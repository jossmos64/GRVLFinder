package be.kuleuven.gt.grvlfinder.elevation;

import android.content.Context;
import android.util.Log;
import org.osmdroid.util.GeoPoint;
import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * DEBUG VERSION - Heavy logging to diagnose the issue
 */
public class HybridElevationService {
    private static final String TAG = "HybridElevationService";
    private Context context;
    private OfflineElevationService offlineService;

    public HybridElevationService(Context context) {
        this.context = context;
        this.offlineService = new OfflineElevationService(context);

        // Log available tiles
        int tileCount = offlineService.getAvailableTilesCount();
        Log.d(TAG, "========================================");
        Log.d(TAG, "HybridElevationService initialized");
        Log.d(TAG, "Available SRTM tiles: " + tileCount);
        Log.d(TAG, "========================================");
    }

    public void addSlopeDataToRoads(List<PolylineResult> roads,
                                    ElevationService.RoadElevationCallback callback) {

        if (roads == null || roads.isEmpty()) {
            Log.w(TAG, "❌ No roads to process");
            if (callback != null) {
                callback.onError("No roads provided");
            }
            return;
        }

        Log.d(TAG, "");
        Log.d(TAG, "╔══════════════════════════════════════════════════════════");
        Log.d(TAG, "║ STARTING ELEVATION PROCESSING");
        Log.d(TAG, "║ Roads to process: " + roads.size());
        Log.d(TAG, "╚══════════════════════════════════════════════════════════");

        // Process in background
        new Thread(() -> {
            try {
                int roadsWithElevation = 0;
                int roadsProcessed = 0;
                int totalPointsProcessed = 0;

                for (int roadIdx = 0; roadIdx < roads.size(); roadIdx++) {
                    PolylineResult road = roads.get(roadIdx);
                    List<GeoPoint> points = road.getPoints();

                    if (points == null || points.size() < 2) {
                        Log.d(TAG, "⚠️ Road " + roadIdx + ": Too few points (" +
                                (points == null ? 0 : points.size()) + ")");
                        continue;
                    }

                    Log.d(TAG, "");
                    Log.d(TAG, "─────────────────────────────────────────────────────");
                    Log.d(TAG, "🛣️  Processing Road " + (roadIdx + 1) + "/" + roads.size());
                    Log.d(TAG, "   Points: " + points.size());

                    // Check before fetching
                    int beforeElevCount = 0;
                    for (GeoPoint p : points) {
                        if (p.getAltitude() != 0.0) beforeElevCount++;
                    }
                    Log.d(TAG, "   Points with elevation BEFORE: " + beforeElevCount);

                    // Fetch elevation for all points
                    List<Double> rawElevations = new ArrayList<>();
                    int fetchedCount = 0;

                    for (int i = 0; i < points.size(); i++) {
                        GeoPoint point = points.get(i);
                        double elevation = offlineService.getElevation(point);
                        rawElevations.add(elevation);

                        if (elevation != 0.0) {
                            fetchedCount++;
                        }

                        // Log first few points
                        if (i < 3) {
                            Log.d(TAG, String.format("   Point %d: (%.6f, %.6f) -> %.1fm",
                                    i, point.getLatitude(), point.getLongitude(), elevation));
                        }
                    }

                    Log.d(TAG, "   Fetched elevations: " + fetchedCount + "/" + points.size() + " non-zero");

                    if (fetchedCount == 0) {
                        Log.w(TAG, "   ❌ NO ELEVATION DATA FETCHED - Missing SRTM tiles?");
                        continue;
                    }

                    // Calculate distances
                    List<Double> distances = new ArrayList<>();
                    double cumulative = 0.0;
                    distances.add(0.0);

                    for (int i = 1; i < points.size(); i++) {
                        cumulative += points.get(i - 1).distanceToAsDouble(points.get(i));
                        distances.add(cumulative);
                    }

                    double totalDist = cumulative;
                    Log.d(TAG, "   Total distance: " + String.format("%.0fm", totalDist));

                    // Clean elevations
                    Log.d(TAG, "   Cleaning elevations...");
                    List<Double> cleanedElevations = ElevationCleanerAdvanced.clean(rawElevations, distances);

                    if (cleanedElevations.size() != points.size()) {
                        Log.e(TAG, "   ❌ SIZE MISMATCH: " + cleanedElevations.size() + " vs " + points.size());
                        continue;
                    }

                    // SET ELEVATIONS ON POINTS - CRITICAL
                    Log.d(TAG, "   Setting elevations on points...");
                    for (int i = 0; i < points.size(); i++) {
                        points.get(i).setAltitude(cleanedElevations.get(i));
                    }

                    // Verify they were set
                    int afterElevCount = 0;
                    double minElev = Double.MAX_VALUE;
                    double maxElev = Double.MIN_VALUE;

                    for (GeoPoint p : points) {
                        double alt = p.getAltitude();
                        if (alt != 0.0) {
                            afterElevCount++;
                            minElev = Math.min(minElev, alt);
                            maxElev = Math.max(maxElev, alt);
                        }
                    }

                    Log.d(TAG, "   Points with elevation AFTER: " + afterElevCount);
                    Log.d(TAG, "   Elevation range: " + String.format("%.1fm - %.1fm", minElev, maxElev));

                    // Calculate and store slope
                    Log.d(TAG, "   Calculating slopes...");
                    ImprovedElevationProcessor.ProcessedElevation processed =
                            ImprovedElevationProcessor.processElevationData(points);

                    if (processed != null && processed.metrics != null) {
                        double maxSlope = processed.metrics.maxSlope;

                        Log.d(TAG, "   Max slope calculated: " + String.format("%.1f%%", maxSlope));

                        // STORE IN POLYLINE RESULT
                        road.setMaxSlope(maxSlope);

                        // Verify it was stored
                        double verifySlope = road.getMaxSlopePercent();
                        Log.d(TAG, "   Slope stored in PolylineResult: " + String.format("%.1f%%", verifySlope));

                        if (verifySlope != maxSlope) {
                            Log.e(TAG, "   ❌ SLOPE NOT STORED CORRECTLY!");
                        } else {
                            Log.d(TAG, "   ✅ Slope stored successfully");
                        }

                        roadsWithElevation++;
                    } else {
                        Log.w(TAG, "   ❌ Failed to process elevation data");
                    }

                    roadsProcessed++;
                    totalPointsProcessed += points.size();
                }

                Log.d(TAG, "");
                Log.d(TAG, "╔══════════════════════════════════════════════════════════");
                Log.d(TAG, "║ ELEVATION PROCESSING COMPLETE");
                Log.d(TAG, "║ Roads processed: " + roadsProcessed + "/" + roads.size());
                Log.d(TAG, "║ Roads with elevation: " + roadsWithElevation);
                Log.d(TAG, "║ Total points: " + totalPointsProcessed);
                Log.d(TAG, "╚══════════════════════════════════════════════════════════");
                Log.d(TAG, "");

                // Callback on main thread
                if (context instanceof android.app.Activity) {
                    ((android.app.Activity) context).runOnUiThread(() -> {
                        if (callback != null) {
                            Log.d(TAG, "✅ Calling success callback with " + roads.size() + " roads");
                            callback.onSuccess(roads);
                        }
                    });
                }

            } catch (Exception e) {
                Log.e(TAG, "❌ ERROR processing elevation data", e);

                if (context instanceof android.app.Activity) {
                    ((android.app.Activity) context).runOnUiThread(() -> {
                        if (callback != null) {
                            callback.onError("Failed to process elevation: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }
}