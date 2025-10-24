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
import be.kuleuven.gt.grvlfinder.routing.display.RoutePointManager;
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
    private final RoutePointManager pointManager;
    private final ElevationFetcher elevationFetcher;

    private List<GeoPoint> drawnRoute;
    private List<GeoPoint> routeWaypoints; // User-placed waypoints
    private List<PolylineResult> roadNetwork;
    private RoadNetworkGraph graph;
    private PremiumElevationGraphView elevationGraphView;
    private RouteElevationUpdateListener elevationUpdateListener;

    private BikeTypeManager bikeTypeManager;
    private ScoreCalculator scoreCalculator;

    private boolean isRecalculating = false;

    public interface RouteElevationUpdateListener {
        void onRouteElevationUpdated(List<GeoPoint> route);
    }

    public RouteManager(MapView mapView) {
        this.mapView = mapView;
        this.context = mapView.getContext();
        this.displayManager = new RouteDisplayManager(mapView);
        this.pointManager = new RoutePointManager(mapView);
        this.elevationFetcher = new ElevationFetcher(context);
        this.drawnRoute = new ArrayList<>();
        this.routeWaypoints = new ArrayList<>();

        setupPointManager();
    }

    private void setupPointManager() {
        pointManager.setUpdateListener(new RoutePointManager.RoutePointUpdateListener() {
            @Override
            public void onRoutePointMoved(int pointIndex, GeoPoint oldPosition, GeoPoint newPosition) {
                handleWaypointMoved(pointIndex, newPosition);
            }

            @Override
            public void onRoutePointDragInProgress(int pointIndex, GeoPoint currentPosition) {
                // Live preview while dragging - update waypoint position temporarily
                if (pointIndex >= 0 && pointIndex < routeWaypoints.size()) {
                    List<GeoPoint> tempWaypoints = new ArrayList<>(routeWaypoints);
                    tempWaypoints.set(pointIndex, currentPosition);

                    // Quick preview without full recalculation
                    updateRoutePreview(tempWaypoints);
                }
            }
        });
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

        // Add to waypoints list
        routeWaypoints.add(snappedPoint);

        if (routeWaypoints.size() == 1) {
            drawnRoute.add(snappedPoint);
            updateDisplay();
            updateRoutePoints();
            fetchElevation();
            return;
        }

        // Recalculate entire route through all waypoints
        recalculateRouteFromWaypoints();
    }

    /**
     * Update route preview during dragging (fast, no elevation)
     */
    private void updateRoutePreview(List<GeoPoint> tempWaypoints) {
        if (isRecalculating || tempWaypoints.isEmpty()) {
            return;
        }

        List<GeoPoint> previewRoute = new ArrayList<>();
        previewRoute.add(tempWaypoints.get(0));

        for (int i = 0; i < tempWaypoints.size() - 1; i++) {
            GeoPoint start = tempWaypoints.get(i);
            GeoPoint end = tempWaypoints.get(i + 1);

            List<GeoPoint> segment = findPath(start, end);
            if (segment != null && !segment.isEmpty()) {
                previewRoute.addAll(segment);
            } else {
                previewRoute.addAll(interpolateStraightLine(start, end));
            }
        }

        // Update display only, don't update elevation or stored route
        displayManager.updateRouteDisplay(previewRoute);
    }

    /**
     * Recalculate route connecting all waypoints
     */
    private void recalculateRouteFromWaypoints() {
        if (routeWaypoints.isEmpty()) {
            drawnRoute.clear();
            updateDisplay();
            updateRoutePoints();
            return;
        }

        isRecalculating = true;

        List<GeoPoint> newRoute = new ArrayList<>();
        newRoute.add(routeWaypoints.get(0));

        for (int i = 0; i < routeWaypoints.size() - 1; i++) {
            GeoPoint start = routeWaypoints.get(i);
            GeoPoint end = routeWaypoints.get(i + 1);

            List<GeoPoint> segment = findPath(start, end);
            if (segment != null && !segment.isEmpty()) {
                Log.d(TAG, "Path segment " + i + ": " + segment.size() + " points");
                newRoute.addAll(segment);
            } else {
                Log.d(TAG, "Using straight line for segment " + i);
                newRoute.addAll(interpolateStraightLine(start, end));
            }
        }

        drawnRoute = newRoute;
        updateDisplay();
        updateRoutePoints();

        isRecalculating = false;

        fetchElevation();

        Log.d(TAG, "Route recalculated: " + drawnRoute.size() + " points through " +
                routeWaypoints.size() + " waypoints");
    }

    /**
     * Handle waypoint being moved by user
     */
    private void handleWaypointMoved(int waypointIndex, GeoPoint newPosition) {
        if (waypointIndex < 0 || waypointIndex >= routeWaypoints.size()) {
            Log.w(TAG, "Invalid waypoint index: " + waypointIndex);
            return;
        }

        Log.d(TAG, "Moving waypoint " + waypointIndex + " to new position");

        // Snap to nearest road
        GeoPoint snappedPosition = RoadSnapper.snapToNearestRoad(newPosition, roadNetwork);

        // Update waypoint
        routeWaypoints.set(waypointIndex, snappedPosition);

        // Recalculate route
        recalculateRouteFromWaypoints();

        Toast.makeText(context, "Waypoint " + (waypointIndex + 1) + " moved", Toast.LENGTH_SHORT).show();
    }

    /**
     * Update route point markers
     */
    private void updateRoutePoints() {
        pointManager.updateRoutePoints(routeWaypoints);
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
     * Remove last waypoint from route
     */
    public void undoLastSegment() {
        if (routeWaypoints.isEmpty()) {
            return;
        }

        // Remove last waypoint
        routeWaypoints.remove(routeWaypoints.size() - 1);

        // Recalculate route
        recalculateRouteFromWaypoints();

        Toast.makeText(context, "Waypoint removed", Toast.LENGTH_SHORT).show();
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
        routeWaypoints.clear();
        updateDisplay();
        pointManager.clearRoutePoints();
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
     * Get waypoints
     */
    public List<GeoPoint> getWaypoints() {
        return new ArrayList<>(routeWaypoints);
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
        pointManager.cleanup();
    }
}