package be.kuleuven.gt.grvlfinder.segments.config;

/**
 * Configuration constants for the segment system.
 * Centralizes all configurable values for easy maintenance.
 */
public class SegmentConfig {

    // Map Display
    public static final int SEGMENT_COLOR = 0xDD9370DB;
    public static final float SEGMENT_LINE_WIDTH = 10.0f;
    public static final int SEGMENT_VISIBLE_COLOR = 0xFF9370DB;
    public static final int SEGMENT_HIDDEN_COLOR = 0xFF888888;

    // Distance Thresholds
    public static final double MAX_ROAD_SEARCH_DISTANCE_METERS = 100.0;
    public static final double MIN_SEGMENT_DISTANCE_METERS = 10.0;
    public static final double MAX_SEGMENT_DISTANCE_METERS = 500_000.0; // 500 km

    // Point Requirements
    public static final int MIN_POINTS_FOR_SEGMENT = 2;
    public static final int MIN_POINTS_FOR_DISPLAY = 2;
    public static final int TYPICAL_SEGMENT_POINTS = 50;

    // File Storage
    public static final String FAVORITES_DIR = "FavoriteSegments";
    public static final String GPX_FILE_EXTENSION = ".gpx";
    public static final int MAX_FILENAME_LENGTH = 100;

    // UI Constants
    public static final int CHECKBOX_VISIBLE_TEXT = 0xFFD0B58A;
    public static final int CHECKBOX_HIDDEN_TEXT = 0xFF999999;
    public static final String VISIBLE_EMOJI = "👁️";
    public static final String HIDDEN_EMOJI = "🔒";
    public static final String CHECKBOX_CHECKED = "☑";
    public static final String CHECKBOX_UNCHECKED = "☐";
    public static final String CATEGORY_EMOJI = "📂";

    // Validation
    public static final int MAX_SEGMENT_NAME_LENGTH = 100;
    public static final int MIN_SEGMENT_NAME_LENGTH = 1;

    // GPX Export
    public static final String GPX_VERSION = "1.1";
    public static final String GPX_CREATOR = "GRVLFinder-Favorites";
    public static final String GPX_NAMESPACE = "http://www.topografix.com/GPX/1/1";
    public static final String GPX_SCHEMA_LOCATION = "http://www.topografix.com/GPX/1/1/gpx.xsd";

    // Default Values
    public static final double DEFAULT_ELEVATION = 0.0;
    public static final boolean DEFAULT_VISIBILITY = true;
    public static final String DEFAULT_CATEGORY_NAME = "My Favorites";
    public static final String UNCATEGORIZED_NAME = "Uncategorized";

    // Search and Filter
    public static final int SEARCH_MIN_CHARACTERS = 1;
    public static final boolean SEARCH_CASE_SENSITIVE = false;

    // Private constructor to prevent instantiation
    private SegmentConfig() {
        throw new AssertionError("Cannot instantiate SegmentConfig");
    }
}