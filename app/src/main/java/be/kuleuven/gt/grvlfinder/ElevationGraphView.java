package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Custom view that displays an elevation profile graph for a route
 */
public class ElevationGraphView extends View {
    private static final String TAG = "ElevationGraphView";

    private List<Double> elevationPoints = new ArrayList<>();
    private List<Double> distancePoints = new ArrayList<>();
    private double minElevation = 0;
    private double maxElevation = 0;
    private double totalDistance = 0;

    private Paint graphPaint;
    private Paint fillPaint;
    private Paint gridPaint;
    private Paint textPaint;
    private Paint backgroundPaint;
    private Paint currentPointPaint;

    private int currentPointIndex = -1;
    private boolean hasData = false;

    public ElevationGraphView(Context context) {
        super(context);
        init();
    }

    public ElevationGraphView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        // Graph line paint
        graphPaint = new Paint();
        graphPaint.setColor(Color.parseColor("#2196F3"));
        graphPaint.setStrokeWidth(3f);
        graphPaint.setStyle(Paint.Style.STROKE);
        graphPaint.setAntiAlias(true);

        // Fill under graph
        fillPaint = new Paint();
        fillPaint.setColor(Color.parseColor("#402196F3"));
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setAntiAlias(true);

        // Grid lines
        gridPaint = new Paint();
        gridPaint.setColor(Color.parseColor("#E0E0E0"));
        gridPaint.setStrokeWidth(1f);
        gridPaint.setStyle(Paint.Style.STROKE);

        // Text labels
        textPaint = new Paint();
        textPaint.setColor(Color.parseColor("#666666"));
        textPaint.setTextSize(24f);
        textPaint.setAntiAlias(true);

        // Background
        backgroundPaint = new Paint();
        backgroundPaint.setColor(Color.WHITE);
        backgroundPaint.setStyle(Paint.Style.FILL);

        // Current point indicator
        currentPointPaint = new Paint();
        currentPointPaint.setColor(Color.parseColor("#FF5722"));
        currentPointPaint.setStyle(Paint.Style.FILL);
        currentPointPaint.setAntiAlias(true);
    }

    /**
     * Update the elevation graph with new route data
     */
    public void updateRoute(List<GeoPoint> routePoints) {
        if (routePoints == null || routePoints.size() < 2) {
            clearData();
            return;
        }

        // --- bereken elevations & absolute cumulative distances (in meters) ---
        List<Double> rawElev = new ArrayList<>();
        List<Double> distMeters = new ArrayList<>();

        double accumulatedMeters = 0.0;
        GeoPoint firstPoint = routePoints.get(0);
        rawElev.add(firstPoint.getAltitude());
        distMeters.add(0.0);

        for (int i = 1; i < routePoints.size(); i++) {
            GeoPoint prev = routePoints.get(i - 1);
            GeoPoint curr = routePoints.get(i);
            double seg = prev.distanceToAsDouble(curr); // meters
            accumulatedMeters += seg;
            distMeters.add(accumulatedMeters);
            rawElev.add(curr.getAltitude());
        }

        // --- clean elevations (distance-aware) ---
        List<Double> cleanedElev = ElevationCleanerAdvanced.clean(rawElev, distMeters);

        // --- convert distances to km for drawing API (your existing code expects km) ---
        distancePoints.clear();
        for (double dm : distMeters) distancePoints.add(dm / 1000.0);

        // replace elevationPoints with cleaned data
        elevationPoints.clear();
        elevationPoints.addAll(cleanedElev);

        // recompute min/max, totalDistance etc.
        double minE = Double.MAX_VALUE, maxE = Double.MIN_VALUE;
        for (Double ev : elevationPoints) {
            if (ev == null || Double.isNaN(ev)) continue;
            minE = Math.min(minE, ev);
            maxE = Math.max(maxE, ev);
        }
        if (minE == Double.MAX_VALUE || maxE == Double.MIN_VALUE) {
            hasData = false;
        } else {
            double range = Math.max(10.0, maxE - minE);
            minElevation = minE - range * 0.1;
            maxElevation = maxE + range * 0.1;
            totalDistance = accumulatedMeters / 1000.0;
            hasData = true;
        }

        invalidate();
    }


    /**
     * Highlight a specific point on the graph
     */
    public void setCurrentPoint(int index) {
        this.currentPointIndex = index;
        invalidate();
    }

    /**
     * Clear all data
     */
    public void clearData() {
        elevationPoints.clear();
        distancePoints.clear();
        hasData = false;
        currentPointIndex = -1;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();

        // Draw background
        canvas.drawRect(0, 0, width, height, backgroundPaint);

        if (!hasData || elevationPoints.size() < 2) {
            // Draw "No elevation data" message
            String message = "Draw a route to see elevation profile";
            float textWidth = textPaint.measureText(message);
            canvas.drawText(message,
                    (width - textWidth) / 2,
                    height / 2,
                    textPaint);
            return;
        }

        // Define graph area (leave space for labels)
        float padding = 40f;
        float graphLeft = padding + 30f;
        float graphRight = width - padding;
        float graphTop = padding;
        float graphBottom = height - padding - 20f;
        float graphWidth = graphRight - graphLeft;
        float graphHeight = graphBottom - graphTop;

        // Draw grid lines
        drawGrid(canvas, graphLeft, graphRight, graphTop, graphBottom);

        // Draw elevation labels
        drawElevationLabels(canvas, graphLeft, graphTop, graphBottom, graphHeight);

        // Draw distance labels
        drawDistanceLabels(canvas, graphLeft, graphRight, graphBottom);

        // Draw elevation profile
        Path elevationPath = new Path();
        Path fillPath = new Path();

        boolean firstPoint = true;

        for (int i = 0; i < elevationPoints.size(); i++) {
            double distance = distancePoints.get(i);
            double elevation = elevationPoints.get(i);

            float x = graphLeft + (float)(distance / totalDistance) * graphWidth;
            float y = graphBottom - (float)((elevation - minElevation) / (maxElevation - minElevation)) * graphHeight;

            if (firstPoint) {
                elevationPath.moveTo(x, y);
                fillPath.moveTo(x, graphBottom);
                fillPath.lineTo(x, y);
                firstPoint = false;
            } else {
                elevationPath.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
        }

        // Close fill path
        fillPath.lineTo(graphRight, graphBottom);
        fillPath.close();

        // Draw fill and line
        canvas.drawPath(fillPath, fillPaint);
        canvas.drawPath(elevationPath, graphPaint);

        // Draw current point indicator
        if (currentPointIndex >= 0 && currentPointIndex < elevationPoints.size()) {
            double distance = distancePoints.get(currentPointIndex);
            double elevation = elevationPoints.get(currentPointIndex);

            float x = graphLeft + (float)(distance / totalDistance) * graphWidth;
            float y = graphBottom - (float)((elevation - minElevation) / (maxElevation - minElevation)) * graphHeight;

            canvas.drawCircle(x, y, 6f, currentPointPaint);
        }

        // Draw statistics
        drawStatistics(canvas, width, graphTop);
    }

    private void drawGrid(Canvas canvas, float left, float right, float top, float bottom) {
        // Horizontal grid lines (3 lines)
        for (int i = 0; i <= 3; i++) {
            float y = top + (bottom - top) * i / 3f;
            canvas.drawLine(left, y, right, y, gridPaint);
        }

        // Vertical grid lines (4 lines)
        for (int i = 0; i <= 4; i++) {
            float x = left + (right - left) * i / 4f;
            canvas.drawLine(x, top, x, bottom, gridPaint);
        }
    }

    private void drawElevationLabels(Canvas canvas, float left, float top, float bottom, float height) {
        textPaint.setTextSize(20f);

        for (int i = 0; i <= 3; i++) {
            double elevation = minElevation + (maxElevation - minElevation) * (3 - i) / 3.0;
            String label = String.format(Locale.US, "%.0fm", elevation);

            float y = top + height * i / 3f + 7f; // Center vertically
            canvas.drawText(label, 5f, y, textPaint);
        }
    }

    private void drawDistanceLabels(Canvas canvas, float left, float right, float bottom) {
        textPaint.setTextSize(20f);

        for (int i = 0; i <= 4; i++) {
            double distance = totalDistance * i / 4.0;
            String label = String.format(Locale.US, "%.1f", distance);

            float x = left + (right - left) * i / 4f;
            float textWidth = textPaint.measureText(label);
            canvas.drawText(label, x - textWidth / 2, bottom + 30f, textPaint);
        }

        // Draw "km" label
        canvas.drawText("km", right + 5f, bottom + 30f, textPaint);
    }

    private void drawStatistics(Canvas canvas, int width, float top) {
        if (!hasData) return;

        textPaint.setTextSize(22f);
        textPaint.setColor(Color.parseColor("#333333"));

        // Calculate statistics
        double[] gainLoss = ElevationCleanerAdvanced.computeGainLoss(elevationPoints);
        double elevationGain = gainLoss[0];
        double elevationLoss = gainLoss[1];

        String statsText = String.format(Locale.US,
                "↗ %.0fm  ↘ %.0fm  Max: %.0fm  Min: %.0fm",
                elevationGain, elevationLoss, maxElevation, minElevation);

        float textWidth = textPaint.measureText(statsText);
        canvas.drawText(statsText, (width - textWidth) / 2, top - 15f, textPaint);
    }

    /**
     * Get elevation statistics for the current route
     */
    public ElevationStats getStats() {
        if (!hasData) return null;

        double elevationGain = 0;
        double elevationLoss = 0;

        for (int i = 1; i < elevationPoints.size(); i++) {
            double diff = elevationPoints.get(i) - elevationPoints.get(i - 1);
            if (diff > 0) {
                elevationGain += diff;
            } else {
                elevationLoss += Math.abs(diff);
            }
        }

        return new ElevationStats(elevationGain, elevationLoss, maxElevation, minElevation);
    }

    public static class ElevationStats {
        public final double elevationGain;
        public final double elevationLoss;
        public final double maxElevation;
        public final double minElevation;

        public ElevationStats(double gain, double loss, double max, double min) {
            this.elevationGain = gain;
            this.elevationLoss = loss;
            this.maxElevation = max;
            this.minElevation = min;
        }

        @Override
        public String toString() {
            return String.format(Locale.US,
                    "Gain: %.0fm, Loss: %.0fm, Max: %.0fm, Min: %.0fm",
                    elevationGain, elevationLoss, maxElevation, minElevation);
        }
    }
}