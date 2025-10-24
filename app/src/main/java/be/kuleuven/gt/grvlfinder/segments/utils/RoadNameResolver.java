package be.kuleuven.gt.grvlfinder.segments.utils;

import org.osmdroid.util.GeoPoint;

import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * Resolves road names from OSM data at specific points.
 * Finds the closest road and extracts its name or reference.
 */
public class RoadNameResolver {
    private static final double MAX_ROAD_DISTANCE_METERS = 100.0;

    /**
     * Get the name of the road at a specific point
     */
    public String getRoadNameAtPoint(GeoPoint point, List<PolylineResult> roads) {
        if (roads == null || roads.isEmpty()) {
            return null;
        }

        PolylineResult closestRoad = findClosestRoad(point, roads);

        if (closestRoad == null) {
            return null;
        }

        return extractRoadName(closestRoad);
    }

    /**
     * Find the closest road to a given point
     */
    private PolylineResult findClosestRoad(GeoPoint point, List<PolylineResult> roads) {
        double minDistance = Double.MAX_VALUE;
        PolylineResult closestRoad = null;

        for (PolylineResult road : roads) {
            double distance = calculateMinDistanceToRoad(point, road);

            if (distance < minDistance) {
                minDistance = distance;
                closestRoad = road;
            }
        }

        // Only return if within acceptable distance
        if (minDistance <= MAX_ROAD_DISTANCE_METERS) {
            return closestRoad;
        }

        return null;
    }

    /**
     * Calculate minimum distance from point to any segment of the road
     */
    private double calculateMinDistanceToRoad(GeoPoint point, PolylineResult road) {
        List<GeoPoint> points = road.getPoints();
        double minDistance = Double.MAX_VALUE;

        for (int i = 0; i < points.size() - 1; i++) {
            GeoPoint a = points.get(i);
            GeoPoint b = points.get(i + 1);

            double distance = distanceToSegment(point, a, b);
            minDistance = Math.min(minDistance, distance);
        }

        return minDistance;
    }

    /**
     * Extract a human-readable name from road tags
     */
    private String extractRoadName(PolylineResult road) {
        Map<String, String> tags = road.getTags();

        // Priority 1: Named roads
        String name = tags.get("name");
        if (name != null && !name.isEmpty()) {
            return name;
        }

        // Priority 2: Road references (e.g., "N3", "A1")
        String ref = tags.get("ref");
        if (ref != null && !ref.isEmpty()) {
            return ref;
        }

        // Priority 3: Highway type
        String highway = tags.get("highway");
        if (highway != null && !highway.isEmpty()) {
            return formatHighwayType(highway);
        }

        return "Unnamed Road";
    }

    /**
     * Format highway type into readable name
     */
    private String formatHighwayType(String highway) {
        String formatted = highway.replace("_", " ");
        return formatted.substring(0, 1).toUpperCase() + formatted.substring(1) + " Road";
    }

    /**
     * Calculate distance from point to line segment
     */
    private double distanceToSegment(GeoPoint p, GeoPoint a, GeoPoint b) {
        double ax = a.getLongitude();
        double ay = a.getLatitude();
        double bx = b.getLongitude();
        double by = b.getLatitude();
        double px = p.getLongitude();
        double py = p.getLatitude();

        double dx = bx - ax;
        double dy = by - ay;

        if (dx == 0 && dy == 0) {
            return p.distanceToAsDouble(a);
        }

        double t = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy);
        t = Math.max(0, Math.min(1, t));

        GeoPoint projected = new GeoPoint(ay + t * dy, ax + t * dx);
        return p.distanceToAsDouble(projected);
    }
}