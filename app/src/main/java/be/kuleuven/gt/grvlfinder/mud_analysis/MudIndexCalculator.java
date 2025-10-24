package be.kuleuven.gt.grvlfinder.mud_analysis;

import android.util.Log;
import java.util.Locale;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;
import be.kuleuven.gt.grvlfinder.weather.model.DailyWeather;

/**
 * Mud Susceptibility Index (MSI) Calculator with OSM Surface Integration
 *
 * CRITICAL: This affects MUD RISK only, NOT quality scores!
 *
 * MSI Formula (updated):
 * MSI = 0.30*F + 0.25*S + 0.20*M + 0.15*R + 0.10*T
 *
 * Where:
 * F = Fine particle fraction factor (soil texture)
 * S = Surface type factor (NEW - from OSM tags)
 * M = Moisture index from recent rain
 * R = Rainfall intensity factor
 * T = Terrain/drainage factor
 */
public class MudIndexCalculator {
    private static final String TAG = "MudIndexCalculator";

    // MSI component weights (UPDATED to include surface type)
    private static final double WEIGHT_FINE_PARTICLES = 0.30;  // Soil texture
    private static final double WEIGHT_SURFACE_TYPE = 0.25;    // NEW: OSM surface
    private static final double WEIGHT_MOISTURE = 0.20;        // Antecedent rainfall
    private static final double WEIGHT_INTENSITY = 0.15;       // Recent heavy rain
    private static final double WEIGHT_TERRAIN = 0.10;         // Drainage/slope

    // Thresholds
    private static final double RAIN_7DAY_MAX_MM = 100.0;
    private static final double RAIN_24H_MAX_MM = 50.0;
    private static final double ORGANIC_CARBON_MAX = 50.0;

    public static class MudAnalysis {
        public double mudSusceptibilityIndex;
        public String riskCategory;
        public String detailedReport;

        // Component scores
        public double fineParticleFactor;
        public double surfaceTypeFactor;  // NEW
        public double moistureIndex;
        public double intensityFactor;
        public double terrainFactor;

        // Input data
        public SoilService.SoilData soilData;
        public Map<String, String> osmTags;  // NEW
        public WeatherCondition weatherData;
        public double elevationM;
        public double slopePercent;

        public MudAnalysis() {
            this.mudSusceptibilityIndex = 0.0;
            this.riskCategory = "Unknown";
            this.detailedReport = "";
        }

        public int getRiskColor() {
            if (mudSusceptibilityIndex >= 0.7) {
                return 0xFFDC143C;
            } else if (mudSusceptibilityIndex >= 0.5) {
                return 0xFFFF4500;
            } else if (mudSusceptibilityIndex >= 0.3) {
                return 0xFFFFA500;
            } else {
                return 0xFF228B22;
            }
        }

        public String getRiskEmoji() {
            if (mudSusceptibilityIndex >= 0.7) {
                return "⛔";
            } else if (mudSusceptibilityIndex >= 0.5) {
                return "⚠️";
            } else if (mudSusceptibilityIndex >= 0.3) {
                return "⚡";
            } else {
                return "✅";
            }
        }
    }

    /**
     * Calculate MSI with OSM tags for surface type
     */
    public static MudAnalysis calculateMSI(
            SoilService.SoilData soilData,
            Map<String, String> osmTags,
            WeatherCondition weatherData,
            double elevationM,
            double slopePercent) {

        MudAnalysis analysis = new MudAnalysis();
        analysis.soilData = soilData;
        analysis.osmTags = osmTags;
        analysis.weatherData = weatherData;
        analysis.elevationM = elevationM;
        analysis.slopePercent = slopePercent;

        // Calculate each component
        analysis.fineParticleFactor = calculateFineParticleFactor(soilData);
        analysis.surfaceTypeFactor = calculateSurfaceTypeFactor(osmTags);  // NEW
        analysis.moistureIndex = calculateMoistureIndex(weatherData);
        analysis.intensityFactor = calculateIntensityFactor(weatherData);
        analysis.terrainFactor = calculateTerrainFactor(slopePercent, elevationM);

        // Calculate weighted MSI
        analysis.mudSusceptibilityIndex =
                WEIGHT_FINE_PARTICLES * analysis.fineParticleFactor +
                        WEIGHT_SURFACE_TYPE * analysis.surfaceTypeFactor +
                        WEIGHT_MOISTURE * analysis.moistureIndex +
                        WEIGHT_INTENSITY * analysis.intensityFactor +
                        WEIGHT_TERRAIN * analysis.terrainFactor;

        analysis.riskCategory = determineRiskCategory(analysis.mudSusceptibilityIndex);
        analysis.detailedReport = generateDetailedReport(analysis);

        Log.d(TAG, String.format("MSI = %.3f (%s) | F=%.2f S=%.2f M=%.2f R=%.2f T=%.2f",
                analysis.mudSusceptibilityIndex, analysis.riskCategory,
                analysis.fineParticleFactor, analysis.surfaceTypeFactor,
                analysis.moistureIndex, analysis.intensityFactor, analysis.terrainFactor));

        return analysis;
    }

    /**
     * Backward compatibility: Calculate MSI without OSM tags
     */
    public static MudAnalysis calculateMSI(
            SoilService.SoilData soilData,
            WeatherCondition weatherData,
            double elevationM,
            double slopePercent) {
        return calculateMSI(soilData, null, weatherData, elevationM, slopePercent);
    }

    /**
     * NEW: Calculate surface type factor from OSM tags
     * This determines how prone the surface is to becoming muddy
     */
    private static double calculateSurfaceTypeFactor(Map<String, String> osmTags) {
        if (osmTags == null || osmTags.isEmpty()) {
            Log.d(TAG, "No OSM tags - using neutral surface factor (0.5)");
            return 0.5;  // Neutral
        }

        String surface = osmTags.get("surface");
        String tracktype = osmTags.get("tracktype");
        String smoothness = osmTags.get("smoothness");

        // Priority: surface > tracktype > smoothness
        if (surface != null && !surface.isEmpty()) {
            return getSurfaceMudFactor(surface);
        }

        if (tracktype != null && !tracktype.isEmpty()) {
            return getTracktypeMudFactor(tracktype);
        }

        if (smoothness != null && !smoothness.isEmpty()) {
            return getSmoothnessMudFactor(smoothness);
        }

        Log.d(TAG, "No relevant OSM tags - using neutral surface factor (0.5)");
        return 0.5;  // Neutral default
    }

    /**
     * Get mud factor from surface tag
     */
    private static double getSurfaceMudFactor(String surface) {
        surface = surface.toLowerCase().trim();

        // Paved surfaces - very low mud risk
        if (surface.equals("asphalt") || surface.equals("concrete") ||
                surface.equals("paved") || surface.equals("sett") ||
                surface.equals("cobblestone") || surface.equals("paving_stones")) {
            Log.d(TAG, "Surface '" + surface + "': Very low mud risk (0.0)");
            return 0.0;
        }

        // Rock/stone - very low
        if (surface.equals("rock") || surface.equals("stone")) {
            Log.d(TAG, "Surface '" + surface + "': Very low mud risk (0.1)");
            return 0.1;
        }

        // Compacted/gravel - low mud risk
        if (surface.equals("compacted")) {
            Log.d(TAG, "Surface 'compacted': Low mud risk (0.25)");
            return 0.25;
        }

        if (surface.equals("gravel") || surface.equals("fine_gravel")) {
            Log.d(TAG, "Surface '" + surface + "': Low-moderate mud risk (0.35)");
            return 0.35;
        }

        // Sand/pebbles - moderate
        if (surface.equals("sand") || surface.equals("pebblestone")) {
            Log.d(TAG, "Surface '" + surface + "': Moderate mud risk (0.45)");
            return 0.45;
        }

        // Unpaved/ground - moderate-high
        if (surface.equals("unpaved") || surface.equals("ground")) {
            Log.d(TAG, "Surface '" + surface + "': Moderate-high mud risk (0.60)");
            return 0.60;
        }

        // Dirt/earth - high
        if (surface.equals("dirt") || surface.equals("earth")) {
            Log.d(TAG, "Surface '" + surface + "': High mud risk (0.75)");
            return 0.75;
        }

        // Grass - high
        if (surface.equals("grass")) {
            Log.d(TAG, "Surface 'grass': High mud risk (0.80)");
            return 0.80;
        }

        // Clay - very high
        if (surface.equals("clay")) {
            Log.d(TAG, "Surface 'clay': Very high mud risk (0.90)");
            return 0.90;
        }

        // Mud - extreme
        if (surface.equals("mud")) {
            Log.d(TAG, "Surface 'mud': Extreme mud risk (1.0)");
            return 1.0;
        }

        // Fuzzy matching
        if (surface.contains("asphalt") || surface.contains("concrete") || surface.contains("paved")) {
            return 0.0;
        }
        if (surface.contains("gravel")) {
            return 0.35;
        }
        if (surface.contains("compacted")) {
            return 0.25;
        }
        if (surface.contains("dirt") || surface.contains("earth") || surface.contains("ground")) {
            return 0.70;
        }
        if (surface.contains("grass")) {
            return 0.80;
        }
        if (surface.contains("clay")) {
            return 0.90;
        }
        if (surface.contains("mud")) {
            return 1.0;
        }

        Log.d(TAG, "Unknown surface '" + surface + "': Using neutral (0.5)");
        return 0.5;  // Unknown
    }

    /**
     * Get mud factor from tracktype tag
     */
    private static double getTracktypeMudFactor(String tracktype) {
        tracktype = tracktype.toLowerCase().trim();

        if (tracktype.equals("grade1")) {
            Log.d(TAG, "Tracktype 'grade1': Very low mud risk (0.1)");
            return 0.1;
        }
        if (tracktype.equals("grade2")) {
            Log.d(TAG, "Tracktype 'grade2': Low mud risk (0.3)");
            return 0.3;
        }
        if (tracktype.equals("grade3")) {
            Log.d(TAG, "Tracktype 'grade3': Moderate mud risk (0.5)");
            return 0.5;
        }
        if (tracktype.equals("grade4")) {
            Log.d(TAG, "Tracktype 'grade4': High mud risk (0.7)");
            return 0.7;
        }
        if (tracktype.equals("grade5")) {
            Log.d(TAG, "Tracktype 'grade5': Very high mud risk (0.9)");
            return 0.9;
        }

        Log.d(TAG, "Unknown tracktype '" + tracktype + "': Using neutral (0.5)");
        return 0.5;
    }

    /**
     * Get mud factor from smoothness tag
     */
    private static double getSmoothnessMudFactor(String smoothness) {
        smoothness = smoothness.toLowerCase().trim();

        if (smoothness.equals("excellent") || smoothness.equals("good")) {
            Log.d(TAG, "Smoothness '" + smoothness + "': Low mud risk (0.2)");
            return 0.2;
        }
        if (smoothness.equals("intermediate")) {
            Log.d(TAG, "Smoothness 'intermediate': Moderate mud risk (0.4)");
            return 0.4;
        }
        if (smoothness.equals("bad")) {
            Log.d(TAG, "Smoothness 'bad': Moderate-high mud risk (0.6)");
            return 0.6;
        }
        if (smoothness.equals("very_bad")) {
            Log.d(TAG, "Smoothness 'very_bad': High mud risk (0.8)");
            return 0.8;
        }
        if (smoothness.equals("horrible") || smoothness.equals("very_horrible") ||
                smoothness.equals("impassable")) {
            Log.d(TAG, "Smoothness '" + smoothness + "': Very high mud risk (0.95)");
            return 0.95;
        }

        Log.d(TAG, "Unknown smoothness '" + smoothness + "': Using neutral (0.5)");
        return 0.5;
    }

    // Rest of the methods remain the same...
    private static double calculateFineParticleFactor(SoilService.SoilData soil) {
        if (soil == null) return 0.0;

        double weightedFine = (soil.clayPercent * 1.2 + soil.siltPercent * 0.8) / 100.0;
        return Math.min(weightedFine, 1.0);
    }

    private static double calculateMoistureIndex(WeatherCondition weather) {
        if (weather == null) return 0.0;

        double total7DayMm = weather.getTotalPrecipitationMm();
        double moistureIndex = Math.min(total7DayMm / RAIN_7DAY_MAX_MM, 1.0);

        return Math.sqrt(moistureIndex);
    }

    private static double calculateIntensityFactor(WeatherCondition weather) {
        if (weather == null || weather.getDailyData() == null || weather.getDailyData().isEmpty()) {
            return 0.0;
        }

        double maxDailyMm = 0.0;
        for (DailyWeather day : weather.getDailyData()) {
            maxDailyMm = Math.max(maxDailyMm, day.getPrecipitationMm());
        }

        double intensityFactor = Math.min(maxDailyMm / RAIN_24H_MAX_MM, 1.0);
        return intensityFactor * intensityFactor;
    }

    private static double calculateTerrainFactor(double slopePercent, double elevationM) {
        double slopeFactor;
        if (slopePercent < 2.0) {
            slopeFactor = 1.0;
        } else if (slopePercent < 5.0) {
            slopeFactor = 0.7;
        } else if (slopePercent < 10.0) {
            slopeFactor = 0.4;
        } else {
            slopeFactor = 0.2;
        }

        double elevationFactor = 0.0;
        if (elevationM < 50) {
            elevationFactor = 0.3;
        } else if (elevationM < 200) {
            elevationFactor = 0.2;
        } else if (elevationM < 500) {
            elevationFactor = 0.1;
        }

        return Math.min(slopeFactor + elevationFactor, 1.0);
    }

    private static String determineRiskCategory(double msi) {
        if (msi >= 0.7) {
            return "Very High";
        } else if (msi >= 0.5) {
            return "High";
        } else if (msi >= 0.3) {
            return "Moderate";
        } else {
            return "Low";
        }
    }

    private static String generateDetailedReport(MudAnalysis analysis) {
        StringBuilder report = new StringBuilder();

        report.append(String.format(Locale.US, "🌧️ MUD SUSCEPTIBILITY ANALYSIS\n\n"));
        report.append(String.format(Locale.US, "Overall Risk: %s %s\n",
                analysis.getRiskEmoji(), analysis.riskCategory));
        report.append(String.format(Locale.US, "Mud Index (MSI): %.2f / 1.00\n\n",
                analysis.mudSusceptibilityIndex));
        report.append("━━━━━━━━━━━━━━━━━━━━━━━\n\n");
        report.append("CONTRIBUTING FACTORS:\n\n");

        // Soil texture
        report.append(String.format(Locale.US, "🔬 Soil Texture: %.0f%%\n",
                analysis.fineParticleFactor * 100));
        if (analysis.soilData != null) {
            report.append(String.format(Locale.US, "   %s (%.0f%% fine particles)\n\n",
                    analysis.soilData.textureClass, analysis.soilData.fineParticleFraction));
        }

        // Surface type - NEW
        report.append(String.format(Locale.US, "🛣️ Surface Type: %.0f%%\n",
                analysis.surfaceTypeFactor * 100));
        if (analysis.osmTags != null) {
            String surface = analysis.osmTags.get("surface");
            String tracktype = analysis.osmTags.get("tracktype");
            if (surface != null) {
                report.append(String.format("   Surface: %s\n", surface));
            }
            if (tracktype != null) {
                report.append(String.format("   Grade: %s\n", tracktype));
            }
            report.append(getSurfaceExplanation(analysis.surfaceTypeFactor));
            report.append("\n");
        }

        // Moisture
        report.append(String.format(Locale.US, "💧 Soil Moisture: %.0f%%\n",
                analysis.moistureIndex * 100));
        if (analysis.weatherData != null) {
            report.append(String.format(Locale.US, "   %.1f mm rain (past 7 days)\n\n",
                    analysis.weatherData.getTotalPrecipitationMm()));
        }

        // Intensity
        report.append(String.format(Locale.US, "⛈️ Rain Intensity: %.0f%%\n",
                analysis.intensityFactor * 100));
        if (analysis.weatherData != null && !analysis.weatherData.getDailyData().isEmpty()) {
            double maxDaily = 0;
            for (DailyWeather day : analysis.weatherData.getDailyData()) {
                maxDaily = Math.max(maxDaily, day.getPrecipitationMm());
            }
            report.append(String.format(Locale.US, "   %.1f mm (peak 24h)\n\n", maxDaily));
        }

        // Terrain
        report.append(String.format(Locale.US, "🏔️ Drainage: %.0f%%\n",
                (1.0 - analysis.terrainFactor) * 100));
        report.append(String.format(Locale.US, "   %.1f%% slope, %.0f m elevation\n\n",
                analysis.slopePercent, analysis.elevationM));

        report.append("━━━━━━━━━━━━━━━━━━━━━━━\n\n");
        report.append(getRecommendations(analysis));

        return report.toString();
    }

    private static String getSurfaceExplanation(double factor) {
        if (factor < 0.2) {
            return "   ✅ Paved/hard surface - excellent drainage";
        } else if (factor < 0.4) {
            return "   🟢 Well-maintained - good drainage";
        } else if (factor < 0.6) {
            return "   🟡 Moderate surface - some mud possible";
        } else if (factor < 0.8) {
            return "   🟠 Loose surface - becomes muddy when wet";
        } else {
            return "   🔴 Soft surface - very prone to mud";
        }
    }

    private static String getRecommendations(MudAnalysis analysis) {
        StringBuilder rec = new StringBuilder();
        rec.append("RECOMMENDATIONS:\n\n");

        if (analysis.mudSusceptibilityIndex >= 0.7) {
            rec.append("⛔ AVOID THIS ROUTE\n");
            rec.append("Extremely high mud risk. Road likely impassable.\n");
            rec.append("Consider alternative paved routes.\n");
        } else if (analysis.mudSusceptibilityIndex >= 0.5) {
            rec.append("⚠️ HIGH CAUTION\n");
            rec.append("Significant mud likely. Suitable only for\n");
            rec.append("experienced riders with appropriate tires.\n");
        } else if (analysis.mudSusceptibilityIndex >= 0.3) {
            rec.append("⚡ MODERATE CAUTION\n");
            rec.append("Some muddy sections possible.\n");
            rec.append("Gravel tires recommended.\n");
        } else {
            rec.append("✅ GOOD CONDITIONS\n");
            rec.append("Low mud risk. Surface should be rideable.\n");
        }

        return rec.toString();
    }

    public static int calculateScorePenalty(MudAnalysis analysis) {
        if (analysis == null) return 0;

        double msi = analysis.mudSusceptibilityIndex;
        int penalty = (int) (msi * msi * 100);

        return -Math.min(penalty, 100);
    }
}