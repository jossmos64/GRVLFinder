package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.util.Log;
import org.osmdroid.util.GeoPoint;
import java.util.List;

public class GpxElevationHelper {
    private static final String TAG = "GpxElevationHelper";

    public interface ElevationCallback {
        void onElevationAdded(List<GeoPoint> routeWithElevation);
        void onError(String error);
    }

    /**
     * Add elevation data to a drawn route before exporting to GPX
     * Now uses offline SRTM data for fast, reliable elevation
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

        // Create dummy road for hybrid elevation service
        PolylineResult dummyRoad = new PolylineResult(route, 0, new java.util.HashMap<>());
        List<PolylineResult> roads = new java.util.ArrayList<>();
        roads.add(dummyRoad);

        // Use hybrid elevation service (offline SRTM data - much faster!)
        HybridElevationService hybridService = new HybridElevationService(context);
        hybridService.addSlopeDataToRoads(roads, new ElevationService.RoadElevationCallback() {
            @Override
            public void onSuccess(List<PolylineResult> updatedResults) {
                Log.d(TAG, "✓ Elevation data fetched successfully from offline tiles");

                // Get the updated points with elevation
                List<GeoPoint> routeWithElevation = updatedResults.get(0).getPoints();

                callback.onElevationAdded(routeWithElevation);
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Failed to fetch elevation: " + error);
                callback.onError(error);
            }
        });
    }
}