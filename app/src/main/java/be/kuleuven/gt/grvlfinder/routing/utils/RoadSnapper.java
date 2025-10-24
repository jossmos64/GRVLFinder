package be.kuleuven.gt.grvlfinder.routing.utils;

import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * Utility for snapping points to nearest road
 */
public class RoadSnapper {
    private static final String TAG = "RoadSnapper";
    private static final double MAX_SNAP_DISTANCE_METERS = 500.0;

    /**
     * Snap a point to the nearest road within max distance
     */
    public static GeoPoint snapToNearestRoad(GeoPoint point, List<PolylineResult> roads) {
        if (roads == null || roads.isEmpty()) {
            return point;
        }

        GeoPoint bestPoint = null;
        double minDistance = Double.MAX_VALUE;

        for (PolylineResult road : roads) {
            List<GeoPoint> points = road.getPoints();

            for (int i = 0; i < points.size() - 1; i++) {
                GeoPoint a = points.get(i);
                GeoPoint b = points.get(i + 1);

                GeoPoint projected = GeometryUtils.projectPointOntoSegment(point, a, b);
                double distance = point.distanceToAsDouble(projected);

                if (distance < minDistance) {
                    minDistance = distance;
                    bestPoint = projected;
                }
            }
        }

        if (minDistance <= MAX_SNAP_DISTANCE_METERS && bestPoint != null) {
            Log.d(TAG, String.format("Snapped to road %.0f meters away", minDistance));
            return bestPoint;
        }

        Log.d(TAG, "No road within snap distance, using original point");
        return point;
    }

    /**
     * Find the road segment closest to a point
     */
    public static PolylineResult findClosestRoad(GeoPoint point, List<PolylineResult> roads) {
        if (roads == null || roads.isEmpty()) {
            return null;
        }

        PolylineResult closest = null;
        double minDistance = Double.MAX_VALUE;

        for (PolylineResult road : roads) {
            List<GeoPoint> points = road.getPoints();

            for (int i = 0; i < points.size() - 1; i++) {
                GeoPoint a = points.get(i);
                GeoPoint b = points.get(i + 1);

                double distance = GeometryUtils.distanceToSegment(point, a, b);

                if (distance < minDistance) {
                    minDistance = distance;
                    closest = road;
                }
            }
        }

        return (minDistance <= MAX_SNAP_DISTANCE_METERS) ? closest : null;
    }

    /**
     * Find road matching a segment
     */
    public static PolylineResult findMatchingRoad(GeoPoint p1, GeoPoint p2,
                                                  List<PolylineResult> roads) {
        double minDistance = Double.MAX_VALUE;
        PolylineResult closest = null;

        for (PolylineResult road : roads) {
            List<GeoPoint> points = road.getPoints();

            for (int i = 0; i < points.size() - 1; i++) {
                GeoPoint a = points.get(i);
                GeoPoint b = points.get(i + 1);

                double dist1 = GeometryUtils.distanceToSegment(p1, a, b);
                double dist2 = GeometryUtils.distanceToSegment(p2, a, b);
                double avgDistance = (dist1 + dist2) / 2.0;

                if (avgDistance < minDistance) {
                    minDistance = avgDistance;
                    closest = road;
                }
            }
        }

        return (minDistance < 50) ? closest : null;
    }
}