package be.kuleuven.gt.grvlfinder.streetview.util;

import org.osmdroid.util.GeoPoint;

import java.util.List;

/**
 * Utility for analyzing road geometry and calculating positions
 */
public class RoadGeometryAnalyzer {
    private static final double MAX_DISTANCE_FROM_ROAD = 25.0;
    private static final double MAX_PERPENDICULAR_DISTANCE = 15.0;

    /**
     * Calculate total length of a road in meters
     */
    public static double calculateRoadLength(List<GeoPoint> roadPoints) {
        double totalLength = 0.0;
        if (roadPoints != null && roadPoints.size() > 1) {
            for (int i = 1; i < roadPoints.size(); i++) {
                totalLength += roadPoints.get(i - 1).distanceToAsDouble(roadPoints.get(i));
            }
        }
        return totalLength;
    }

    /**
     * Find position along road (0.0 to 1.0) for a given location
     */
    public static double findPositionAlongRoad(List<GeoPoint> roadPoints, GeoPoint imageLocation) {
        double minDistance = Double.MAX_VALUE;
        int closestSegmentIndex = -1;
        double positionOnSegment = 0.0;

        for (int i = 0; i < roadPoints.size() - 1; i++) {
            GeoPoint p1 = roadPoints.get(i);
            GeoPoint p2 = roadPoints.get(i + 1);

            double segmentDistance = p1.distanceToAsDouble(p2);
            if (segmentDistance < 1.0) continue;

            double distToSegment = distanceToSegment(imageLocation, p1, p2);

            if (distToSegment < minDistance) {
                minDistance = distToSegment;
                closestSegmentIndex = i;
                positionOnSegment = projectPointOnSegment(imageLocation, p1, p2);
            }
        }

        if (closestSegmentIndex < 0 || minDistance > MAX_DISTANCE_FROM_ROAD) {
            return -1;
        }

        double distanceToSegment = 0;
        for (int i = 0; i < closestSegmentIndex; i++) {
            distanceToSegment += roadPoints.get(i).distanceToAsDouble(roadPoints.get(i + 1));
        }

        GeoPoint p1 = roadPoints.get(closestSegmentIndex);
        GeoPoint p2 = roadPoints.get(closestSegmentIndex + 1);
        double segmentLength = p1.distanceToAsDouble(p2);

        distanceToSegment += positionOnSegment * segmentLength;

        double totalLength = calculateRoadLength(roadPoints);
        return totalLength > 0 ? distanceToSegment / totalLength : -1;
    }

    /**
     * Calculate minimum distance from a point to the road
     */
    public static double minDistanceToRoad(List<GeoPoint> roadPoints, GeoPoint point) {
        double minDist = Double.MAX_VALUE;
        for (GeoPoint p : roadPoints) {
            double dist = p.distanceToAsDouble(point);
            minDist = Math.min(minDist, dist);
        }
        return minDist;
    }

    /**
     * Calculate perpendicular distance from point to nearest road segment
     */
    public static double perpendicularDistanceToRoad(List<GeoPoint> roadPoints, GeoPoint point) {
        double minPerpDist = Double.MAX_VALUE;

        for (int i = 0; i < roadPoints.size() - 1; i++) {
            GeoPoint p1 = roadPoints.get(i);
            GeoPoint p2 = roadPoints.get(i + 1);

            double segmentDistance = p1.distanceToAsDouble(p2);
            if (segmentDistance < 1.0) continue;

            double perpDist = distanceToSegment(point, p1, p2);
            minPerpDist = Math.min(minPerpDist, perpDist);
        }

        return minPerpDist;
    }

    /**
     * Check if a point is close enough to the road
     */
    public static boolean isPointNearRoad(List<GeoPoint> roadPoints, GeoPoint point) {
        double perpDistance = perpendicularDistanceToRoad(roadPoints, point);
        return perpDistance <= MAX_PERPENDICULAR_DISTANCE;
    }

    private static double distanceToSegment(GeoPoint point, GeoPoint p1, GeoPoint p2) {
        double t = projectPointOnSegment(point, p1, p2);
        t = Math.max(0, Math.min(1, t));

        double lat = p1.getLatitude() + t * (p2.getLatitude() - p1.getLatitude());
        double lon = p1.getLongitude() + t * (p2.getLongitude() - p1.getLongitude());

        return point.distanceToAsDouble(new GeoPoint(lat, lon));
    }

    private static double projectPointOnSegment(GeoPoint point, GeoPoint p1, GeoPoint p2) {
        double dx = p2.getLongitude() - p1.getLongitude();
        double dy = p2.getLatitude() - p1.getLatitude();

        if (dx == 0 && dy == 0) return 0;

        return ((point.getLongitude() - p1.getLongitude()) * dx +
                (point.getLatitude() - p1.getLatitude()) * dy) / (dx * dx + dy * dy);
    }
}