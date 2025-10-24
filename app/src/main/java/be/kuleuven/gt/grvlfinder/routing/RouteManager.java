package be.kuleuven.gt.grvlfinder.routing;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.Nullable;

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
 * HYBRID: Main route management compatible with both osmdroid and Mapsforge
 * Gracefully handles offline Mapsforge mode with limited functionality
 */
public class RouteManager {
    private static final String TAG = "RouteManager";
    private static final int UNDO_SEGMENT_MAX_POINTS = 100;
    private static final double UNDO_SEGMENT_MAX_DISTANCE = 300.0;

    private final Context context;
    @Nullable
    private final MapView mapView;
    @Nullable
    private final RouteDisplayManager displayManager;
    @Nullable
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
    private final boolean isMapsforgeMode;

    public interface RouteElevationUpdateListener {
        void onRouteElevationUpdated(List<GeoPoint> route);
    }

    /**
     * FIXED: Constructor with null-safety for Mapsforge compatibility
     * @param mapView Can be null when using Mapsforge offline maps
     */
    public RouteManager(@Nullable MapView mapView) {
        this(mapView, null);
    }

    /**
     * Constructor with explicit context for Mapsforge mode
     * @param mapView Can be null when using Mapsforge offline maps
     * @param fallbackContext Context to use when mapView is null
     */
    public RouteManager(@Nullable MapView mapView, @Nullable Context fallbackContext) {
        this.mapView = mapView;

        // CRITICAL: Handle null mapView (Mapsforge mode)
        if (mapView != null) {
            this.context = mapView.getContext();
            this.displayManager = new RouteDisplayManager(mapView);
            this.pointManager = new RoutePointManager(mapView);
            this.isMapsforgeMode = false;
            Log.d(TAG, "✅ RouteManager initialized in osmdroid mode");
        } else {
            // Mapsforge mode - limited functionality
            this.context = fallbackContext;
            this.displayManager = null;
            this.pointManager = null;
            this.isMapsforgeMode = true;
            Log.w(TAG, "⚠️ RouteManager initialized in Mapsforge mode (display features disabled)");
        }

        // ElevationFetcher needs a context - use fallback if available
        Context elevationContext = context != null ? context : fallbackContext;
        this.elevationFetcher = new ElevationFetcher(elevationContext);

        this.drawnRoute = new ArrayList<>();
        this.routeWaypoints = new ArrayList<>();

        if (pointManager != null) {
            setupPointManager();
        }
    }

    private void setupPointManager() {
        if (pointManager == null) return;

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
        if (elevationGraphView != null) {
            elevationGraphView.setBikeTypeManager(bikeTypeManager);
        }
    }

    public void setElevationGraphView(PremiumElevationGraphView elevationGraphView) {
        this.elevationGraphView = elevationGraphView;
        if (bikeTypeManager != null) {
            elevationGraphView.setBikeTypeManager(bikeTypeManager);
        }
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
     * Works in both modes but visual feedback only in osmdroid mode
     */
    public void addPointToRoute(GeoPoint tappedPoint) {
        setRouteProcessing(true);
        if (isMapsforgeMode) {
            Log.w(TAG, "⚠️ Visual route drawing not supported in Mapsforge mode");
            // Still process route internally for data/export purposes
            routeWaypoints.add(tappedPoint);
            recalculateRouteFromWaypoints();
            return;
        }

        GeoPoint snappedPoint = RoadSnapper.snapToNearestRoad(tappedPoint, roadNetwork);

        if (displayManager != null) {
            displayManager.showSnapMarker(snappedPoint);
        }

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
        if (isRecalculating || tempWaypoints.isEmpty() || isMapsforgeMode) {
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

        // Use optimized preview rendering with aggressive simplification
        if (displayManager != null) {
            displayManager.updateRoutePreview(previewRoute); // NEW METHOD
        }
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

        if (context != null) {
            Toast.makeText(context, "Waypoint " + (waypointIndex + 1) + " moved",
                    Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Update route point markers (only in osmdroid mode)
     */
    private void updateRoutePoints() {
        if (pointManager != null) {
            pointManager.updateRoutePoints(routeWaypoints);
        }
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

        if (context != null) {
            Toast.makeText(context, "Waypoint removed", Toast.LENGTH_SHORT).show();
        }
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
                // Handle context being null in Mapsforge mode
                if (context instanceof Activity) {
                    ((Activity) context).runOnUiThread(() -> handleElevationUpdate(routeWithElevation));
                } else {
                    handleElevationUpdate(routeWithElevation);
                }
            }

            @Override
            public void onProgress(int current, int total) {
                // Optional: Update UI with progress
            }

            @Override
            public void onError(String error) {
                if (context instanceof Activity) {
                    ((Activity) context).runOnUiThread(() -> {
                        if (context != null) {
                            Toast.makeText(context, "Elevation fetch failed",
                                    Toast.LENGTH_SHORT).show();
                        }
                        updateElevationGraph();
                    });
                }
            }
        });
    }

    /**
     * Handle elevation data update
     */
    private void handleElevationUpdate(List<GeoPoint> routeWithElevation) {
        drawnRoute.clear();
        drawnRoute.addAll(routeWithElevation);

        Log.d(TAG, "✅ Elevation data updated");
        updateElevationGraph();

        if (elevationUpdateListener != null) {
            elevationUpdateListener.onRouteElevationUpdated(new ArrayList<>(drawnRoute));
        }
    }

    /**
     * Update elevation graph display
     */
    private void updateElevationGraph() {
        if (elevationGraphView == null) {
            setRouteProcessing(false);
            return;
        }

        if (drawnRoute.isEmpty()) {
            elevationGraphView.clearData();
            setRouteProcessing(false);
            return;
        }

        Log.d(TAG, "Updating elevation graph: " + drawnRoute.size() + " points");

        if (roadNetwork != null && !roadNetwork.isEmpty()) {
            elevationGraphView.updateRoute(new ArrayList<>(drawnRoute), roadNetwork);
        } else {
            elevationGraphView.updateRoute(new ArrayList<>(drawnRoute));
        }
        setRouteProcessing(false);
    }

    private void setRouteProcessing(boolean processing) {
        if (!(context instanceof android.app.Activity)) return;
        android.app.Activity act = (android.app.Activity) context;
        act.runOnUiThread(() -> {
            android.view.View overlay = act.findViewById(be.kuleuven.gt.grvlfinder.R.id.routeBlockingOverlay);
            if (overlay != null) {
                overlay.setVisibility(processing ? android.view.View.VISIBLE : android.view.View.GONE);
            }
        });
    }

    /**
     * Update route display (only in osmdroid mode)
     */
    private void updateDisplay() {
        if (displayManager != null) {
            displayManager.updateRouteDisplay(drawnRoute);

            // Log performance stats
            Log.d(TAG, "Route display: " + displayManager.getPerformanceStats());
        }
    }

    /**
     * Clear entire route
     */
    public void clearRoute() {
        drawnRoute.clear();
        routeWaypoints.clear();
        updateDisplay();

        if (pointManager != null) {
            pointManager.clearRoutePoints();
        }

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
     * Check if in Mapsforge mode
     */
    public boolean isMapsforgeMode() {
        return isMapsforgeMode;
    }

    /**
     * Check if visual display is available
     */
    public boolean isVisualDisplayAvailable() {
        return !isMapsforgeMode && displayManager != null;
    }

    /**
     * Get route statistics (works in both modes)
     */
    public RouteStats getRouteStats() {
        if (drawnRoute.size() < 2) {
            return new RouteStats(0, 0, 0);
        }

        double totalDistance = 0;
        double elevationGain = 0;
        double elevationLoss = 0;

        for (int i = 0; i < drawnRoute.size() - 1; i++) {
            GeoPoint p1 = drawnRoute.get(i);
            GeoPoint p2 = drawnRoute.get(i + 1);

            totalDistance += p1.distanceToAsDouble(p2);

            double elevDiff = p2.getAltitude() - p1.getAltitude();
            if (elevDiff > 0) {
                elevationGain += elevDiff;
            } else {
                elevationLoss += Math.abs(elevDiff);
            }
        }

        return new RouteStats(totalDistance, elevationGain, elevationLoss);
    }

    /**
     * Route statistics container
     */
    public static class RouteStats {
        public final double distanceMeters;
        public final double elevationGainMeters;
        public final double elevationLossMeters;

        public RouteStats(double distance, double gain, double loss) {
            this.distanceMeters = distance;
            this.elevationGainMeters = gain;
            this.elevationLossMeters = loss;
        }

        public double getDistanceKm() {
            return distanceMeters / 1000.0;
        }

        @Override
        public String toString() {
            return String.format("Distance: %.2f km, Elevation: +%.0fm / -%.0fm",
                    getDistanceKm(), elevationGainMeters, elevationLossMeters);
        }
    }

    /**
     * Clean up resources
     */
    public void cleanup() {
        elevationFetcher.shutdown();

        if (pointManager != null) {
            pointManager.cleanup();
        }
    }
}