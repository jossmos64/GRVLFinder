package be.kuleuven.gt.grvlfinder.segments.utils;

import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;

/**
 * Data class to hold calculated metrics for a segment.
 * Provides various statistics about a favorite segment.
 */
public class SegmentMetrics {
    private final double totalDistanceMeters;
    private final int pointCount;
    private final double minElevation;
    private final double maxElevation;
    private final double elevationGain;
    private final double elevationLoss;

    private SegmentMetrics(Builder builder) {
        this.totalDistanceMeters = builder.totalDistanceMeters;
        this.pointCount = builder.pointCount;
        this.minElevation = builder.minElevation;
        this.maxElevation = builder.maxElevation;
        this.elevationGain = builder.elevationGain;
        this.elevationLoss = builder.elevationLoss;
    }

    /**
     * Calculate metrics for a segment
     */
    public static SegmentMetrics calculate(FavoriteSegment segment) {
        return calculate(segment.getPoints());
    }

    /**
     * Calculate metrics for a list of points
     */
    public static SegmentMetrics calculate(List<GeoPoint> points) {
        Builder builder = new Builder();

        if (points == null || points.isEmpty()) {
            return builder.build();
        }

        builder.pointCount = points.size();

        // Calculate distance
        double totalDistance = 0;
        for (int i = 1; i < points.size(); i++) {
            totalDistance += points.get(i - 1).distanceToAsDouble(points.get(i));
        }
        builder.totalDistanceMeters = totalDistance;

        // Calculate elevation metrics
        double minElev = Double.MAX_VALUE;
        double maxElev = Double.MIN_VALUE;
        double gain = 0;
        double loss = 0;

        for (int i = 0; i < points.size(); i++) {
            double elevation = points.get(i).getAltitude();

            if (!Double.isNaN(elevation)) {
                minElev = Math.min(minElev, elevation);
                maxElev = Math.max(maxElev, elevation);

                if (i > 0) {
                    double prevElevation = points.get(i - 1).getAltitude();
                    if (!Double.isNaN(prevElevation)) {
                        double diff = elevation - prevElevation;
                        if (diff > 0) {
                            gain += diff;
                        } else {
                            loss += Math.abs(diff);
                        }
                    }
                }
            }
        }

        builder.minElevation = (minElev == Double.MAX_VALUE) ? 0 : minElev;
        builder.maxElevation = (maxElev == Double.MIN_VALUE) ? 0 : maxElev;
        builder.elevationGain = gain;
        builder.elevationLoss = loss;

        return builder.build();
    }

    // Getters
    public double getTotalDistanceMeters() { return totalDistanceMeters; }
    public double getTotalDistanceKm() { return totalDistanceMeters / 1000.0; }
    public int getPointCount() { return pointCount; }
    public double getMinElevation() { return minElevation; }
    public double getMaxElevation() { return maxElevation; }
    public double getElevationGain() { return elevationGain; }
    public double getElevationLoss() { return elevationLoss; }
    public double getElevationRange() { return maxElevation - minElevation; }

    private static class Builder {
        double totalDistanceMeters = 0;
        int pointCount = 0;
        double minElevation = 0;
        double maxElevation = 0;
        double elevationGain = 0;
        double elevationLoss = 0;

        SegmentMetrics build() {
            return new SegmentMetrics(this);
        }
    }
}