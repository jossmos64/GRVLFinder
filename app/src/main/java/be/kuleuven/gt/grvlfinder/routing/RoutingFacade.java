package be.kuleuven.gt.grvlfinder.routing;

import android.content.Context;
import android.util.Log;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.List;

import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PremiumElevationGraphView;
import be.kuleuven.gt.grvlfinder.gpx_analysis.ScoreCalculator;
import be.kuleuven.gt.grvlfinder.routing.factory.RoutingServiceFactory;
import be.kuleuven.gt.grvlfinder.routing.model.RouteMetrics;
import be.kuleuven.gt.grvlfinder.routing.service.OSRMRoutingService;
import be.kuleuven.gt.grvlfinder.routing.service.SmartRoutingService;

/**
 * Simplified facade for routing functionality
 * Provides unified interface to all routing features
 */
public class RoutingFacade {
    private static final String TAG = "RoutingFacade";

    private final Context context;
    private final RouteManager routeManager;
    private final BikeTypeManager bikeTypeManager;
    private final ScoreCalculator scoreCalculator;

    private SmartRoutingService smartRoutingService;
    private OSRMRoutingService osrmRoutingService;

    public RoutingFacade(MapView mapView, BikeTypeManager bikeTypeManager,
                         ScoreCalculator scoreCalculator) {
        this.context = mapView.getContext();
        this.routeManager = new RouteManager(mapView);
        this.bikeTypeManager = bikeTypeManager;
        this.scoreCalculator = scoreCalculator;

        routeManager.setDependencies(bikeTypeManager, scoreCalculator);
        initializeServices();
    }

    private void initializeServices() {
        smartRoutingService = new SmartRoutingService(context, bikeTypeManager, scoreCalculator);
        osrmRoutingService = new OSRMRoutingService(context);
    }

    /**
     * Set road network for interactive drawing
     */
    public void setRoadNetwork(List<PolylineResult> roads) {
        routeManager.setRoadNetwork(roads);
    }

    /**
     * Set elevation graph view
     */
    public void setElevationGraphView(PremiumElevationGraphView graphView) {
        routeManager.setElevationGraphView(graphView);
    }

    /**
     * Set elevation update listener
     */
    public void setElevationUpdateListener(RouteManager.RouteElevationUpdateListener listener) {
        routeManager.setElevationUpdateListener(listener);
    }

    /**
     * Add waypoint to interactive route
     */
    public void addWaypoint(GeoPoint point) {
        routeManager.addPointToRoute(point);
    }

    /**
     * Undo last segment
     */
    public void undoLastSegment() {
        routeManager.undoLastSegment();
    }

    /**
     * Clear current route
     */
    public void clearRoute() {
        routeManager.clearRoute();
    }

    /**
     * Get current route
     */
    public List<GeoPoint> getCurrentRoute() {
        return routeManager.getDrawnRoute();
    }

    /**
     * Check if route exists
     */
    public boolean hasRoute() {
        return routeManager.hasRoute();
    }

    /**
     * Calculate smart route between two points
     */
    public void calculateSmartRoute(GeoPoint start, GeoPoint end, RouteCallback callback) {
        smartRoutingService.calculateRoute(start, end,
                new SmartRoutingService.SmartRoutingCallback() {
                    @Override
                    public void onRouteCalculated(List<GeoPoint> route, RouteMetrics metrics) {
                        Log.d(TAG, "Smart route calculated: " + metrics.getSummary());
                        if (callback != null) {
                            callback.onSuccess(route, metrics);
                        }
                    }

                    @Override
                    public void onError(String error) {
                        Log.e(TAG, "Smart routing error: " + error);
                        if (callback != null) {
                            callback.onError(error);
                        }
                    }
                });
    }

    /**
     * Calculate OSRM route between two points
     */
    public void calculateOSRMRoute(GeoPoint start, GeoPoint end, RouteCallback callback) {
        osrmRoutingService.calculateRoute(start, end,
                new OSRMRoutingService.RoutingCallback() {
                    @Override
                    public void onRouteCalculated(List<GeoPoint> route) {
                        Log.d(TAG, "OSRM route calculated with " + route.size() + " points");
                        if (callback != null) {
                            callback.onSuccess(route, null);
                        }
                    }

                    @Override
                    public void onError(String error) {
                        Log.e(TAG, "OSRM routing error: " + error);
                        if (callback != null) {
                            callback.onError(error);
                        }
                    }
                });
    }

    /**
     * Calculate route using configured service
     */
    public void calculateRoute(GeoPoint start, GeoPoint end, RouteCallback callback) {
        RoutingServiceFactory.RoutingMode mode = RoutingServiceFactory.getRoutingMode(context);

        switch (mode) {
            case SMART:
                calculateSmartRoute(start, end, callback);
                break;
            case OSRM:
                calculateOSRMRoute(start, end, callback);
                break;
            case DIRECT:
                // Simple direct line
                List<GeoPoint> directRoute = List.of(start, end);
                if (callback != null) {
                    callback.onSuccess(directRoute, null);
                }
                break;
        }
    }

    /**
     * Clean up resources
     */
    public void cleanup() {
        routeManager.cleanup();
        if (smartRoutingService != null) {
            smartRoutingService.shutdown();
        }
        if (osrmRoutingService != null) {
            osrmRoutingService.shutdown();
        }
    }

    /**
     * Unified route callback interface
     */
    public interface RouteCallback {
        void onSuccess(List<GeoPoint> route, RouteMetrics metrics);
        void onError(String error);
    }
}