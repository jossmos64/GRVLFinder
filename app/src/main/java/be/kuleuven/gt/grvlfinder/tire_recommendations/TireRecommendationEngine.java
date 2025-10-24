package be.kuleuven.gt.grvlfinder.tire_recommendations;

import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tire Recommendation Engine based on Rene Herse research
 *
 * Key principles:
 * - Wider tires are NOT slower (even up to 55mm)
 * - Supple casings are critical for speed and comfort
 * - Lower pressure = more comfort, grip, fewer flats
 * - Knobs only help in mud/dirt/snow, not on gravel
 * - Width provides more comfort and puncture resistance
 */
public class TireRecommendationEngine {
    private static final String TAG = "TireRecommendation";

    /**
     * Complete tire recommendation with all details
     */
    public static class TireRecommendation {
        public String primaryRecommendation;      // Main width + tread advice
        public String widthRecommendation;        // Specific width advice (e.g., "38-48mm")
        public String treadRecommendation;        // Tread pattern advice
        public String casingRecommendation;       // Casing type advice
        public String pressureRecommendation;     // Pressure guidance
        public String reasoningExplanation;       // Why this recommendation
        public List<String> keyPoints;            // Bullet points
        public String warningMessage;             // Any warnings (e.g., mud risk)
        public int confidenceScore;               // 0-100 how confident we are

        public TireRecommendation() {
            this.keyPoints = new ArrayList<>();
            this.confidenceScore = 50;
        }

        public String getFullReport() {
            StringBuilder report = new StringBuilder();
            report.append("🚴 TIRE RECOMMENDATION\n\n");
            report.append(primaryRecommendation).append("\n\n");

            report.append("━━━━━━━━━━━━━━━━━━━━━━━\n\n");

            report.append("📏 WIDTH:\n");
            report.append(widthRecommendation).append("\n\n");

            report.append("🔧 TREAD PATTERN:\n");
            report.append(treadRecommendation).append("\n\n");

            report.append("🛡️ CASING:\n");
            report.append(casingRecommendation).append("\n\n");

            report.append("💨 PRESSURE:\n");
            report.append(pressureRecommendation).append("\n\n");

            if (warningMessage != null && !warningMessage.isEmpty()) {
                report.append("⚠️ WARNING:\n");
                report.append(warningMessage).append("\n\n");
            }

            report.append("━━━━━━━━━━━━━━━━━━━━━━━\n\n");

            report.append("💡 WHY THIS RECOMMENDATION:\n");
            report.append(reasoningExplanation).append("\n\n");

            if (!keyPoints.isEmpty()) {
                report.append("KEY POINTS:\n");
                for (String point : keyPoints) {
                    report.append("• ").append(point).append("\n");
                }
            }

            return report.toString();
        }
    }

    /**
     * Generate complete tire recommendation based on road conditions
     */
    public static TireRecommendation generateRecommendation(
            Map<String, String> roadTags,
            double mudSusceptibilityIndex,
            double maxSlopePercent,
            double roadLengthKm,
            boolean hasWeatherData) {

        TireRecommendation rec = new TireRecommendation();

        // Extract surface information
        String surface = roadTags.getOrDefault("surface", "unknown");
        String smoothness = roadTags.getOrDefault("smoothness", "");
        String tracktype = roadTags.getOrDefault("tracktype", "");

        Log.d(TAG, String.format("Generating recommendation: surface=%s, MSI=%.2f, slope=%.1f%%",
                surface, mudSusceptibilityIndex, maxSlopePercent));

        // Determine surface category
        SurfaceCategory category = categorizeSurface(surface, smoothness, tracktype);

        // Generate recommendations for each aspect
        rec.widthRecommendation = recommendWidth(category, mudSusceptibilityIndex, maxSlopePercent);
        rec.treadRecommendation = recommendTread(category, mudSusceptibilityIndex, hasWeatherData);
        rec.casingRecommendation = recommendCasing(category, mudSusceptibilityIndex);
        rec.pressureRecommendation = recommendPressure(category);

        // Generate primary recommendation
        rec.primaryRecommendation = generatePrimaryRecommendation(category, mudSusceptibilityIndex);

        // Generate reasoning
        rec.reasoningExplanation = generateReasoning(category, mudSusceptibilityIndex, surface);

        // Add key points
        rec.keyPoints = generateKeyPoints(category, mudSusceptibilityIndex);

        // Add warnings if needed
        rec.warningMessage = generateWarnings(category, mudSusceptibilityIndex, maxSlopePercent);

        // Calculate confidence
        rec.confidenceScore = calculateConfidence(category, hasWeatherData);

        return rec;
    }

    /**
     * Surface categories based on Rene Herse research
     */
    private enum SurfaceCategory {
        PAVED_SMOOTH,       // Asphalt, concrete
        PAVED_ROUGH,        // Rough pavement, chip seal
        GRAVEL_HARDPACK,    // Compacted gravel, good tracktype
        GRAVEL_LOOSE,       // Loose gravel
        DIRT_HARDPACK,      // Compacted dirt
        DIRT_LOOSE,         // Loose dirt, earth
        MUD_RISK,           // Muddy conditions
        UNKNOWN
    }

    /**
     * Categorize surface type
     */
    private static SurfaceCategory categorizeSurface(String surface, String smoothness, String tracktype) {
        surface = surface.toLowerCase();

        // 1. Check for dirt/earth FIRST (om "unpaved" correct te vangen)
        if (surface.contains("dirt") || surface.contains("ground") ||
                surface.contains("earth") || surface.contains("unpaved")) {

            // Grades 1 & 2 are firm
            if (tracktype.equals("grade1") || tracktype.equals("grade2")) {
                return SurfaceCategory.DIRT_HARDPACK;
            }

            // Grades 3, 4, 5 are loose
            if (tracktype.equals("grade3") || tracktype.equals("grade4") || tracktype.equals("grade5")) {
                return SurfaceCategory.DIRT_LOOSE;
            }

            // Default/unknown tracktype for dirt: assume loose
            return SurfaceCategory.DIRT_LOOSE;
        }

        // 2. Check for paved surfaces (wordt nu niet meer onterecht getriggerd door "unpaved")
        if (surface.contains("asphalt") || surface.contains("paved") ||
                surface.contains("concrete")) {
            if (smoothness.equals("bad") || smoothness.equals("very_bad")) {
                return SurfaceCategory.PAVED_ROUGH;
            }
            return SurfaceCategory.PAVED_SMOOTH;
        }

        // 3. Check for gravel
        if (surface.contains("gravel") || surface.contains("fine_gravel") ||
                surface.contains("compacted")) {

            // Grades 1 & 2 are firm, well-maintained
            if (tracktype.equals("grade1") || tracktype.equals("grade2")) {
                return SurfaceCategory.GRAVEL_HARDPACK;
            }

            // Grades 3, 4, 5 are loose, rough, or unmaintained
            if (tracktype.equals("grade3") || tracktype.equals("grade4") || tracktype.equals("grade5")) {
                return SurfaceCategory.GRAVEL_LOOSE;
            }

            // Default/unknown tracktype for gravel: assume loose for safety/comfort
            return SurfaceCategory.GRAVEL_LOOSE;
        }

        return SurfaceCategory.UNKNOWN;
    }

    /**
     * Recommend tire width based on Rene Herse research
     * Key insight: Wider is NOT slower, provides more comfort and grip
     */
    private static String recommendWidth(SurfaceCategory category, double msi, double slope) {
        StringBuilder width = new StringBuilder();

        switch (category) {
            case PAVED_SMOOTH:
                width.append("32-38mm - Minimum for comfort\n\n");
                width.append("Research shows 32mm is the minimum for road feel without harshness. ");
                width.append("38mm will be more comfortable with no speed penalty. ");
                width.append("On smooth pavement, tests show 44mm tires roll at the same speed as 28mm.");
                break;

            case PAVED_ROUGH:
                width.append("38-42mm - Better for rough surfaces\n\n");
                width.append("On rough pavement, wider tires save massive energy. ");
                width.append("Tests on cobblestones showed 75W savings with 40mm vs 28mm tires! ");
                width.append("Lower pressure = less vibration loss = much faster.");
                break;

            case GRAVEL_HARDPACK:
                width.append("38-48mm - Sweet spot for hardpack gravel\n\n");
                width.append("This width provides excellent comfort and grip. ");
                width.append("38mm is minimum, 42-48mm is ideal for most riders. ");
                width.append("50% more air volume from 32mm→38mm = much more comfort.");
                break;

            case GRAVEL_LOOSE:
                width.append("42-55mm - Wider is better for loose gravel\n\n");
                width.append("On loose gravel, width provides flotation and grip. ");
                width.append("48mm hits the sweet spot between gravel and MTB. ");
                width.append("Tests show no speed penalty up to 55mm width. ");
                width.append("Wider = lower pressure = better traction.");
                break;

            case DIRT_HARDPACK:
                width.append("38-48mm - Good balance for dirt roads\n\n");
                width.append("Supple casings conform to surface for better grip. ");
                width.append("Lower pressure prevents bouncing and energy loss. ");
                if (msi > 0.5) {
                    width.append("\n⚠️ With mud risk, consider 48mm for lower pressure capability.");
                }
                break;

            case DIRT_LOOSE:
            case MUD_RISK:
                width.append("48-55mm - Maximum width recommended\n\n");
                width.append("Wider tires provide:\n");
                width.append("• Flotation over soft surfaces\n");
                width.append("• Much lower pressure (higher grip)\n");
                width.append("• Better mud shedding\n");
                width.append("• Fewer flats (soft tire deflects sharp objects)\n\n");
                width.append("3x the air volume of 31mm = huge comfort gain.");
                break;

            default:
                width.append("38-48mm - Safe general recommendation\n\n");
                width.append("When in doubt, go wider. Modern research shows wider tires ");
                width.append("are NOT slower and provide massive benefits in comfort, ");
                width.append("grip, and puncture resistance.");
                break;
        }

        return width.toString();
    }

    /**
     * Recommend tread pattern based on Rene Herse research
     * Key insight: Knobs only help in mud/dirt/snow, not on hardpack gravel
     */
    private static String recommendTread(SurfaceCategory category, double msi, boolean hasWeather) {
        StringBuilder tread = new StringBuilder();

        boolean needsKnobs = (category == SurfaceCategory.DIRT_LOOSE ||
                category == SurfaceCategory.MUD_RISK ||
                msi > 0.5);

        if (needsKnobs) {
            tread.append("DUAL-PURPOSE KNOBBIES recommended\n\n");
            tread.append("Conditions require knobs:\n");
            tread.append("• Dirt/mud/soft surfaces present\n");
            if (msi > 0.5) {
                tread.append("• High mud risk (MSI = ").append(String.format(Locale.US, "%.2f", msi)).append(")\n");
            }
            tread.append("\nKnobs dig into soft surfaces for traction. ");
            tread.append("Modern dual-purpose knobbies roll well on pavement too. ");
            tread.append("Choose staggered tread for quieter rolling.");
        } else {
            tread.append("SLICK or SEMI-SLICK recommended\n\n");
            tread.append("On hardpack gravel, knobs don't help:\n");
            tread.append("• Gravel slides on gravel (not tire on gravel)\n");
            tread.append("• Supple casing provides grip through conformity\n");
            tread.append("• Slicks roll faster and quieter\n\n");

            if (category == SurfaceCategory.PAVED_SMOOTH || category == SurfaceCategory.PAVED_ROUGH) {
                tread.append("For pavement, fine ribs interlock with road surface. ");
                tread.append("This provides excellent wet-weather grip.");
            } else {
                tread.append("Semi-slick with side knobs gives best of both:\n");
                tread.append("• Fast-rolling center\n");
                tread.append("• Corner grip from side knobs\n");
                tread.append("• No awkward transitions when leaning");
            }
        }

        return tread.toString();
    }

    /**
     * Recommend casing type
     * Trade-off between speed and durability
     */
    private static String recommendCasing(SurfaceCategory category, double msi) {
        StringBuilder casing = new StringBuilder();

        boolean toughConditions = (category == SurfaceCategory.DIRT_LOOSE ||
                category == SurfaceCategory.MUD_RISK ||
                msi > 0.6);

        boolean moderateConditions = (category == SurfaceCategory.GRAVEL_LOOSE ||
                (msi > 0.3 && msi <= 0.6));

        if (toughConditions) {
            casing.append("ENDURANCE PLUS - Maximum protection\n\n");
            casing.append("Recommended for:\n");
            casing.append("• Sharp rocks and debris\n");
            casing.append("• Remote areas (flat = long walk)\n");
            casing.append("• Very muddy conditions\n\n");
            casing.append("Still lighter and faster than most 'gravel' tires. ");
            casing.append("Bead-to-bead sidewall protection.");
        } else if (moderateConditions) {
            casing.append("ENDURANCE - Best balance\n\n");
            casing.append("Recommended for most gravel racing:\n");
            casing.append("• Ultra-fine thread (supple, fast)\n");
            casing.append("• Denser weave (stronger)\n");
            casing.append("• Cut-resistant layer\n\n");
            casing.append("Rolls as fast as racing casings but much tougher. ");
            casing.append("Ideal for mixed conditions.");
        } else {
            casing.append("STANDARD or EXTRALIGHT\n\n");
            casing.append("For relatively smooth conditions:\n");
            casing.append("• EXTRALIGHT: Maximum speed and feel\n");
            casing.append("• STANDARD: Good balance of speed and durability\n\n");
            casing.append("Supple casings provide:\n");
            casing.append("• Better traction (conforms to surface)\n");
            casing.append("• Lower rolling resistance\n");
            casing.append("• Superior road feel\n\n");
            casing.append("Note: Wider tires run lower pressure = fewer flats anyway.");
        }

        return casing.toString();
    }

    /**
     * Recommend tire pressure approach
     */
    private static String recommendPressure(SurfaceCategory category) {
        StringBuilder pressure = new StringBuilder();

        pressure.append("Use a TIRE PRESSURE CALCULATOR for your weight\n\n");
        pressure.append("General principles:\n");
        pressure.append("• Lower pressure = more comfort, grip, fewer flats\n");
        pressure.append("• Start with 'soft' recommendation for gravel\n");
        pressure.append("• Use 'firm' if you feel suspension bob when sprinting\n\n");

        switch (category) {
            case PAVED_SMOOTH:
            case PAVED_ROUGH:
                pressure.append("For pavement: Start with 'firm' pressure\n");
                pressure.append("You can go lower than you think - tests show ");
                pressure.append("lower pressure is often faster due to less vibration loss.");
                break;

            case GRAVEL_HARDPACK:
                pressure.append("For hardpack gravel: Start with 'soft' pressure\n");
                pressure.append("This provides the plush feel without bottoming out. ");
                pressure.append("Still enough support for hard cornering.");
                break;

            case GRAVEL_LOOSE:
            case DIRT_HARDPACK:
                pressure.append("For loose gravel/dirt: Use 'soft' to very soft\n");
                pressure.append("Lower pressure lets tire conform to surface. ");
                pressure.append("Increases contact patch = more grip. ");
                pressure.append("Won't pinch flat with wide tires.");
                break;

            case DIRT_LOOSE:
            case MUD_RISK:
                pressure.append("For mud/loose dirt: Minimum safe pressure\n");
                pressure.append("As low as you can go without burping (tubeless). ");
                pressure.append("Wide tires can run surprisingly low - even 15-20 PSI. ");
                pressure.append("Soft tire deflects around objects = fewer flats.");
                break;

            default:
                pressure.append("Start with 'soft' pressure and adjust from there.");
                break;
        }

        pressure.append("\n\n💡 Counter-intuitive fact: Softer tires are often FASTER ");
        pressure.append("because they lose less energy to vibration.");

        return pressure.toString();
    }

    /**
     * Generate primary recommendation summary
     */
    /**
     * Generate primary recommendation summary
     */
    private static String generatePrimaryRecommendation(SurfaceCategory category, double msi) {
        String width, tread;

        // --- Bepaal breedte op basis van categorie ---
        switch (category) {
            case DIRT_LOOSE:
            case MUD_RISK:
                // Alleen de slechtste categorieën krijgen de maximale breedte
                width = "48-55mm";
                break;

            case GRAVEL_LOOSE:
                // Los grind: breed. Als het OOK modderig is, extra breed.
                width = (msi > 0.5) ? "48-55mm" : "42-55mm";
                break;

            case PAVED_ROUGH:
            case GRAVEL_HARDPACK:
            case DIRT_HARDPACK:
                // Dit is nu de standaard voor "unpaved"
                // 38-48mm is perfect (dit is de "42-48" die je zocht)
                width = "38-48mm";
                break;

            case PAVED_SMOOTH:
                width = "32-38mm";
                break;

            default: // UNKNOWN
                // Onbekend: wees voorzichtig. 42-48mm, tenzij modderig.
                width = (msi > 0.5) ? "48-55mm" : "42-48mm";
                break;
        }

        // --- Bepaal profiel ---
        if (msi > 0.5 || category == SurfaceCategory.DIRT_LOOSE || category == SurfaceCategory.MUD_RISK) {
            tread = "dual-purpose knobbies";
        } else if (category == SurfaceCategory.PAVED_SMOOTH || category == SurfaceCategory.PAVED_ROUGH) {
            tread = "slick with fine ribs";
        } else {
            tread = "semi-slick or slick";
        }

        return String.format("Recommended: %s %s with supple casing, run at low pressure",
                width, tread);
    }

    /**
     * Generate detailed reasoning explanation
     */
    private static String generateReasoning(SurfaceCategory category, double msi, String surface) {
        StringBuilder reasoning = new StringBuilder();

        reasoning.append("Based on surface analysis (").append(surface).append(")");
        if (msi > 0.3) {
            reasoning.append(" and mud risk (MSI=").append(String.format(Locale.US, "%.2f", msi)).append(")");
        }
        reasoning.append(":\n\n");

        reasoning.append("Modern tire research shows:\n\n");

        reasoning.append("1. WIDTH: Wider is NOT slower. Tests up to 55mm show ");
        reasoning.append("no speed penalty. Wider tires provide massive comfort gains ");
        reasoning.append("and can run lower pressure for better grip.\n\n");

        reasoning.append("2. PRESSURE: Lower pressure is often faster because you lose ");
        reasoning.append("less energy to vibration. On rough surfaces, tests show savings ");
        reasoning.append("of 75+ watts with wider, softer tires.\n\n");

        reasoning.append("3. CASING: Supple casings are critical. They conform to the surface ");
        reasoning.append("providing better grip than stiff casings, even without knobs.\n\n");

        if (msi > 0.5 || category == SurfaceCategory.DIRT_LOOSE || category == SurfaceCategory.MUD_RISK) {
            reasoning.append("4. TREAD: Your conditions need knobs. On soft/muddy surfaces, ");
            reasoning.append("knobs dig in for traction. On hardpack gravel, knobs don't help ");
            reasoning.append("(gravel slides on gravel, not tire on gravel).\n\n");
        } else {
            reasoning.append("4. TREAD: Slicks/semi-slicks recommended. On hardpack surfaces, ");
            reasoning.append("a supple casing provides all the grip you need through conformity. ");
            reasoning.append("Knobs only help in mud/dirt/snow.\n\n");
        }

        reasoning.append("5. FLATS: Wider tires at lower pressure = fewer flats. ");
        reasoning.append("A soft tire deflects around sharp objects instead of puncturing.");

        return reasoning.toString();
    }

    /**
     * Generate key takeaway points
     */
    private static List<String> generateKeyPoints(SurfaceCategory category, double msi) {
        List<String> points = new ArrayList<>();

        points.add("Wider tires are NOT slower (proven up to 55mm)");
        points.add("Lower pressure = more comfort + often faster");
        points.add("Supple casings are more important than width");
        points.add("Wider tires last twice as long (spread wear)");
        points.add("Lower pressure = fewer flats (soft tire deflects)");

        if (msi > 0.5) {
            points.add("Current conditions favor knobby tread");
            points.add("Run lowest safe pressure for mud traction");
        } else if (category == SurfaceCategory.GRAVEL_HARDPACK) {
            points.add("Slicks work great on hardpack gravel");
            points.add("Knobs only help in actual mud/dirt");
        }

        return points;
    }

    /**
     * Generate warnings if applicable
     */
    private static String generateWarnings(SurfaceCategory category, double msi, double slope) {
        StringBuilder warnings = new StringBuilder();

        if (msi > 0.6) {
            warnings.append("🌧️ HIGH MUD RISK\n");
            warnings.append("• Strongly recommend 48-55mm knobbies\n");
            warnings.append("• Run minimum safe pressure\n");
            warnings.append("• Consider tubeless with sealant\n\n");
        } else if (msi > 0.4) {
            warnings.append("⚡ MODERATE MUD RISK\n");
            warnings.append("• Consider dual-purpose tread\n");
            warnings.append("• Lower pressure will help\n\n");
        }

        if (slope > 10.0) {
            warnings.append("🏔️ STEEP TERRAIN\n");
            warnings.append("• Use 'firm' pressure to reduce suspension bob\n");
            warnings.append("• Wider tires still better for descents\n\n");
        }

        if (category == SurfaceCategory.UNKNOWN) {
            warnings.append("ℹ️ LIMITED DATA\n");
            warnings.append("• Default to wider tires (42-48mm)\n");
            warnings.append("• Bring dual-purpose tread for versatility\n");
        }

        return warnings.toString().trim();
    }

    /**
     * Calculate confidence in recommendation
     */
    private static int calculateConfidence(SurfaceCategory category, boolean hasWeatherData) {
        int confidence = 60; // Base confidence

        // Higher confidence for well-defined surfaces
        if (category != SurfaceCategory.UNKNOWN) {
            confidence += 20;
        }

        // Higher confidence with weather data
        if (hasWeatherData) {
            confidence += 10;
        }

        // Well-researched categories get higher confidence
        if (category == SurfaceCategory.GRAVEL_HARDPACK ||
                category == SurfaceCategory.GRAVEL_LOOSE ||
                category == SurfaceCategory.PAVED_SMOOTH) {
            confidence += 10;
        }

        return Math.min(100, confidence);
    }

    /**
     * Quick tire summary for UI display
     */
    public static String getQuickSummary(TireRecommendation rec) {
        return rec.primaryRecommendation;
    }
}