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
 * UPDATED: Enhanced Mud-Aware Score Calculator
 * Uses comprehensive soil properties from 16 GeoTIFF files
 *
 * Now includes:
 * - Fine particle analysis (clay + silt)
 * - Moisture retention capacity (field capacity - wilting point)
 * - Bulk density (soil compaction)
 * - Coarse fragments (drainage improvement)
 * - Organic carbon (soil structure)
 * - Recent rainfall intensity
 * - Terrain drainage (slope + elevation)
 */
public class UpdatedMudAwareScoreCalculator extends WeatherAwareScoreCalculator {
    private static final String TAG = "UpdatedMudScoreCalc";

    private Context context;
    private boolean mudAnalysisEnabled = true;
    private Map<String, EnhancedMudIndexCalculator.EnhancedMudAnalysis> mudCache = new HashMap<>();
    private EnhancedOfflineSoilService enhancedSoilService;

    public UpdatedMudAwareScoreCalculator(Map<String, Integer> weights, Context context) {
        super(weights);
        this.context = context;
        this.enhancedSoilService = new EnhancedOfflineSoilService(context);
        Log.d(TAG, "✓ UpdatedMudAwareScoreCalculator initialized with enhanced offline soil service");
    }

    /**
     * Enable/disable mud analysis
     */
    public void setMudAnalysisEnabled(boolean enabled) {
        this.mudAnalysisEnabled = enabled;
    }

    public boolean isMudAnalysisEnabled() {
        return mudAnalysisEnabled;
    }

    /**
     * Calculate score with enhanced mud susceptibility analysis
     */
    @Override
    public int calculateScoreWithSlope(Map<String, String> tags, List<GeoPoint> points,
                                       double maxSlopePercent) {
        // Get base score from weather-aware calculator
        int baseScore = super.calculateScoreWithSlope(tags, points, maxSlopePercent);

        // Apply enhanced mud penalty if enabled
        if (mudAnalysisEnabled && shouldAnalyzeMud(tags)) {
            int mudPenalty = calculateEnhancedMudPenalty(tags, points, maxSlopePercent);

            if (mudPenalty < 0) {
                Log.d(TAG, String.format("Enhanced mud penalty: %d (base: %d, final: %d)",
                        mudPenalty, baseScore, baseScore + mudPenalty));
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
     * Calculate enhanced mud-based score penalty
     */
    private int calculateEnhancedMudPenalty(Map<String, String> tags, List<GeoPoint> points,
                                            double slopePercent) {
        if (points == null || points.isEmpty()) return 0;

        // Use midpoint of road for analysis
        GeoPoint midpoint = points.get(points.size() / 2);

        // Check cache first
        String cacheKey = String.format("%.4f,%.4f",
                midpoint.getLatitude(), midpoint.getLongitude());

        if (mudCache.containsKey(cacheKey)) {
            EnhancedMudIndexCalculator.EnhancedMudAnalysis cached = mudCache.get(cacheKey);
            return EnhancedMudIndexCalculator.calculateScorePenalty(cached);
        }

        // For real-time scoring, return 0 (full analysis requires async operations)
        return 0;
    }

    /**
     * Perform ENHANCED mud analysis for a specific location
     * Uses all 16 GeoTIFF soil properties
     */
    public void analyzeEnhancedMudRisk(GeoPoint location, double slopePercent,
                                       EnhancedMudAnalysisCallback callback) {
        if (!mudAnalysisEnabled) {
            if (callback != null) {
                callback.onError("Mud analysis is disabled");
            }
            return;
        }

        Log.d(TAG, "🌍 Starting ENHANCED mud analysis for: " + location);

        // Perform analysis in background thread
        new Thread(() -> {
            try {
                // 1. Read ENHANCED soil data from GeoTIFF files (OFFLINE)
                Log.d(TAG, "📖 Reading enhanced soil properties from GeoTIFF files...");
                EnhancedSoilData soilData = enhancedSoilService.getEnhancedSoilData(location);

                if (soilData == null || !soilData.isValid()) {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        if (callback != null) {
                            callback.onError("Soil data unavailable for this location");
                        }
                    });
                    return;
                }

                Log.d(TAG, "✓ Enhanced soil data loaded: " + soilData.toString());

                // 2. Get elevation (offline SRTM)
                double elevation = 0.0;
                if (context != null) {
                    OfflineElevationService elevService = new OfflineElevationService(context);
                    elevation = elevService.getElevation(location);
                    Log.d(TAG, String.format("✓ Elevation: %.0f m", elevation));
                }

                // 3. Get weather condition (should already be loaded)
                WeatherService.WeatherCondition weather = getCurrentWeatherCondition();

                if (weather == null) {
                    Log.w(TAG, "⚠ No weather data available, using defaults");
                    weather = new WeatherService.WeatherCondition();
                    weather.totalPrecipitationMm = 0.0;
                    weather.rainyDaysCount = 0;
                }

                // 4. Calculate ENHANCED MSI using comprehensive formula
                Log.d(TAG, "🧮 Calculating Enhanced Mud Susceptibility Index...");
                EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis =
                        EnhancedMudIndexCalculator.calculateEnhancedMSI(
                                soilData, weather, elevation, slopePercent);

                // Cache result
                String cacheKey = String.format("%.4f,%.4f",
                        location.getLatitude(), location.getLongitude());
                mudCache.put(cacheKey, analysis);

                Log.d(TAG, String.format("✓ ENHANCED mud analysis complete: MSI=%.3f (%s)",
                        analysis.mudSusceptibilityIndex, analysis.riskCategory));

                // Return result on main thread
                if (callback != null) {
                    new Handler(Looper.getMainLooper()).post(() ->
                            callback.onAnalysisComplete(analysis));
                }

            } catch (Exception e) {
                Log.e(TAG, "❌ Enhanced mud analysis failed", e);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (callback != null) {
                        callback.onError("Analysis failed: " + e.getMessage());
                    }
                });
            }
        }).start();
    }

    /**
     * Get cached enhanced mud analysis for a location
     */
    public EnhancedMudIndexCalculator.EnhancedMudAnalysis getCachedEnhancedMudAnalysis(GeoPoint location) {
        String cacheKey = String.format("%.4f,%.4f",
                location.getLatitude(), location.getLongitude());
        return mudCache.get(cacheKey);
    }

    /**
     * Clear mud analysis cache
     */
    public void clearMudCache() {
        mudCache.clear();
        if (enhancedSoilService != null) {
            enhancedSoilService.clearCache();
        }
    }

    /**
     * Get enhanced mud risk summary for current conditions
     */
    public String getEnhancedMudRiskSummary() {
        if (!mudAnalysisEnabled) {
            return "Mud analysis disabled";
        }

        WeatherService.WeatherCondition weather = getCurrentWeatherCondition();

        if (weather == null) {
            return "No weather data available for mud analysis";
        }

        StringBuilder summary = new StringBuilder();
        summary.append("🌧️ ENHANCED MUD RISK ASSESSMENT\n\n");

        if (weather.isMuddy) {
            summary.append("⚠️ HIGH MUD RISK\n");
            summary.append(String.format("Recent rainfall: %.1f mm (past 7 days)\n",
                    weather.totalPrecipitationMm));
            summary.append("Unpaved roads likely affected\n\n");
            summary.append("📊 Using comprehensive soil analysis:\n");
            summary.append("• Soil texture (clay/silt/sand)\n");
            summary.append("• Moisture retention capacity\n");
            summary.append("• Bulk density & compaction\n");
            summary.append("• Organic matter content\n");
            summary.append("• Terrain drainage\n\n");
            summary.append("Recommendation: Use mud analysis for\n");
            summary.append("specific segments before riding");
        } else {
            summary.append("✅ LOW MUD RISK\n");
            summary.append("Limited recent rainfall\n");
            summary.append("Unpaved roads should be rideable\n\n");
            summary.append("📊 Comprehensive soil data available\n");
            summary.append("for detailed analysis if needed");
        }

        return summary.toString();
    }

    /**
     * Callback interface for enhanced mud analysis
     */
    public interface EnhancedMudAnalysisCallback {
        void onAnalysisComplete(EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis);
        void onError(String error);
    }
}