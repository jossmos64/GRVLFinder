package be.kuleuven.gt.grvlfinder.strava.utils;

/**
 * Utility class for validating GPX content.
 */
public class GpxValidator {

    /**
     * Validate that content is valid GPX format
     */
    public static boolean isValidGpxContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            return false;
        }

        String lowerContent = content.toLowerCase().trim();

        // Must contain GPX XML structure
        boolean hasXmlDeclaration = lowerContent.startsWith("<?xml");
        boolean hasGpxTag = lowerContent.contains("<gpx");
        boolean hasTrackData = lowerContent.contains("<trk") ||
                lowerContent.contains("<rte") ||
                lowerContent.contains("<wpt");

        return (hasXmlDeclaration || hasGpxTag) && hasTrackData;
    }

    private GpxValidator() {
        // Prevent instantiation
    }
}