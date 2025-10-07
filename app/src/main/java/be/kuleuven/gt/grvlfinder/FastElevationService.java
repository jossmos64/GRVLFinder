package be.kuleuven.gt.grvlfinder;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Maximum accuracy elevation service:
 * - Sample every 25-30m (catches all slopes accurately)
 * - Spatial deduplication across all roads (speed optimization)
 * - Distance-weighted interpolation (better than nearest neighbor)
 * - Multi-scale slope detection
 */
public class FastElevationService {
    private static final String TAG = "FastElevationService";
    private static final ExecutorService executor = Executors.newFixedThreadPool(2);

    private static final double MIN_VALID_ELEVATION = -200.0;
    private static final double MAX_VALID_ELEVATION = 9000.0;
    private static final double SPATIAL_DEDUP_METERS = 12.0; // Tight dedup radius
    private static final int BATCH_SIZE = 50;
    private static final double SAMPLE_INTERVAL_METERS = 30.0; // Dense: every 30m

    public interface ElevationCallback {
        void onSuccess(List<PolylineResult> updatedResults);
        void onError(String error);
    }

    public static void addElevationData(List<PolylineResult> roads, ElevationCallback callback) {
        if (roads == null || roads.isEmpty()) {
            if (callback != null) {
                new Handler(Looper.getMainLooper()).post(() -> callback.onError("No roads provided"));
            }
            return;
        }

        Log.d(TAG, "Processing " + roads.size() + " roads with maximum accuracy");

        executor.execute(() -> {
            try {
                long startTime = System.currentTimeMillis();

                // Build global spatial index with tight deduplication
                GlobalSpatialIndex globalIndex = new GlobalSpatialIndex();
                List<RoadElevationRequest> requests = new ArrayList<>();

                int totalPointsBefore = 0;

                for (int i = 0; i < roads.size(); i++) {
                    PolylineResult road = roads.get(i);
                    List<GeoPoint> points = road.getPoints();

                    // Dense sampling every 30m
                    List<GeoPoint> sampledPoints = sampleAlongDistance(points, SAMPLE_INTERVAL_METERS);
                    totalPointsBefore += sampledPoints.size();

                    RoadElevationRequest request = new RoadElevationRequest();
                    request.roadIndex = i;
                    request.originalPoints = points;
                    request.sampledPoints = sampledPoints;
                    request.globalIndices = new ArrayList<>();

                    // Map to global deduplicated index
                    for (GeoPoint point : sampledPoints) {
                        int globalIdx = globalIndex.addOrGetIndex(point);
                        request.globalIndices.add(globalIdx);
                    }

                    requests.add(request);
                }

                int uniquePoints = globalIndex.getUniquePointCount();
                double deduplicationRatio = (1.0 - (double)uniquePoints / totalPointsBefore) * 100;

                Log.d(TAG, String.format("Sampled %d points → %d unique (%.1f%% dedup)",
                        totalPointsBefore, uniquePoints, deduplicationRatio));

                // Fetch elevations for unique points only
                List<Double> globalElevations = fetchElevationsBatched(globalIndex.getUniquePoints());

                // Clean obvious outliers in batch
                globalElevations = cleanElevationData(globalElevations);

                // Apply elevations back to roads with distance-weighted interpolation
                for (RoadElevationRequest request : requests) {
                    PolylineResult road = roads.get(request.roadIndex);

                    // Get elevations for this road's sampled points
                    List<Double> sampledElevations = new ArrayList<>();
                    for (int globalIdx : request.globalIndices) {
                        sampledElevations.add(globalElevations.get(globalIdx));
                    }

                    // Distance-weighted interpolation to ALL original points
                    distanceWeightedInterpolation(road.getPoints(), request.sampledPoints, sampledElevations);

                    // Calculate max slope using multiple window sizes
                    double maxSlope = calculateMaxSlopeMultiScale(road.getPoints());
                    road.setMaxSlope(maxSlope);

                    if (maxSlope > 8.0) {
                        Log.d(TAG, String.format("Road %d: %.1f%% max slope",
                                request.roadIndex, maxSlope));
                    }
                }

                long elapsed = System.currentTimeMillis() - startTime;
                Log.d(TAG, String.format("✓ Completed in %dms (%.1f roads/sec)",
                        elapsed, roads.size() * 1000.0 / elapsed));

                new Handler(Looper.getMainLooper()).post(() -> {
                    if (callback != null) {
                        callback.onSuccess(roads);
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Elevation processing error", e);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (callback != null) {
                        callback.onError(e.getMessage());
                    }
                });
            }
        });
    }

    /**
     * Sample points densely along road (every 30m)
     */
    private static List<GeoPoint> sampleAlongDistance(List<GeoPoint> points, double intervalMeters) {
        if (points.size() < 2) return new ArrayList<>(points);

        List<GeoPoint> sampled = new ArrayList<>();
        sampled.add(points.get(0));

        double accumulatedDistance = 0.0;
        double nextSampleDistance = intervalMeters;

        for (int i = 1; i < points.size(); i++) {
            GeoPoint prev = points.get(i - 1);
            GeoPoint curr = points.get(i);
            double segmentDistance = prev.distanceToAsDouble(curr);

            double segmentStart = accumulatedDistance;
            double segmentEnd = accumulatedDistance + segmentDistance;

            // Add all sample points within this segment
            while (nextSampleDistance <= segmentEnd) {
                if (nextSampleDistance > segmentStart) {
                    double ratio = (nextSampleDistance - segmentStart) / segmentDistance;
                    double lat = prev.getLatitude() + ratio * (curr.getLatitude() - prev.getLatitude());
                    double lon = prev.getLongitude() + ratio * (curr.getLongitude() - prev.getLongitude());
                    sampled.add(new GeoPoint(lat, lon));
                }
                nextSampleDistance += intervalMeters;
            }

            accumulatedDistance += segmentDistance;
        }

        // Always include last point
        if (!sampled.contains(points.get(points.size() - 1))) {
            sampled.add(points.get(points.size() - 1));
        }

        return sampled;
    }

    /**
     * Clean elevation data - remove obvious spikes
     */
    private static List<Double> cleanElevationData(List<Double> elevations) {
        List<Double> cleaned = new ArrayList<>(elevations);

        if (cleaned.size() < 3) return cleaned;

        // Remove obvious vertical spikes (>30m jump that reverses)
        for (int i = 1; i < cleaned.size() - 1; i++) {
            double prev = cleaned.get(i - 1);
            double curr = cleaned.get(i);
            double next = cleaned.get(i + 1);

            double jump1 = curr - prev;
            double jump2 = next - curr;

            // Spike detection: large jump that reverses
            if (Math.abs(jump1) > 30.0 && jump1 * jump2 < 0 && Math.abs(jump1 + jump2) < 15.0) {
                cleaned.set(i, (prev + next) / 2.0);
                Log.d(TAG, String.format("Removed spike at index %d: %.1fm", i, curr));
            }
        }

        return cleaned;
    }

    /**
     * Distance-weighted interpolation: better accuracy than nearest neighbor
     * Uses inverse distance weighting with nearest 3-4 points
     */
    private static void distanceWeightedInterpolation(List<GeoPoint> allPoints,
                                                      List<GeoPoint> sampledPoints,
                                                      List<Double> sampledElevations) {
        for (GeoPoint point : allPoints) {
            // Find nearest 4 sampled points
            List<DistanceElevation> nearest = new ArrayList<>();

            for (int i = 0; i < sampledPoints.size(); i++) {
                double dist = point.distanceToAsDouble(sampledPoints.get(i));
                nearest.add(new DistanceElevation(dist, sampledElevations.get(i)));
            }

            // Sort by distance
            nearest.sort((a, b) -> Double.compare(a.distance, b.distance));

            // If very close to a sampled point, just use that
            if (nearest.get(0).distance < 1.0) {
                point.setAltitude(nearest.get(0).elevation);
                continue;
            }

            // Inverse distance weighted average of nearest 4 points
            int numPoints = Math.min(4, nearest.size());
            double weightedSum = 0.0;
            double weightSum = 0.0;

            for (int i = 0; i < numPoints; i++) {
                double dist = nearest.get(i).distance;
                double weight = 1.0 / (dist * dist); // Inverse square distance
                weightedSum += nearest.get(i).elevation * weight;
                weightSum += weight;
            }

            double interpolated = weightedSum / weightSum;
            point.setAltitude(interpolated);
        }
    }

    /**
     * Multi-scale slope detection: check different window sizes
     * This catches both short steep sections and longer gradual climbs
     */
    private static double calculateMaxSlopeMultiScale(List<GeoPoint> points) {
        if (points.size() < 2) return 0.0;

        double maxSlope = 0.0;

        // Check immediate slopes (point to point)
        for (int i = 0; i < points.size() - 1; i++) {
            GeoPoint p1 = points.get(i);
            GeoPoint p2 = points.get(i + 1);

            double horizontalDist = p1.distanceToAsDouble(p2);
            if (horizontalDist < 5) continue;

            double elevDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
            double slope = (elevDiff / horizontalDist) * 100.0;

            if (slope > maxSlope && slope < 45.0) {
                maxSlope = slope;
            }
        }

        // Check short sections (3-5 points, ~50-100m)
        for (int windowSize = 3; windowSize <= 5 && windowSize < points.size(); windowSize++) {
            for (int i = 0; i < points.size() - windowSize; i++) {
                GeoPoint p1 = points.get(i);
                GeoPoint p2 = points.get(i + windowSize);

                double horizontalDist = p1.distanceToAsDouble(p2);
                if (horizontalDist < 20) continue;

                double elevDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
                double slope = (elevDiff / horizontalDist) * 100.0;

                if (slope > maxSlope && slope < 45.0) {
                    maxSlope = slope;
                }
            }
        }

        // Check medium sections (10 points, ~200m)
        int windowSize = Math.min(10, points.size() / 2);
        if (windowSize >= 3) {
            for (int i = 0; i < points.size() - windowSize; i++) {
                GeoPoint p1 = points.get(i);
                GeoPoint p2 = points.get(i + windowSize);

                double horizontalDist = p1.distanceToAsDouble(p2);
                if (horizontalDist < 50) continue;

                double elevDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
                double slope = (elevDiff / horizontalDist) * 100.0;

                if (slope > maxSlope && slope < 45.0) {
                    maxSlope = slope;
                }
            }
        }

        return maxSlope;
    }

    /**
     * Fetch elevations in batches of 50
     */
    private static List<Double> fetchElevationsBatched(List<GeoPoint> points) throws Exception {
        List<Double> allElevations = new ArrayList<>();

        for (int start = 0; start < points.size(); start += BATCH_SIZE) {
            int end = Math.min(start + BATCH_SIZE, points.size());
            List<GeoPoint> batch = points.subList(start, end);

            try {
                List<Double> batchElevations = fetchBatchElevations(batch);
                allElevations.addAll(batchElevations);

                if (end < points.size()) {
                    Thread.sleep(550);
                }
            } catch (Exception e) {
                Log.w(TAG, "Batch failed: " + e.getMessage());
                for (int i = 0; i < batch.size(); i++) {
                    allElevations.add(100.0);
                }
            }
        }

        return allElevations;
    }

    private static List<Double> fetchBatchElevations(List<GeoPoint> batch) throws Exception {
        StringBuilder locations = new StringBuilder();
        for (int i = 0; i < batch.size(); i++) {
            if (i > 0) locations.append("|");
            GeoPoint point = batch.get(i);
            locations.append(String.format(java.util.Locale.US, "%.6f,%.6f",
                    point.getLatitude(), point.getLongitude()));
        }

        String apiUrl = "https://api.opentopodata.org/v1/srtm30m";
        String fullUrl = apiUrl + "?locations=" + locations.toString();

        HttpURLConnection conn = null;
        try {
            URL url = new URL(fullUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);

            int responseCode = conn.getResponseCode();
            if (responseCode != 200) {
                throw new Exception("API returned HTTP " + responseCode);
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            return parseElevationResponse(response.toString(), batch.size());

        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static List<Double> parseElevationResponse(String responseText, int expectedCount) throws Exception {
        JSONObject responseJson = new JSONObject(responseText);
        JSONArray results = responseJson.getJSONArray("results");

        List<Double> elevations = new ArrayList<>();
        for (int i = 0; i < results.length(); i++) {
            JSONObject result = results.getJSONObject(i);
            if (result.has("elevation") && !result.isNull("elevation")) {
                double elev = result.getDouble("elevation");
                if (elev >= MIN_VALID_ELEVATION && elev <= MAX_VALID_ELEVATION) {
                    elevations.add(elev);
                } else {
                    elevations.add(100.0);
                }
            } else {
                elevations.add(100.0);
            }
        }

        return elevations;
    }

    private static class GlobalSpatialIndex {
        private List<GeoPoint> uniquePoints = new ArrayList<>();

        int addOrGetIndex(GeoPoint point) {
            for (int i = 0; i < uniquePoints.size(); i++) {
                GeoPoint existing = uniquePoints.get(i);
                if (point.distanceToAsDouble(existing) < SPATIAL_DEDUP_METERS) {
                    return i;
                }
            }

            int index = uniquePoints.size();
            uniquePoints.add(point);
            return index;
        }

        List<GeoPoint> getUniquePoints() {
            return uniquePoints;
        }

        int getUniquePointCount() {
            return uniquePoints.size();
        }
    }

    private static class RoadElevationRequest {
        int roadIndex;
        List<GeoPoint> originalPoints;
        List<GeoPoint> sampledPoints;
        List<Integer> globalIndices;
    }

    private static class DistanceElevation {
        double distance;
        double elevation;

        DistanceElevation(double distance, double elevation) {
            this.distance = distance;
            this.elevation = elevation;
        }
    }
}