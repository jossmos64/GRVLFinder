package be.kuleuven.gt.grvlfinder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Distance-aware elevation cleaning that:
 * - replaces invalid values by interpolation,
 * - median-filters in a physical window (meters),
 * - applies adaptive smoothing only on gentle slopes,
 * - detects & fixes short spikes and wide "plateau" spikes safely,
 * - avoids making impossible steep ramps when fixing plateaus.
 */
public class ElevationCleanerAdvanced {

    // Tunable constants
    private static final double MIN_VALID_ELEVATION = -200.0;
    private static final double MAX_VALID_ELEVATION = 9000.0;

    // Physical windows (in meters)
    private static final double MEDIAN_WINDOW_M = 15.0;     // median uses ±15 m
    private static final double SMOOTH_WINDOW_M = 25.0;     // smoothing uses ±25 m
    private static final double MAX_SPIKE_HORIZ_M = 50.0;   // single-point spike max horizontal span
    private static final double SINGLE_SPIKE_HEIGHT_M = 12.0; // single-point spike height threshold

    // Plateau (wide spike) detection
    private static final double PLATEAU_JUMP_THRESHOLD_M = 12.0; // initial jump to consider plateau
    private static final double PLATEAU_FLAT_TOLERANCE_M = 6.0;  // plateau internal flatness tolerance
    private static final double PLATEAU_RETURN_TOLERANCE_M = 12.0; // must return close to start elevation
    private static final double MAX_PLATEAU_DISTANCE_M = 400.0; // max physical width to consider as plateau
    private static final double MIN_FLATTEN_HORIZ_M = 20.0; // avoid flattening tiny horizontal gaps
    private static final double MAX_SLOPE_FOR_FLATTEN = 0.40; // avoid creating >40% slopes during flatten

    // Slope preservation
    private static final double SLOPE_PRESERVE_THRESHOLD = 0.12; // don't smooth if local slope > 12%

    // Gain/loss threshold
    private static final double GAIN_THRESHOLD_M = 3.0; // ignore tiny <3m changes for total gain

    // Public API
    // elevations: meters
    // distancesMeters: cumulative distance from start, in meters (same length as elevations)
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
            e[i] = (ev == null) ? Double.NaN : ev;
            d[i] = distancesMeters.get(i);
        }

        // 1) Replace invalid values by linear interpolation between nearest valid neighbors
        replaceInvalidsByDistanceInterpolation(e, d);

        // 2) Median filter in physical window (small, conservative)
        double[] med = medianFilterByDistance(e, d, MEDIAN_WINDOW_M, 2.0 /*replace threshold m*/);

        // 3) Remove single-point spikes (distance-aware)
        double[] singleFixed = removeSinglePointSpikes(med, d);

        // 4) Adaptive smoothing (only where slope is gentle)
        double[] smoothed = adaptiveSmoothing(singleFixed, d, SMOOTH_WINDOW_M, SLOPE_PRESERVE_THRESHOLD);

        // 5) Detect & fix wide plateaus (distance-aware), but only if safe (no crazy slopes created)
        double[] plateauFixed = fixPlateauSpikes(smoothed, d);

        // Build return list
        List<Double> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(plateauFixed[i]);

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
        return !Double.isNaN(v) && !Double.isInfinite(v) && v >= MIN_VALID_ELEVATION && v <= MAX_VALID_ELEVATION;
    }

    private static void replaceInvalidsByDistanceInterpolation(double[] e, double[] d) {
        int n = e.length;
        for (int i = 0; i < n; i++) {
            if (isValidElevation(e[i])) continue;

            // find nearest valid left
            int L = i - 1;
            while (L >= 0 && !isValidElevation(e[L])) L--;
            int R = i + 1;
            while (R < n && !isValidElevation(e[R])) R++;

            if (L >= 0 && R < n) {
                // linear interpolation by distance
                double t = (d[i] - d[L]) / (d[R] - d[L]);
                e[i] = e[L] * (1 - t) + e[R] * t;
            } else if (L >= 0) {
                e[i] = e[L];
            } else if (R < n) {
                e[i] = e[R];
            } else {
                e[i] = 0.0; // fallback very unlikely
            }
        }
    }

    private static double[] medianFilterByDistance(double[] e, double[] d, double windowM, double replaceIfDiffGT) {
        int n = e.length;
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            double centerDist = d[i];
            int start = i, end = i;
            while (start > 0 && (centerDist - d[start - 1]) <= windowM) start--;
            while (end < n - 1 && (d[end + 1] - centerDist) <= windowM) end++;

            List<Double> vals = new ArrayList<>();
            for (int k = start; k <= end; k++) vals.add(e[k]);
            Collections.sort(vals);
            double median = vals.get(vals.size() / 2);
            if (Math.abs(e[i] - median) > replaceIfDiffGT) out[i] = median;
            else out[i] = e[i];
        }
        return out;
    }

    private static double[] removeSinglePointSpikes(double[] e, double[] d) {
        int n = e.length;
        double[] out = e.clone();
        for (int i = 1; i < n - 1; i++) {
            double horiz1 = d[i] - d[i - 1];
            double horiz2 = d[i + 1] - d[i];
            if (horiz1 <= 0 || horiz2 <= 0) continue;

            if (horiz1 <= MAX_SPIKE_HORIZ_M && horiz2 <= MAX_SPIKE_HORIZ_M) {
                double jump1 = e[i] - e[i - 1];
                double jump2 = e[i + 1] - e[i];
                boolean large = Math.abs(jump1) > SINGLE_SPIKE_HEIGHT_M;
                boolean reverse = (jump1 * jump2 < 0);
                boolean cancel = Math.abs(jump1 + jump2) < (SINGLE_SPIKE_HEIGHT_M * 0.75);

                if (large && reverse && cancel) {
                    // distance-aware linear interpolation between i-1 and i+1
                    double distLeft = d[i - 1], distRight = d[i + 1], distCurr = d[i];
                    double t = (distCurr - distLeft) / (distRight - distLeft);
                    out[i] = e[i - 1] * (1 - t) + e[i + 1] * t;
                }
            }
        }
        return out;
    }

    private static double[] adaptiveSmoothing(double[] e, double[] d, double windowM, double slopePreserveThreshold) {
        int n = e.length;
        double[] out = e.clone();

        for (int i = 0; i < n; i++) {
            double center = d[i];
            // find left/right indices that are approx -windowM, +windowM
            int L = i, R = i;
            while (L > 0 && (center - d[L - 1]) <= windowM) L--;
            while (R < n - 1 && (d[R + 1] - center) <= windowM) R++;

            if (L == i || R == i) continue; // no enough neighbours

            double leftElev = e[L];
            double rightElev = e[R];
            double horiz = d[R] - d[L];
            if (horiz <= 0) continue;

            double slopeLR = Math.abs(rightElev - leftElev) / horiz; // meters per meter

            if (slopeLR < slopePreserveThreshold) {
                // perform weighted average in window (triangular weights)
                double sum = 0.0, wsum = 0.0;
                for (int k = L; k <= R; k++) {
                    double w = 1.0 - (Math.abs(d[k] - center) / (windowM + 1e-9));
                    if (w < 0) w = 0;
                    sum += e[k] * w;
                    wsum += w;
                }
                if (wsum > 0) {
                    double smoothVal = sum / wsum;
                    // blend conservatively: keep half original to avoid over-smoothing
                    out[i] = 0.5 * e[i] + 0.5 * smoothVal;
                }
            }
            // else: skip smoothing to preserve steep slope
        }

        return out;
    }

    /**
     * Find wide plateau spikes: pattern up -> flat -> down close to start elev.
     * Uses physical distance and rejects flattening if it would create an impossibly steep ramp.
     */
    private static double[] fixPlateauSpikes(double[] e, double[] d) {
        int n = e.length;
        double[] out = e.clone();

        for (int i = 1; i < n - 2; i++) {
            double startElev = out[i - 1];
            double currElev = out[i];
            double jump = currElev - startElev;

            if (Math.abs(jump) < PLATEAU_JUMP_THRESHOLD_M) continue;

            // look for plateau region that stays near currElev
            int j = i;
            while (j < n - 1
                    && Math.abs(out[j] - currElev) <= PLATEAU_FLAT_TOLERANCE_M
                    && (d[j] - d[i]) <= MAX_PLATEAU_DISTANCE_M) {
                j++;
            }

            if (j >= n) continue;

            double afterElev = out[j]; // first sample after plateau-like flat
            if (Math.abs(afterElev - startElev) > PLATEAU_RETURN_TOLERANCE_M) {
                // didn't return near start elevation — not a plateau spike
                continue;
            }

            double startDist = d[i - 1];
            double endDist = d[j];
            double horiz = endDist - startDist;
            if (horiz < MIN_FLATTEN_HORIZ_M) continue; // avoid tiny horizontals

            // ensure flattening won't create too steep a slope
            double potentialSlope = Math.abs(afterElev - startElev) / horiz;
            if (potentialSlope > MAX_SLOPE_FOR_FLATTEN) {
                // too steep if flattened — skip
                continue;
            }

            // safe to flatten: interpolate linearly between startElev and afterElev for indices i..j-1
            for (int k = i; k < j; k++) {
                double t = (d[k] - startDist) / (horiz);
                out[k] = startElev * (1 - t) + afterElev * t;
            }

            // skip processed block
            i = j;
        }

        return out;
    }
}
