package be.kuleuven.gt.grvlfinder.segments.utils;

import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;

/**
 * Helper class for geometric calculations on segments.
 * Provides distance calculations and proximity detection.
 */
public class SegmentGeometryHelper {

    /**
     * Find a segment near a given point
     */
    public FavoriteSegment findNearbySegment(List<FavoriteSegment> segments,
                                             GeoPoint point,
                                             double maxDistanceMeters) {
        for (FavoriteSegment segment : segments) {
            List<GeoPoint> points = segment.getPoints();

            for (int i = 0; i < points.size() - 1; i++) {
                GeoPoint a = points.get(i);
                GeoPoint b = points.get(i + 1);

                double dist = distanceToSegment(point, a, b);
                if (dist <= maxDistanceMeters) {
                    return segment;
                }
            }
        }

        return null;
    }

    /**
     * Calculate the shortest distance from a point to a line segment
     */
    public double distanceToSegment(GeoPoint p, GeoPoint a, GeoPoint b) {
        double ax = a.getLongitude();
        double ay = a.getLatitude();
        double bx = b.getLongitude();
        double by = b.getLatitude();
        double px = p.getLongitude();
        double py = p.getLatitude();

        double dx = bx - ax;
        double dy = by - ay;

        // Handle degenerate case where a and b are the same point
        if (dx == 0 && dy == 0) {
            return p.distanceToAsDouble(a);
        }

        // Calculate projection parameter
        double t = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy);

        // Clamp t to [0, 1] to stay on the segment
        t = Math.max(0, Math.min(1, t));

        // Calculate projected point
        GeoPoint projected = new GeoPoint(ay + t * dy, ax + t * dx);

        return p.distanceToAsDouble(projected);
    }

    /**
     * Calculate total distance of a segment
     */
    public double calculateSegmentDistance(FavoriteSegment segment) {
        return calculateDistance(segment.getPoints());
    }

    /**
     * Calculate distance along a list of points
     */
    public double calculateDistance(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            return 0.0;
        }

        double totalDistance = 0;
        for (int i = 1; i < points.size(); i++) {
            totalDistance += points.get(i - 1).distanceToAsDouble(points.get(i));
        }
        return totalDistance;
    }

    /**
     * Find the closest point on a segment to a given point
     */
    public GeoPoint findClosestPointOnSegment(GeoPoint point, FavoriteSegment segment) {
        List<GeoPoint> points = segment.getPoints();
        if (points.isEmpty()) {
            return null;
        }

        GeoPoint closestPoint = null;
        double minDistance = Double.MAX_VALUE;

        for (int i = 0; i < points.size() - 1; i++) {
            GeoPoint a = points.get(i);
            GeoPoint b = points.get(i + 1);

            GeoPoint projected = projectPointOntoSegment(point, a, b);
            double distance = point.distanceToAsDouble(projected);

            if (distance < minDistance) {
                minDistance = distance;
                closestPoint = projected;
            }
        }

        return closestPoint;
    }

    /**
     * Project a point onto a line segment
     */
    private GeoPoint projectPointOntoSegment(GeoPoint p, GeoPoint a, GeoPoint b) {
        double ax = a.getLongitude();
        double ay = a.getLatitude();
        double bx = b.getLongitude();
        double by = b.getLatitude();
        double px = p.getLongitude();
        double py = p.getLatitude();

        double dx = bx - ax;
        double dy = by - ay;

        if (dx == 0 && dy == 0) {
            return new GeoPoint(a);
        }

        double t = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy);
        t = Math.max(0, Math.min(1, t));

        return new GeoPoint(ay + t * dy, ax + t * dx);
    }
}