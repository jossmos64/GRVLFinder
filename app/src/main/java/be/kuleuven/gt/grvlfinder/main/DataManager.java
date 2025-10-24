package be.kuleuven.gt.grvlfinder.main;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.maps.HybridOverpassService;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator;
import be.kuleuven.gt.grvlfinder.offline_maps.OfflineDataManager;

/**
 * Enhanced DataManager with hybrid online/offline support
 * Maintains backward compatibility with existing code
 */
public class DataManager {
    private static final String TAG = "DataManager";
    private static final double MAX_VIEWPORT_SPAN_DEG = 0.3;
    private static final long CACHE_TTL_MS = 60 * 1000;

    private final Context context;
    private final SharedPreferences prefs;
    private final MudAwareScoreCalculator scoreCalculator;
    private final BikeTypeManager bikeTypeManager;

    // NEW: Hybrid service for online/offline
    private final HybridOverpassService hybridOverpassService;
    private final OfflineDataManager offlineDataManager;

    // Cache
    private BoundingBox lastBBoxQueried = null;
    private List<PolylineResult> lastResultsCache = null;
    private long lastQueryTimeMs = 0;
    private boolean hasLoadedRoads = false;

    private Map<String, Integer> weights;

    public DataManager(Context context, SharedPreferences prefs,
                       MudAwareScoreCalculator scoreCalculator,
                       BikeTypeManager bikeTypeManager) {
        this.context = context;
        this.prefs = prefs;
        this.scoreCalculator = scoreCalculator;
        this.bikeTypeManager = bikeTypeManager;

        // Initialize hybrid service
        this.hybridOverpassService = new HybridOverpassService(context);
        this.offlineDataManager = new OfflineDataManager(context);

        // Initialize default weights
        this.weights = new HashMap<>();
        weights.put("surface", 10);
        weights.put("smoothness", 5);
        weights.put("tracktype", 10);
        weights.put("bicycle", 0);
        weights.put("width", 10);
        weights.put("length", 10);
        weights.put("slope", 10);
    }

    /**
     * Load weights from preferences
     */
    public void loadWeights() {
        for (String key : weights.keySet()) {
            int saved = prefs.getInt("weight_" + key, weights.get(key));
            weights.put(key, saved);
        }
        scoreCalculator.updateWeights(weights);
        Log.d(TAG, "Weights loaded from preferences");
    }

    /**
     * Save weights to preferences
     */
    public void saveWeights(Map<String, Integer> weights) {
        SharedPreferences.Editor editor = prefs.edit();
        for (Map.Entry<String, Integer> entry : weights.entrySet()) {
            editor.putInt("weight_" + entry.getKey(), entry.getValue());
        }
        editor.apply();
        Log.d(TAG, "Weights saved to preferences");
    }

    /**
     * Fetch roads using hybrid service (automatically online or offline)
     */
    public void fetchRoads(BoundingBox bbox, Context context, FetchCallback callback) {
        // Log whether using online or offline
        boolean isOffline = offlineDataManager.shouldUseOfflineRoadData();
        Log.d(TAG, "Fetching roads in " + (isOffline ? "OFFLINE" : "ONLINE") + " mode");

        hybridOverpassService.fetchData(bbox, scoreCalculator, bikeTypeManager,
                new HybridOverpassService.DataCallback() {
                    @Override
                    public void onPreExecute() {
                        if (callback != null) {
                            callback.onPreExecute();
                        }
                    }

                    @Override
                    public void onSuccess(List<PolylineResult> results) {
                        lastBBoxQueried = bbox;
                        lastResultsCache = results;
                        lastQueryTimeMs = System.currentTimeMillis();
                        hasLoadedRoads = true;

                        Log.d(TAG, "Successfully fetched " + results.size() + " roads");

                        if (callback != null) {
                            callback.onSuccess(results);
                        }
                    }

                    @Override
                    public void onError(String error) {
                        Log.e(TAG, "Error fetching roads: " + error);

                        if (callback != null) {
                            callback.onError(error);
                        }
                    }
                });
    }

    /**
     * Check if cached results are still valid and can be reused
     */
    public boolean canUseCachedResults(BoundingBox bbox) {
        boolean isValid = lastBBoxQueried != null
                && bboxSimilar(bbox, lastBBoxQueried)
                && lastResultsCache != null
                && (System.currentTimeMillis() - lastQueryTimeMs) < CACHE_TTL_MS;

        if (isValid) {
            Log.d(TAG, "Using cached results (" + lastResultsCache.size() + " roads)");
        }

        return isValid;
    }

    /**
     * Check if two bounding boxes are similar enough to reuse cache
     */
    private boolean bboxSimilar(BoundingBox a, BoundingBox b) {
        double tol = 0.002;
        return Math.abs(a.getLatNorth() - b.getLatNorth()) < tol &&
                Math.abs(a.getLatSouth() - b.getLatSouth()) < tol &&
                Math.abs(a.getLonEast() - b.getLonEast()) < tol &&
                Math.abs(a.getLonWest() - b.getLonWest()) < tol;
    }

    /**
     * Invalidate cache - forces fresh data fetch on next request
     */
    public void invalidateCache() {
        lastBBoxQueried = null;
        lastResultsCache = null;
        lastQueryTimeMs = 0;
        hasLoadedRoads = false;
        Log.d(TAG, "Cache invalidated");
    }

    /**
     * Rescore all cached roads (e.g., after weather data changes)
     */
    public void rescoreRoadsWithWeather() {
        if (lastResultsCache == null || lastResultsCache.isEmpty()) {
            Log.d(TAG, "No cached roads to rescore");
            return;
        }

        Log.d(TAG, "Rescoring " + lastResultsCache.size() + " roads with weather data");

        for (PolylineResult road : lastResultsCache) {
            int newScore;
            double maxSlope = road.getMaxSlopePercent();

            if (maxSlope >= 0) {
                newScore = scoreCalculator.calculateScoreWithSlope(
                        road.getTags(), road.getPoints(), maxSlope
                );
            } else {
                newScore = scoreCalculator.calculateScore(
                        road.getTags(), road.getPoints()
                );
            }

            road.setScore(newScore);
        }

        Log.d(TAG, "Rescoring complete");
    }

    // ==================== NEW: Offline Mode Support ====================

    /**
     * Check if using offline mode
     */
    public boolean isUsingOfflineMode() {
        if (offlineDataManager != null) {
            return offlineDataManager.shouldUseOfflineRoadData();
        }
        return false;
    }

    /**
     * Check if offline data is available for current bbox
     */
    public boolean hasOfflineDataForBbox(BoundingBox bbox) {
        if (hybridOverpassService != null) {
            return hybridOverpassService.hasOfflineDataForBbox(bbox);
        }
        return false;
    }

    /**
     * Get offline data status
     */
    public OfflineDataManager.OfflineDataStatus getOfflineStatus() {
        return offlineDataManager.getStatus();
    }

    /**
     * Enable or disable offline mode
     */
    public void setOfflineMode(boolean enabled) {
        if (offlineDataManager != null) {
            offlineDataManager.setUseOfflineRoadData(enabled);
        }
    }

    // ==================== Getters ====================

    public List<PolylineResult> getCachedResults() {
        return lastResultsCache;
    }

    public boolean hasLoadedRoads() {
        return hasLoadedRoads;
    }

    public Map<String, Integer> getWeights() {
        return weights;
    }

    // ==================== Static Utilities ====================

    public static boolean isValidViewport(BoundingBox bbox) {
        double latSpan = bbox.getLatNorth() - bbox.getLatSouth();
        double lonSpan = bbox.getLonEast() - bbox.getLonWest();
        return latSpan <= MAX_VIEWPORT_SPAN_DEG && lonSpan <= MAX_VIEWPORT_SPAN_DEG;
    }

    public static GeoPoint calculateCenter(BoundingBox bbox) {
        return new GeoPoint(
                (bbox.getLatNorth() + bbox.getLatSouth()) / 2.0,
                (bbox.getLonEast() + bbox.getLonWest()) / 2.0
        );
    }

    // ==================== Callback Interface ====================

    public interface FetchCallback {
        void onPreExecute();
        void onSuccess(List<PolylineResult> results);
        void onError(String error);
    }
}