//package be.kuleuven.gt.grvlfinder.mud_analysis;
//
//import android.util.Log;
//
//import java.util.Locale;
//import java.util.Map;
//
//import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;
//import be.kuleuven.gt.grvlfinder.weather.model.DailyWeather;
//
///**
// * FIXED: Enhanced Mud Susceptibility Index Calculator V2
// * Properly handles DRY vs WET conditions
// *
// * KEY FIX: OSM tag factor only applies when there's significant rain
// * In dry conditions, unpaved surfaces get minimal or no penalty
// */
//public class EnhancedMudIndexCalculatorV2 {
//    private static final String TAG = "EnhancedMudCalcV2";
//
//    // CRITICAL: Rainfall threshold for mud risk
//    private static final double MUD_RISK_RAINFALL_THRESHOLD = 10.0; // mm in 7 days
//
//    // MSI component weights - ADJUSTED for conditional OSM impact
//    private static final double WEIGHT_FINE_PARTICLES = 0.30;  // Soil texture
//    private static final double WEIGHT_OSM_TAGS = 0.25;        // OSM surface (CONDITIONAL)
//    private static final double WEIGHT_MOISTURE = 0.20;        // Water retention
//    private static final double WEIGHT_RAINFALL = 0.15;        // Recent precipitation
//    private static final double WEIGHT_TERRAIN = 0.10;         // Drainage/slope
//
//    // Normalization constants
//    private static final double MAX_PRECIP_7DAY_MM = 70.0;
//    private static final double MAX_PRECIP_24H_MM = 50.0;
//    private static final double MAX_SLOPE_DEGREES = 20.0;
//
//    public static class EnhancedMudAnalysisV2 {
//        public double mudSusceptibilityIndex;
//        public String riskCategory;
//        public String detailedReport;
//
//        public double fineParticleFactor;
//        public double osmTagFactor;
//        public double moistureIndex;
//        public double rainfallFactor;
//        public double terrainFactor;
//
//        public EnhancedSoilData soilData;
//        public Map<String, String> osmTags;
//        public OsmTagMudMapper.MudRiskLevel osmRiskLevel;
//        public WeatherCondition weatherData;
//        public double elevationM;
//        public double slopePercent;
//
//        public EnhancedMudAnalysisV2() {
//            this.mudSusceptibilityIndex = 0.0;
//            this.riskCategory = "Unknown";
//            this.detailedReport = "";
//        }
//
//        public int getRiskColor() {
//            if (mudSusceptibilityIndex >= 0.66) {
//                return 0xFFDC143C;
//            } else if (mudSusceptibilityIndex >= 0.46) {
//                return 0xFFFF4500;
//            } else if (mudSusceptibilityIndex >= 0.26) {
//                return 0xFFFFA500;
//            } else {
//                return 0xFF228B22;
//            }
//        }
//
//        public String getRiskEmoji() {
//            if (mudSusceptibilityIndex >= 0.66) {
//                return "⛔";
//            } else if (mudSusceptibilityIndex >= 0.46) {
//                return "⚠️";
//            } else if (mudSusceptibilityIndex >= 0.26) {
//                return "⚡";
//            } else {
//                return "✅";
//            }
//        }
//    }
//
//    public static EnhancedMudAnalysisV2 calculateEnhancedMSI(
//            EnhancedSoilData soilData,
//            Map<String, String> osmTags,
//            WeatherCondition weatherData,
//            double elevationM,
//            double slopePercent) {
//
//        EnhancedMudAnalysisV2 analysis = new EnhancedMudAnalysisV2();
//        analysis.soilData = soilData;
//        analysis.osmTags = osmTags;
//        analysis.weatherData = weatherData;
//        analysis.elevationM = elevationM;
//        analysis.slopePercent = slopePercent;
//
//        // Calculate each component
//        analysis.fineParticleFactor = calculateFineParticleFactor(soilData);
//        analysis.osmTagFactor = calculateOsmTagFactor(osmTags, analysis);
//        analysis.moistureIndex = calculateMoistureRetentionIndex(soilData);
//        analysis.rainfallFactor = calculateRainfallIntensity(weatherData);
//        analysis.terrainFactor = calculateTerrainDrainage(slopePercent, elevationM);
//
//        // FIXED: Determine if conditions are dry or wet
//        double rainfall = (weatherData != null) ? weatherData.getTotalPrecipitationMm() : 0.0;
//        boolean hasSignificantRain = (rainfall >= MUD_RISK_RAINFALL_THRESHOLD);
//
//        // Calculate MSI with conditional OSM weight
//        double effectiveOsmWeight;
//        double redistributedWeight;
//
//        if (hasSignificantRain) {
//            // WET: OSM tags are important
//            effectiveOsmWeight = WEIGHT_OSM_TAGS;
//            redistributedWeight = 0.0;
//            Log.d(TAG, String.format("WET conditions (%.1fmm): OSM tags ACTIVE (weight=%.2f)",
//                    rainfall, effectiveOsmWeight));
//        } else {
//            // DRY: OSM tags don't matter much, redistribute weight
//            effectiveOsmWeight = 0.05; // Keep minimal weight for inherently wet surfaces
//            redistributedWeight = WEIGHT_OSM_TAGS - 0.05; // 0.20 to redistribute
//            Log.d(TAG, String.format("DRY conditions (%.1fmm): OSM tags MINIMAL (weight=%.2f)",
//                    rainfall, effectiveOsmWeight));
//        }
//
//        // Redistribute OSM weight to other factors when dry
//        analysis.mudSusceptibilityIndex =
//                WEIGHT_FINE_PARTICLES * analysis.fineParticleFactor +
//                        effectiveOsmWeight * analysis.osmTagFactor +
//                        (WEIGHT_MOISTURE + redistributedWeight * 0.4) * analysis.moistureIndex +
//                        (WEIGHT_RAINFALL + redistributedWeight * 0.4) * analysis.rainfallFactor +
//                        (WEIGHT_TERRAIN + redistributedWeight * 0.2) * analysis.terrainFactor;
//
//        analysis.mudSusceptibilityIndex = Math.max(0.0, Math.min(1.0, analysis.mudSusceptibilityIndex));
//        analysis.riskCategory = determineRiskCategory(analysis.mudSusceptibilityIndex);
//        analysis.detailedReport = generateDetailedReport(analysis, hasSignificantRain);
//
//        Log.d(TAG, String.format("Enhanced MSI = %.3f (%s) | F=%.2f O=%.2f M=%.2f R=%.2f T=%.2f (Rain: %s)",
//                analysis.mudSusceptibilityIndex, analysis.riskCategory,
//                analysis.fineParticleFactor, analysis.osmTagFactor,
//                analysis.moistureIndex, analysis.rainfallFactor, analysis.terrainFactor,
//                hasSignificantRain ? "WET" : "DRY"));
//
//        return analysis;
//    }
//
//    private static double calculateFineParticleFactor(EnhancedSoilData soil) {
//        if (soil == null) return 0.0;
//
//        double totalTexture = soil.clayPercent + soil.siltPercent + soil.sandPercent;
//
//        if (totalTexture < 10.0) {
//            Log.w(TAG, "No valid soil texture data available");
//            return 0.0;
//        }
//
//        double weightedFine = (soil.clayPercent * 1.3 + soil.siltPercent * 0.9) / totalTexture;
//        double coarseReduction = 1.0 - (soil.coarseFragmentsPercent / 200.0);
//        coarseReduction = Math.max(0.5, Math.min(1.0, coarseReduction));
//
//        double result = weightedFine * coarseReduction;
//        return Math.min(1.0, result);
//    }
//
//    private static double calculateOsmTagFactor(Map<String, String> osmTags,
//                                                EnhancedMudAnalysisV2 analysis) {
//        if (osmTags == null || osmTags.isEmpty()) {
//            Log.w(TAG, "No OSM tags available, using neutral risk");
//            return 0.3; // Neutral value instead of 0.5 (less aggressive)
//        }
//
//        OsmTagMudMapper.MudRiskLevel riskLevel =
//                OsmTagMudMapper.getMudRiskLevelFromTags(osmTags);
//
//        analysis.osmRiskLevel = riskLevel;
//
//        Log.d(TAG, String.format("OSM surface factor: %.2f (%s - %s)",
//                riskLevel.weight, riskLevel.category, riskLevel.description));
//
//        return riskLevel.weight;
//    }
//
//    private static double calculateMoistureRetentionIndex(EnhancedSoilData soil) {
//        if (soil == null) return 0.0;
//
//        double fieldCapacity = soil.volWater33kPa;
//        double wiltingPoint = soil.volWater1500kPa;
//
//        if (fieldCapacity <= 0) {
//            Log.w(TAG, "No valid field capacity data");
//            return 0.0;
//        }
//
//        double availableWater = fieldCapacity - wiltingPoint;
//        double moistureIndex = availableWater / fieldCapacity;
//        moistureIndex = Math.max(0.0, Math.min(1.0, moistureIndex));
//
//        if (soil.bulkDensity > 0) {
//            double compactionFactor = Math.min(1.0, soil.bulkDensity / 1.6);
//            moistureIndex *= (0.8 + 0.2 * compactionFactor);
//        }
//
//        return moistureIndex;
//    }
//
//    private static double calculateRainfallIntensity(WeatherCondition weather) {
//        if (weather == null || weather.getDailyData() == null || weather.getDailyData().isEmpty()) {
//            return 0.0;
//        }
//
//        double precip7Day = weather.getTotalPrecipitationMm();
//
//        double maxDaily = 0.0;
//        for (DailyWeather day : weather.getDailyData()) {
//            maxDaily = Math.max(maxDaily, day.getPrecipitationMm());
//        }
//
//        double component7Day = Math.min(1.0, precip7Day / MAX_PRECIP_7DAY_MM);
//        double component24H = Math.min(1.0, maxDaily / MAX_PRECIP_24H_MM);
//
//        return component7Day * 0.6 + component24H * 0.4;
//    }
//
//    private static double calculateTerrainDrainage(double slopePercent, double elevationM) {
//        double slopeDegrees = Math.toDegrees(Math.atan(slopePercent / 100.0));
//        double slopeFactor = 1.0 - Math.min(1.0, slopeDegrees / MAX_SLOPE_DEGREES);
//
//        double elevationFactor = 0.0;
//        if (elevationM < 50) {
//            elevationFactor = 0.3;
//        } else if (elevationM < 200) {
//            elevationFactor = 0.15;
//        } else if (elevationM < 500) {
//            elevationFactor = 0.05;
//        }
//
//        return Math.min(1.0, slopeFactor + elevationFactor);
//    }
//
//    private static String determineRiskCategory(double msi) {
//        if (msi >= 0.66) {
//            return "Very High";
//        } else if (msi >= 0.46) {
//            return "High";
//        } else if (msi >= 0.26) {
//            return "Moderate";
//        } else {
//            return "Low";
//        }
//    }
//
//    private static String generateDetailedReport(EnhancedMudAnalysisV2 analysis, boolean hasSignificantRain) {
//        StringBuilder report = new StringBuilder();
//
//        report.append(String.format(Locale.US,
//                "🌧️ MUD SUSCEPTIBILITY ANALYSIS\n\n"));
//
//        report.append(String.format(Locale.US,
//                "Overall Risk: %s %s\n",
//                analysis.getRiskEmoji(), analysis.riskCategory));
//
//        report.append(String.format(Locale.US,
//                "Mud Index (MSI): %.2f / 1.00\n\n",
//                analysis.mudSusceptibilityIndex));
//
//        report.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
//
//        report.append("CONTRIBUTING FACTORS:\n\n");
//
//        // OSM Surface Condition - WITH CONTEXT
//        if (analysis.osmRiskLevel != null) {
//            report.append(String.format(Locale.US,
//                    "%s Road Surface: %.0f%%",
//                    analysis.osmRiskLevel.emoji,
//                    analysis.osmTagFactor * 100));
//
//            // CRITICAL: Show if this factor is active
//            if (!hasSignificantRain) {
//                report.append(" (ℹ️ Minimal impact - DRY conditions)");
//            } else {
//                report.append(" (🌧️ ACTIVE - WET conditions)");
//            }
//            report.append("\n");
//
//            String surfaceTag = analysis.osmTags != null ? analysis.osmTags.get("surface") : null;
//            String tracktypeTag = analysis.osmTags != null ? analysis.osmTags.get("tracktype") : null;
//            String highwayTag = analysis.osmTags != null ? analysis.osmTags.get("highway") : null;
//
//            if (surfaceTag != null) {
//                report.append(String.format("   Surface: %s\n", surfaceTag));
//            }
//            if (tracktypeTag != null) {
//                report.append(String.format("   Grade: %s\n", tracktypeTag));
//            }
//            if (highwayTag != null) {
//                report.append(String.format("   Highway: %s\n", highwayTag));
//            }
//
//            report.append(String.format("   %s\n", analysis.osmRiskLevel.description));
//
//            if (!hasSignificantRain) {
//                report.append("   ℹ️ Surface type matters most AFTER rain (>10mm)\n");
//                report.append("   Current: DRY - unpaved roads should be fine\n");
//            } else {
//                double rainfall = analysis.weatherData.getTotalPrecipitationMm();
//                report.append(String.format("   🌧️ %.1fmm recent rain - surface IS affecting risk\n", rainfall));
//            }
//            report.append("\n");
//        }
//
//        // Soil Texture (if available)
//        if (analysis.soilData != null && analysis.soilData.isValid()) {
//            report.append(String.format(Locale.US,
//                    "🔬 Soil Texture: %.0f%%\n",
//                    analysis.fineParticleFactor * 100));
//            report.append(String.format(Locale.US,
//                    "   Clay: %.1f%%, Silt: %.1f%%, Sand: %.1f%%\n",
//                    analysis.soilData.clayPercent,
//                    analysis.soilData.siltPercent,
//                    analysis.soilData.sandPercent));
//            if (analysis.soilData.coarseFragmentsPercent > 5) {
//                report.append(String.format(Locale.US,
//                        "   Gravel/stones: %.1f%% (improves drainage)\n",
//                        analysis.soilData.coarseFragmentsPercent));
//            }
//            report.append("\n");
//        }
//
//        // Water Retention
//        if (analysis.soilData != null && analysis.soilData.isValid()) {
//            report.append(String.format(Locale.US,
//                    "💧 Water Retention: %.0f%%\n",
//                    analysis.moistureIndex * 100));
//            double awc = analysis.soilData.volWater33kPa - analysis.soilData.volWater1500kPa;
//            report.append(String.format(Locale.US,
//                    "   Available water capacity: %.2f cm³/cm³\n\n",
//                    awc));
//        }
//
//        // Recent Rainfall
//        report.append(String.format(Locale.US,
//                "⛈️ Recent Rainfall: %.0f%%\n",
//                analysis.rainfallFactor * 100));
//        if (analysis.weatherData != null) {
//            double rainfall = analysis.weatherData.getTotalPrecipitationMm();
//            report.append(String.format(Locale.US,
//                    "   Past 7 days: %.1f mm\n",
//                    rainfall));
//
//            if (rainfall < MUD_RISK_RAINFALL_THRESHOLD) {
//                report.append("   ✅ DRY conditions - mud risk is LOW\n");
//            } else {
//                report.append("   🌧️ WET conditions - mud risk is ACTIVE\n");
//            }
//            report.append("\n");
//        }
//
//        // Terrain Drainage
//        report.append(String.format(Locale.US,
//                "🏔️ Terrain Drainage: %.0f%%\n",
//                (1.0 - analysis.terrainFactor) * 100));
//        report.append(String.format(Locale.US,
//                "   Slope: %.1f%%\n",
//                analysis.slopePercent));
//        report.append(String.format(Locale.US,
//                "   Elevation: %.0f m\n\n",
//                analysis.elevationM));
//
//        report.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
//
//        // Recommendations
//        report.append("RECOMMENDATIONS:\n\n");
//
//        if (!hasSignificantRain) {
//            // DRY CONDITION RECOMMENDATIONS
//            if (analysis.mudSusceptibilityIndex >= 0.26) {
//                report.append("☀️ DRY CONDITIONS\n");
//                report.append("Recent rainfall is minimal (<10mm in 7 days).\n");
//                report.append("Most unpaved roads should be rideable.\n");
//                report.append("Standard gravel tires are suitable.\n");
//            } else {
//                report.append("✅ EXCELLENT CONDITIONS\n");
//                report.append("Dry weather and good road surface.\n");
//                report.append("Ideal for gravel riding.\n");
//            }
//        } else {
//            // WET CONDITION RECOMMENDATIONS
//            if (analysis.mudSusceptibilityIndex >= 0.66) {
//                report.append("⛔ AVOID THIS ROUTE\n");
//                report.append("Extremely high mud risk. Road likely impassable.\n");
//                report.append("Consider alternative paved routes.\n");
//            } else if (analysis.mudSusceptibilityIndex >= 0.46) {
//                report.append("⚠️ HIGH CAUTION\n");
//                report.append("Significant mud likely. Suitable only for\n");
//                report.append("experienced riders with appropriate tires.\n");
//                report.append("Expect slow progress and difficult conditions.\n");
//            } else if (analysis.mudSusceptibilityIndex >= 0.26) {
//                report.append("⚡ MODERATE CAUTION\n");
//                report.append("Some muddy sections possible.\n");
//                report.append("Gravel tires recommended. Plan extra time.\n");
//            } else {
//                report.append("✅ GOOD CONDITIONS\n");
//                report.append("Low mud risk despite recent rain.\n");
//                report.append("Road should be rideable.\n");
//            }
//        }
//
//        return report.toString();
//    }
//
//    public static int calculateScorePenalty(EnhancedMudAnalysisV2 analysis) {
//        if (analysis == null) return 0;
//
//        double msi = analysis.mudSusceptibilityIndex;
//
//        // Check if DRY conditions
//        boolean isDry = (analysis.weatherData == null ||
//                analysis.weatherData.getTotalPrecipitationMm() < MUD_RISK_RAINFALL_THRESHOLD);
//
//        if (isDry) {
//            // DRY: Much lighter penalties
//            if (msi >= 0.66) {
//                return -20; // Only for inherently wet surfaces
//            } else if (msi >= 0.46) {
//                return -10;
//            } else {
//                return 0; // No penalty for dry conditions
//            }
//        }
//
//        // WET: Full penalties
//        int penalty = (int) (msi * msi * 100);
//        return -Math.min(penalty, 100);
//    }
//}