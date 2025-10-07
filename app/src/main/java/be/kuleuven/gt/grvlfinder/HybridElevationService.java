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
 * Hybrid elevation service that uses offline SRTM data with improved processing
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
     * Now uses ImprovedElevationProcessor for accurate slope calculation
     */
    public void addSlopeDataToRoads(List<PolylineResult> roads,
                                    ElevationService.RoadElevationCallback callback) {
        executor.execute(() -> {
            try {
                Log.d(TAG, "Adding elevation data to " + roads.size() + " roads (offline)");

                int roadsProcessed = 0;

                for (PolylineResult road : roads) {
                    List<GeoPoint> points = road.getPoints();

                    // Fetch raw elevation for every point
                    for (GeoPoint point : points) {
                        double elevation = offlineService.getElevation(point);
                        point.setAltitude(elevation);
                    }

                    // Process elevations and calculate accurate slope using improved processor
                    double maxSlope = ImprovedElevationProcessor.calculateMaxSlopePercent(points);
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