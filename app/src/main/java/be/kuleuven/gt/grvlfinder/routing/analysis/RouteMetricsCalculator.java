package be.kuleuven.gt.grvlfinder.routing.analysis;

import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.routing.model.RouteMetrics;
import be.kuleuven.gt.grvlfinder.routing.utils.RoadSnapper;

/**
 * Calculate detailed metrics for routes
 */
public class RouteMetricsCalculator {

    /**
     * Calculate comprehensive route metrics
     */
    public static RouteMetrics calculateMetrics(List<GeoPoint> route, List<PolylineResult> roads) {
        RouteMetrics.Builder builder = new RouteMetrics.Builder();

        if (route == null || route.isEmpty()) {
            return builder.build();
        }

        double totalDistance = 0;
        double gravelDistance = 0;
        double pavedDistance = 0;
        double maxSlope = 0;
        GeoPoint steepestPoint = null;

        for (int i = 0; i < route.size() - 1; i++) {
            GeoPoint p1 = route.get(i);
            GeoPoint p2 = route.get(i + 1);

            double segmentDistance = p1.distanceToAsDouble(p2);
            totalDistance += segmentDistance;

            // Find matching road for this segment
            PolylineResult matchingRoad = RoadSnapper.findMatchingRoad(p1, p2, roads);

            if (matchingRoad != null) {
                String surface = matchingRoad.getTags().get("surface");

                if (SurfaceClassifier.isGravel(surface)) {
                    gravelDistance += segmentDistance;
                } else if (SurfaceClassifier.isPaved(surface)) {
                    pavedDistance += segmentDistance;
                }

                // Track steepest point
                double slope = matchingRoad.getMaxSlopePercent();
                if (slope > maxSlope) {
                    maxSlope = slope;
                    steepestPoint = p1;
                }
            }
        }

        return builder
                .setTotalDistanceKm(totalDistance / 1000.0)
                .setGravelDistanceKm(gravelDistance / 1000.0)
                .setPavedDistanceKm(pavedDistance / 1000.0)
                .setMaxSlopePercent(maxSlope)
                .setSteepestPoint(steepestPoint)
                .setTotalPoints(route.size())
                .build();
    }

    /**
     * Calculate basic distance metrics only
     */
    public static RouteMetrics calculateBasicMetrics(List<GeoPoint> route) {
        RouteMetrics.Builder builder = new RouteMetrics.Builder();

        if (route == null || route.isEmpty()) {
            return builder.build();
        }

        double totalDistance = 0;
        for (int i = 0; i < route.size() - 1; i++) {
            totalDistance += route.get(i).distanceToAsDouble(route.get(i + 1));
        }

        return builder
                .setTotalDistanceKm(totalDistance / 1000.0)
                .setTotalPoints(route.size())
                .build();
    }
}