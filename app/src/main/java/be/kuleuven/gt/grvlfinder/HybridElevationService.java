package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import org.osmdroid.util.GeoPoint;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Hybrid elevation service that uses offline SRTM data
 */
public class HybridElevationService {
    private static final String TAG = "HybridElevationService";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    private OfflineElevationService offlineService;
    private Context context;

    public HybridElevationService(Context context) {
        this.context = context;
        this.offlineService = new OfflineElevationService(context);
    }

    /**
     * Get elevations for multiple points (fast, no API calls needed!)
     */
    public void getElevations(List<GeoPoint> points, ElevationCallback callback) {
        executor.execute(() -> {
            try {
                List<Double> elevations = new ArrayList<>();

                for (GeoPoint point : points) {
                    double elevation = offlineService.getElevation(point);
                    elevations.add(elevation);
                }

                new Handler(Looper.getMainLooper()).post(() -> {
                    callback.onSuccess(elevations);
                });

            } catch (Exception e) {
                Log.e(TAG, "Error getting elevations", e);
                new Handler(Looper.getMainLooper()).post(() -> {
                    callback.onError(e.getMessage());
                });
            }
        });
    }

    /**
     * Add elevation data to roads (replaces ElevationService.addSlopeDataToRoads)
     */
    public void addSlopeDataToRoads(List<PolylineResult> roads,
                                    ElevationService.RoadElevationCallback callback) {
        executor.execute(() -> {
            try {
                Log.d(TAG, "Adding elevation data to " + roads.size() + " roads (offline)");

                int roadsProcessed = 0;

                for (PolylineResult road : roads) {
                    List<GeoPoint> points = road.getPoints();

                    // Get elevation for every point (no API limits!)
                    for (GeoPoint point : points) {
                        double elevation = offlineService.getElevation(point);
                        point.setAltitude(elevation);
                    }

                    // Calculate slope from elevation data
                    double maxSlope = calculateMaxSlope(points);
                    road.setMaxSlope(maxSlope);

                    roadsProcessed++;

                    if (roadsProcessed % 50 == 0) {
                        Log.d(TAG, "Processed " + roadsProcessed + "/" + roads.size() + " roads");
                    }
                }

                Log.d(TAG, "✓ Successfully processed all " + roads.size() + " roads with offline elevation data");

                new Handler(Looper.getMainLooper()).post(() -> {
                    callback.onSuccess(roads);
                });

            } catch (Exception e) {
                Log.e(TAG, "Error processing roads", e);
                new Handler(Looper.getMainLooper()).post(() -> {
                    callback.onError(e.getMessage());
                });
            }
        });
    }

    /**
     * Calculate maximum slope from elevation data
     */
    private double calculateMaxSlope(List<GeoPoint> points) {
        if (points.size() < 2) return 0.0;

        double maxSlope = 0.0;

        for (int i = 1; i < points.size(); i++) {
            GeoPoint p1 = points.get(i - 1);
            GeoPoint p2 = points.get(i);

            double elevationDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
            double horizontalDist = p1.distanceToAsDouble(p2);

            if (horizontalDist > 10.0) { // Ignore very short segments
                double slope = (elevationDiff / horizontalDist) * 100.0;
                maxSlope = Math.max(maxSlope, slope);
            }
        }

        return Math.min(maxSlope, 35.0); // Cap at 35%
    }

    public interface ElevationCallback {
        void onSuccess(List<Double> elevations);
        void onError(String error);
    }

    /**
     * Clear cached tiles from memory
     */
    public void clearCache() {
        offlineService.clearCache();
    }
}