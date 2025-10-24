package be.kuleuven.gt.grvlfinder.routing.elevation;

import android.content.Context;
import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import be.kuleuven.gt.grvlfinder.elevation.ElevationCleanerAdvanced;
import be.kuleuven.gt.grvlfinder.elevation.OfflineElevationService;
import be.kuleuven.gt.grvlfinder.routing.utils.GeometryUtils;

/**
 * Fetch and process elevation data for routes
 */
public class ElevationFetcher {
    private static final String TAG = "ElevationFetcher";
    private static final int PROGRESS_LOG_INTERVAL = 50;

    private final Context context;
    private final ExecutorService executor;

    public ElevationFetcher(Context context) {
        this.context = context.getApplicationContext();
        this.executor = Executors.newSingleThreadExecutor();
    }

    public interface ElevationCallback {
        void onElevationFetched(List<GeoPoint> routeWithElevation);
        void onProgress(int current, int total);
        void onError(String error);
    }

    /**
     * Fetch elevation data for route asynchronously
     */
    public void fetchElevationAsync(List<GeoPoint> route, ElevationCallback callback) {
        if (route == null || route.isEmpty()) {
            if (callback != null) {
                callback.onError("Route is empty");
            }
            return;
        }

        executor.execute(() -> {
            try {
                List<GeoPoint> result = fetchElevationSync(route, callback);
                if (callback != null) {
                    callback.onElevationFetched(result);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error fetching elevation", e);
                if (callback != null) {
                    callback.onError(e.getMessage());
                }
            }
        });
    }

    /**
     * Fetch elevation data synchronously
     */
    public List<GeoPoint> fetchElevationSync(List<GeoPoint> route, ElevationCallback callback) {
        Log.d(TAG, "Fetching elevation for " + route.size() + " points");

        OfflineElevationService elevService = new OfflineElevationService(context);
        List<GeoPoint> updatedRoute = new ArrayList<>();

        // Fetch elevation for each point
        for (int i = 0; i < route.size(); i++) {
            GeoPoint point = route.get(i);
            double elevation = elevService.getElevation(point);

            GeoPoint updatedPoint = new GeoPoint(point.getLatitude(), point.getLongitude());
            updatedPoint.setAltitude(elevation);
            updatedRoute.add(updatedPoint);

            // Report progress
            if (callback != null && i % PROGRESS_LOG_INTERVAL == 0) {
                final int current = i;
                callback.onProgress(current, route.size());
            }
        }

        // Clean elevations
        List<GeoPoint> cleanedRoute = cleanElevations(updatedRoute);

        Log.d(TAG, "✓ Elevation fetching complete");
        return cleanedRoute;
    }

    /**
     * Clean elevation data using advanced cleaner
     */
    private List<GeoPoint> cleanElevations(List<GeoPoint> route) {
        // Calculate distances
        List<Double> distances = GeometryUtils.calculateCumulativeDistances(route);

        // Extract raw elevations
        List<Double> rawElevations = new ArrayList<>();
        for (GeoPoint point : route) {
            rawElevations.add(point.getAltitude());
        }

        Log.d(TAG, "Raw elevation sample: " +
                rawElevations.subList(0, Math.min(10, rawElevations.size())));

        // Clean elevations
        List<Double> cleanedElevations = ElevationCleanerAdvanced.clean(rawElevations, distances);

        Log.d(TAG, "Cleaned elevation sample: " +
                cleanedElevations.subList(0, Math.min(10, cleanedElevations.size())));

        // Apply cleaned elevations
        List<GeoPoint> cleanedRoute = new ArrayList<>();
        for (int i = 0; i < route.size() && i < cleanedElevations.size(); i++) {
            GeoPoint point = route.get(i);
            GeoPoint cleanedPoint = new GeoPoint(point.getLatitude(), point.getLongitude());
            cleanedPoint.setAltitude(cleanedElevations.get(i));
            cleanedRoute.add(cleanedPoint);
        }

        return cleanedRoute;
    }

    /**
     * Shutdown executor
     */
    public void shutdown() {
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
    }
}