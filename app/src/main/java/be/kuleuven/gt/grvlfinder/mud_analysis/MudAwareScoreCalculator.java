package be.kuleuven.gt.grvlfinder.mud_analysis;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import org.osmdroid.util.GeoPoint;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.elevation.OfflineElevationService;
import be.kuleuven.gt.grvlfinder.weather.WeatherAwareScoreCalculator;
import be.kuleuven.gt.grvlfinder.weather.WeatherService;

/**
 * Enhanced score calculator with integrated Mud Susceptibility Analysis
 * NOW USES OFFLINE SOIL DATA from GeoTIFF files!
 *
 * This calculator:
 * 1. Fetches soil data OFFLINE from assets/soil_tiles/*.tif
 * 2. Falls back to API only if offline fails
 * 3. Combines with weather and terrain data
 * 4. Calculates Mud Susceptibility Index (MSI)
 * 5. Applies penalties to muddy roads
 */
public class MudAwareScoreCalculator extends WeatherAwareScoreCalculator {
    private static final String TAG = "MudAwareScoreCalc";

    private Context context;
    private boolean mudAnalysisEnabled = true;
    private Map<String, MudIndexCalculator.MudAnalysis> mudCache = new HashMap<>();
    private OfflineSoilService offlineSoilService;

    public MudAwareScoreCalculator(Map<String, Integer> weights, Context context) {
        super(weights);
        this.context = context;
        this.offlineSoilService = new OfflineSoilService(context);
        Log.d(TAG, "✓ MudAwareScoreCalculator initialized with offline soil service");
    }

    /**
     * Enable/disable mud analysis (can be expensive with API calls)
     */
    public void setMudAnalysisEnabled(boolean enabled) {
        this.mudAnalysisEnabled = enabled;
    }

    public boolean isMudAnalysisEnabled() {
        return mudAnalysisEnabled;
    }

    /**
     * Calculate score with mud susceptibility analysis
     */
    @Override
    public int calculateScoreWithSlope(Map<String, String> tags, List<GeoPoint> points,
                                       double maxSlopePercent) {
        // Get base score from weather-aware calculator
        int baseScore = super.calculateScoreWithSlope(tags, points, maxSlopePercent);

        // Apply mud penalty if enabled
        if (mudAnalysisEnabled && shouldAnalyzeMud(tags)) {
            int mudPenalty = calculateMudPenalty(tags, points, maxSlopePercent);

            if (mudPenalty < 0) {
                Log.d(TAG, String.format("Mud penalty applied: %d (base score: %d)",
                        mudPenalty, baseScore));
            }

            return Math.max(0, baseScore + mudPenalty);
        }

        return baseScore;
    }

    /**
     * Determine if mud analysis is needed for this road
     */
    private boolean shouldAnalyzeMud(Map<String, String> tags) {
        String surface = tags.get("surface");
        if (surface == null) return false;

        surface = surface.toLowerCase();

        // Only analyze unpaved surfaces
        return surface.contains("dirt") ||
                surface.contains("ground") ||
                surface.contains("earth") ||
                surface.contains("unpaved") ||
                surface.contains("gravel") ||
                surface.contains("compacted");
    }

    /**
     * Calculate mud-based score penalty
     */
    private int calculateMudPenalty(Map<String, String> tags, List<GeoPoint> points,
                                    double slopePercent) {
        if (points == null || points.isEmpty()) return 0;

        // Use midpoint of road for analysis
        GeoPoint midpoint = points.get(points.size() / 2);

        // Check cache first (avoid redundant API calls)
        String cacheKey = String.format("%.4f,%.4f",
                midpoint.getLatitude(), midpoint.getLongitude());

        if (mudCache.containsKey(cacheKey)) {
            MudIndexCalculator.MudAnalysis cached = mudCache.get(cacheKey);
            return MudIndexCalculator.calculateScorePenalty(cached);
        }

        // For now, return 0 - actual implementation would fetch soil data
        // This requires async operations, so better done in OverpassService
        return 0;
    }

    /**
     * Perform full mud analysis for a specific location
     * NOW USES OFFLINE SOIL DATA FIRST!
     */
    public void analyzeMudRisk(GeoPoint location, double slopePercent,
                               MudAnalysisCallback callback) {
        if (!mudAnalysisEnabled) {
            if (callback != null) {
                callback.onError("Mud analysis is disabled");
            }
            return;
        }

        Log.d(TAG, "Starting mud analysis for: " + location);

        // Try OFFLINE soil data first (much faster!)
        new Thread(() -> {
            try {
                Log.d(TAG, "🔍 Attempting to read OFFLINE soil data from GeoTIFF files...");

                SoilService.SoilData soilData = offlineSoilService.getSoilData(location);

                if (soilData != null && soilData.sandPercent > 0) {
                    // SUCCESS: Got offline data!
                    Log.d(TAG, "✓ SUCCESS: Using OFFLINE soil data from GeoTIFF tiles");
                    completeMudAnalysis(location, soilData, slopePercent, callback);
                } else {
                    // FALLBACK: Try API (will likely fail with 500 error)
                    Log.w(TAG, "⚠ Offline data not available, trying API fallback...");
                    fallbackToApiSoilData(location, slopePercent, callback);
                }
            } catch (Exception e) {
                Log.e(TAG, "❌ Offline soil data failed: " + e.getMessage(), e);
                Log.w(TAG, "Trying API fallback...");
                fallbackToApiSoilData(location, slopePercent, callback);
            }
        }).start();
    }

    /**
     * Fallback to API-based soil data (likely to fail with HTTP 500)
     */
    private void fallbackToApiSoilData(GeoPoint location, double slopePercent,
                                       MudAnalysisCallback callback) {
        Log.d(TAG, "Attempting API soil data fetch...");

        SoilService.fetchSoilData(location, new SoilService.SoilCallback() {
            @Override
            public void onSoilDataReceived(SoilService.SoilData soilData) {
                Log.d(TAG, "✓ API soil data received");
                completeMudAnalysis(location, soilData, slopePercent, callback);
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "❌ API soil data fetch failed: " + error);

                // Notify user on main thread
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (callback != null) {
                        callback.onError("Soil data unavailable: " + error);
                    }
                });
            }
        });
    }

    /**
     * Complete the mud analysis with soil data from either offline or API
     */
    private void completeMudAnalysis(GeoPoint location, SoilService.SoilData soilData,
                                     double slopePercent, MudAnalysisCallback callback) {
        // Get elevation (use offline service if available)
        double elevation = 0.0;
        if (context != null) {
            OfflineElevationService elevService = new OfflineElevationService(context);
            elevation = elevService.getElevation(location);
        }

        // Get weather condition (should already be loaded)
        WeatherService.WeatherCondition weather = getCurrentWeatherCondition();

        // Calculate MSI
        MudIndexCalculator.MudAnalysis analysis =
                MudIndexCalculator.calculateMSI(soilData, weather, elevation, slopePercent);

        // Cache result
        String cacheKey = String.format("%.4f,%.4f",
                location.getLatitude(), location.getLongitude());
        mudCache.put(cacheKey, analysis);

        Log.d(TAG, String.format("✓ Mud analysis complete: MSI=%.2f (%s)",
                analysis.mudSusceptibilityIndex, analysis.riskCategory));

        // Return result on main thread
        if (callback != null) {
            new Handler(Looper.getMainLooper()).post(() ->
                    callback.onAnalysisComplete(analysis));
        }
    }

    /**
     * Get cached mud analysis for a location
     */
    public MudIndexCalculator.MudAnalysis getCachedMudAnalysis(GeoPoint location) {
        String cacheKey = String.format("%.4f,%.4f",
                location.getLatitude(), location.getLongitude());
        return mudCache.get(cacheKey);
    }

    /**
     * Clear mud analysis cache
     */
    public void clearMudCache() {
        mudCache.clear();
    }

    /**
     * Get mud risk summary for current conditions
     */
    public String getMudRiskSummary() {
        if (!mudAnalysisEnabled) {
            return "Mud analysis disabled";
        }

        WeatherService.WeatherCondition weather = getCurrentWeatherCondition();

        if (weather == null) {
            return "No weather data available for mud analysis";
        }

        StringBuilder summary = new StringBuilder();
        summary.append("🌧️ MUD RISK ASSESSMENT\n\n");

        if (weather.isMuddy) {
            summary.append("⚠️ HIGH MUD RISK\n");
            summary.append(String.format("Recent rainfall: %.1f mm\n",
                    weather.totalPrecipitationMm));
            summary.append("Unpaved roads likely affected\n\n");
            summary.append("Recommendation: Stick to paved routes or\n");
            summary.append("use mud analysis for specific segments");
        } else {
            summary.append("✅ LOW MUD RISK\n");
            summary.append("Limited recent rainfall\n");
            summary.append("Unpaved roads should be rideable");
        }

        return summary.toString();
    }

    /**
     * Callback interface for mud analysis
     */
    public interface MudAnalysisCallback {
        void onAnalysisComplete(MudIndexCalculator.MudAnalysis analysis);
        void onError(String error);
    }
}