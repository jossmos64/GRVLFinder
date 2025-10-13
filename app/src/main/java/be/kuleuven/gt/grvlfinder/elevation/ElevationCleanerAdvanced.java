package be.kuleuven.gt.grvlfinder.elevation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * FIXED: Smart spike detection based on context
 * Removes GPS errors while preserving real terrain
 */
public class ElevationCleanerAdvanced {

    private static final double MIN_VALID_ELEVATION = -200.0;
    private static final double MAX_VALID_ELEVATION = 9000.0;
    private static final double GAIN_THRESHOLD_M = 3.0;

    /**
     * Clean elevation data with smart spike detection
     */
    public static List<Double> clean(List<Double> elevations, List<Double> distancesMeters) {
        if (elevations == null || distancesMeters == null) return Collections.emptyList();
        if (elevations.size() != distancesMeters.size() || elevations.size() < 2) {
            return new ArrayList<>(elevations);
        }

        int n = elevations.size();
        double[] e = new double[n];
        double[] d = new double[n];

        for (int i = 0; i < n; i++) {
            Double ev = elevations.get(i);
            e[i] = (ev == null || Double.isNaN(ev)) ? Double.NaN : ev;
            d[i] = distancesMeters.get(i);
        }

        // Step 1: Replace NaN/invalid values
        replaceInvalidsByDistanceInterpolation(e, d);

        // Step 2: Remove spikes based on SLOPE, not absolute height
        removeUnrealisticSpikes(e, d);

        List<Double> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            out.add(e[i]);
        }
        return out;
    }

    public static double[] computeGainLoss(List<Double> elevations) {
        double gain = 0.0, loss = 0.0;
        if (elevations == null || elevations.size() < 2) return new double[]{0.0, 0.0};

        for (int i = 1; i < elevations.size(); i++) {
            double a = elevations.get(i - 1);
            double b = elevations.get(i);
            if (Double.isNaN(a) || Double.isNaN(b)) continue;
            double diff = b - a;
            if (Math.abs(diff) < GAIN_THRESHOLD_M) continue;
            if (diff > 0) gain += diff; else loss += -diff;
        }
        return new double[]{gain, loss};
    }

    // ------------------ Internal helpers ------------------

    private static boolean isValidElevation(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v) &&
                v >= MIN_VALID_ELEVATION && v <= MAX_VALID_ELEVATION;
    }

    private static void replaceInvalidsByDistanceInterpolation(double[] e, double[] d) {
        int n = e.length;
        for (int i = 0; i < n; i++) {
            if (isValidElevation(e[i])) continue;

            int L = i - 1;
            while (L >= 0 && !isValidElevation(e[L])) L--;
            int R = i + 1;
            while (R < n && !isValidElevation(e[R])) R++;

            if (L >= 0 && R < n) {
                double t = (d[i] - d[L]) / (d[R] - d[L]);
                e[i] = e[L] * (1 - t) + e[R] * t;
            } else if (L >= 0) {
                e[i] = e[L];
            } else if (R < n) {
                e[i] = e[R];
            } else {
                e[i] = 100.0;
            }
        }
    }

    /**
     * ✅ FIXED: Remove spikes based on SLOPE, not absolute height
     * A 10m jump over 5m distance is a spike (200% slope!)
     * A 10m jump over 100m distance is fine (10% slope)
     */
    private static void removeUnrealisticSpikes(double[] e, double[] d) {
        int n = e.length;
        double MAX_REALISTIC_SLOPE = 0.35; // 35% = steep but possible
        int spikesRemoved = 0;

        for (int i = 1; i < n - 1; i++) {
            double distBefore = d[i] - d[i-1];
            double distAfter = d[i+1] - d[i];

            // Skip if segments are too short to judge
            if (distBefore < 1.0 || distAfter < 1.0) continue;

            double left = e[i - 1];
            double curr = e[i];
            double right = e[i + 1];

            double elevChangeBefore = curr - left;
            double elevChangeAfter = right - curr;

            // Calculate slopes (as ratio, not percentage)
            double slopeBefore = Math.abs(elevChangeBefore) / distBefore;
            double slopeAfter = Math.abs(elevChangeAfter) / distAfter;

            // Check if this is a spike:
            // 1. BOTH slopes are unrealistically steep (>35%)
            // 2. Direction reverses (up then down, or down then up)
            // 3. The changes nearly cancel out (spike, not a plateau)
            boolean bothSlopesUnrealistic = slopeBefore > MAX_REALISTIC_SLOPE &&
                    slopeAfter > MAX_REALISTIC_SLOPE;
            boolean reversesDirection = (elevChangeBefore * elevChangeAfter < 0);
            boolean changesCancel = Math.abs(elevChangeBefore + elevChangeAfter) <
                    Math.max(Math.abs(elevChangeBefore), Math.abs(elevChangeAfter)) * 0.3;

            if (bothSlopesUnrealistic && reversesDirection && changesCancel) {
                // This is a GPS spike - remove it via interpolation
                double totalDist = distBefore + distAfter;
                double weight = distBefore / totalDist;
                double corrected = left * (1 - weight) + right * weight;

                android.util.Log.d("ElevationCleaner",
                        String.format("Removed spike at point %d: %.1fm -> %.1fm (slopes: %.0f%%, %.0f%%)",
                                i, curr, corrected, slopeBefore * 100, slopeAfter * 100));

                e[i] = corrected;
                spikesRemoved++;
            }
        }

        if (spikesRemoved > 0) {
            android.util.Log.d("ElevationCleaner", "Total spikes removed: " + spikesRemoved);
        }
    }
}