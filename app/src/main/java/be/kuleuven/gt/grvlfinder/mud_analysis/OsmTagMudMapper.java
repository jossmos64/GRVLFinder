//package be.kuleuven.gt.grvlfinder.mud_analysis;
//
//import android.util.Log;
//import java.util.HashMap;
//import java.util.Map;
//
///**
// * ADJUSTED: More reasonable mud risk weights for dry conditions
// *
// * KEY CHANGES:
// * - Reduced penalties for common unpaved surfaces (dirt, gravel, compacted)
// * - Only high penalties for truly problematic surfaces (mud, marsh, clay)
// * - More nuanced gradation between surface types
// */
//public class OsmTagMudMapper {
//    private static final String TAG = "OsmTagMudMapper";
//
//    // Surface tag mappings - ADJUSTED weights
//    private static final Map<String, MudRiskLevel> SURFACE_MAP = new HashMap<String, MudRiskLevel>() {{
//        // Paved surfaces - No risk (0.0)
//        put("asphalt", new MudRiskLevel(0.0, "🟢", "Very Low", "Water runs off; no mud"));
//        put("concrete", new MudRiskLevel(0.0, "🟢", "Very Low", "Non-porous, stays dry"));
//        put("paved", new MudRiskLevel(0.0, "🟢", "Very Low", "Drains well, solid"));
//        put("sett", new MudRiskLevel(0.0, "🟢", "Very Low", "Stone blocks, well drained"));
//        put("cobblestone", new MudRiskLevel(0.0, "🟢", "Very Low", "Historic stone surface"));
//        put("paving_stones", new MudRiskLevel(0.0, "🟢", "Very Low", "Interlocking pavers"));
//
//        // Rock/Stone surfaces - Very Low risk (0.0-0.1)
//        put("rock", new MudRiskLevel(0.05, "🟢", "Low", "Exposed rock, may be slippery"));
//        put("stone", new MudRiskLevel(0.05, "🟢", "Low", "Natural stone surface"));
//
//        // Compacted/Gravel surfaces - Low risk (0.1-0.2) - REDUCED from 0.2-0.3
//        put("gravel", new MudRiskLevel(0.15, "🟢", "Low", "Drains well, minimal mud when wet"));
//        put("compacted", new MudRiskLevel(0.20, "🟢", "Low", "Compacted surface, good drainage"));
//        put("fine_gravel", new MudRiskLevel(0.25, "🟢", "Low", "Fine gravel, some puddles possible"));
//
//        // Grass with pavers - Moderate risk (0.35) - REDUCED from 0.4
//        put("grass_paver", new MudRiskLevel(0.35, "🟡", "Moderate", "Partly hardened, slightly muddy"));
//
//        // Sand/Pebbles - Moderate risk (0.40-0.45) - REDUCED from 0.5
//        put("sand", new MudRiskLevel(0.40, "🟡", "Moderate", "Can become soft when wet"));
//        put("pebblestone", new MudRiskLevel(0.45, "🟡", "Moderate", "May hold puddles"));
//        put("woodchips", new MudRiskLevel(0.45, "🟡", "Moderate", "Absorbs water, becomes soggy"));
//
//        // General unpaved - Moderate/High (0.5-0.6) - REDUCED from 0.6-0.7
//        put("unpaved", new MudRiskLevel(0.50, "🟡", "Moderate", "Can be muddy after rain"));
//        put("ground", new MudRiskLevel(0.55, "🟡", "Moderate", "Gets muddy when wet"));
//        put("dirt", new MudRiskLevel(0.60, "🟠", "High", "Becomes muddy after rain"));
//        put("earth", new MudRiskLevel(0.65, "🟠", "High", "Moderate mud potential"));
//        put("loose", new MudRiskLevel(0.60, "🟠", "High", "Uncompacted, muddy when wet"));
//
//        // Grass - High risk (0.70) - REDUCED from 0.8
//        put("grass", new MudRiskLevel(0.70, "🟠", "High", "Slippery when wet, poor traction"));
//
//        // Clay - Very High risk (0.85) - REDUCED from 0.9
//        put("clay", new MudRiskLevel(0.85, "🔴", "Very High", "Severe mud formation when wet"));
//
//        // Mud - Extreme risk (0.95) - REDUCED from 1.0
//        put("mud", new MudRiskLevel(0.95, "🔴", "Very High", "Always muddy, impassable in rain"));
//
//        // Marsh/Bog - Extreme risk (1.0) - NEW category for truly impassable
//        put("marsh", new MudRiskLevel(1.0, "🔴", "Extreme", "Permanently wet, impassable"));
//        put("bog", new MudRiskLevel(1.0, "🔴", "Extreme", "Permanently soft ground"));
//        put("swamp", new MudRiskLevel(1.0, "🔴", "Extreme", "Waterlogged at all times"));
//
//        // Winter surfaces - No mud (0.0)
//        put("snow", new MudRiskLevel(0.0, "🟢", "Low", "Frozen, no mud but slippery"));
//        put("ice", new MudRiskLevel(0.0, "🟢", "Low", "Frozen solid, no mud"));
//
//        // Highway types - ADJUSTED for realism
//        put("motorway", new MudRiskLevel(0.0, "🟢", "Very Low", "Fully paved, no mud"));
//        put("trunk", new MudRiskLevel(0.0, "🟢", "Very Low", "Major paved road"));
//        put("primary", new MudRiskLevel(0.0, "🟢", "Very Low", "Main asphalt road"));
//        put("secondary", new MudRiskLevel(0.05, "🟢", "Low", "Mostly paved"));
//        put("tertiary", new MudRiskLevel(0.10, "🟢", "Low", "Paved rural road"));
//        put("unclassified", new MudRiskLevel(0.25, "🟡", "Moderate", "Small rural road, may be unpaved"));
//        put("residential", new MudRiskLevel(0.05, "🟢", "Low", "Urban residential, paved"));
//        put("service", new MudRiskLevel(0.15, "🟢", "Low", "Driveways or private roads"));
//        put("track", new MudRiskLevel(0.55, "🟡", "Moderate", "Agricultural/forestry, unpaved")); // REDUCED from 0.7
//        put("path", new MudRiskLevel(0.50, "🟡", "Moderate", "Narrow trail, can be muddy")); // REDUCED from 0.6
//        put("footway", new MudRiskLevel(0.45, "🟡", "Moderate", "Pedestrian path")); // REDUCED from 0.6
//        put("bridleway", new MudRiskLevel(0.50, "🟡", "Moderate", "Horse trail, soft soil")); // REDUCED from 0.6
//        put("cycleway", new MudRiskLevel(0.10, "🟢", "Low", "Usually paved or gravel"));
//        put("living_street", new MudRiskLevel(0.05, "🟢", "Low", "Urban shared street"));
//        put("road", new MudRiskLevel(0.35, "🟡", "Moderate", "Unspecified, may be unpaved")); // REDUCED from 0.5
//        put("construction", new MudRiskLevel(0.65, "🟠", "High", "Under construction, muddy")); // REDUCED from 0.7
//    }};
//
//    // Tracktype tag mappings - ADJUSTED
//    private static final Map<String, MudRiskLevel> TRACKTYPE_MAP = new HashMap<String, MudRiskLevel>() {{
//        put("grade1", new MudRiskLevel(0.0, "🟢", "Very Low", "Solid paved or sealed, no mud"));
//        put("grade2", new MudRiskLevel(0.15, "🟢", "Low", "Well-maintained gravel, good drainage")); // REDUCED from 0.2
//        put("grade3", new MudRiskLevel(0.45, "🟡", "Moderate", "Mixed surface, soft spots")); // REDUCED from 0.6
//        put("grade4", new MudRiskLevel(0.60, "🟠", "High", "Unpaved, becomes muddy")); // REDUCED from 0.7
//        put("grade5", new MudRiskLevel(0.80, "🔴", "Very High", "Unmaintained, deep mud")); // REDUCED from 0.9
//    }};
//
//    // Smoothness tag mappings - ADJUSTED
//    private static final Map<String, MudRiskLevel> SMOOTHNESS_MAP = new HashMap<String, MudRiskLevel>() {{
//        put("excellent", new MudRiskLevel(0.0, "🟢", "Very Low", "Smooth surface, no mud"));
//        put("good", new MudRiskLevel(0.05, "🟢", "Low", "Minor imperfections"));
//        put("intermediate", new MudRiskLevel(0.15, "🟢", "Low", "Slight bumps, fine gravel"));
//        put("bad", new MudRiskLevel(0.55, "🟡", "Moderate", "Uneven, some mud potential")); // REDUCED from 0.7
//        put("very_bad", new MudRiskLevel(0.75, "🟠", "High", "Deep ruts, muddy")); // REDUCED from 0.9
//        put("horrible", new MudRiskLevel(0.90, "🔴", "Very High", "Nearly impassable")); // REDUCED from 0.95
//        put("very_horrible", new MudRiskLevel(0.95, "🔴", "Extreme", "Extremely difficult"));
//        put("impassable", new MudRiskLevel(1.0, "🔴", "Extreme", "Cannot be used"));
//    }};
//
//    public static class MudRiskLevel {
//        public final double weight;
//        public final String emoji;
//        public final String category;
//        public final String description;
//
//        public MudRiskLevel(double weight, String emoji, String category, String description) {
//            this.weight = weight;
//            this.emoji = emoji;
//            this.category = category;
//            this.description = description;
//        }
//
//        @Override
//        public String toString() {
//            return String.format("%s %s (%.1f)", emoji, category, weight);
//        }
//    }
//
//    /**
//     * Calculate mud risk factor from OSM tags
//     */
//    public static double calculateMudRiskFromTags(Map<String, String> osmTags) {
//        if (osmTags == null || osmTags.isEmpty()) {
//            Log.w(TAG, "No OSM tags provided, using low default");
//            return 0.15; // Low default - assume unpaved but well-maintained
//        }
//
//        String surface = osmTags.get("surface");
//        if (surface != null && !surface.isEmpty()) {
//            MudRiskLevel surfaceRisk = getMudRiskFromSurface(surface);
//            Log.d(TAG, String.format("Surface '%s' → %s", surface, surfaceRisk));
//            return surfaceRisk.weight;
//        }
//
//        String tracktype = osmTags.get("tracktype");
//        if (tracktype != null && !tracktype.isEmpty()) {
//            MudRiskLevel tracktypeRisk = getMudRiskFromTracktype(tracktype);
//            Log.d(TAG, String.format("Tracktype '%s' → %s", tracktype, tracktypeRisk));
//            return tracktypeRisk.weight;
//        }
//
//        String smoothness = osmTags.get("smoothness");
//        if (smoothness != null && !smoothness.isEmpty()) {
//            MudRiskLevel smoothnessRisk = getMudRiskFromSmoothness(smoothness);
//            Log.d(TAG, String.format("Smoothness '%s' → %s", smoothness, smoothnessRisk));
//            return smoothnessRisk.weight;
//        }
//
//        // Check highway type as last resort
//        String highway = osmTags.get("highway");
//        if (highway != null && !highway.isEmpty()) {
//            return getDefaultRiskFromHighway(highway);
//        }
//
//        Log.w(TAG, "No relevant tags found, using low default");
//        return 0.15; // Low default - assume well-maintained unpaved
//    }
//
//    /**
//     * Get a reasonable default mud risk based on highway type alone
//     */
//    private static double getDefaultRiskFromHighway(String highway) {
//        switch (highway.toLowerCase()) {
//            case "track":
//                // Tracks are usually compacted dirt/gravel
//                return 0.15; // Low risk - like grade2
//            case "path":
//            case "bridleway":
//                return 0.20; // Low-moderate
//            case "cycleway":
//                return 0.10; // Very low - usually maintained
//            case "unclassified":
//            case "service":
//                return 0.15; // Low - usually passable
//            default:
//                return 0.15; // Default low
//        }
//    }
//
//    public static MudRiskLevel getMudRiskLevelFromTags(Map<String, String> osmTags) {
//        if (osmTags == null || osmTags.isEmpty()) {
//            return new MudRiskLevel(0.15, "🟢", "Low", "Unpaved road, likely well-maintained");
//        }
//
//        String surface = osmTags.get("surface");
//        if (surface != null && !surface.isEmpty()) {
//            return getMudRiskFromSurface(surface);
//        }
//
//        String tracktype = osmTags.get("tracktype");
//        if (tracktype != null && !tracktype.isEmpty()) {
//            return getMudRiskFromTracktype(tracktype);
//        }
//
//        String smoothness = osmTags.get("smoothness");
//        if (smoothness != null && !smoothness.isEmpty()) {
//            return getMudRiskFromSmoothness(smoothness);
//        }
//
//        // Check highway type
//        String highway = osmTags.get("highway");
//        if (highway != null && !highway.isEmpty()) {
//            double risk = getDefaultRiskFromHighway(highway);
//            return new MudRiskLevel(risk, "🟢", "Low", "Typical " + highway + " road");
//        }
//
//        return new MudRiskLevel(0.15, "🟢", "Low", "Unpaved road, likely well-maintained");
//    }
//
//    private static MudRiskLevel getMudRiskFromSurface(String surface) {
//        if (surface == null) {
//            return new MudRiskLevel(0.15, "🟢", "Low", "No surface data");
//        }
//
//        surface = surface.toLowerCase().trim();
//
//        if (SURFACE_MAP.containsKey(surface)) {
//            return SURFACE_MAP.get(surface);
//        }
//
//        // Fuzzy matching
//        if (surface.contains("asphalt") || surface.contains("concrete") || surface.contains("paved")) {
//            return SURFACE_MAP.get("paved");
//        }
//        if (surface.contains("gravel")) {
//            if (surface.contains("fine")) {
//                return SURFACE_MAP.get("fine_gravel");
//            }
//            return SURFACE_MAP.get("gravel");
//        }
//        if (surface.contains("compacted")) {
//            return SURFACE_MAP.get("compacted");
//        }
//        if (surface.contains("dirt") || surface.contains("earth") || surface.contains("ground")) {
//            return SURFACE_MAP.get("dirt");
//        }
//        if (surface.contains("clay")) {
//            return SURFACE_MAP.get("clay");
//        }
//        if (surface.contains("grass")) {
//            if (surface.contains("paver")) {
//                return SURFACE_MAP.get("grass_paver");
//            }
//            return SURFACE_MAP.get("grass");
//        }
//        if (surface.contains("mud")) {
//            return SURFACE_MAP.get("mud");
//        }
//        if (surface.contains("sand")) {
//            return SURFACE_MAP.get("sand");
//        }
//        if (surface.contains("rock") || surface.contains("stone")) {
//            return SURFACE_MAP.get("rock");
//        }
//
//        Log.w(TAG, "Unknown surface type: " + surface);
//        return new MudRiskLevel(0.15, "🟢", "Low", "Unknown surface: " + surface);
//    }
//
//    private static MudRiskLevel getMudRiskFromTracktype(String tracktype) {
//        if (tracktype == null) {
//            return new MudRiskLevel(0.3, "❓", "Unknown", "No tracktype data");
//        }
//
//        tracktype = tracktype.toLowerCase().trim();
//
//        if (TRACKTYPE_MAP.containsKey(tracktype)) {
//            return TRACKTYPE_MAP.get(tracktype);
//        }
//
//        if (tracktype.contains("grade")) {
//            for (int i = 1; i <= 5; i++) {
//                if (tracktype.contains(String.valueOf(i))) {
//                    return TRACKTYPE_MAP.get("grade" + i);
//                }
//            }
//        }
//
//        Log.w(TAG, "Unknown tracktype: " + tracktype);
//        return new MudRiskLevel(0.3, "❓", "Unknown", "Unknown tracktype: " + tracktype);
//    }
//
//    private static MudRiskLevel getMudRiskFromSmoothness(String smoothness) {
//        if (smoothness == null) {
//            return new MudRiskLevel(0.3, "❓", "Unknown", "No smoothness data");
//        }
//
//        smoothness = smoothness.toLowerCase().trim();
//
//        if (SMOOTHNESS_MAP.containsKey(smoothness)) {
//            return SMOOTHNESS_MAP.get(smoothness);
//        }
//
//        // Fuzzy matching
//        if (smoothness.contains("excellent") || smoothness.contains("perfect")) {
//            return SMOOTHNESS_MAP.get("excellent");
//        }
//        if (smoothness.contains("good")) {
//            return SMOOTHNESS_MAP.get("good");
//        }
//        if (smoothness.contains("intermediate") || smoothness.contains("medium")) {
//            return SMOOTHNESS_MAP.get("intermediate");
//        }
//        if (smoothness.contains("impassable")) {
//            return SMOOTHNESS_MAP.get("impassable");
//        }
//        if (smoothness.contains("very_horrible") || smoothness.contains("verybad")) {
//            return SMOOTHNESS_MAP.get("very_horrible");
//        }
//        if (smoothness.contains("horrible")) {
//            return SMOOTHNESS_MAP.get("horrible");
//        }
//        if (smoothness.contains("very_bad") || smoothness.contains("verybad")) {
//            return SMOOTHNESS_MAP.get("very_bad");
//        }
//        if (smoothness.contains("bad")) {
//            return SMOOTHNESS_MAP.get("bad");
//        }
//
//        Log.w(TAG, "Unknown smoothness: " + smoothness);
//        return new MudRiskLevel(0.3, "❓", "Unknown", "Unknown smoothness: " + smoothness);
//    }
//
//    public static boolean shouldAnalyzeMud(Map<String, String> osmTags) {
//        double mudRisk = calculateMudRiskFromTags(osmTags);
//        return mudRisk > 0.1;
//    }
//
//    public static String getDetailedConditionDescription(Map<String, String> osmTags) {
//        if (osmTags == null || osmTags.isEmpty()) {
//            return "Unknown road condition";
//        }
//
//        StringBuilder desc = new StringBuilder();
//
//        String surface = osmTags.get("surface");
//        if (surface != null && !surface.isEmpty()) {
//            MudRiskLevel surfaceRisk = getMudRiskFromSurface(surface);
//            desc.append(String.format("Surface: %s %s\n%s\n",
//                    surfaceRisk.emoji, surface, surfaceRisk.description));
//        }
//
//        String tracktype = osmTags.get("tracktype");
//        if (tracktype != null && !tracktype.isEmpty()) {
//            MudRiskLevel tracktypeRisk = getMudRiskFromTracktype(tracktype);
//            desc.append(String.format("\nMaintenance: %s %s\n%s\n",
//                    tracktypeRisk.emoji, tracktype, tracktypeRisk.description));
//        }
//
//        String smoothness = osmTags.get("smoothness");
//        if (smoothness != null && !smoothness.isEmpty()) {
//            MudRiskLevel smoothnessRisk = getMudRiskFromSmoothness(smoothness);
//            desc.append(String.format("\nSmoothness: %s %s\n%s\n",
//                    smoothnessRisk.emoji, smoothness, smoothnessRisk.description));
//        }
//
//        return desc.length() > 0 ? desc.toString() : "No road condition data available";
//    }
//
//    public static String getConditionSummary(Map<String, String> osmTags) {
//        MudRiskLevel risk = getMudRiskLevelFromTags(osmTags);
//
//        String tagSource = "";
//        if (osmTags != null) {
//            if (osmTags.containsKey("surface")) tagSource = "surface=" + osmTags.get("surface");
//            else if (osmTags.containsKey("tracktype")) tagSource = "tracktype=" + osmTags.get("tracktype");
//            else if (osmTags.containsKey("smoothness")) tagSource = "smoothness=" + osmTags.get("smoothness");
//        }
//
//        return String.format("%s %s (%s)", risk.emoji, risk.category, tagSource);
//    }
//}