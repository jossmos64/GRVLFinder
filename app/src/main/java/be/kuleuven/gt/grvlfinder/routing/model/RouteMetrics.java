package be.kuleuven.gt.grvlfinder.routing.model;

import org.osmdroid.util.GeoPoint;

/**
 * Immutable route statistics and metrics
 */
public class RouteMetrics {
    private final double totalDistanceKm;
    private final double gravelDistanceKm;
    private final double pavedDistanceKm;
    private final double maxSlopePercent;
    private final GeoPoint steepestPoint;
    private final int totalPoints;

    private RouteMetrics(Builder builder) {
        this.totalDistanceKm = builder.totalDistanceKm;
        this.gravelDistanceKm = builder.gravelDistanceKm;
        this.pavedDistanceKm = builder.pavedDistanceKm;
        this.maxSlopePercent = builder.maxSlopePercent;
        this.steepestPoint = builder.steepestPoint;
        this.totalPoints = builder.totalPoints;
    }

    public double getTotalDistanceKm() {
        return totalDistanceKm;
    }

    public double getGravelDistanceKm() {
        return gravelDistanceKm;
    }

    public double getPavedDistanceKm() {
        return pavedDistanceKm;
    }

    public double getMaxSlopePercent() {
        return maxSlopePercent;
    }

    public GeoPoint getSteepestPoint() {
        return steepestPoint;
    }

    public int getTotalPoints() {
        return totalPoints;
    }

    public double getGravelPercentage() {
        return totalDistanceKm > 0 ? (gravelDistanceKm / totalDistanceKm) * 100 : 0;
    }

    public double getPavedPercentage() {
        return totalDistanceKm > 0 ? (pavedDistanceKm / totalDistanceKm) * 100 : 0;
    }

    public String getSummary() {
        return String.format(
                "Distance: %.1f km\n" +
                        "Gravel: %.1f km (%.0f%%)\n" +
                        "Paved: %.1f km (%.0f%%)\n" +
                        "Max slope: %.1f%%",
                totalDistanceKm,
                gravelDistanceKm, getGravelPercentage(),
                pavedDistanceKm, getPavedPercentage(),
                maxSlopePercent
        );
    }

    public static class Builder {
        private double totalDistanceKm;
        private double gravelDistanceKm;
        private double pavedDistanceKm;
        private double maxSlopePercent;
        private GeoPoint steepestPoint;
        private int totalPoints;

        public Builder setTotalDistanceKm(double totalDistanceKm) {
            this.totalDistanceKm = totalDistanceKm;
            return this;
        }

        public Builder setGravelDistanceKm(double gravelDistanceKm) {
            this.gravelDistanceKm = gravelDistanceKm;
            return this;
        }

        public Builder setPavedDistanceKm(double pavedDistanceKm) {
            this.pavedDistanceKm = pavedDistanceKm;
            return this;
        }

        public Builder setMaxSlopePercent(double maxSlopePercent) {
            this.maxSlopePercent = maxSlopePercent;
            return this;
        }

        public Builder setSteepestPoint(GeoPoint steepestPoint) {
            this.steepestPoint = steepestPoint;
            return this;
        }

        public Builder setTotalPoints(int totalPoints) {
            this.totalPoints = totalPoints;
            return this;
        }

        public RouteMetrics build() {
            return new RouteMetrics(this);
        }
    }
}