package be.kuleuven.gt.grvlfinder.routing.analysis;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Classify road surfaces for routing analysis
 */
public class SurfaceClassifier {

    private static final Set<String> GRAVEL_SURFACES = new HashSet<>(Arrays.asList(
            "gravel", "dirt", "ground", "earth", "unpaved",
            "compacted", "fine_gravel", "pebblestone", "sand"
    ));

    private static final Set<String> PAVED_SURFACES = new HashSet<>(Arrays.asList(
            "asphalt", "paved", "concrete", "paving_stones", "sett"
    ));

    /**
     * Check if surface is gravel/unpaved
     */
    public static boolean isGravel(String surface) {
        if (surface == null || surface.isEmpty()) {
            return false;
        }

        String normalized = surface.toLowerCase().trim();

        for (String gravelType : GRAVEL_SURFACES) {
            if (normalized.contains(gravelType)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Check if surface is paved
     */
    public static boolean isPaved(String surface) {
        if (surface == null || surface.isEmpty()) {
            return false;
        }

        String normalized = surface.toLowerCase().trim();

        for (String pavedType : PAVED_SURFACES) {
            if (normalized.contains(pavedType)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Get surface quality score (0-100)
     * Higher = better quality for cycling
     */
    public static int getSurfaceQualityScore(String surface) {
        if (surface == null || surface.isEmpty()) {
            return 50; // Unknown
        }

        String normalized = surface.toLowerCase().trim();

        // Excellent surfaces
        if (normalized.contains("asphalt") || normalized.contains("concrete")) {
            return 90;
        }

        // Good surfaces
        if (normalized.contains("paved") || normalized.contains("paving_stones")) {
            return 80;
        }

        // Moderate surfaces
        if (normalized.contains("compacted") || normalized.contains("fine_gravel")) {
            return 60;
        }

        // Poor surfaces
        if (normalized.contains("gravel") || normalized.contains("dirt")) {
            return 40;
        }

        // Very poor surfaces
        if (normalized.contains("sand") || normalized.contains("mud")) {
            return 20;
        }

        return 50; // Default
    }

    /**
     * Get human-readable surface type
     */
    public static String getSurfaceType(String surface) {
        if (surface == null || surface.isEmpty()) {
            return "Unknown";
        }

        if (isPaved(surface)) {
            return "Paved";
        } else if (isGravel(surface)) {
            return "Gravel";
        } else {
            return "Mixed";
        }
    }
}