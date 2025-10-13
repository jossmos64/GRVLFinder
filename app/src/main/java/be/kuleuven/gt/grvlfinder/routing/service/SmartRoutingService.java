package be.kuleuven.gt.grvlfinder.routing.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.gpx_analysis.ScoreCalculator;
import be.kuleuven.gt.grvlfinder.maps.OverpassServiceSync;
import be.kuleuven.gt.grvlfinder.routing.analysis.RouteMetricsCalculator;
import be.kuleuven.gt.grvlfinder.routing.graph.RoadGraphNode;
import be.kuleuven.gt.grvlfinder.routing.graph.RoadNetworkGraph;
import be.kuleuven.gt.grvlfinder.routing.model.RouteMetrics;
import be.kuleuven.gt.grvlfinder.routing.pathfinding.AStarPathfinder;

/**
 * Smart routing service with bike-type aware path planning
 */
public class SmartRoutingService {
    private static final String TAG = "SmartRoutingService";
    private static final double BBOX_EXPANSION_FACTOR = 0.2;

    private final Context context;
    private final BikeTypeManager bikeTypeManager;
    private final ScoreCalculator scoreCalculator;
    private final ExecutorService executor;

    public SmartRoutingService(Context context, BikeTypeManager bikeTypeManager,
                               ScoreCalculator scoreCalculator) {
        this.context = context.getApplicationContext();
        this.bikeTypeManager = bikeTypeManager;
        this.scoreCalculator = scoreCalculator;
        this.executor = Executors.newSingleThreadExecutor();
    }

    public interface SmartRoutingCallback {
        void onRouteCalculated(List<GeoPoint> route, RouteMetrics metrics);
        void onError(String error);
    }

    /**
     * Calculate optimal route based on bike type preferences
     */
    public void calculateRoute(GeoPoint start, GeoPoint end, SmartRoutingCallback callback) {
        Handler mainHandler = new Handler(Looper.getMainLooper());

        executor.execute(() -> {
            try {
                // Fetch road network
                BoundingBox bbox = createExpandedBBox(start, end);
                Log.d(TAG, "Fetching road network in bbox");

                List<PolylineResult> roads = OverpassServiceSync.fetchDataSync(bbox, scoreCalculator);

                if (roads == null || roads.isEmpty()) {
                    mainHandler.post(() -> callback.onError("No roads found in area"));
                    return;
                }

                Log.d(TAG, "Found " + roads.size() + " roads");

                // Build weighted graph
                RoadNetworkGraph graph = new RoadNetworkGraph();
                graph.buildWeightedGraph(roads);

                // Find nearest nodes
                RoadGraphNode startNode = graph.findNearestNode(start);
                RoadGraphNode endNode = graph.findNearestNode(end);

                if (startNode == null || endNode == null) {
                    mainHandler.post(() ->
                            callback.onError("Cannot connect start/end to road network"));
                    return;
                }

                Log.d(TAG, "Running pathfinding...");

                // Find optimal path
                AStarPathfinder pathfinder = new AStarPathfinder();
                List<GeoPoint> route = pathfinder.findDetailedPath(
                        startNode, endNode, start, end);

                if (route == null || route.isEmpty()) {
                    mainHandler.post(() -> callback.onError("No route found"));
                    return;
                }

                // Calculate metrics
                RouteMetrics metrics = RouteMetricsCalculator.calculateMetrics(route, roads);

                Log.d(TAG, String.format("Route found: %.1f km with %d points",
                        metrics.getTotalDistanceKm(), route.size()));

                mainHandler.post(() -> callback.onRouteCalculated(route, metrics));

            } catch (Exception e) {
                Log.e(TAG, "Routing error", e);
                mainHandler.post(() -> callback.onError("Routing failed: " + e.getMessage()));
            }
        });
    }

    /**
     * Create expanded bounding box for road network fetch
     */
    private BoundingBox createExpandedBBox(GeoPoint start, GeoPoint end) {
        double minLat = Math.min(start.getLatitude(), end.getLatitude());
        double maxLat = Math.max(start.getLatitude(), end.getLatitude());
        double minLon = Math.min(start.getLongitude(), end.getLongitude());
        double maxLon = Math.max(start.getLongitude(), end.getLongitude());

        double latMargin = (maxLat - minLat) * BBOX_EXPANSION_FACTOR;
        double lonMargin = (maxLon - minLon) * BBOX_EXPANSION_FACTOR;

        return new BoundingBox(
                maxLat + latMargin, maxLon + lonMargin,
                minLat - latMargin, minLon - lonMargin
        );
    }

    public void shutdown() {
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
    }
}