package be.kuleuven.gt.grvlfinder.elevation;

import android.content.Context;
import android.util.Log;
import org.osmdroid.util.GeoPoint;
import java.util.ArrayList;
import java.util.List;

public class GpxElevationHelper {
    private static final String TAG = "GpxElevationHelper";

    public interface ElevationCallback {
        void onElevationAdded(List<GeoPoint> routeWithElevation);
        void onError(String error);
    }

    /**
     * Add elevation data to a drawn route before exporting to GPX
     * Uses offline SRTM data for fast, reliable elevation
     */
    public static void addElevationToRoute(Context context, List<GeoPoint> route, ElevationCallback callback) {
        if (route == null || route.isEmpty()) {
            callback.onError("No route provided");
            return;
        }

        // Check if route already has elevation data
        boolean hasElevation = false;
        for (GeoPoint point : route) {
            if (point.getAltitude() != 0.0) {
                hasElevation = true;
                break;
            }
        }

        if (hasElevation) {
            Log.d(TAG, "Route already has elevation data");
            callback.onElevationAdded(route);
            return;
        }

        Log.d(TAG, "Fetching elevation data from offline SRTM tiles for " + route.size() + " points");

        // Fetch elevation in background thread
        new Thread(() -> {
            try {
                OfflineElevationService elevService = new OfflineElevationService(context);
                List<GeoPoint> routeWithElevation = new ArrayList<>();

                // Fetch elevation for each point
                for (int i = 0; i < route.size(); i++) {
                    GeoPoint point = route.get(i);
                    double elevation = elevService.getElevation(point);

                    GeoPoint updatedPoint = new GeoPoint(point.getLatitude(), point.getLongitude());
                    updatedPoint.setAltitude(elevation);
                    routeWithElevation.add(updatedPoint);

                    if (i % 50 == 0) {
                        Log.d(TAG, String.format("Fetching elevation: %d/%d points", i, route.size()));
                    }
                }

                // Calculate distances for cleaning
                List<Double> distances = new ArrayList<>();
                double cumulative = 0.0;
                distances.add(0.0);
                for (int i = 1; i < routeWithElevation.size(); i++) {
                    cumulative += routeWithElevation.get(i-1).distanceToAsDouble(routeWithElevation.get(i));
                    distances.add(cumulative);
                }

                // Extract raw elevations
                List<Double> rawElevations = new ArrayList<>();
                for (GeoPoint p : routeWithElevation) {
                    rawElevations.add(p.getAltitude());
                }

                // Clean elevations
                List<Double> cleanedElevations = ElevationCleanerAdvanced.clean(rawElevations, distances);

                // Apply cleaned elevations
                for (int i = 0; i < routeWithElevation.size() && i < cleanedElevations.size(); i++) {
                    routeWithElevation.get(i).setAltitude(cleanedElevations.get(i));
                }

                // Return to main thread
                if (context instanceof android.app.Activity) {
                    ((android.app.Activity) context).runOnUiThread(() -> {
                        Log.d(TAG, "✓ Elevation data fetched and cleaned successfully");
                        callback.onElevationAdded(routeWithElevation);
                    });
                }

            } catch (Exception e) {
                Log.e(TAG, "Error fetching elevation data", e);
                if (context instanceof android.app.Activity) {
                    ((android.app.Activity) context).runOnUiThread(() -> {
                        callback.onError("Failed to fetch elevation: " + e.getMessage());
                    });
                }
            }
        }).start();
    }
}