package be.kuleuven.gt.grvlfinder.routing.utils;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Geometric utility functions for routing
 */
public class GeometryUtils {

    /**
     * Project a point onto a line segment
     */
    public static GeoPoint projectPointOntoSegment(GeoPoint point, GeoPoint segmentStart, GeoPoint segmentEnd) {
        double ax = segmentStart.getLongitude();
        double ay = segmentStart.getLatitude();
        double bx = segmentEnd.getLongitude();
        double by = segmentEnd.getLatitude();
        double px = point.getLongitude();
        double py = point.getLatitude();

        double dx = bx - ax;
        double dy = by - ay;

        if (dx == 0 && dy == 0) {
            return segmentStart;
        }

        double t = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy);
        t = Math.max(0, Math.min(1, t));

        return new GeoPoint(ay + t * dy, ax + t * dx);
    }

    /**
     * Calculate distance from point to line segment
     */
    public static double distanceToSegment(GeoPoint point, GeoPoint segmentStart, GeoPoint segmentEnd) {
        GeoPoint projected = projectPointOntoSegment(point, segmentStart, segmentEnd);
        return point.distanceToAsDouble(projected);
    }

    /**
     * Create interpolated points between two locations
     */
    public static List<GeoPoint> interpolate(GeoPoint start, GeoPoint end, int numSegments) {
        List<GeoPoint> points = new ArrayList<>();

        for (int i = 1; i <= numSegments; i++) {
            double ratio = (double) i / numSegments;
            double lat = start.getLatitude() + ratio * (end.getLatitude() - start.getLatitude());
            double lon = start.getLongitude() + ratio * (end.getLongitude() - start.getLongitude());
            points.add(new GeoPoint(lat, lon));
        }

        return points;
    }

    /**
     * Calculate total distance of a route
     */
    public static double calculateTotalDistance(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            return 0.0;
        }

        double totalDistance = 0.0;
        for (int i = 0; i < points.size() - 1; i++) {
            totalDistance += points.get(i).distanceToAsDouble(points.get(i + 1));
        }

        return totalDistance;
    }

    /**
     * Calculate cumulative distances along route
     */
    public static List<Double> calculateCumulativeDistances(List<GeoPoint> points) {
        List<Double> distances = new ArrayList<>();
        distances.add(0.0);

        double cumulative = 0.0;
        for (int i = 1; i < points.size(); i++) {
            cumulative += points.get(i - 1).distanceToAsDouble(points.get(i));
            distances.add(cumulative);
        }

        return distances;
    }
}