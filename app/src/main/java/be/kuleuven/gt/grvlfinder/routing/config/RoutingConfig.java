package be.kuleuven.gt.grvlfinder.routing.config;

/**
 * Routing configuration constants
 */
public class RoutingConfig {

    // OSRM Configuration
    public static final String DEFAULT_OSRM_URL = "https://router.project-osrm.org/route/v1/bicycle/";
    public static final int OSRM_TIMEOUT_MS = 10000;

    // Pathfinding Configuration
    public static final int MAX_PATHFINDING_ITERATIONS = 10000;
    public static final double MAX_ROUTE_DISTANCE_KM = 50.0;

    // Snapping Configuration
    public static final double SNAP_DISTANCE_METERS = 500.0;
    public static final double GRAPH_SNAP_DISTANCE_METERS = 100.0;

    // Display Configuration
    public static final int ROUTE_COLOR_BLUE = 0xFF0000FF;
    public static final float ROUTE_WIDTH = 5.0f;
    public static final int SNAP_MARKER_DURATION_MS = 1000;

    // Elevation Configuration
    public static final int ELEVATION_PROGRESS_INTERVAL = 50;

    // Undo Configuration
    public static final int UNDO_MAX_POINTS = 100;
    public static final double UNDO_MAX_DISTANCE_METERS = 300.0;

    // Interpolation Configuration
    public static final double INTERPOLATION_SEGMENT_METERS = 30.0;

    // Graph Configuration
    public static final int COORDINATE_PRECISION = 6;

    // BoundingBox Configuration
    public static final double BBOX_EXPANSION_FACTOR = 0.2;

    private RoutingConfig() {
        // Prevent instantiation
    }
}