package be.kuleuven.gt.grvlfinder.strava.config;

/**
 * Configuration constants for Strava API integration.
 * Centralized location for all Strava-related URLs and settings.
 */
public class StravaConfig {

    // OAuth Configuration
    public static final String CLIENT_ID = "178588";
    public static final String REDIRECT_URI = "http://localhost/exchange_token";

    // API URLs
    public static final String BASE_URL = "https://www.strava.com/api/v3";
    public static final String AUTH_URL = "https://www.strava.com/oauth/authorize";
    public static final String BACKEND_TOKEN_URL = "https://grvlfinderbackend.netlify.app/api/strava-token-exchange";

    // Storage
    public static final String PREFS_NAME = "strava_prefs";

    // Web URLs
    public static final String STRAVA_WEBSITE = "https://www.strava.com";
    public static final String STRAVA_TERMS_URL = "https://www.strava.com/legal/terms";
    public static final String STRAVA_PRIVACY_URL = "https://www.strava.com/legal/privacy";
    public static final String STRAVA_API_DOCS = "https://developers.strava.com";
    public static final String GRVLFINDER_PRIVACY_URL = "https://grvlfinderbackend.netlify.app/";

    // API Endpoints
    public static final String ENDPOINT_ATHLETE_ROUTES = "/athlete/routes?per_page=50";
    public static final String ENDPOINT_ROUTE_EXPORT_GPX = "/routes/%s/export_gpx";

    // Network Timeouts (milliseconds)
    public static final int CONNECT_TIMEOUT = 15000;
    public static final int READ_TIMEOUT = 30000;

    private StravaConfig() {
        // Prevent instantiation
    }
}