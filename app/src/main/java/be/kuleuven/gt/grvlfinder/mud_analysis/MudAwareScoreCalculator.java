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
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Enhanced with OSM tags for mud analysis
 * IMPORTANT: Quality scores are NOT affected by OSM tags
 * OSM tags ONLY affect mud risk (MSI)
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
        Log.d(TAG, "✓ MudAwareScoreCalculator initialized with OSM surface support");
    }

    public void setMudAnalysisEnabled(boolean enabled) {
        this.mudAnalysisEnabled = enabled;
    }

    public boolean isMudAnalysisEnabled() {
        return mudAnalysisEnabled;
    }

    @Override
    public int calculateScoreWithSlope(Map<String, String> tags, List<GeoPoint> points,
                                       double maxSlopePercent) {
        // Quality score is NOT affected by OSM tags
        int baseScore = super.calculateScoreWithSlope(tags, points, maxSlopePercent);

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

    private boolean shouldAnalyzeMud(Map<String, String> tags) {
        String surface = tags.get("surface");
        if (surface == null) return false;

        surface = surface.toLowerCase();

        return surface.contains("dirt") ||
                surface.contains("ground") ||
                surface.contains("earth") ||
                surface.contains("unpaved") ||
                surface.contains("gravel") ||
                surface.contains("compacted");
    }

    private int calculateMudPenalty(Map<String, String> tags, List<GeoPoint> points,
                                    double slopePercent) {
        if (points == null || points.isEmpty()) return 0;

        GeoPoint midpoint = points.get(points.size() / 2);

        String cacheKey = String.format("%.4f,%.4f",
                midpoint.getLatitude(), midpoint.getLongitude());

        if (mudCache.containsKey(cacheKey)) {
            MudIndexCalculator.MudAnalysis cached = mudCache.get(cacheKey);
            return MudIndexCalculator.calculateScorePenalty(cached);
        }

        return 0;
    }

    /**
     * NEW: Analyze mud risk WITH OSM tags
     */
    public void analyzeMudRisk(GeoPoint location, Map<String, String> osmTags,
                               double slopePercent, MudAnalysisCallback callback) {
        if (!mudAnalysisEnabled) {
            if (callback != null) {
                callback.onError("Mud analysis is disabled");
            }
            return;
        }

        Log.d(TAG, "Starting mud analysis with OSM tags for: " + location);

        new Thread(() -> {
            try {
                Log.d(TAG, "📖 Reading OFFLINE soil data from GeoTIFF files...");

                SoilService.SoilData soilData = offlineSoilService.getSoilData(location);

                if (soilData != null && soilData.sandPercent > 0) {
                    Log.d(TAG, "✓ SUCCESS: Using OFFLINE soil data");
                    completeMudAnalysis(location, soilData, osmTags, slopePercent, callback);
                } else {
                    Log.w(TAG, "⚠ Offline data not available, trying API fallback...");
                    fallbackToApiSoilData(location, osmTags, slopePercent, callback);
                }
            } catch (Exception e) {
                Log.e(TAG, "✗ Offline soil data failed: " + e.getMessage(), e);
                fallbackToApiSoilData(location, osmTags, slopePercent, callback);
            }
        }).start();
    }

    /**
     * BACKWARD COMPATIBILITY: Analyze without OSM tags
     */
    public void analyzeMudRisk(GeoPoint location, double slopePercent,
                               MudAnalysisCallback callback) {
        analyzeMudRisk(location, null, slopePercent, callback);
    }

    private void fallbackToApiSoilData(GeoPoint location, Map<String, String> osmTags,
                                       double slopePercent, MudAnalysisCallback callback) {
        Log.d(TAG, "Attempting API soil data fetch...");

        SoilService.fetchSoilData(location, new SoilService.SoilCallback() {
            @Override
            public void onSoilDataReceived(SoilService.SoilData soilData) {
                Log.d(TAG, "✓ API soil data received");
                completeMudAnalysis(location, soilData, osmTags, slopePercent, callback);
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "✗ API soil data fetch failed: " + error);

                new Handler(Looper.getMainLooper()).post(() -> {
                    if (callback != null) {
                        callback.onError("Soil data unavailable: " + error);
                    }
                });
            }
        });
    }

    private void completeMudAnalysis(GeoPoint location, SoilService.SoilData soilData,
                                     Map<String, String> osmTags, double slopePercent,
                                     MudAnalysisCallback callback) {
        double elevation = 0.0;
        if (context != null) {
            OfflineElevationService elevService = new OfflineElevationService(context);
            elevation = elevService.getElevation(location);
        }

        WeatherCondition weather = getCurrentWeatherCondition();

        // Calculate MSI WITH OSM tags
        MudIndexCalculator.MudAnalysis analysis =
                MudIndexCalculator.calculateMSI(soilData, osmTags, weather, elevation, slopePercent);

        String cacheKey = String.format("%.4f,%.4f",
                location.getLatitude(), location.getLongitude());
        mudCache.put(cacheKey, analysis);

        Log.d(TAG, String.format("✓ Mud analysis complete: MSI=%.2f (%s) | Surface factor=%.2f",
                analysis.mudSusceptibilityIndex, analysis.riskCategory, analysis.surfaceTypeFactor));

        if (callback != null) {
            new Handler(Looper.getMainLooper()).post(() ->
                    callback.onAnalysisComplete(analysis));
        }
    }

    public MudIndexCalculator.MudAnalysis getCachedMudAnalysis(GeoPoint location) {
        String cacheKey = String.format("%.4f,%.4f",
                location.getLatitude(), location.getLongitude());
        return mudCache.get(cacheKey);
    }

    public void clearMudCache() {
        mudCache.clear();
    }

    public String getMudRiskSummary() {
        if (!mudAnalysisEnabled) {
            return "Mud analysis disabled";
        }

        WeatherCondition weather = getCurrentWeatherCondition();

        if (weather == null) {
            return "No weather data available for mud analysis";
        }

        StringBuilder summary = new StringBuilder();
        summary.append("🌧️ MUD RISK ASSESSMENT\n\n");

        if (weather.isMuddy()) {
            summary.append("⚠️ HIGH MUD RISK\n");
            summary.append(String.format("Recent rainfall: %.1f mm\n",
                    weather.getTotalPrecipitationMm()));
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

    public interface MudAnalysisCallback {
        void onAnalysisComplete(MudIndexCalculator.MudAnalysis analysis);
        void onError(String error);
    }
}