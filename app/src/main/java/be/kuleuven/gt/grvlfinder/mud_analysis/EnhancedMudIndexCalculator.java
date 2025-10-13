package be.kuleuven.gt.grvlfinder.mud_analysis;

import android.util.Log;

import java.util.Locale;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;
import be.kuleuven.gt.grvlfinder.weather.model.DailyWeather;

/**
 * Enhanced Mud Susceptibility Index (MSI) Calculator
 * Uses comprehensive soil properties from GeoTIFF rasters
 *
 * MSI Formula:
 * MSI = 0.35*F + 0.25*M + 0.15*R + 0.15*T + 0.10*S
 *
 * Where:
 * F = Fine particle fraction (clay + silt)
 * M = Moisture retention index (field capacity - wilting point)
 * R = Recent rainfall intensity
 * T = Terrain drainage factor (slope-based)
 * S = Organic matter stability factor
 */
public class EnhancedMudIndexCalculator {
    private static final String TAG = "EnhancedMudCalc";

    // MSI component weights (total = 1.0)
    private static final double WEIGHT_FINE_PARTICLES = 0.35;  // Soil texture
    private static final double WEIGHT_MOISTURE = 0.25;        // Water retention
    private static final double WEIGHT_RAINFALL = 0.15;        // Recent precipitation
    private static final double WEIGHT_TERRAIN = 0.15;         // Drainage/slope
    private static final double WEIGHT_ORGANIC = 0.10;         // Soil structure

    // Normalization constants
    private static final double MAX_PRECIP_7DAY_MM = 70.0;
    private static final double MAX_PRECIP_24H_MM = 50.0;
    private static final double MAX_SLOPE_DEGREES = 20.0;
    private static final double MAX_ORGANIC_CARBON = 5.0;  // g/kg

    /**
     * Complete mud analysis result
     */
    public static class EnhancedMudAnalysis {
        public double mudSusceptibilityIndex; // Final MSI (0-1)
        public String riskCategory;           // Low/Moderate/High/Very High
        public String detailedReport;

        // Component scores (0-1 each)
        public double fineParticleFactor;
        public double moistureIndex;
        public double rainfallFactor;
        public double terrainFactor;
        public double organicFactor;

        // Input data
        public EnhancedSoilData soilData;
        public WeatherCondition weatherData;
        public double elevationM;
        public double slopePercent;

        public EnhancedMudAnalysis() {
            this.mudSusceptibilityIndex = 0.0;
            this.riskCategory = "Unknown";
            this.detailedReport = "";
        }

        /**
         * Get color code for UI display
         */
        public int getRiskColor() {
            if (mudSusceptibilityIndex >= 0.66) {
                return 0xFFDC143C; // Very High - Dark red
            } else if (mudSusceptibilityIndex >= 0.46) {
                return 0xFFFF4500; // High - Orange-red
            } else if (mudSusceptibilityIndex >= 0.26) {
                return 0xFFFFA500; // Moderate - Orange
            } else {
                return 0xFF228B22; // Low - Green
            }
        }

        /**
         * Get emoji indicator
         */
        public String getRiskEmoji() {
            if (mudSusceptibilityIndex >= 0.66) {
                return "⛔"; // Very high
            } else if (mudSusceptibilityIndex >= 0.46) {
                return "⚠️"; // High
            } else if (mudSusceptibilityIndex >= 0.26) {
                return "⚡"; // Moderate
            } else {
                return "✅"; // Low
            }
        }
    }

    /**
     * Calculate comprehensive MSI using all available soil properties
     */
    public static EnhancedMudAnalysis calculateEnhancedMSI(
            EnhancedSoilData soilData,
            WeatherCondition weatherData,
            double elevationM,
            double slopePercent) {

        EnhancedMudAnalysis analysis = new EnhancedMudAnalysis();
        analysis.soilData = soilData;
        analysis.weatherData = weatherData;
        analysis.elevationM = elevationM;
        analysis.slopePercent = slopePercent;

        // Calculate each component
        analysis.fineParticleFactor = calculateFineParticleFactor(soilData);
        analysis.moistureIndex = calculateMoistureRetentionIndex(soilData);
        analysis.rainfallFactor = calculateRainfallIntensity(weatherData);
        analysis.terrainFactor = calculateTerrainDrainage(slopePercent, elevationM);
        analysis.organicFactor = calculateOrganicStability(soilData);

        // Calculate weighted MSI
        analysis.mudSusceptibilityIndex =
                WEIGHT_FINE_PARTICLES * analysis.fineParticleFactor +
                        WEIGHT_MOISTURE * analysis.moistureIndex +
                        WEIGHT_RAINFALL * analysis.rainfallFactor +
                        WEIGHT_TERRAIN * analysis.terrainFactor +
                        WEIGHT_ORGANIC * analysis.organicFactor;

        // Clamp to [0, 1]
        analysis.mudSusceptibilityIndex = Math.max(0.0, Math.min(1.0, analysis.mudSusceptibilityIndex));

        // Determine risk category
        analysis.riskCategory = determineRiskCategory(analysis.mudSusceptibilityIndex);

        // Generate detailed report
        analysis.detailedReport = generateDetailedReport(analysis);

        Log.d(TAG, String.format("Enhanced MSI = %.3f (%s) | F=%.2f M=%.2f R=%.2f T=%.2f S=%.2f",
                analysis.mudSusceptibilityIndex, analysis.riskCategory,
                analysis.fineParticleFactor, analysis.moistureIndex,
                analysis.rainfallFactor, analysis.terrainFactor, analysis.organicFactor));

        return analysis;
    }

    /**
     * F: Fine particle fraction (clay + silt)
     * Formula: F = (clay + silt) / (clay + silt + sand)
     */
    private static double calculateFineParticleFactor(EnhancedSoilData soil) {
        if (soil == null) return 0.0;

        double totalTexture = soil.clayPercent + soil.siltPercent + soil.sandPercent;

        if (totalTexture < 10.0) {
            Log.w(TAG, "Invalid soil texture data (total < 10%)");
            return 0.0;
        }

        double fineFraction = (soil.clayPercent + soil.siltPercent) / totalTexture;

        // Weight clay more heavily (clay particles bind with water)
        double weightedFine = (soil.clayPercent * 1.3 + soil.siltPercent * 0.9) / totalTexture;

        // Reduce impact if coarse fragments are present (improves drainage)
        double coarseReduction = 1.0 - (soil.coarseFragmentsPercent / 200.0);
        coarseReduction = Math.max(0.5, Math.min(1.0, coarseReduction));

        double result = weightedFine * coarseReduction;

        Log.d(TAG, String.format("Fine particle factor: %.3f (clay=%.1f%%, silt=%.1f%%, sand=%.1f%%, coarse=%.1f%%)",
                result, soil.clayPercent, soil.siltPercent, soil.sandPercent, soil.coarseFragmentsPercent));

        return Math.min(1.0, result);
    }

    /**
     * M: Moisture retention index
     * Formula: M = (vol_water_-33kPa - vol_water_-1500kPa) / vol_water_-33kPa
     *
     * This measures plant-available water capacity, which correlates with mud risk
     */
    private static double calculateMoistureRetentionIndex(EnhancedSoilData soil) {
        if (soil == null) return 0.0;

        double fieldCapacity = soil.volWater33kPa;      // Water at field capacity
        double wiltingPoint = soil.volWater1500kPa;     // Water at wilting point

        if (fieldCapacity <= 0) {
            Log.w(TAG, "Invalid field capacity data");
            return 0.0;
        }

        // Available water capacity (AWC)
        double availableWater = fieldCapacity - wiltingPoint;

        // Normalize by field capacity
        double moistureIndex = availableWater / fieldCapacity;

        // Higher AWC means soil holds more water → higher mud risk
        moistureIndex = Math.max(0.0, Math.min(1.0, moistureIndex));

        // Adjust for bulk density (compacted soil drains worse)
        if (soil.bulkDensity > 0) {
            double compactionFactor = Math.min(1.0, soil.bulkDensity / 1.6);
            moistureIndex *= (0.8 + 0.2 * compactionFactor);
        }

        Log.d(TAG, String.format("Moisture retention: %.3f (FC=%.2f, WP=%.2f, AWC=%.2f, BD=%.2f)",
                moistureIndex, fieldCapacity, wiltingPoint, availableWater, soil.bulkDensity));

        return moistureIndex;
    }

    /**
     * R: Rainfall intensity factor
     * Formula: R = min(1, precip_7day/70) × 0.6 + min(1, precip_24h_max/50) × 0.4
     */
    private static double calculateRainfallIntensity(WeatherCondition weather) {
        if (weather == null || weather.getDailyData() == null || weather.getDailyData().isEmpty()) {
            return 0.0;
        }

        // 7-day cumulative precipitation
        double precip7Day = weather.getTotalPrecipitationMm();

        // Maximum 24-hour precipitation
        double maxDaily = 0.0;
        for (DailyWeather day : weather.getDailyData()) {
            maxDaily = Math.max(maxDaily, day.getPrecipitationMm());
        }

        // Weighted combination (antecedent moisture + recent intensity)
        double component7Day = Math.min(1.0, precip7Day / MAX_PRECIP_7DAY_MM);
        double component24H = Math.min(1.0, maxDaily / MAX_PRECIP_24H_MM);

        double rainfallFactor = component7Day * 0.6 + component24H * 0.4;

        Log.d(TAG, String.format("Rainfall intensity: %.3f (7day=%.1fmm, max24h=%.1fmm)",
                rainfallFactor, precip7Day, maxDaily));

        return rainfallFactor;
    }

    /**
     * T: Terrain drainage factor
     * Formula: T = 1 - min(1, slope/20)
     *
     * Flat terrain = poor drainage = high factor
     * Steep terrain = good drainage = low factor
     */
    private static double calculateTerrainDrainage(double slopePercent, double elevationM) {
        // Convert slope percent to degrees for more intuitive scaling
        double slopeDegrees = Math.toDegrees(Math.atan(slopePercent / 100.0));

        // Normalize slope (0-20° range)
        double slopeFactor = 1.0 - Math.min(1.0, slopeDegrees / MAX_SLOPE_DEGREES);

        // Elevation adjustment (low-lying areas have worse drainage)
        double elevationFactor = 0.0;
        if (elevationM < 50) {
            elevationFactor = 0.3; // Very low (potential water table issues)
        } else if (elevationM < 200) {
            elevationFactor = 0.15; // Low
        } else if (elevationM < 500) {
            elevationFactor = 0.05; // Moderate
        }

        double terrainFactor = Math.min(1.0, slopeFactor + elevationFactor);

        Log.d(TAG, String.format("Terrain drainage: %.3f (slope=%.1f%%, elev=%.0fm)",
                terrainFactor, slopePercent, elevationM));

        return terrainFactor;
    }

    /**
     * S: Organic matter stability factor
     * Formula: S = min(1, organicC / 5)
     *
     * Higher organic carbon improves soil structure and infiltration
     * BUT also increases water retention
     * Net effect: slight reduction in mud risk at moderate levels
     */
    private static double calculateOrganicStability(EnhancedSoilData soil) {
        if (soil == null) return 0.0;

        // Average organic carbon from both depths
        double avgOrganic = (soil.organicCarbon0_5 + soil.organicCarbon5_15) / 2.0;

        // Normalize to 0-1 scale
        double organicFactor = Math.min(1.0, avgOrganic / MAX_ORGANIC_CARBON);

        // Optimal organic content is around 2-3% (improves structure without excess retention)
        // Too high = peat-like, holds too much water
        if (avgOrganic > 3.0) {
            organicFactor *= 1.2; // Increase mud risk for very high organic content
        } else if (avgOrganic < 1.0) {
            organicFactor *= 0.7; // Low organic = poor structure, but drains fast
        }

        organicFactor = Math.min(1.0, organicFactor);

        Log.d(TAG, String.format("Organic stability: %.3f (OC_0-5=%.2f, OC_5-15=%.2f)",
                organicFactor, soil.organicCarbon0_5, soil.organicCarbon5_15));

        return organicFactor;
    }

    /**
     * Determine risk category from MSI
     */
    private static String determineRiskCategory(double msi) {
        if (msi >= 0.66) {
            return "Very High";
        } else if (msi >= 0.46) {
            return "High";
        } else if (msi >= 0.26) {
            return "Moderate";
        } else {
            return "Low";
        }
    }

    /**
     * Generate detailed human-readable report
     */
    private static String generateDetailedReport(EnhancedMudAnalysis analysis) {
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
                "🔬 Soil Texture: %.0f%%\n",
                analysis.fineParticleFactor * 100));
        if (analysis.soilData != null) {
            report.append(String.format(Locale.US,
                    "   Clay: %.1f%%, Silt: %.1f%%, Sand: %.1f%%\n",
                    analysis.soilData.clayPercent,
                    analysis.soilData.siltPercent,
                    analysis.soilData.sandPercent));
            if (analysis.soilData.coarseFragmentsPercent > 5) {
                report.append(String.format(Locale.US,
                        "   Gravel/stones: %.1f%% (improves drainage)\n",
                        analysis.soilData.coarseFragmentsPercent));
            }
            report.append("\n");
        }

        report.append(String.format(Locale.US,
                "💧 Water Retention: %.0f%%\n",
                analysis.moistureIndex * 100));
        if (analysis.soilData != null) {
            double awc = analysis.soilData.volWater33kPa - analysis.soilData.volWater1500kPa;
            report.append(String.format(Locale.US,
                    "   Available water capacity: %.2f cm³/cm³\n",
                    awc));
            report.append(String.format(Locale.US,
                    "   Bulk density: %.2f g/cm³\n\n",
                    analysis.soilData.bulkDensity));
        }

        report.append(String.format(Locale.US,
                "⛈️ Recent Rainfall: %.0f%%\n",
                analysis.rainfallFactor * 100));
        if (analysis.weatherData != null) {
            report.append(String.format(Locale.US,
                    "   Past 7 days: %.1f mm\n",
                    analysis.weatherData.getTotalPrecipitationMm()));

            double maxDaily = 0;
            if (analysis.weatherData.getDailyData() != null) {
                for (DailyWeather day : analysis.weatherData.getDailyData()) {
                    maxDaily = Math.max(maxDaily, day.getPrecipitationMm());
                }
            }
            report.append(String.format(Locale.US,
                    "   Peak 24h: %.1f mm\n\n",
                    maxDaily));
        }

        report.append(String.format(Locale.US,
                "🏔️ Terrain Drainage: %.0f%%\n",
                (1.0 - analysis.terrainFactor) * 100)); // Invert for readability
        report.append(String.format(Locale.US,
                "   Slope: %.1f%%\n",
                analysis.slopePercent));
        report.append(String.format(Locale.US,
                "   Elevation: %.0f m\n\n",
                analysis.elevationM));

        report.append(String.format(Locale.US,
                "🌱 Organic Content: %.0f%%\n",
                analysis.organicFactor * 100));
        if (analysis.soilData != null) {
            double avgOC = (analysis.soilData.organicCarbon0_5 + analysis.soilData.organicCarbon5_15) / 2.0;
            report.append(String.format(Locale.US,
                    "   %.2f g/kg organic carbon\n\n",
                    avgOC));
        }

        report.append("━━━━━━━━━━━━━━━━━━━━━━━━\n\n");

        // Recommendations
        report.append("RECOMMENDATIONS:\n\n");

        if (analysis.mudSusceptibilityIndex >= 0.66) {
            report.append("⛔ AVOID THIS ROUTE\n");
            report.append("Extremely high mud risk. Road likely impassable.\n");
            report.append("Consider alternative paved routes.\n");
        } else if (analysis.mudSusceptibilityIndex >= 0.46) {
            report.append("⚠️ HIGH CAUTION\n");
            report.append("Significant mud likely. Suitable only for\n");
            report.append("experienced riders with appropriate tires.\n");
            report.append("Expect slow progress and difficult conditions.\n");
        } else if (analysis.mudSusceptibilityIndex >= 0.26) {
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
     */
    public static int calculateScorePenalty(EnhancedMudAnalysis analysis) {
        if (analysis == null) return 0;

        double msi = analysis.mudSusceptibilityIndex;

        // Quadratic scaling for penalties
        // Very high (0.66-1.0): -43 to -100 points
        // High (0.46-0.66): -21 to -43 points
        // Moderate (0.26-0.46): -7 to -21 points
        // Low (0-0.26): 0 to -7 points

        int penalty = (int) (msi * msi * 100);

        return -Math.min(penalty, 100);
    }
}