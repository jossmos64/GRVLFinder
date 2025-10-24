package be.kuleuven.gt.grvlfinder.gpx_analysis;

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
import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import be.kuleuven.gt.grvlfinder.elevation.ImprovedElevationProcessor;

public class PremiumElevationGraphView extends View {
    private static final String TAG = "PremiumElevationGraphView";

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
    private Paint touchIndicatorPaint;

    private int currentPointIndex = -1;
    private boolean hasData = false;
    private List<PolylineResult> lastResults = null;
    private boolean enableTouch = true;
    private float touchX = -1;
    private float touchY = -1;
    private boolean useSimplifiedRendering = false;

    // Bike type affects category → color mapping (reuse map UI colors)
    private be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager bikeTypeManager;

    // Lightweight spatial index for roads (bbox with small padding)
    private static class RoadBounds {
        PolylineResult road;
        double minLat, maxLat, minLon, maxLon;
    }
    private final java.util.List<RoadBounds> roadBoundsIndex = new java.util.ArrayList<>();

    public PremiumElevationGraphView(Context context) {
        super(context);
        init();
    }

    public PremiumElevationGraphView(Context context, AttributeSet attrs) {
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

        touchIndicatorPaint = new Paint();
        touchIndicatorPaint.setColor(Color.parseColor("#FF5722"));
        touchIndicatorPaint.setStyle(Paint.Style.FILL);
        touchIndicatorPaint.setAntiAlias(true);
        touchIndicatorPaint.setTextSize(28f);
    }

    public void updateRoute(List<GeoPoint> routePoints, List<PolylineResult> roadResults) {
        this.lastResults = roadResults;
        rebuildRoadBoundsIndex();
        updateRoute(routePoints);
    }

    public void updateRoute(List<GeoPoint> routePoints) {
        Log.d(TAG, "updateRoute called with " + (routePoints != null ? routePoints.size() : 0) + " points");

        if (routePoints == null || routePoints.size() < 2) {
            clearData();
            return;
        }

        // NEW: Simplify route first to reduce processing
        // The graph doesn't need every single point - 500-1000 points is plenty
        List<GeoPoint> simplified = routePoints;
        if (routePoints.size() > 1000) {
            // Use a fixed tolerance for graph display
            simplified = be.kuleuven.gt.grvlfinder.routing.utils.RouteSimplifier
                    .simplifyDouglasPeucker(routePoints, 15.0); // 15 meter tolerance
            Log.d(TAG, "Simplified for graph: " + routePoints.size() + " → " + simplified.size());
        }

        // Use improved elevation processor
        ImprovedElevationProcessor.ProcessedElevation processed =
                ImprovedElevationProcessor.processElevationData(simplified);

        if (processed == null) {
            clearData();
            return;
        }

        // Convert to lists for graph rendering
        List<Double> cleaned = new ArrayList<>();
        List<Double> distMeters = new ArrayList<>();

        for (int i = 0; i < processed.elevations.length; i++) {
            cleaned.add(processed.elevations[i]);
            distMeters.add(processed.distances[i]);
        }

        // Rest of your existing code for resampling and rendering...
        List<Double> smoothDist = new ArrayList<>();
        List<Double> smoothElev = new ArrayList<>();
        double step = 3.0;

        smoothDist.add(distMeters.get(0));
        smoothElev.add(cleaned.get(0));

        int idx = 0;
        double total = distMeters.get(distMeters.size() - 1);

        for (double d = step; d < total; d += step) {
            while (idx < distMeters.size() - 1 && distMeters.get(idx + 1) < d) idx++;
            if (idx >= distMeters.size() - 1) break;

            double d1 = distMeters.get(idx);
            double d2 = distMeters.get(idx + 1);
            double e1 = cleaned.get(idx);
            double e2 = cleaned.get(idx + 1);

            if (d2 - d1 > 0) {
                double ratio = (d - d1) / (d2 - d1);
                double interp = e1 + ratio * (e2 - e1);
                smoothDist.add(d);
                smoothElev.add(interp);
            }
        }

        smoothDist.add(total);
        smoothElev.add(cleaned.get(cleaned.size() - 1));

        roadQualityColors.clear();
        if (lastResults != null && !lastResults.isEmpty()) {
            buildOptimizedColorSegments(routePoints, smoothDist);
        }

        distancePoints.clear();
        elevationPoints.clear();
        for (int i = 0; i < smoothDist.size(); i++) {
            distancePoints.add(smoothDist.get(i) / 1000.0);
            elevationPoints.add(smoothElev.get(i));
        }

        totalDistance = smoothDist.get(smoothDist.size() - 1) / 1000.0;

        double minE = Double.MAX_VALUE, maxE = Double.MIN_VALUE;
        for (Double ev : elevationPoints) {
            if (ev == null || Double.isNaN(ev) || Double.isInfinite(ev)) continue;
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

    public void setBikeTypeManager(be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager manager) {
        this.bikeTypeManager = manager;
    }

    private void rebuildRoadBoundsIndex() {
        roadBoundsIndex.clear();
        if (lastResults == null || lastResults.isEmpty()) return;
        for (PolylineResult pr : lastResults) {
            List<GeoPoint> pts = pr.getPoints();
            if (pts == null || pts.isEmpty()) continue;
            double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
            double minLon = Double.MAX_VALUE, maxLon = -Double.MAX_VALUE;
            for (GeoPoint gp : pts) {
                double la = gp.getLatitude();
                double lo = gp.getLongitude();
                if (la < minLat) minLat = la;
                if (la > maxLat) maxLat = la;
                if (lo < minLon) minLon = lo;
                if (lo > maxLon) maxLon = lo;
            }
            // Pad ~100m in degrees
            double padLat = 100.0 / 111320.0;
            double padLon = 100.0 / (111320.0 * Math.cos(Math.toRadians((minLat + maxLat) / 2.0)) + 1e-9);
            RoadBounds rb = new RoadBounds();
            rb.road = pr;
            rb.minLat = minLat - padLat;
            rb.maxLat = maxLat + padLat;
            rb.minLon = minLon - padLon;
            rb.maxLon = maxLon + padLon;
            roadBoundsIndex.add(rb);
        }
    }

    private void buildOptimizedColorSegments(List<GeoPoint> routePoints, List<Double> smoothDist) {
        List<ColorSegment> segments = new ArrayList<>();
        //double sampleInterval = 50.0;
        //double totalDist = smoothDist.get(smoothDist.size() - 1);

        // NEW: Adaptive sampling interval based on route length
        double totalDist = smoothDist.get(smoothDist.size() - 1);
        double sampleInterval = Math.max(50.0, totalDist / 200.0); // Max 200 samples


        for (double d = 0; d <= totalDist; d += sampleInterval) {
            GeoPoint point = getPointAtDistance(routePoints, d);
            int color = getRoadQualityColorForPoint(point);
            segments.add(new ColorSegment(d, color));
        }

        GeoPoint lastPoint = routePoints.get(routePoints.size() - 1);
        segments.add(new ColorSegment(totalDist, getRoadQualityColorForPoint(lastPoint)));

        for (int i = 0; i < smoothDist.size(); i++) {
            double dist = smoothDist.get(i);
            int color = getColorForDistance(segments, dist);
            roadQualityColors.add(color);
        }
    }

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

    private int getColorForDistance(List<ColorSegment> segments, double distance) {
        for (int i = 0; i < segments.size() - 1; i++) {
            if (distance >= segments.get(i).distance && distance <= segments.get(i + 1).distance) {
                return segments.get(i).color;
            }
        }
        return segments.get(segments.size() - 1).color;
    }

    private int getRoadQualityColorForPoint(GeoPoint point) {
        if (lastResults == null || lastResults.isEmpty()) {
            return Color.parseColor("#CCCCCC");
        }

        // 1) Filter candidate roads by bbox first (fast)
        java.util.List<RoadBounds> candidates = new java.util.ArrayList<>();
        double la = point.getLatitude();
        double lo = point.getLongitude();
        for (RoadBounds rb : roadBoundsIndex) {
            if (la >= rb.minLat && la <= rb.maxLat && lo >= rb.minLon && lo <= rb.maxLon) {
                candidates.add(rb);
            }
        }

        if (candidates.isEmpty()) {
            return Color.parseColor("#CCCCCC");
        }

        // 2) Among candidates, choose nearest segment and copy its already-decided color
        double bestDist = Double.MAX_VALUE;
        PolylineResult bestRoad = null;
        for (RoadBounds rb : candidates) {
            List<GeoPoint> rp = rb.road.getPoints();
            if (rp == null || rp.size() < 2) continue;
            // Sample along the polyline at moderate resolution
            int step = Math.max(1, rp.size() / 100);
            for (int i = 1; i < rp.size(); i += step) {
                double d = point.distanceToAsDouble(rp.get(i));
                if (d < bestDist) {
                    bestDist = d;
                    bestRoad = rb.road;
                    if (bestDist < 15.0) break; // good enough
                }
            }
            if (bestDist < 15.0) break;
        }

        if (bestRoad == null) {
            return Color.parseColor("#CCCCCC");
        }

        // Map to the exact polyline color used in the map via category
        int color = getCategoryColorForRoad(bestRoad);
        return color;
    }

    private int getCategoryColorForRoad(PolylineResult road) {
        be.kuleuven.gt.grvlfinder.gpx_analysis.FilterManager.RoadCategory category;
        try {
            category = be.kuleuven.gt.grvlfinder.gpx_analysis.FilterManager
                    .categorizeRoad(road.getScore(), road, bikeTypeManager);
        } catch (Exception e) {
            // Fallback to basic threshold if categorization fails
            int s = road.getScore();
            if (s >= 20) return 0xDD228B22; // green
            else if (s >= 10) return 0xDDFFA500; // yellow
            else if (s >= 0) return 0xCCDC143C; // red
            else return 0xDD999999; // gray
        }

        // Match PolylineRenderer colors exactly
        switch (category) {
            case GREEN:
                return 0xDD228B22;  // Forest green
            case YELLOW:
                return 0xDDFFA500;  // Orange
            case RED:
                return 0xCCDC143C;  // Crimson red
            case BLUE:
                return 0xDD4169E1;  // Royal blue for asphalt
            default:
                return 0xDD999999;  // Gray
        }
    }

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
        touchX = -1;
        touchY = -1;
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

        drawGrid(canvas, graphLeft, graphRight, graphTop, graphBottom);
        drawElevationLabels(canvas, graphLeft, graphTop, graphBottom, graphHeight);
        drawDistanceLabels(canvas, graphLeft, graphRight, graphBottom);

        double elevationRange = Math.max(1.0, maxElevation - minElevation);

        // Draw elevation path with gradient fill first
        drawSmoothElevationPath(canvas, graphLeft, graphRight, graphBottom, graphWidth, graphHeight, elevationRange);

        // Then draw quality segments on top so they're visible
        drawQualitySegments(canvas, graphLeft, graphBottom, graphWidth, graphHeight, elevationRange);

        if (touchX > 0) {
            drawTouchIndicator(canvas, graphLeft, graphRight, graphTop, graphBottom, graphWidth, graphHeight, elevationRange);
        }

        drawStatistics(canvas, width, graphTop);
        drawQualityLegend(canvas, width, graphBottom);
    }

    private void drawTouchIndicator(Canvas canvas, float graphLeft, float graphRight, float graphTop,
                                    float graphBottom, float graphWidth, float graphHeight, double elevationRange) {
        if (touchX < graphLeft || touchX > graphRight) return;

        float normalizedX = (touchX - graphLeft) / graphWidth;
        double touchDistance = normalizedX * totalDistance;

        int closestIndex = 0;
        double minDiff = Double.MAX_VALUE;
        for (int i = 0; i < distancePoints.size(); i++) {
            double diff = Math.abs(distancePoints.get(i) - touchDistance);
            if (diff < minDiff) {
                minDiff = diff;
                closestIndex = i;
            }
        }

        if (closestIndex >= 0 && closestIndex < elevationPoints.size()) {
            double dist = distancePoints.get(closestIndex);
            double elev = elevationPoints.get(closestIndex);

            // Calculate local slope at this point
            double slope = calculateSlopeAtIndex(closestIndex);

            float x = graphLeft + (float)(dist / totalDistance) * graphWidth;
            float y = graphBottom - (float)((elev - minElevation) / elevationRange) * graphHeight;

            // Vertical line
            Paint linePaint = new Paint();
            linePaint.setColor(Color.parseColor("#FF5722"));
            linePaint.setStrokeWidth(2f);
            linePaint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(x, graphTop, x, graphBottom, linePaint);

            // Circle on line
            touchIndicatorPaint.setColor(Color.parseColor("#FF5722"));
            canvas.drawCircle(x, y, 12f, touchIndicatorPaint);
            touchIndicatorPaint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, 8f, touchIndicatorPaint);

            // Info box (now with 3 lines including slope)
            String distText = String.format(Locale.US, "%.2f km", dist);
            String elevText = String.format(Locale.US, "%.0f m", elev);
            String slopeText = String.format(Locale.US, "%.1f%%", slope);

            Paint boxPaint = new Paint();
            boxPaint.setColor(Color.parseColor("#DD000000"));
            boxPaint.setStyle(Paint.Style.FILL);
            boxPaint.setAntiAlias(true);

            Paint boxTextPaint = new Paint();
            boxTextPaint.setColor(Color.WHITE);
            boxTextPaint.setTextSize(24f);
            boxTextPaint.setAntiAlias(true);

            // Slope color coding (updated for negative slopes)
            Paint slopeTextPaint = new Paint(boxTextPaint);
            double absSlope = Math.abs(slope);

            if (absSlope > 12.0) {
                slopeTextPaint.setColor(Color.parseColor("#FF5555")); // Red - very steep
            } else if (absSlope > 8.0) {
                slopeTextPaint.setColor(Color.parseColor("#FFAA00")); // Orange - steep
            } else if (absSlope > 6.0) {
                slopeTextPaint.setColor(Color.parseColor("#FFDD00")); // Yellow - moderate
            } else if (absSlope > 3.0) {
                slopeTextPaint.setColor(Color.parseColor("#AADDFF")); // Light blue - gentle
            } else {
                slopeTextPaint.setColor(Color.parseColor("#55FF55")); // Green - flat
            }

            float boxWidth = 140f;
            float boxHeight = 95f; // Increased for 3 lines
            float boxX = x + 15f;
            float boxY = y - 47f; // Adjusted to center better

            if (boxX + boxWidth > graphRight) {
                boxX = x - boxWidth - 15f;
            }
            if (boxY < graphTop) {
                boxY = graphTop + 10f;
            }
            if (boxY + boxHeight > graphBottom) {
                boxY = graphBottom - boxHeight - 10f;
            }

            canvas.drawRoundRect(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 8f, 8f, boxPaint);
            canvas.drawText(distText, boxX + 10f, boxY + 28f, boxTextPaint);
            canvas.drawText(elevText, boxX + 10f, boxY + 55f, boxTextPaint);
            canvas.drawText(slopeText, boxX + 10f, boxY + 82f, slopeTextPaint); // Color-coded slope
        }
    }

    private void drawSmoothElevationPath(Canvas canvas, float graphLeft, float graphRight, float graphBottom,
                                         float graphWidth, float graphHeight, double elevationRange) {
        if (elevationPoints.size() < 2) return;

        Path elevationPath = new Path();
        Path fillPath = new Path();

        float[] xCoords = new float[elevationPoints.size()];
        float[] yCoords = new float[elevationPoints.size()];

        for (int i = 0; i < elevationPoints.size(); i++) {
            double dist = distancePoints.get(i);
            double elev = elevationPoints.get(i);
            xCoords[i] = graphLeft + (float)(dist / totalDistance) * graphWidth;
            yCoords[i] = graphBottom - (float)((elev - minElevation) / elevationRange) * graphHeight;
        }

        elevationPath.moveTo(xCoords[0], yCoords[0]);
        fillPath.moveTo(xCoords[0], graphBottom);
        fillPath.lineTo(xCoords[0], yCoords[0]);

        for (int i = 0; i < elevationPoints.size() - 1; i++) {
            float x1 = xCoords[i];
            float y1 = yCoords[i];
            float x2 = xCoords[i + 1];
            float y2 = yCoords[i + 1];
            float tension = 0.4f;
            float cp1x = x1 + (x2 - x1) * tension;
            float cp1y = y1;
            float cp2x = x2 - (x2 - x1) * tension;
            float cp2y = y2;

            if (i > 0 && i < elevationPoints.size() - 2) {
                float x0 = xCoords[i - 1];
                float y0 = yCoords[i - 1];
                float x3 = xCoords[i + 2];
                float y3 = yCoords[i + 2];
                if (x2 - x0 != 0) {
                    float m1y = (y2 - y0) / (x2 - x0);
                    cp1y = y1 + m1y * (x2 - x1) * tension;
                }
                if (x3 - x1 != 0) {
                    float m2y = (y3 - y1) / (x3 - x1);
                    cp2y = y2 - m2y * (x2 - x1) * tension;
                }
            }

            elevationPath.cubicTo(cp1x, cp1y, cp2x, cp2y, x2, y2);
            fillPath.cubicTo(cp1x, cp1y, cp2x, cp2y, x2, y2);
        }

        fillPath.lineTo(xCoords[xCoords.length - 1], graphBottom);
        fillPath.close();

        fillPaint.setShader(new LinearGradient(0, graphBottom - graphHeight, 0, graphBottom,
                Color.parseColor("#502196F3"), Color.parseColor("#102196F3"), Shader.TileMode.CLAMP));
        canvas.drawPath(fillPath, fillPaint);
        fillPaint.setShader(null);

        graphPaint.setColor(Color.parseColor("#1976D2"));
        graphPaint.setStrokeWidth(3.5f);
        canvas.drawPath(elevationPath, graphPaint);
    }

    private void drawQualitySegments(Canvas canvas, float graphLeft, float graphBottom,
                                     float graphWidth, float graphHeight, double elevationRange) {
        if (useSimplifiedRendering || roadQualityColors.isEmpty() || elevationPoints.size() < 2) {
            return;
        }

        int n = Math.min(elevationPoints.size() - 1, roadQualityColors.size());
        // Reduce draw calls for very long routes by skipping with stride
        int stride = 1;
        if (n > 4000) {
            stride = Math.max(2, n / 2000); // cap to ~2000 quads
        }

        for (int i = 0; i < n; i += stride) {
            int j = Math.min(i + stride, n - 1);

            double distStart = distancePoints.get(i);
            double distEnd = distancePoints.get(j);
            double elevStart = elevationPoints.get(i);
            double elevEnd = elevationPoints.get(j);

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

    private void drawQualityLegend(Canvas canvas, int width, float bottom) {
        if (roadQualityColors.isEmpty()) return;
        textPaint.setTextSize(16f);
        textPaint.setColor(Color.parseColor("#666666"));
        float legendY = bottom + 45f;
        float centerX = width / 2f;
        String[] labels = {"Excellent", "Decent", "Poor", "Unknown"};
        int[] colors = {Color.parseColor("#228B22"), Color.parseColor("#FFA500"),
                Color.parseColor("#DC143C"), Color.parseColor("#999999")};
        float itemWidth = 110f;
        float startX = centerX - (labels.length * itemWidth) / 2f;
        for (int i = 0; i < labels.length; i++) {
            float x = startX + i * itemWidth;
            qualityPaint.setColor(colors[i]);
            qualityPaint.setAlpha(220);
            canvas.drawRect(x, legendY - 10f, x + 25f, legendY + 10f, qualityPaint);
            canvas.drawText(labels[i], x + 30f, legendY + 5f, textPaint);
        }
    }

    private void drawGrid(Canvas canvas, float left, float right, float top, float bottom) {
        for (int i = 0; i <= 3; i++) {
            float y = top + (bottom - top) * i / 3f;
            canvas.drawLine(left, y, right, y, gridPaint);
        }
        for (int i = 0; i <= 4; i++) {
            float x = left + (right - left) * i / 4f;
            canvas.drawLine(x, top, x, bottom, gridPaint);
        }
    }

    private void drawElevationLabels(Canvas canvas, float left, float top, float bottom, float height) {
        textPaint.setTextSize(20f);
        textPaint.setColor(Color.parseColor("#666666"));
        for (int i = 0; i <= 3; i++) {
            double elevation = minElevation + (maxElevation - minElevation) * (3 - i) / 3.0;
            String label = String.format(Locale.US, "%.0fm", elevation);
            float y = top + height * i / 3f + 7f;
            canvas.drawText(label, 5f, y, textPaint);
        }
    }

    private void drawDistanceLabels(Canvas canvas, float left, float right, float bottom) {
        textPaint.setTextSize(20f);
        textPaint.setColor(Color.parseColor("#666666"));
        for (int i = 0; i <= 4; i++) {
            double distance = totalDistance * i / 4.0;
            String label = String.format(Locale.US, "%.1f", distance);
            float x = left + (right - left) * i / 4f;
            float textWidth = textPaint.measureText(label);
            canvas.drawText(label, x - textWidth / 2, bottom + 30f, textPaint);
        }
        canvas.drawText("km", right + 5f, bottom + 30f, textPaint);
    }

    private double[] computeGainLossManual(List<Double> points) {
        double gain = 0;
        double loss = 0;
        if (points == null || points.size() < 2) return new double[] {0, 0};

        for (int i = 1; i < points.size(); i++) {
            double diff = points.get(i) - points.get(i - 1);
            if (diff > 0) {
                gain += diff;
            } else {
                loss += Math.abs(diff);
            }
        }
        return new double[] { gain, loss };
    }

    private void drawStatistics(Canvas canvas, int width, float top) {
        if (!hasData) return;

        textPaint.setTextSize(22f);
        textPaint.setColor(Color.parseColor("#333333"));

        double[] gainLoss = computeGainLossManual(elevationPoints);
        // Als je toch de cleaner wilt proberen en alleen wilt gebruiken als die valide is:
        // double[] cleaner = ElevationCleanerAdvanced.computeGainLoss(elevationPoints);
        // if (cleaner != null && (cleaner[0] != 0 || cleaner[1] != 0)) gainLoss = cleaner;

        String statsText = String.format(Locale.US,
                "↗ %.0fm  ↘ %.0fm  Max: %.0fm  Min: %.0fm",
                gainLoss[0], gainLoss[1], maxElevation, minElevation);

        float textWidth = textPaint.measureText(statsText);
        canvas.drawText(statsText, (width - textWidth) / 2, top - 15f, textPaint);
    }

    public ElevationStats getStats() {
        if (!hasData) return null;

        double[] gainLoss = computeGainLossManual(elevationPoints);
        //zelfde fallback-idee als hierboven mogelijk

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
    }

    public void setTouchEnabled(boolean enabled) {
        this.enableTouch = enabled;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!enableTouch || !hasData) return super.onTouchEvent(event);

        touchX = event.getX();
        touchY = event.getY();

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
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
    private double calculateSlopeAtIndex(int index) {
        if (index < 1 || index >= elevationPoints.size() - 1) {
            return 0.0;
        }

        // Use a small window around the point for more stable slope calculation
        int windowSize = Math.min(5, elevationPoints.size() / 10); // 5 points or 10% of data
        int startIdx = Math.max(0, index - windowSize);
        int endIdx = Math.min(elevationPoints.size() - 1, index + windowSize);

        // Calculate average slope in the window (preserving direction)
        double totalSlope = 0.0;
        int count = 0;

        for (int i = startIdx; i < endIdx; i++) {
            double distDiff = (distancePoints.get(i + 1) - distancePoints.get(i)) * 1000.0; // Convert km to m

            if (distDiff > 1.0) { // Only consider segments > 1m
                double elevDiff = elevationPoints.get(i + 1) - elevationPoints.get(i);
                double slope = (elevDiff / distDiff) * 100.0; // Percentage (with sign!)
                totalSlope += slope;
                count++;
            }
        }

        return count > 0 ? totalSlope / count : 0.0;
    }

    public void setSimplifiedRenderingMode(boolean enabled) {
        this.useSimplifiedRendering = enabled;
        // When enabled, skip quality coloring entirely for speed
    }
}