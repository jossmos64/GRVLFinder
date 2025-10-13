package be.kuleuven.gt.grvlfinder.routing;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PremiumElevationGraphView;
import be.kuleuven.gt.grvlfinder.gpx_analysis.ScoreCalculator;
import be.kuleuven.gt.grvlfinder.routing.display.RouteDisplayManager;
import be.kuleuven.gt.grvlfinder.routing.elevation.ElevationFetcher;
import be.kuleuven.gt.grvlfinder.routing.graph.RoadGraphNode;
import be.kuleuven.gt.grvlfinder.routing.graph.RoadNetworkGraph;
import be.kuleuven.gt.grvlfinder.routing.pathfinding.AStarPathfinder;
import be.kuleuven.gt.grvlfinder.routing.utils.RoadSnapper;

/**
 * Main route management and interactive drawing
 */
public class RouteManager {
    private static final String TAG = "RouteManager";
    private static final int UNDO_SEGMENT_MAX_POINTS = 100;
    private static final double UNDO_SEGMENT_MAX_DISTANCE = 300.0;

    private final Context context;
    private final MapView mapView;
    private final RouteDisplayManager displayManager;
    private final ElevationFetcher elevationFetcher;

    private List<GeoPoint> drawnRoute;
    private List<PolylineResult> roadNetwork;
    private RoadNetworkGraph graph;
    private PremiumElevationGraphView elevationGraphView;
    private RouteElevationUpdateListener elevationUpdateListener;

    private BikeTypeManager bikeTypeManager;
    private ScoreCalculator scoreCalculator;

    public interface RouteElevationUpdateListener {
        void onRouteElevationUpdated(List<GeoPoint> route);
    }

    public RouteManager(MapView mapView) {
        this.mapView = mapView;
        this.context = mapView.getContext();
        this.displayManager = new RouteDisplayManager(mapView);
        this.elevationFetcher = new ElevationFetcher(context);
        this.drawnRoute = new ArrayList<>();
    }

    public void setDependencies(BikeTypeManager bikeTypeManager, ScoreCalculator scoreCalculator) {
        this.bikeTypeManager = bikeTypeManager;
        this.scoreCalculator = scoreCalculator;
    }

    public void setElevationGraphView(PremiumElevationGraphView elevationGraphView) {
        this.elevationGraphView = elevationGraphView;
        Log.d(TAG, "Elevation graph view connected");
    }

    public void setElevationUpdateListener(RouteElevationUpdateListener listener) {
        this.elevationUpdateListener = listener;
    }

    /**
     * Set available road network for snapping and pathfinding
     */
    public void setRoadNetwork(List<PolylineResult> roads) {
        this.roadNetwork = roads;

        if (roads != null && !roads.isEmpty()) {
            graph = new RoadNetworkGraph();
            graph.buildFromRoads(roads);
            Log.d(TAG, "Road network updated: " + graph.getNodeCount() + " nodes");
        } else {
            graph = null;
        }
    }

    /**
     * Add point to route with snapping and pathfinding
     */
    public void addPointToRoute(GeoPoint tappedPoint) {
        GeoPoint snappedPoint = RoadSnapper.snapToNearestRoad(tappedPoint, roadNetwork);
        displayManager.showSnapMarker(snappedPoint);

        if (drawnRoute.isEmpty()) {
            drawnRoute.add(snappedPoint);
            updateDisplay();
            fetchElevation();
            return;
        }

        GeoPoint lastPoint = drawnRoute.get(drawnRoute.size() - 1);
        List<GeoPoint> pathSegment = findPath(lastPoint, snappedPoint);

        if (pathSegment != null && !pathSegment.isEmpty()) {
            Log.d(TAG, "Added path segment: " + pathSegment.size() + " points");
            drawnRoute.addAll(pathSegment);
        } else {
            Log.d(TAG, "Pathfinding failed, using straight line");
            drawnRoute.addAll(interpolateStraightLine(lastPoint, snappedPoint));
        }

        updateDisplay();
        fetchElevation();
    }

    /**
     * Find path between two points using A*
     */
    private List<GeoPoint> findPath(GeoPoint start, GeoPoint end) {
        if (graph == null || graph.isEmpty()) {
            return null;
        }

        RoadGraphNode startNode = graph.findNearestNode(start);
        RoadGraphNode endNode = graph.findNearestNode(end);

        if (startNode == null || endNode == null) {
            Log.d(TAG, "Cannot find nodes in graph");
            return null;
        }

        AStarPathfinder pathfinder = new AStarPathfinder();
        return pathfinder.findDetailedPath(startNode, endNode, start, end);
    }

    /**
     * Create straight line interpolation as fallback
     */
    private List<GeoPoint> interpolateStraightLine(GeoPoint start, GeoPoint end) {
        double distance = start.distanceToAsDouble(end);
        int numSegments = Math.max(1, (int) (distance / 30.0));

        List<GeoPoint> points = new ArrayList<>();
        for (int i = 1; i <= numSegments; i++) {
            double ratio = (double) i / numSegments;
            double lat = start.getLatitude() + ratio * (end.getLatitude() - start.getLatitude());
            double lon = start.getLongitude() + ratio * (end.getLongitude() - start.getLongitude());
            points.add(new GeoPoint(lat, lon));
        }

        return points;
    }

    /**
     * Remove last segment from route
     */
    public void undoLastSegment() {
        if (drawnRoute.isEmpty()) {
            return;
        }

        int originalSize = drawnRoute.size();

        if (originalSize == 1) {
            drawnRoute.clear();
        } else {
            GeoPoint lastPoint = drawnRoute.get(originalSize - 1);
            int removeCount = 0;

            for (int i = originalSize - 2; i >= 0 && removeCount < UNDO_SEGMENT_MAX_POINTS; i--) {
                double distance = drawnRoute.get(i).distanceToAsDouble(lastPoint);
                removeCount++;
                if (distance > UNDO_SEGMENT_MAX_DISTANCE) {
                    break;
                }
            }

            for (int i = 0; i < removeCount && !drawnRoute.isEmpty(); i++) {
                drawnRoute.remove(drawnRoute.size() - 1);
            }
        }

        updateDisplay();
        updateElevationGraph();
        Toast.makeText(context, "Segment removed", Toast.LENGTH_SHORT).show();
    }

    /**
     * Fetch elevation data for entire route
     */
    private void fetchElevation() {
        if (drawnRoute.isEmpty()) {
            return;
        }

        elevationFetcher.fetchElevationAsync(drawnRoute, new ElevationFetcher.ElevationCallback() {
            @Override
            public void onElevationFetched(List<GeoPoint> routeWithElevation) {
                ((Activity) context).runOnUiThread(() -> {
                    drawnRoute.clear();
                    drawnRoute.addAll(routeWithElevation);

                    Log.d(TAG, "✓ Elevation data updated");
                    updateElevationGraph();

                    if (elevationUpdateListener != null) {
                        elevationUpdateListener.onRouteElevationUpdated(
                                new ArrayList<>(drawnRoute));
                    }
                });
            }

            @Override
            public void onProgress(int current, int total) {
                // Optional: Update UI with progress
            }

            @Override
            public void onError(String error) {
                ((Activity) context).runOnUiThread(() -> {
                    Toast.makeText(context, "Elevation fetch failed", Toast.LENGTH_SHORT).show();
                    updateElevationGraph();
                });
            }
        });
    }

    /**
     * Update elevation graph display
     */
    private void updateElevationGraph() {
        if (elevationGraphView == null) {
            return;
        }

        if (drawnRoute.isEmpty()) {
            elevationGraphView.clearData();
            return;
        }

        Log.d(TAG, "Updating elevation graph: " + drawnRoute.size() + " points");

        if (roadNetwork != null && !roadNetwork.isEmpty()) {
            elevationGraphView.updateRoute(new ArrayList<>(drawnRoute), roadNetwork);
        } else {
            elevationGraphView.updateRoute(new ArrayList<>(drawnRoute));
        }
    }

    /**
     * Update route display
     */
    private void updateDisplay() {
        displayManager.updateRouteDisplay(drawnRoute);
    }

    /**
     * Clear entire route
     */
    public void clearRoute() {
        drawnRoute.clear();
        updateDisplay();
        if (elevationGraphView != null) {
            elevationGraphView.clearData();
        }
    }

    /**
     * Get current route
     */
    public List<GeoPoint> getDrawnRoute() {
        return new ArrayList<>(drawnRoute);
    }

    /**
     * Check if route exists
     */
    public boolean hasRoute() {
        return !drawnRoute.isEmpty();
    }

    /**
     * Clean up resources
     */
    public void cleanup() {
        elevationFetcher.shutdown();
    }
}