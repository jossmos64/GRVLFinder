package be.kuleuven.gt.grvlfinder;

import java.util.ArrayList;
import java.util.Arrays;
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

        // na plateauFixed is berekend:
        double[] finalFixed = punishAbsurdChanges(plateauFixed, d);

// bouw en return lijst uit finalFixed (zoals eerder)
        List<Double> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(finalFixed[i]);
        return out;

    }

    /**
     * Final pass that punishes any absurd local height jumps:
     * - fixes edge spikes (first/last),
     * - fixes single-point or short spikes missed earlier,
     * - smooths a brutal jump between end and start by blending ends.
     */
    private static double[] punishAbsurdChanges(double[] e, double[] d) {
        int n = e.length;
        double[] out = e.clone();

        if (n < 3) return out;

        // conservative thresholds (can tune)
        double maxJump = SINGLE_SPIKE_HEIGHT_M;         // 12m by default
        double cancelFactor = 0.75;                     // used to detect canceling jumps
        int blendCount = Math.max(3, n / 50);          // number of points to blend at ends if needed

        // 1) Fix interior points: if a point is an outlier relative to immediate neighbors, interpolate
        for (int i = 1; i < n - 1; i++) {
            double left = out[i - 1];
            double curr = out[i];
            double right = out[i + 1];

            double jumpL = curr - left;
            double jumpR = right - curr;

            // case A: classic single-point spike (large up then large down or vice versa) -> interpolate
            if (Math.abs(jumpL) > maxJump && Math.abs(jumpR) > maxJump) {
                if (jumpL * jumpR < 0 && Math.abs(jumpL + jumpR) < (maxJump * cancelFactor)) {
                    // interpolate by distance
                    // use linear interpolation between neighbours by distance (if distances available)
                    out[i] = (left + right) / 2.0;
                    continue;
                }
            }

            // case B: curr deviates strongly from median of small neighborhood -> replace by median
            // build tiny window of up to 2 neighbors each side if available
            int s = Math.max(0, i - 2);
            int t = Math.min(n - 1, i + 2);
            List<Double> vals = new ArrayList<>();
            for (int k = s; k <= t; k++) vals.add(out[k]);
            Collections.sort(vals);
            double median = vals.get(vals.size() / 2);
            if (Math.abs(curr - median) > maxJump) {
                out[i] = median;
            }
        }

        // 2) Fix first and last if they are absurd compared to neighbours
        if (Math.abs(out[0] - out[1]) > maxJump) {
            // Use median of first small window or simply set equal to next point
            double medianStart = out[1];
            if (n > 2) {
                // median of first three points
                double[] firstThree = new double[]{out[0], out[1], out[2]};
                Arrays.sort(firstThree);
                medianStart = firstThree[1];
            }
            out[0] = medianStart;
        }

        if (Math.abs(out[n - 1] - out[n - 2]) > maxJump) {
            double medianEnd = out[n - 2];
            if (n > 2) {
                double[] lastThree = new double[]{out[n - 3], out[n - 2], out[n - 1]};
                Arrays.sort(lastThree);
                medianEnd = lastThree[1];
            }
            out[n - 1] = medianEnd;
        }

        // 3) Fix brutal jump between end and start (wrap-around) regardless of loop-ness
        double wrapJump = Math.abs(out[n - 1] - out[0]);
        if (wrapJump > maxJump) {
            // blend last blendCount points with first blendCount points linearly
            int bc = Math.min(blendCount, n / 4); // never blend too many points
            for (int i = 0; i < bc; i++) {
                double alpha = (double)(i + 1) / (bc + 1); // increases from small -> almost 1
                int idxStart = i;
                int idxEnd = n - bc + i;
                double startVal = out[idxStart];
                double endVal = out[idxEnd];

                // target is a linear mix towards the neighbor so that end and start meet smoothly
                double mixedStart = (1 - alpha) * startVal + alpha * endVal;
                double mixedEnd = (1 - alpha) * endVal + alpha * startVal;

                out[idxStart] = mixedStart;
                out[idxEnd] = mixedEnd;
            }
        }

        // 4) final sweep: clamp any remaining absurd adjacent jumps by local interpolation
        for (int i = 1; i < n; i++) {
            double prev = out[i - 1];
            double curr = out[i];
            if (Double.isNaN(curr) || Double.isInfinite(curr)) continue;
            if (Math.abs(curr - prev) > maxJump * 2) {
                // large stubborn jump -> interpolate across a tiny window
                if (i < n - 1) {
                    out[i] = (prev + out[i + 1]) / 2.0;
                } else {
                    out[i] = prev;
                }
            }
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

    private static double[] fixPlateauSpikes(double[] e, double[] d) {
        int n = e.length;
        double[] out = e.clone();

        int i = 1;
        while (i < n - 3) {
            double startElev = out[i - 1];
            double currElev = out[i];
            double jumpUp = currElev - startElev;

            // Only consider if there's a noticeable jump (up or down)
            if (Math.abs(jumpUp) < PLATEAU_JUMP_THRESHOLD_M)
            { i++; continue; }

            // Look ahead for a region that stays relatively flat compared to current level
            int j = i + 1;
            double plateauRef = currElev;
            while (j < n - 1) {
                double horiz = d[j] - d[i];
                if (horiz > MAX_PLATEAU_DISTANCE_M) break;
                if (Math.abs(out[j] - plateauRef) > PLATEAU_FLAT_TOLERANCE_M * 1.5) break; // a bit more tolerant
                j++;
            }

            if (j >= n - 1) break;

            double endElev = out[j];
            double totalHoriz = d[j] - d[i - 1];
            if (totalHoriz < MIN_FLATTEN_HORIZ_M) { i++; continue; }

            // check if it roughly returns near the original baseline
            double returnDiff = endElev - startElev;
            if (Math.abs(returnDiff) > PLATEAU_RETURN_TOLERANCE_M * 1.5) {
                // Not a symmetric plateau, maybe a real climb
                i++;
                continue;
            }

            // Check slope if flattened (avoid crazy ramps)
            double potentialSlope = Math.abs(returnDiff) / totalHoriz;
            if (potentialSlope > MAX_SLOPE_FOR_FLATTEN * 1.2) {
                i++;
                continue;
            }

            //Flatten plateau region smoothly between start and end
            for (int k = i; k <= j; k++) {
                double t = (d[k] - d[i - 1]) / totalHoriz;
                out[k] = startElev * (1 - t) + endElev * t;
            }

            //jump to the end of this plateau
            i = j + 1;
        }

        return out;
    }

}
