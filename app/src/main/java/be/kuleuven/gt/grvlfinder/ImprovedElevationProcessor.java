package be.kuleuven.gt.grvlfinder;

import android.util.Log;
import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Improved elevation data processor that preserves accuracy while removing genuine errors
 */
public class ImprovedElevationProcessor {
    private static final String TAG = "ElevationProcessor";

    // Validation thresholds
    private static final double MIN_VALID_ELEVATION = -420.0;
    private static final double MAX_VALID_ELEVATION = 9000.0;
    private static final double MAX_REALISTIC_SLOPE_PERCENT = 35.0;
    private static final double MAX_SINGLE_JUMP_METERS = 15.0;

    // Processing parameters
    private static final double MIN_SEGMENT_LENGTH = 5.0;
    private static final double SPIKE_DETECTION_WINDOW = 30.0;
    private static final double SMOOTHING_WINDOW = 20.0;
    private static final double GAIN_LOSS_THRESHOLD = 2.0;

    /**
     * Main processing pipeline - returns cleaned elevation data
     */
    public static ProcessedElevation processElevationData(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            Log.w(TAG, "Insufficient points for processing");
            return null;
        }

        Log.d(TAG, "=== Starting Elevation Processing ===");
        Log.d(TAG, "Input: " + points.size() + " points");

        // Extract raw data
        double[] elevations = new double[points.size()];
        double[] distances = new double[points.size()];

        distances[0] = 0.0;
        elevations[0] = points.get(0).getAltitude();

        for (int i = 1; i < points.size(); i++) {
            distances[i] = distances[i-1] + points.get(i-1).distanceToAsDouble(points.get(i));
            elevations[i] = points.get(i).getAltitude();
        }

        logElevationStats("Raw data", elevations);

        // Replace invalid values
        replaceInvalidValues(elevations, distances);
        logElevationStats("After invalid replacement", elevations);

        // Remove single-point spikes
        removeSinglePointSpikes(elevations, distances);
        logElevationStats("After spike removal", elevations);

        // Apply conservative smoothing
        double[] smoothed = applyConservativeSmoothing(elevations, distances);
        logElevationStats("After smoothing", smoothed);

        // Validate slopes
        validateAndFixSlopes(smoothed, distances);
        logElevationStats("After slope validation", smoothed);

        // Calculate metrics
        ElevationMetrics metrics = calculateMetrics(smoothed, distances);

        Log.d(TAG, "=== Processing Complete ===");
        Log.d(TAG, metrics.toString());

        // Update original points
        for (int i = 0; i < points.size(); i++) {
            points.get(i).setAltitude(smoothed[i]);
        }

        return new ProcessedElevation(smoothed, distances, metrics);
    }

    private static void replaceInvalidValues(double[] elevations, double[] distances) {
        int replaced = 0;
        for (int i = 0; i < elevations.length; i++) {
            if (!isValidElevation(elevations[i])) {
                elevations[i] = interpolateElevation(elevations, distances, i);
                replaced++;
            }
        }
        if (replaced > 0) {
            Log.d(TAG, "Replaced " + replaced + " invalid values");
        }
    }

    private static boolean isValidElevation(double elevation) {
        return !Double.isNaN(elevation) &&
                !Double.isInfinite(elevation) &&
                elevation >= MIN_VALID_ELEVATION &&
                elevation <= MAX_VALID_ELEVATION;
    }

    private static double interpolateElevation(double[] elevations, double[] distances, int index) {
        int leftIdx = -1, rightIdx = -1;

        for (int i = index - 1; i >= 0; i--) {
            if (isValidElevation(elevations[i])) {
                leftIdx = i;
                break;
            }
        }

        for (int i = index + 1; i < elevations.length; i++) {
            if (isValidElevation(elevations[i])) {
                rightIdx = i;
                break;
            }
        }

        if (leftIdx >= 0 && rightIdx >= 0) {
            double leftDist = distances[index] - distances[leftIdx];
            double rightDist = distances[rightIdx] - distances[index];
            double totalDist = leftDist + rightDist;
            double weight = leftDist / totalDist;
            return elevations[leftIdx] * (1 - weight) + elevations[rightIdx] * weight;
        } else if (leftIdx >= 0) {
            return elevations[leftIdx];
        } else if (rightIdx >= 0) {
            return elevations[rightIdx];
        }

        return 0.0;
    }

    private static void removeSinglePointSpikes(double[] elevations, double[] distances) {
        int spikesRemoved = 0;

        for (int i = 1; i < elevations.length - 1; i++) {
            double distBefore = distances[i] - distances[i-1];
            double distAfter = distances[i+1] - distances[i];

            if (distBefore > SPIKE_DETECTION_WINDOW || distAfter > SPIKE_DETECTION_WINDOW) {
                continue;
            }

            double jumpUp = elevations[i] - elevations[i-1];
            double jumpDown = elevations[i+1] - elevations[i];

            boolean isSpike = Math.abs(jumpUp) > MAX_SINGLE_JUMP_METERS &&
                    Math.abs(jumpDown) > MAX_SINGLE_JUMP_METERS &&
                    (jumpUp * jumpDown < 0) &&
                    Math.abs(jumpUp + jumpDown) < MAX_SINGLE_JUMP_METERS * 0.5;

            if (isSpike) {
                double totalDist = distBefore + distAfter;
                double weight = distBefore / totalDist;
                elevations[i] = elevations[i-1] * (1 - weight) + elevations[i+1] * weight;
                spikesRemoved++;
            }
        }

        if (spikesRemoved > 0) {
            Log.d(TAG, "Removed " + spikesRemoved + " spikes");
        }
    }

    private static double[] applyConservativeSmoothing(double[] elevations, double[] distances) {
        double[] smoothed = new double[elevations.length];

        for (int i = 0; i < elevations.length; i++) {
            List<Integer> windowIndices = new ArrayList<>();
            List<Double> windowWeights = new ArrayList<>();

            for (int j = 0; j < elevations.length; j++) {
                double dist = Math.abs(distances[j] - distances[i]);

                if (dist <= SMOOTHING_WINDOW) {
                    windowIndices.add(j);
                    double weight = Math.exp(-(dist * dist) / (2 * SMOOTHING_WINDOW * SMOOTHING_WINDOW));
                    windowWeights.add(weight);
                }
            }

            double localSlope = calculateLocalSlope(elevations, distances, i, windowIndices);

            if (Math.abs(localSlope) < 8.0) {
                double weightedSum = 0.0;
                double weightSum = 0.0;

                for (int k = 0; k < windowIndices.size(); k++) {
                    int idx = windowIndices.get(k);
                    double weight = windowWeights.get(k);
                    weightedSum += elevations[idx] * weight;
                    weightSum += weight;
                }

                double smoothedValue = weightedSum / weightSum;
                smoothed[i] = 0.7 * elevations[i] + 0.3 * smoothedValue;
            } else {
                smoothed[i] = elevations[i];
            }
        }

        return smoothed;
    }

    private static double calculateLocalSlope(double[] elevations, double[] distances,
                                              int centerIdx, List<Integer> windowIndices) {
        if (windowIndices.size() < 2) return 0.0;

        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        int n = windowIndices.size();

        for (int idx : windowIndices) {
            double x = distances[idx] - distances[centerIdx];
            double y = elevations[idx];
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumX2 += x * x;
        }

        double slope = (n * sumXY - sumX * sumY) / (n * sumX2 - sumX * sumX);
        return Math.abs(slope) * 100.0;
    }

    private static void validateAndFixSlopes(double[] elevations, double[] distances) {
        int fixed = 0;

        for (int i = 1; i < elevations.length; i++) {
            double horizontalDist = distances[i] - distances[i-1];

            if (horizontalDist < MIN_SEGMENT_LENGTH) {
                continue;
            }

            double elevationChange = Math.abs(elevations[i] - elevations[i-1]);
            double slope = (elevationChange / horizontalDist) * 100.0;

            if (slope > MAX_REALISTIC_SLOPE_PERCENT) {
                int nextValidIdx = -1;
                for (int j = i + 1; j < elevations.length; j++) {
                    double testDist = distances[j] - distances[i-1];
                    double testChange = Math.abs(elevations[j] - elevations[i-1]);
                    double testSlope = (testChange / testDist) * 100.0;

                    if (testSlope <= MAX_REALISTIC_SLOPE_PERCENT) {
                        nextValidIdx = j;
                        break;
                    }
                }

                if (nextValidIdx > 0) {
                    double startElev = elevations[i-1];
                    double endElev = elevations[nextValidIdx];
                    double totalDist = distances[nextValidIdx] - distances[i-1];

                    for (int k = i; k < nextValidIdx; k++) {
                        double ratio = (distances[k] - distances[i-1]) / totalDist;
                        elevations[k] = startElev + ratio * (endElev - startElev);
                        fixed++;
                    }
                }
            }
        }

        if (fixed > 0) {
            Log.d(TAG, "Fixed " + fixed + " unrealistic slopes");
        }
    }

    private static ElevationMetrics calculateMetrics(double[] elevations, double[] distances) {
        ElevationMetrics metrics = new ElevationMetrics();

        metrics.minElevation = Double.MAX_VALUE;
        metrics.maxElevation = Double.MIN_VALUE;
        metrics.totalGain = 0.0;
        metrics.totalLoss = 0.0;
        metrics.maxSlope = 0.0;

        for (int i = 0; i < elevations.length; i++) {
            metrics.minElevation = Math.min(metrics.minElevation, elevations[i]);
            metrics.maxElevation = Math.max(metrics.maxElevation, elevations[i]);

            if (i > 0) {
                double horizontalDist = distances[i] - distances[i-1];

                if (horizontalDist >= MIN_SEGMENT_LENGTH) {
                    double elevChange = elevations[i] - elevations[i-1];

                    if (Math.abs(elevChange) >= GAIN_LOSS_THRESHOLD) {
                        if (elevChange > 0) {
                            metrics.totalGain += elevChange;
                        } else {
                            metrics.totalLoss += Math.abs(elevChange);
                        }
                    }

                    double slope = Math.abs(elevChange / horizontalDist) * 100.0;
                    metrics.maxSlope = Math.max(metrics.maxSlope, slope);
                }
            }
        }

        metrics.totalDistance = distances[distances.length - 1];

        return metrics;
    }

    private static void logElevationStats(String stage, double[] elevations) {
        double min = Double.MAX_VALUE;
        double max = Double.MIN_VALUE;
        double sum = 0;

        for (double elev : elevations) {
            min = Math.min(min, elev);
            max = Math.max(max, elev);
            sum += elev;
        }

        double avg = sum / elevations.length;
        double range = max - min;

        Log.d(TAG, String.format("%s: min=%.1f max=%.1f avg=%.1f range=%.1f",
                stage, min, max, avg, range));
    }

    /**
     * Calculate maximum slope from elevation data
     */
    public static double calculateMaxSlopePercent(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            return -1.0;
        }

        ProcessedElevation processed = processElevationData(points);

        if (processed == null) {
            return -1.0;
        }

        return processed.metrics.maxSlope;
    }

    /**
     * Calculate average slope from elevation data
     */
    public static double calculateAverageSlopePercent(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            return -1.0;
        }

        ProcessedElevation processed = processElevationData(points);

        if (processed == null || processed.metrics.totalDistance == 0) {
            return -1.0;
        }

        double totalElevChange = processed.metrics.totalGain + processed.metrics.totalLoss;
        return (totalElevChange / processed.metrics.totalDistance) * 100.0;
    }

    /**
     * Container for processed elevation data
     */
    public static class ProcessedElevation {
        public final double[] elevations;
        public final double[] distances;
        public final ElevationMetrics metrics;

        public ProcessedElevation(double[] elevations, double[] distances, ElevationMetrics metrics) {
            this.elevations = elevations;
            this.distances = distances;
            this.metrics = metrics;
        }
    }

    /**
     * Elevation metrics
     */
    public static class ElevationMetrics {
        public double minElevation;
        public double maxElevation;
        public double totalGain;
        public double totalLoss;
        public double maxSlope;
        public double totalDistance;

        @Override
        public String toString() {
            return String.format("Metrics: min=%.0fm max=%.0fm gain=%.0fm loss=%.0fm maxSlope=%.1f%% dist=%.0fm",
                    minElevation, maxElevation, totalGain, totalLoss, maxSlope, totalDistance);
        }
    }
}