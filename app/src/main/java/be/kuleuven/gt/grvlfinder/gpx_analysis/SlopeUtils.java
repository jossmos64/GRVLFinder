package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.util.Log;

import org.osmdroid.util.GeoPoint;
import java.util.List;

/**
 * Centralized slope calculation utility - use this everywhere
 */
public class SlopeUtils {
    private static final double MIN_DISTANCE_THRESHOLD = 5.0; // meters

    /**
     * Calculate both average and max slope for a route/segment
     * @return [avgSlope, maxSlope] in percentage, or [-1.0, -1.0] if no valid data
     */
    public static double[] calculateSlopes(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            return new double[]{-1.0, -1.0};
        }

        double totalSlope = 0.0;
        double maxSlope = 0.0;
        int validSegments = 0;

        // Track the steepest segment for debugging
        int steepestIndex = -1;
        double steepestElevDiff = 0;
        double steepestHorizDist = 0;

        for (int i = 1; i < points.size(); i++) {
            GeoPoint p1 = points.get(i - 1);
            GeoPoint p2 = points.get(i);

            double elevationDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
            double horizontalDist = p1.distanceToAsDouble(p2);

            if (horizontalDist > MIN_DISTANCE_THRESHOLD) {
                double slope = (elevationDiff / horizontalDist) * 100.0;
                totalSlope += slope;
                validSegments++;

                if (slope > maxSlope) {
                    maxSlope = slope;
                    steepestIndex = i;
                    steepestElevDiff = elevationDiff;
                    steepestHorizDist = horizontalDist;
                }
            }
        }

        // Log the steepest segment details
        if (steepestIndex > 0) {
            GeoPoint p1 = points.get(steepestIndex - 1);
            GeoPoint p2 = points.get(steepestIndex);

            Log.d("SlopeUtils", String.format(
                    "STEEPEST SEGMENT: index=%d, slope=%.2f%%, elevDiff=%.1fm, horizDist=%.1fm, " +
                            "p1=(%.6f,%.6f,%.1fm), p2=(%.6f,%.6f,%.1fm)",
                    steepestIndex, maxSlope, steepestElevDiff, steepestHorizDist,
                    p1.getLatitude(), p1.getLongitude(), p1.getAltitude(),
                    p2.getLatitude(), p2.getLongitude(), p2.getAltitude()
            ));
        }

        double avgSlope = validSegments > 0 ? totalSlope / validSegments : -1.0;

        Log.d("SlopeUtils", String.format(
                "Slope calculation: %d valid segments, avg=%.2f%%, max=%.2f%%",
                validSegments, avgSlope, maxSlope
        ));

        return new double[]{avgSlope, maxSlope};
    }

    /**
     * Find the exact point with the steepest slope
     * @return GeoPoint at steepest location, or null if not found
     */
    public static GeoPoint findSteepestPoint(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            return null;
        }

        double maxSlope = 0.0;
        GeoPoint steepestPoint = null;

        for (int i = 1; i < points.size(); i++) {
            GeoPoint p1 = points.get(i - 1);
            GeoPoint p2 = points.get(i);

            double elevDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
            double horizontalDist = p1.distanceToAsDouble(p2);

            if (horizontalDist > MIN_DISTANCE_THRESHOLD) {
                double slope = (elevDiff / horizontalDist) * 100.0;
                if (slope > maxSlope) {
                    maxSlope = slope;
                    steepestPoint = p2;
                }
            }
        }

        return steepestPoint;
    }

    /**
     * Check if a route/segment has sufficient elevation data
     */
    public static boolean hasValidElevationData(List<GeoPoint> points) {
        if (points == null || points.isEmpty()) {
            return false;
        }

        int nonZeroCount = 0;
        for (GeoPoint p : points) {
            if (p.getAltitude() != 0.0) {
                nonZeroCount++;
            }
        }

        return nonZeroCount > points.size() / 2;
    }
}