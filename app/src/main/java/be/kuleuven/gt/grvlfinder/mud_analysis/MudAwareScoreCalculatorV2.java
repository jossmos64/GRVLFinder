//package be.kuleuven.gt.grvlfinder.mud_analysis;
//
//import android.content.Context;
//import android.os.Handler;
//import android.os.Looper;
//import android.util.Log;
//import org.osmdroid.util.GeoPoint;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//
//import be.kuleuven.gt.grvlfinder.elevation.OfflineElevationService;
//import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;
//
///**
// * FIXED: MudAwareScoreCalculator with proper dry/wet condition handling
// * - In DRY conditions: Minimal penalties, only for inherently problematic surfaces
// * - In WET conditions: Full OSM-based mud analysis with all factors
// */
//public class MudAwareScoreCalculatorV2 extends MudAwareScoreCalculator {
//    private static final String TAG = "MudAwareScoreCalcV2";
//
//    // CRITICAL: Rainfall threshold for mud risk (mm in past 7 days)
//    private static final double MUD_RISK_RAINFALL_THRESHOLD = 10.0;
//
//    // Light penalty for inherently wet surfaces even when dry
//    private static final int DRY_INHERENT_PENALTY = -15;
//
//    private Context context;
//    private boolean mudAnalysisEnabled = true;
//    private Map<String, EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2> mudCacheV2 = new HashMap<>();
//    private EnhancedOfflineSoilService offlineSoilService;
//
//    public MudAwareScoreCalculatorV2(Map<String, Integer> weights, Context context) {
//        super(weights, context);
//        this.context = context;
//        this.offlineSoilService = new EnhancedOfflineSoilService(context);
//        Log.d(TAG, "✓ MudAwareScoreCalculatorV2 initialized with dry/wet condition support");
//    }
//
//    @Override
//    public void setMudAnalysisEnabled(boolean enabled) {
//        super.setMudAnalysisEnabled(enabled);
//        this.mudAnalysisEnabled = enabled;
//    }
//
//    @Override
//    public boolean isMudAnalysisEnabled() {
//        return mudAnalysisEnabled;
//    }
//
//    /**
//     * FIXED: Calculate score with proper dry/wet condition handling
//     */
//    @Override
//    public int calculateScoreWithSlope(Map<String, String> tags, List<GeoPoint> points,
//                                       double maxSlopePercent) {
//        // Get base score from weather-aware calculator
//        int baseScore = super.calculateScoreWithSlope(tags, points, maxSlopePercent);
//
//        // Apply mud penalty if enabled
//        if (mudAnalysisEnabled && shouldAnalyzeMudV2(tags)) {
//            int mudPenalty = calculateMudPenaltyV2(tags, points, maxSlopePercent);
//
//            if (mudPenalty < 0) {
//                Log.d(TAG, String.format("Mud penalty: %d (base: %d → final: %d)",
//                        mudPenalty, baseScore, baseScore + mudPenalty));
//            }
//
//            return Math.max(0, baseScore + mudPenalty);
//        }
//
//        return baseScore;
//    }
//
//    /**
//     * Determine if mud analysis is needed
//     */
//    private boolean shouldAnalyzeMudV2(Map<String, String> tags) {
//        return OsmTagMudMapper.shouldAnalyzeMud(tags);
//    }
//
//    /**
//     * FIXED: Calculate mud penalty with proper dry/wet distinction
//     *
//     * DRY CONDITIONS (< 10mm rain in 7 days):
//     * - Most unpaved surfaces: NO PENALTY
//     * - Only inherently wet/soft surfaces get light penalty
//     *
//     * WET CONDITIONS (>= 10mm rain):
//     * - Full OSM-based mud risk analysis
//     * - Penalties scale with surface type and rainfall amount
//     */
//    private int calculateMudPenaltyV2(Map<String, String> tags, List<GeoPoint> points,
//                                      double slopePercent) {
//        if (points == null || points.isEmpty()) return 0;
//
//        // Get weather data
//        WeatherCondition weather = getCurrentWeatherCondition();
//        double rainfall = (weather != null) ? weather.getTotalPrecipitationMm() : 0.0;
//        boolean hasSignificantRain = (rainfall >= MUD_RISK_RAINFALL_THRESHOLD);
//
//        // Get surface type
//        String surface = tags.get("surface");
//        if (surface == null) surface = "";
//        surface = surface.toLowerCase();
//
//        // DRY CONDITIONS: Minimal penalties
//        if (!hasSignificantRain) {
//            return calculateDryConditionPenalty(surface, tags);
//        }
//
//        // WET CONDITIONS: Full analysis
//        return calculateWetConditionPenalty(tags, points, slopePercent, rainfall);
//    }
//
//    /**
//     * Calculate penalty for DRY conditions
//     * Only penalize surfaces that are ALWAYS problematic (marsh, bog, etc.)
//     */
//    private int calculateDryConditionPenalty(String surface, Map<String, String> tags) {
//        // Surfaces that are INHERENTLY wet/soft even without rain
//        if (surface.equals("mud") || surface.equals("marsh") ||
//                surface.equals("bog") || surface.equals("swamp")) {
//            Log.d(TAG, String.format("DRY penalty for inherently wet surface '%s': %d",
//                    surface, DRY_INHERENT_PENALTY));
//            return DRY_INHERENT_PENALTY;
//        }
//
//        // All other surfaces: NO PENALTY when dry
//        Log.d(TAG, String.format("DRY conditions: NO penalty for surface '%s'", surface));
//        return 0;
//    }
//
//    /**
//     * Calculate penalty for WET conditions
//     * Full OSM-based mud risk analysis
//     */
//    private int calculateWetConditionPenalty(Map<String, String> tags, List<GeoPoint> points,
//                                             double slopePercent, double rainfall) {
//        // Use cached analysis if available
//        GeoPoint midpoint = points.get(points.size() / 2);
//        String cacheKey = String.format("%.4f,%.4f",
//                midpoint.getLatitude(), midpoint.getLongitude());
//
//        if (mudCacheV2.containsKey(cacheKey)) {
//            EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 cached = mudCacheV2.get(cacheKey);
//            int penalty = EnhancedMudIndexCalculatorV2.calculateScorePenalty(cached);
//            Log.d(TAG, String.format("WET penalty (cached): %d (rainfall=%.1fmm)",
//                    penalty, rainfall));
//            return penalty;
//        }
//
//        // Quick OSM-based estimate for wet conditions
//        double osmRisk = OsmTagMudMapper.calculateMudRiskFromTags(tags);
//
//        // Scale penalty with rainfall intensity
//        double rainfallFactor = Math.min(rainfall / 50.0, 1.0); // Max at 50mm
//        double adjustedRisk = osmRisk * (0.5 + 0.5 * rainfallFactor);
//
//        int penalty = (int) -(adjustedRisk * adjustedRisk * 100);
//        penalty = Math.max(penalty, -100);
//
//        Log.d(TAG, String.format("WET penalty: %d (rainfall=%.1fmm, risk=%.2f, adjusted=%.2f)",
//                penalty, rainfall, osmRisk, adjustedRisk));
//
//        return penalty;
//    }
//
//    /**
//     * Perform full mud analysis for a specific location with OSM tags
//     */
//    public void analyzeMudRiskV2(GeoPoint location, Map<String, String> osmTags,
//                                 double slopePercent, MudAnalysisCallbackV2 callback) {
//        if (!mudAnalysisEnabled) {
//            if (callback != null) {
//                callback.onError("Mud analysis is disabled");
//            }
//            return;
//        }
//
//        Log.d(TAG, "Starting comprehensive mud analysis with OSM tags for: " + location);
//
//        new Thread(() -> {
//            try {
//                Log.d(TAG, "📖 Reading OFFLINE soil data from GeoTIFF files...");
//
//                EnhancedSoilData soilData = offlineSoilService.getEnhancedSoilData(location);
//
//                if (soilData != null && soilData.isValid()) {
//                    Log.d(TAG, "✓ SUCCESS: Using OFFLINE soil data");
//                    completeMudAnalysisV2(location, soilData, osmTags, slopePercent, callback);
//                } else {
//                    Log.w(TAG, "⚠ Offline soil data not available");
//                    completeMudAnalysisWithoutSoil(location, osmTags, slopePercent, callback);
//                }
//            } catch (Exception e) {
//                Log.e(TAG, "❌ Offline soil data failed: " + e.getMessage(), e);
//                completeMudAnalysisWithoutSoil(location, osmTags, slopePercent, callback);
//            }
//        }).start();
//    }
//
//    /**
//     * Complete mud analysis WITH soil data
//     */
//    private void completeMudAnalysisV2(GeoPoint location, EnhancedSoilData soilData,
//                                       Map<String, String> osmTags, double slopePercent,
//                                       MudAnalysisCallbackV2 callback) {
//        double elevation = 0.0;
//        if (context != null) {
//            OfflineElevationService elevService = new OfflineElevationService(context);
//            elevation = elevService.getElevation(location);
//        }
//
//        WeatherCondition weather = getCurrentWeatherCondition();
//
//        EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis =
//                EnhancedMudIndexCalculatorV2.calculateEnhancedMSI(
//                        soilData, osmTags, weather, elevation, slopePercent);
//
//        String cacheKey = String.format("%.4f,%.4f",
//                location.getLatitude(), location.getLongitude());
//        mudCacheV2.put(cacheKey, analysis);
//
//        Log.d(TAG, String.format("✓ Comprehensive mud analysis complete: MSI=%.2f (%s)",
//                analysis.mudSusceptibilityIndex, analysis.riskCategory));
//
//        if (callback != null) {
//            new Handler(Looper.getMainLooper()).post(() ->
//                    callback.onAnalysisComplete(analysis));
//        }
//    }
//
//    /**
//     * Complete mud analysis WITHOUT soil data (OSM tags only)
//     */
//    private void completeMudAnalysisWithoutSoil(GeoPoint location, Map<String, String> osmTags,
//                                                double slopePercent, MudAnalysisCallbackV2 callback) {
//        double elevation = 0.0;
//        if (context != null) {
//            OfflineElevationService elevService = new OfflineElevationService(context);
//            elevation = elevService.getElevation(location);
//        }
//
//        WeatherCondition weather = getCurrentWeatherCondition();
//
//        EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis =
//                EnhancedMudIndexCalculatorV2.calculateEnhancedMSI(
//                        null, osmTags, weather, elevation, slopePercent);
//
//        Log.d(TAG, String.format("✓ Mud analysis (OSM-based): MSI=%.2f (%s)",
//                analysis.mudSusceptibilityIndex, analysis.riskCategory));
//
//        if (callback != null) {
//            new Handler(Looper.getMainLooper()).post(() ->
//                    callback.onAnalysisComplete(analysis));
//        }
//    }
//
//    /**
//     * Get cached V2 mud analysis for a location
//     */
//    public EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 getCachedMudAnalysisV2(GeoPoint location) {
//        String cacheKey = String.format("%.4f,%.4f",
//                location.getLatitude(), location.getLongitude());
//        return mudCacheV2.get(cacheKey);
//    }
//
//    /**
//     * Clear mud analysis cache (both V1 and V2)
//     */
//    @Override
//    public void clearMudCache() {
//        super.clearMudCache();
//        mudCacheV2.clear();
//    }
//
//    /**
//     * Callback interface for V2 mud analysis with OSM tags
//     */
//    public interface MudAnalysisCallbackV2 {
//        void onAnalysisComplete(EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis);
//        void onError(String error);
//    }
//}