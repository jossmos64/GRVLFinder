package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.MotionEvent;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Enhanced elevation profile with Strava/Garmin/Komoot-style smooth curves
 * and road quality color coding beneath the profile
 */
public class ElevationGraphView extends View {
    private static final String TAG = "ElevationGraphView";

    private List<Double> elevationPoints = new ArrayList<>();
    private List<Double> distancePoints = new ArrayList<>();
    private List<Integer> roadQualityColors = new ArrayList<>();
    private double minElevation = 0;
    private double maxElevation = 0;
    private double totalDistance = 0;

    private Paint graphPaint;
    private Paint fillPaint;
    private Paint gridPaint;
    private Paint textPaint;
    private Paint backgroundPaint;
    private Paint currentPointPaint;
    private Paint qualityPaint;

    private int currentPointIndex = -1;
    private boolean hasData = false;

    private List<PolylineResult> lastResults = null;

    private boolean enableTouch = true;
    private float touchX = -1;
    private float touchY = -1;

    public ElevationGraphView(Context context) {
        super(context);
        init();
    }

    public ElevationGraphView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        graphPaint = new Paint();
        graphPaint.setColor(Color.parseColor("#2196F3"));
        graphPaint.setStrokeWidth(3f);
        graphPaint.setStyle(Paint.Style.STROKE);
        graphPaint.setAntiAlias(true);

        fillPaint = new Paint();
        fillPaint.setColor(Color.parseColor("#402196F3"));
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setAntiAlias(true);

        gridPaint = new Paint();
        gridPaint.setColor(Color.parseColor("#E0E0E0"));
        gridPaint.setStrokeWidth(1f);
        gridPaint.setStyle(Paint.Style.STROKE);

        textPaint = new Paint();
        textPaint.setColor(Color.parseColor("#666666"));
        textPaint.setTextSize(24f);
        textPaint.setAntiAlias(true);

        backgroundPaint = new Paint();
        backgroundPaint.setColor(Color.WHITE);
        backgroundPaint.setStyle(Paint.Style.FILL);

        currentPointPaint = new Paint();
        currentPointPaint.setColor(Color.parseColor("#FF5722"));
        currentPointPaint.setStyle(Paint.Style.FILL);
        currentPointPaint.setAntiAlias(true);

        qualityPaint = new Paint();
        qualityPaint.setStyle(Paint.Style.FILL);
        qualityPaint.setAntiAlias(true);
    }

    /**
     * Update route with road quality information
     */
    public void updateRoute(List<GeoPoint> routePoints, List<PolylineResult> roadResults) {
        this.lastResults = roadResults;
        updateRoute(routePoints);
    }

    /**
     * Update the elevation graph with new route data
     */
    public void updateRoute(List<GeoPoint> routePoints) {
        if (routePoints == null || routePoints.size() < 2) {
            clearData();
            return;
        }

        // Calculate elevations & cumulative distance
        List<Double> rawElev = new ArrayList<>();
        List<Double> distMeters = new ArrayList<>();
        double accumulated = 0.0;

        GeoPoint first = routePoints.get(0);
        rawElev.add(first.getAltitude());
        distMeters.add(0.0);

        for (int i = 1; i < routePoints.size(); i++) {
            GeoPoint prev = routePoints.get(i - 1);
            GeoPoint curr = routePoints.get(i);
            double seg = prev.distanceToAsDouble(curr);
            accumulated += seg;
            distMeters.add(accumulated);
            rawElev.add(curr.getAltitude());
        }

        // Clean elevations
        List<Double> cleaned = ElevationCleanerAdvanced.clean(rawElev, distMeters);
        if (cleaned == null || cleaned.isEmpty()) cleaned = rawElev;

        // Ultra-fine resampling for Strava-like smoothness
        List<Double> smoothDist = new ArrayList<>();
        List<Double> smoothElev = new ArrayList<>();
        double step = 3.0; // Very fine resolution (3 meters)

        smoothDist.add(distMeters.get(0));
        smoothElev.add(cleaned.get(0));

        int idx = 0;
        double total = distMeters.get(distMeters.size() - 1);

        for (double d = step; d < total; d += step) {
            while (idx < distMeters.size() - 1 && distMeters.get(idx + 1) < d) idx++;
            double d1 = distMeters.get(idx);
            double d2 = distMeters.get(idx + 1);
            double e1 = cleaned.get(idx);
            double e2 = cleaned.get(idx + 1);
            double ratio = (d - d1) / (d2 - d1);
            double interp = e1 + ratio * (e2 - e1);
            smoothDist.add(d);
            smoothElev.add(interp);
        }

        smoothDist.add(total);
        smoothElev.add(cleaned.get(cleaned.size() - 1));

        // Build road quality color segments (much lighter - only sample at key points)
        roadQualityColors.clear();
        if (lastResults != null && !lastResults.isEmpty()) {
            buildOptimizedColorSegments(routePoints, smoothDist);
        }

        // Update data for drawing
        distancePoints.clear();
        elevationPoints.clear();
        for (int i = 0; i < smoothDist.size(); i++) {
            distancePoints.add(smoothDist.get(i) / 1000.0); // Convert to km
            elevationPoints.add(smoothElev.get(i));
        }

        totalDistance = smoothDist.get(smoothDist.size() - 1) / 1000.0;

        // Min/max elevation with padding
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
            hasData = true;
        }

        invalidate();
    }

    /**
     * Optimized color segment builder - only samples at strategic points
     */
    private void buildOptimizedColorSegments(List<GeoPoint> routePoints, List<Double> smoothDist) {
        // Instead of checking every point, build color segments by sampling every ~50 meters
        List<ColorSegment> segments = new ArrayList<>();

        double sampleInterval = 50.0; // Sample every 50 meters
        double totalDist = smoothDist.get(smoothDist.size() - 1);

        for (double d = 0; d <= totalDist; d += sampleInterval) {
            GeoPoint point = getPointAtDistance(routePoints, d);
            int color = getRoadQualityColorForPoint(point);
            segments.add(new ColorSegment(d, color));
        }

        // Add final point
        GeoPoint lastPoint = routePoints.get(routePoints.size() - 1);
        segments.add(new ColorSegment(totalDist, getRoadQualityColorForPoint(lastPoint)));

        // Now interpolate colors for smooth points
        for (int i = 0; i < smoothDist.size(); i++) {
            double dist = smoothDist.get(i);
            int color = getColorForDistance(segments, dist);
            roadQualityColors.add(color);
        }
    }

    /**
     * Get point at specific distance along route
     */
    private GeoPoint getPointAtDistance(List<GeoPoint> routePoints, double targetDistance) {
        double accumulated = 0.0;

        for (int i = 1; i < routePoints.size(); i++) {
            GeoPoint prev = routePoints.get(i - 1);
            GeoPoint curr = routePoints.get(i);
            double segDist = prev.distanceToAsDouble(curr);

            if (accumulated + segDist >= targetDistance) {
                double ratio = (targetDistance - accumulated) / segDist;
                double lat = prev.getLatitude() + ratio * (curr.getLatitude() - prev.getLatitude());
                double lon = prev.getLongitude() + ratio * (curr.getLongitude() - prev.getLongitude());
                return new GeoPoint(lat, lon);
            }

            accumulated += segDist;
        }

        return routePoints.get(routePoints.size() - 1);
    }

    /**
     * Get color from segments at specific distance
     */
    private int getColorForDistance(List<ColorSegment> segments, double distance) {
        for (int i = 0; i < segments.size() - 1; i++) {
            if (distance >= segments.get(i).distance && distance <= segments.get(i + 1).distance) {
                return segments.get(i).color;
            }
        }
        return segments.get(segments.size() - 1).color;
    }

    /**
     * Simplified road quality check - uses cached nearest road lookup
     */
    private int getRoadQualityColorForPoint(GeoPoint point) {
        if (lastResults == null || lastResults.isEmpty()) {
            return Color.parseColor("#CCCCCC");
        }

        double minDist = Double.MAX_VALUE;
        int bestScore = -1;

        // Only check the first 100 roads or all if less (performance optimization)
        int roadsToCheck = Math.min(100, lastResults.size());

        for (int i = 0; i < roadsToCheck; i++) {
            PolylineResult road = lastResults.get(i);
            List<GeoPoint> roadPoints = road.getPoints();

            // Only sample every 5th point of the road (further optimization)
            for (int j = 0; j < roadPoints.size(); j += 5) {
                double dist = point.distanceToAsDouble(roadPoints.get(j));
                if (dist < minDist && dist < 100.0) {
                    minDist = dist;
                    bestScore = road.getScore();
                }
            }
        }

        return getColorFromScore(bestScore);
    }

    /**
     * Convert score to color
     */
    private int getColorFromScore(int score) {
        if (score >= 20) {
            return Color.parseColor("#228B22"); // Green
        } else if (score >= 10) {
            return Color.parseColor("#FFA500"); // Orange
        } else if (score >= 0) {
            return Color.parseColor("#DC143C"); // Red
        } else {
            return Color.parseColor("#999999"); // Gray
        }
    }

    /**
     * Helper class for color segments
     */
    private static class ColorSegment {
        double distance;
        int color;

        ColorSegment(double distance, int color) {
            this.distance = distance;
            this.color = color;
        }
    }

    public void setCurrentPoint(int index) {
        this.currentPointIndex = index;
        invalidate();
    }

    public void clearData() {
        elevationPoints.clear();
        distancePoints.clear();
        roadQualityColors.clear();
        hasData = false;
        currentPointIndex = -1;
        lastResults = null;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();

        canvas.drawRect(0, 0, width, height, backgroundPaint);

        if (!hasData || elevationPoints.size() < 2) {
            String message = "Draw a route to see elevation profile";
            float textWidth = textPaint.measureText(message);
            canvas.drawText(message, (width - textWidth) / 2, height / 2, textPaint);
            return;
        }

        float padding = 60f;
        float graphLeft = padding + 40f;
        float graphRight = width - padding;
        float graphTop = padding;
        float graphBottom = height - padding * 1.8f;
        float graphWidth = graphRight - graphLeft;
        float graphHeight = graphBottom - graphTop;

        // Draw grid and labels
        drawGrid(canvas, graphLeft, graphRight, graphTop, graphBottom);
        drawElevationLabels(canvas, graphLeft, graphTop, graphBottom, graphHeight);
        drawDistanceLabels(canvas, graphLeft, graphRight, graphBottom);

        double elevationRange = Math.max(1.0, maxElevation - minElevation);

        // Draw color-coded quality segments UNDER the elevation profile
        drawQualitySegments(canvas, graphLeft, graphBottom, graphWidth, graphHeight, elevationRange);

        // Draw smooth elevation path with cubic Bezier curves (Strava-style)
        drawSmoothElevationPath(canvas, graphLeft, graphRight, graphBottom, graphWidth, graphHeight, elevationRange);

        // Draw current point indicator
        if (currentPointIndex >= 0 && currentPointIndex < elevationPoints.size()) {
            double dist = distancePoints.get(currentPointIndex);
            double elev = elevationPoints.get(currentPointIndex);

            float x = graphLeft + (float)(dist / totalDistance) * graphWidth;
            float y = graphBottom - (float)((elev - minElevation) / elevationRange) * graphHeight;

            // Outer circle
            currentPointPaint.setColor(Color.parseColor("#FF5722"));
            canvas.drawCircle(x, y, 10f, currentPointPaint);

            // Inner white circle
            currentPointPaint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, 6f, currentPointPaint);
        }

        // Draw statistics and legend
        drawStatistics(canvas, width, graphTop);
        drawQualityLegend(canvas, width, graphBottom);
    }

    /**
     * Draw ultra-smooth elevation path using cubic Bezier interpolation
     */
    private void drawSmoothElevationPath(Canvas canvas, float graphLeft, float graphRight, float graphBottom,
                                         float graphWidth, float graphHeight, double elevationRange) {
        Path elevationPath = new Path();
        Path fillPath = new Path();

        // Calculate all screen coordinates first
        float[] xCoords = new float[elevationPoints.size()];
        float[] yCoords = new float[elevationPoints.size()];

        for (int i = 0; i < elevationPoints.size(); i++) {
            double dist = distancePoints.get(i);
            double elev = elevationPoints.get(i);

            xCoords[i] = graphLeft + (float)(dist / totalDistance) * graphWidth;
            yCoords[i] = graphBottom - (float)((elev - minElevation) / elevationRange) * graphHeight;
        }

        // Start paths
        elevationPath.moveTo(xCoords[0], yCoords[0]);
        fillPath.moveTo(xCoords[0], graphBottom);
        fillPath.lineTo(xCoords[0], yCoords[0]);

        // Draw smooth curves using Catmull-Rom spline control points
        for (int i = 0; i < elevationPoints.size() - 1; i++) {
            float x1 = xCoords[i];
            float y1 = yCoords[i];
            float x2 = xCoords[i + 1];
            float y2 = yCoords[i + 1];

            // Calculate control points for smooth cubic Bezier curve
            float tension = 0.4f; // Smoothing factor (0.3-0.5 works well)

            // Control point 1: extend from current point
            float cp1x = x1 + (x2 - x1) * tension;
            float cp1y = y1;

            // Control point 2: approach next point
            float cp2x = x2 - (x2 - x1) * tension;
            float cp2y = y2;

            // For more advanced smoothing, consider neighboring points
            if (i > 0 && i < elevationPoints.size() - 2) {
                float x0 = xCoords[i - 1];
                float y0 = yCoords[i - 1];
                float x3 = xCoords[i + 2];
                float y3 = yCoords[i + 2];

                // Catmull-Rom tangent calculation
                float m1y = (y2 - y0) / (x2 - x0);
                float m2y = (y3 - y1) / (x3 - x1);

                cp1y = y1 + m1y * (x2 - x1) * tension;
                cp2y = y2 - m2y * (x2 - x1) * tension;
            }

            elevationPath.cubicTo(cp1x, cp1y, cp2x, cp2y, x2, y2);
            fillPath.cubicTo(cp1x, cp1y, cp2x, cp2y, x2, y2);
        }

        fillPath.lineTo(xCoords[xCoords.length - 1], graphBottom);
        fillPath.close();

        // Draw fill with gradient
        fillPaint.setShader(new LinearGradient(
                0, graphBottom - graphHeight,
                0, graphBottom,
                Color.parseColor("#502196F3"),
                Color.parseColor("#102196F3"),
                Shader.TileMode.CLAMP
        ));
        canvas.drawPath(fillPath, fillPaint);
        fillPaint.setShader(null);

        // Draw elevation line
        graphPaint.setColor(Color.parseColor("#1976D2"));
        graphPaint.setStrokeWidth(3.5f);
        graphPaint.setAntiAlias(true);
        canvas.drawPath(elevationPath, graphPaint);
    }

    /**
     * Draw color-coded quality segments beneath the elevation profile
     */
    private void drawQualitySegments(Canvas canvas, float graphLeft, float graphBottom,
                                     float graphWidth, float graphHeight, double elevationRange) {
        if (roadQualityColors.isEmpty()) return;

        for (int i = 0; i < elevationPoints.size() - 1; i++) {
            double distStart = distancePoints.get(i);
            double distEnd = distancePoints.get(i + 1);
            double elevStart = elevationPoints.get(i);
            double elevEnd = elevationPoints.get(i + 1);

            float x1 = graphLeft + (float)(distStart / totalDistance) * graphWidth;
            float x2 = graphLeft + (float)(distEnd / totalDistance) * graphWidth;
            float y1 = graphBottom - (float)((elevStart - minElevation) / elevationRange) * graphHeight;
            float y2 = graphBottom - (float)((elevEnd - minElevation) / elevationRange) * graphHeight;

            // Draw colored segment under the elevation line
            qualityPaint.setColor(roadQualityColors.get(i));
            qualityPaint.setAlpha(100); // Semi-transparent

            Path segmentPath = new Path();
            segmentPath.moveTo(x1, graphBottom);
            segmentPath.lineTo(x1, y1);
            segmentPath.lineTo(x2, y2);
            segmentPath.lineTo(x2, graphBottom);
            segmentPath.close();

            canvas.drawPath(segmentPath, qualityPaint);
        }
    }

    /**
     * Draw legend showing road quality colors
     */
    private void drawQualityLegend(Canvas canvas, int width, float bottom) {
        if (roadQualityColors.isEmpty()) return;

        textPaint.setTextSize(16f);
        textPaint.setColor(Color.parseColor("#666666"));

        float legendY = bottom + 45f;
        float centerX = width / 2f;

        String[] labels = {"Excellent", "Decent", "Poor", "Unknown"};
        int[] colors = {
                Color.parseColor("#228B22"),
                Color.parseColor("#FFA500"),
                Color.parseColor("#DC143C"),
                Color.parseColor("#999999")
        };

        float itemWidth = 110f;
        float startX = centerX - (labels.length * itemWidth) / 2f;

        for (int i = 0; i < labels.length; i++) {
            float x = startX + i * itemWidth;

            // Draw color box
            qualityPaint.setColor(colors[i]);
            qualityPaint.setAlpha(220);
            canvas.drawRect(x, legendY - 10f, x + 25f, legendY + 10f, qualityPaint);

            // Draw label
            canvas.drawText(labels[i], x + 30f, legendY + 5f, textPaint);
        }
    }

    private void drawGrid(Canvas canvas, float left, float right, float top, float bottom) {
        // Horizontal lines
        for (int i = 0; i <= 3; i++) {
            float y = top + (bottom - top) * i / 3f;
            canvas.drawLine(left, y, right, y, gridPaint);
        }

        // Vertical lines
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

            float y = top + height * i / 3f + 7f;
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

        canvas.drawText("km", right + 5f, bottom + 30f, textPaint);
    }

    private void drawStatistics(Canvas canvas, int width, float top) {
        if (!hasData) return;

        textPaint.setTextSize(22f);
        textPaint.setColor(Color.parseColor("#333333"));

        double[] gainLoss = ElevationCleanerAdvanced.computeGainLoss(elevationPoints);
        double elevationGain = gainLoss[0];
        double elevationLoss = gainLoss[1];

        String statsText = String.format(Locale.US,
                "â†— %.0fm  â†˜ %.0fm  Max: %.0fm  Min: %.0fm",
                elevationGain, elevationLoss, maxElevation, minElevation);

        float textWidth = textPaint.measureText(statsText);
        canvas.drawText(statsText, (width - textWidth) / 2, top - 15f, textPaint);
    }

    public ElevationStats getStats() {
        if (!hasData) return null;

        double[] gainLoss = ElevationCleanerAdvanced.computeGainLoss(elevationPoints);
        return new ElevationStats(gainLoss[0], gainLoss[1], maxElevation, minElevation);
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

    public void setTouchEnabled(boolean enabled) {
        this.enableTouch = enabled;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!enableTouch || !hasData) {
            return super.onTouchEvent(event);
        }

        float x = event.getX();
        float y = event.getY();

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                touchX = x;
                touchY = y;
                updateTouchPoint();
                invalidate();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touchX = -1;
                touchY = -1;
                invalidate();
                return true;
        }

        return super.onTouchEvent(event);
    }

    private void updateTouchPoint() {
        int width = getWidth();
        float padding = 60f;
        float graphLeft = padding + 40f;
        float graphRight = width - padding;
        float graphWidth = graphRight - graphLeft;

        if (touchX < graphLeft || touchX > graphRight) {
            return;
        }

        // Calculate which point is closest to touch
        float normalizedX = (touchX - graphLeft) / graphWidth;
        double touchDistance = normalizedX * totalDistance;

        // Find closest data point
        int closestIndex = 0;
        double minDiff = Double.MAX_VALUE;

        for (int i = 0; i < distancePoints.size(); i++) {
            double diff = Math.abs(distancePoints.get(i) - touchDistance);
            if (diff < minDiff) {
                minDiff = diff;
                closestIndex = i;
            }
        }

        setCurrentPoint(closestIndex);
    }
}