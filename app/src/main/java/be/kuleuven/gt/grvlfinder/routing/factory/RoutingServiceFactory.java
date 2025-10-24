package be.kuleuven.gt.grvlfinder.routing.factory;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.ScoreCalculator;
import be.kuleuven.gt.grvlfinder.routing.service.OSRMRoutingService;
import be.kuleuven.gt.grvlfinder.routing.service.SmartRoutingService;

/**
 * Factory for creating routing service instances
 */
public class RoutingServiceFactory {

    public enum RoutingMode {
        SMART,      // Bike-aware routing
        OSRM,       // External OSRM service
        DIRECT      // Straight line
    }

    /**
     * Create routing service based on preferences
     */
    public static Object createRoutingService(Context context,
                                              BikeTypeManager bikeTypeManager,
                                              ScoreCalculator scoreCalculator) {
        RoutingMode mode = getRoutingMode(context);

        switch (mode) {
            case SMART:
                return new SmartRoutingService(context, bikeTypeManager, scoreCalculator);

            case OSRM:
                return new OSRMRoutingService(context);

            case DIRECT:
            default:
                return null; // Direct line handled by RouteManager
        }
    }

    /**
     * Get routing mode from preferences
     */
    public static RoutingMode getRoutingMode(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String modeStr = prefs.getString("routing_mode", "smart");

        switch (modeStr.toLowerCase()) {
            case "osrm":
                return RoutingMode.OSRM;
            case "direct":
                return RoutingMode.DIRECT;
            case "smart":
            default:
                return RoutingMode.SMART;
        }
    }

    /**
     * Check if road snapping is enabled
     */
    public static boolean isSnapEnabled(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getBoolean("enable_road_snapping", true);
    }

    /**
     * Get snap distance from preferences
     */
    public static double getSnapDistance(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String distanceStr = prefs.getString("snap_distance", "500");
        try {
            return Double.parseDouble(distanceStr);
        } catch (NumberFormatException e) {
            return 500.0;
        }
    }

    /**
     * Check if elevation fetching is enabled
     */
    public static boolean isElevationEnabled(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getBoolean("enable_elevation_fetch", true);
    }

    /**
     * Check if elevation cleaning is enabled
     */
    public static boolean isElevationCleaningEnabled(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getBoolean("enable_elevation_cleaning", true);
    }
}