package be.kuleuven.gt.grvlfinder.mud_analysis;

import android.util.Log;

import java.util.Locale;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;
import be.kuleuven.gt.grvlfinder.weather.model.DailyWeather;

/**
 * Mud Susceptibility Index (MSI) Calculator
 *
 * Combines multiple factors to determine how prone a road is to mud formation:
 * - Soil texture (fine particle content)
 * - Recent precipitation (antecedent moisture)
 * - Rainfall intensity (recent heavy rain)
 * - Terrain/drainage (slope and elevation)
 * - Organic content (water retention)
 *
 * MSI Formula:
 * MSI = 0.35*F + 0.25*M + 0.15*R + 0.15*T + 0.10*S
 *
 * Where:
 * F = Fine particle fraction factor (0-1)
 * M = Moisture index from recent rain (0-1)
 * R = Rainfall intensity factor (0-1)
 * T = Terrain/drainage factor (0-1)
 * S = Organic matter factor (0-1)
 *
 * Result: MSI ∈ [0, 1]
 * - 0.0-0.3: Low mud risk
 * - 0.3-0.5: Moderate mud risk
 * - 0.5-0.7: High mud risk
 * - 0.7-1.0: Very high mud risk
 */
public class MudIndexCalculator {
    private static final String TAG = "MudIndexCalculator";

    // MSI component weights
    private static final double WEIGHT_FINE_PARTICLES = 0.35;  // Soil texture (most important)
    private static final double WEIGHT_MOISTURE = 0.25;        // Antecedent rainfall
    private static final double WEIGHT_INTENSITY = 0.15;       // Recent heavy rain
    private static final double WEIGHT_TERRAIN = 0.15;         // Drainage/slope
    private static final double WEIGHT_ORGANIC = 0.10;         // Organic content

    // Thresholds
    private static final double RAIN_7DAY_MAX_MM = 100.0;      // Max expected 7-day rain
    private static final double RAIN_24H_MAX_MM = 50.0;        // Max expected 24h rain
    private static final double ORGANIC_CARBON_MAX = 50.0;     // Max organic C (g/kg)

    /**
     * Complete mud analysis result
     */
    public static class MudAnalysis {
        public double mudSusceptibilityIndex; // Final MSI (0-1)
        public String riskCategory;           // Low/Moderate/High/Very High
        public String detailedReport;

        // Component scores (0-1 each)
        public double fineParticleFactor;
        public double moistureIndex;
        public double intensityFactor;
        public double terrainFactor;
        public double organicFactor;

        // Input data references
        public SoilService.SoilData soilData;
        public WeatherCondition weatherData;
        public double elevationM;
        public double slopePercent;

        public MudAnalysis() {
            this.mudSusceptibilityIndex = 0.0;
            this.riskCategory = "Unknown";
            this.detailedReport = "";
        }

        /**
         * Get color code for UI display
         */
        public int getRiskColor() {
            if (mudSusceptibilityIndex >= 0.7) {
                return 0xFFDC143C; // Dark red
            } else if (mudSusceptibilityIndex >= 0.5) {
                return 0xFFFF4500; // Orange-red
            } else if (mudSusceptibilityIndex >= 0.3) {
                return 0xFFFFA500; // Orange
            } else {
                return 0xFF228B22; // Green
            }
        }

        /**
         * Get emoji indicator
         */
        public String getRiskEmoji() {
            if (mudSusceptibilityIndex >= 0.7) {
                return "⛔"; // Very high
            } else if (mudSusceptibilityIndex >= 0.5) {
                return "⚠️"; // High
            } else if (mudSusceptibilityIndex >= 0.3) {
                return "⚡"; // Moderate
            } else {
                return "✅"; // Low
            }
        }
    }

    /**
     * Calculate complete Mud Susceptibility Index
     */
    public static MudAnalysis calculateMSI(
            SoilService.SoilData soilData,
            WeatherCondition weatherData,
            double elevationM,
            double slopePercent) {

        MudAnalysis analysis = new MudAnalysis();
        analysis.soilData = soilData;
        analysis.weatherData = weatherData;
        analysis.elevationM = elevationM;
        analysis.slopePercent = slopePercent;

        // Calculate each component
        analysis.fineParticleFactor = calculateFineParticleFactor(soilData);
        analysis.moistureIndex = calculateMoistureIndex(weatherData);
        analysis.intensityFactor = calculateIntensityFactor(weatherData);
        analysis.terrainFactor = calculateTerrainFactor(slopePercent, elevationM);
        analysis.organicFactor = calculateOrganicFactor(soilData);

        // Calculate weighted MSI
        analysis.mudSusceptibilityIndex =
                WEIGHT_FINE_PARTICLES * analysis.fineParticleFactor +
                        WEIGHT_MOISTURE * analysis.moistureIndex +
                        WEIGHT_INTENSITY * analysis.intensityFactor +
                        WEIGHT_TERRAIN * analysis.terrainFactor +
                        WEIGHT_ORGANIC * analysis.organicFactor;

        // Determine risk category
        analysis.riskCategory = determineRiskCategory(analysis.mudSusceptibilityIndex);

        // Generate detailed report
        analysis.detailedReport = generateDetailedReport(analysis);

        Log.d(TAG, String.format("MSI = %.3f (%s) | F=%.2f M=%.2f R=%.2f T=%.2f S=%.2f",
                analysis.mudSusceptibilityIndex, analysis.riskCategory,
                analysis.fineParticleFactor, analysis.moistureIndex,
                analysis.intensityFactor, analysis.terrainFactor, analysis.organicFactor));

        return analysis;
    }

    /**
     * F: Fine particle fraction factor (0-1)
     * Based on silt + clay content
     */
    private static double calculateFineParticleFactor(SoilService.SoilData soil) {
        if (soil == null) return 0.0;

        // Fine particles (silt + clay) as percentage
        double finePercent = soil.fineParticleFraction;

        // Clay is more problematic than silt for mud formation
        // Weight: clay × 1.2, silt × 0.8
        double weightedFine = (soil.clayPercent * 1.2 + soil.siltPercent * 0.8) / 100.0;

        // Normalize to 0-1
        return Math.min(weightedFine, 1.0);
    }

    /**
     * M: Moisture index from antecedent rainfall (0-1)
     * Based on 7-day cumulative precipitation
     */
    private static double calculateMoistureIndex(WeatherCondition weather) {
        if (weather == null) return 0.0;

        // Total precipitation in past 7 days
        double total7DayMm = weather.getTotalPrecipitationMm();

        // Normalize against expected maximum
        double moistureIndex = Math.min(total7DayMm / RAIN_7DAY_MAX_MM, 1.0);

        // Apply non-linear scaling (square root) to emphasize high values
        return Math.sqrt(moistureIndex);
    }

    /**
     * R: Rainfall intensity factor (0-1)
     * Based on peak 24-hour rainfall
     */
    private static double calculateIntensityFactor(WeatherCondition weather) {
        if (weather == null || weather.getDailyData() == null || weather.getDailyData().isEmpty()) {
            return 0.0;
        }

        // Find maximum daily precipitation
        double maxDailyMm = 0.0;
        for (DailyWeather day : weather.getDailyData()) {
            maxDailyMm = Math.max(maxDailyMm, day.getPrecipitationMm());
        }

        // Normalize against expected maximum
        double intensityFactor = Math.min(maxDailyMm / RAIN_24H_MAX_MM, 1.0);

        // Heavy rain has disproportionate impact (square scaling)
        return intensityFactor * intensityFactor;
    }

    /**
     * T: Terrain/drainage factor (0-1)
     * Based on slope and elevation
     * Lower slope = worse drainage = more mud
     */
    private static double calculateTerrainFactor(double slopePercent, double elevationM) {
        // Slope factor: flat areas (0-2%) have poor drainage
        // Steep areas (>10%) have good drainage
        double slopeFactor;
        if (slopePercent < 2.0) {
            slopeFactor = 1.0; // Flat = poor drainage
        } else if (slopePercent < 5.0) {
            slopeFactor = 0.7; // Gentle slope = moderate drainage
        } else if (slopePercent < 10.0) {
            slopeFactor = 0.4; // Moderate slope = good drainage
        } else {
            slopeFactor = 0.2; // Steep = excellent drainage
        }

        // Elevation factor: low-lying areas may have higher water table
        // This is a simplified model - ideally would use DEM analysis
        double elevationFactor = 0.0;
        if (elevationM < 50) {
            elevationFactor = 0.3; // Very low elevation
        } else if (elevationM < 200) {
            elevationFactor = 0.2; // Low elevation
        } else if (elevationM < 500) {
            elevationFactor = 0.1; // Moderate elevation
        }

        // Combined terrain factor
        return Math.min(slopeFactor + elevationFactor, 1.0);
    }

    /**
     * S: Soil organic matter factor (0-1)
     * High organic content increases water retention
     */
    private static double calculateOrganicFactor(SoilService.SoilData soil) {
        if (soil == null) return 0.0;

        // Normalize organic carbon content
        double organicFactor = Math.min(soil.organicCarbon / ORGANIC_CARBON_MAX, 1.0);

        // Organic matter has moderate impact compared to texture
        return organicFactor * 0.8; // Scale down slightly
    }

    /**
     * Determine risk category from MSI
     */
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

    /**
     * Generate detailed human-readable report
     */
    private static String generateDetailedReport(MudAnalysis analysis) {
        StringBuilder report = new StringBuilder();

        report.append(String.format(Locale.US,
                "🌧️ MUD SUSCEPTIBILITY ANALYSIS\n\n"));

        report.append(String.format(Locale.US,
                "Overall Risk: %s %s\n",
                analysis.getRiskEmoji(), analysis.riskCategory));

        report.append(String.format(Locale.US,
                "Mud Index (MSI): %.2f / 1.00\n\n",
                analysis.mudSusceptibilityIndex));

        report.append("━━━━━━━━━━━━━━━━━━━━━━━━\n\n");

        // Component breakdown
        report.append("CONTRIBUTING FACTORS:\n\n");

        report.append(String.format(Locale.US,
                "🏔️ Soil Texture: %.0f%%\n",
                analysis.fineParticleFactor * 100));
        if (analysis.soilData != null) {
            report.append(String.format(Locale.US,
                    "   %s (%.0f%% fine particles)\n\n",
                    analysis.soilData.textureClass,
                    analysis.soilData.fineParticleFraction));
        }

        report.append(String.format(Locale.US,
                "💧 Soil Moisture: %.0f%%\n",
                analysis.moistureIndex * 100));
        if (analysis.weatherData != null) {
            report.append(String.format(Locale.US,
                    "   %.1f mm rain (past 7 days)\n\n",
                    analysis.weatherData.getTotalPrecipitationMm()));
        }

        report.append(String.format(Locale.US,
                "⛈️ Rain Intensity: %.0f%%\n",
                analysis.intensityFactor * 100));
        if (analysis.weatherData != null && !analysis.weatherData.getDailyData().isEmpty()) {
            double maxDaily = 0;
            for (DailyWeather day : analysis.weatherData.getDailyData()) {
                maxDaily = Math.max(maxDaily, day.getPrecipitationMm());
            }
            report.append(String.format(Locale.US,
                    "   %.1f mm (peak 24h)\n\n", maxDaily));
        }

        report.append(String.format(Locale.US,
                "📍 Drainage: %.0f%%\n",
                (1.0 - analysis.terrainFactor) * 100)); // Invert for readability
        report.append(String.format(Locale.US,
                "   %.1f%% slope, %.0f m elevation\n\n",
                analysis.slopePercent, analysis.elevationM));

        report.append(String.format(Locale.US,
                "🌱 Organic Content: %.0f%%\n",
                analysis.organicFactor * 100));
        if (analysis.soilData != null) {
            report.append(String.format(Locale.US,
                    "   %.1f g/kg organic carbon\n\n",
                    analysis.soilData.organicCarbon));
        }

        report.append("━━━━━━━━━━━━━━━━━━━━━━━━\n\n");

        // Recommendations
        report.append("RECOMMENDATIONS:\n\n");

        if (analysis.mudSusceptibilityIndex >= 0.7) {
            report.append("⛔ AVOID THIS ROUTE\n");
            report.append("Extremely high mud risk. Road likely impassable.\n");
            report.append("Consider alternative paved routes.\n");
        } else if (analysis.mudSusceptibilityIndex >= 0.5) {
            report.append("⚠️ HIGH CAUTION\n");
            report.append("Significant mud likely. Suitable only for\n");
            report.append("experienced riders with appropriate tires.\n");
            report.append("Expect slow progress and difficult conditions.\n");
        } else if (analysis.mudSusceptibilityIndex >= 0.3) {
            report.append("⚡ MODERATE CAUTION\n");
            report.append("Some muddy sections possible.\n");
            report.append("Gravel tires recommended. Plan extra time.\n");
        } else {
            report.append("✅ GOOD CONDITIONS\n");
            report.append("Low mud risk. Surface should be rideable.\n");
            report.append("Standard gravel tires suitable.\n");
        }

        return report.toString();
    }

    /**
     * Calculate score penalty for road scoring system
     * Returns negative penalty to subtract from road score
     */
    public static int calculateScorePenalty(MudAnalysis analysis) {
        if (analysis == null) return 0;

        double msi = analysis.mudSusceptibilityIndex;

        // Scale penalty based on MSI
        // Very high (0.7-1.0): -50 to -100 points
        // High (0.5-0.7): -25 to -50 points
        // Moderate (0.3-0.5): -10 to -25 points
        // Low (0-0.3): 0 to -10 points

        int penalty = (int) (msi * msi * 100); // Quadratic scaling

        return -Math.min(penalty, 100); // Cap at -100
    }
}