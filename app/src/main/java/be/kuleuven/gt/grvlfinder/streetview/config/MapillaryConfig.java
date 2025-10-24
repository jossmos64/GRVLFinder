package be.kuleuven.gt.grvlfinder.streetview.config;

/**
 * Configuration constants for Mapillary API integration.
 * API token is securely stored on the backend.
 */
public class MapillaryConfig {

    // Backend proxy URL (API token stored securely as environment variable)
    public static final String PROXY_BASE_URL = "https://grvlfinderbackend.netlify.app/.netlify/functions/mapillary_proxy";

    // Network Timeouts (milliseconds)
    public static final int CONNECT_TIMEOUT = 30000;
    public static final int READ_TIMEOUT = 45000;

    // Search parameters
    public static final int SEARCH_RADIUS = 50; // meters
    public static final double BBOX_BUFFER = 0.002; // ~200m buffer
    public static final int MAX_IMAGES_PER_REQUEST = 2000;

    // Web URLs
    public static final String MAPILLARY_WEBSITE = "https://www.mapillary.com";
    public static final String MAPILLARY_TERMS_URL = "https://www.mapillary.com/terms";
    public static final String MAPILLARY_PRIVACY_URL = "https://www.mapillary.com/privacy";

    private MapillaryConfig() {
        // Prevent instantiation
    }
}