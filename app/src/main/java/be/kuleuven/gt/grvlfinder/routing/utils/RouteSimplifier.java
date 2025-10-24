package be.kuleuven.gt.grvlfinder.routing.utils;

import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Optimized polyline simplification using Douglas-Peucker algorithm
 * Dramatically reduces point count while maintaining visual quality
 */
public final class RouteSimplifier {
    private static final String TAG = "RouteSimplifier";

    private RouteSimplifier() {}

    /**
     * Simplify route using Douglas-Peucker algorithm with zoom-aware tolerance
     * @param points Original route points
     * @param toleranceMeters Distance tolerance in meters
     * @return Simplified list of points (typically 70-95% fewer points)
     */
    public static List<GeoPoint> simplifyDouglasPeucker(List<GeoPoint> points, double toleranceMeters) {
        if (points == null || points.size() < 3) {
            return points;
        }

        long startTime = System.currentTimeMillis();
        int originalCount = points.size();

        boolean[] keep = new boolean[points.size()];
        keep[0] = true;
        keep[points.size() - 1] = true;

        simplifySection(points, 0, points.size() - 1, toleranceMeters, keep);

        List<GeoPoint> simplified = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            if (keep[i]) {
                simplified.add(points.get(i));
            }
        }

        long duration = System.currentTimeMillis() - startTime;
        double reduction = 100.0 * (1.0 - (double) simplified.size() / originalCount);

        Log.d(TAG, String.format("Simplified %d → %d points (%.1f%% reduction) in %dms",
                originalCount, simplified.size(), reduction, duration));

        return simplified;
    }

    /**
     * Recursive Douglas-Peucker section simplification
     */
    private static void simplifySection(List<GeoPoint> points, int start, int end,
                                        double tolerance, boolean[] keep) {
        if (end <= start + 1) {
            return;
        }

        double maxDistance = -1;
        int maxIndex = -1;

        GeoPoint lineStart = points.get(start);
        GeoPoint lineEnd = points.get(end);

        // Find point furthest from the line segment
        for (int i = start + 1; i < end; i++) {
            double distance = perpendicularDistanceMeters(points.get(i), lineStart, lineEnd);
            if (distance > maxDistance) {
                maxDistance = distance;
                maxIndex = i;
            }
        }

        // If furthest point exceeds tolerance, keep it and recurse
        if (maxDistance > tolerance && maxIndex != -1) {
            keep[maxIndex] = true;
            simplifySection(points, start, maxIndex, tolerance, keep);
            simplifySection(points, maxIndex, end, tolerance, keep);
        }
    }

    /**
     * Calculate perpendicular distance from point to line segment in meters
     * Uses geographic approximation for performance
     */
    private static double perpendicularDistanceMeters(GeoPoint point, GeoPoint lineStart, GeoPoint lineEnd) {
        // Convert to local meters coordinate system for accurate distance
        double latScale = 111_320.0; // meters per degree latitude
        double avgLat = (lineStart.getLatitude() + lineEnd.getLatitude()) / 2.0;
        double lonScale = 111_320.0 * Math.cos(Math.toRadians(avgLat));

        // Line segment endpoints in meters
        double ax = lineStart.getLongitude() * lonScale;
        double ay = lineStart.getLatitude() * latScale;
        double bx = lineEnd.getLongitude() * lonScale;
        double by = lineEnd.getLatitude() * latScale;

        // Point to project in meters
        double px = point.getLongitude() * lonScale;
        double py = point.getLatitude() * latScale;

        // Vector from A to B
        double vx = bx - ax;
        double vy = by - ay;

        // Vector from A to P
        double wx = px - ax;
        double wy = py - ay;

        // Dot product to find projection parameter
        double dotProduct = vx * wx + vy * wy;

        if (dotProduct <= 0) {
            // P projects before A, return distance to A
            return Math.hypot(px - ax, py - ay);
        }

        double segmentLengthSquared = vx * vx + vy * vy;

        if (segmentLengthSquared <= dotProduct) {
            // P projects after B, return distance to B
            return Math.hypot(px - bx, py - by);
        }

        // P projects onto segment, find perpendicular distance
        double t = dotProduct / segmentLengthSquared;
        double projectionX = ax + t * vx;
        double projectionY = ay + t * vy;

        return Math.hypot(px - projectionX, py - projectionY);
    }

    /**
     * Calculate zoom-aware tolerance for simplification
     * Higher zoom = tighter tolerance (more detail)
     * Lower zoom = looser tolerance (more simplification)
     *
     * @param zoom Current map zoom level
     * @param latitude Latitude of route (affects meter-per-pixel scale)
     * @return Tolerance in meters
     */
    public static double calculateZoomAwareTolerance(double zoom, double latitude) {
        // Calculate meters per pixel at this zoom/latitude
        double metersPerPixel = 156543.03392 * Math.cos(Math.toRadians(latitude)) / Math.pow(2, zoom);

        // Target: simplify to ~2-4 pixels of deviation
        // At high zoom (18+): tight tolerance (~5-10m)
        // At medium zoom (12-17): moderate (~10-40m)
        // At low zoom (<12): loose (~40-100m)
        double pixelTolerance = 3.0;
        double tolerance = metersPerPixel * pixelTolerance;

        // Clamp to reasonable range
        return Math.max(5.0, Math.min(100.0, tolerance));
    }

    /**
     * Split long route into manageable chunks for rendering
     * Prevents single massive Path objects that overwhelm the renderer
     *
     * @param points Route points to chunk
     * @param maxChunkSize Maximum points per chunk (2000-5000 recommended)
     * @return List of route chunks
     */
    public static List<List<GeoPoint>> chunkRoute(List<GeoPoint> points, int maxChunkSize) {
        List<List<GeoPoint>> chunks = new ArrayList<>();

        if (points == null || points.isEmpty()) {
            return chunks;
        }

        for (int i = 0; i < points.size(); i += maxChunkSize) {
            int end = Math.min(i + maxChunkSize, points.size());
            chunks.add(new ArrayList<>(points.subList(i, end)));
        }

        Log.d(TAG, String.format("Split %d points into %d chunks of max %d points",
                points.size(), chunks.size(), maxChunkSize));

        return chunks;
    }

    /**
     * Aggressive simplification for live preview during dragging
     * Uses 2-3x normal tolerance for ultra-fast rendering
     */
    public static List<GeoPoint> simplifyForPreview(List<GeoPoint> points, double zoom, double latitude) {
        double normalTolerance = calculateZoomAwareTolerance(zoom, latitude);
        double previewTolerance = normalTolerance * 2.5; // More aggressive
        return simplifyDouglasPeucker(points, previewTolerance);
    }

    /**
     * Calculate reduction statistics
     */
    public static SimplificationStats getStats(int originalCount, int simplifiedCount) {
        double reductionPercent = 100.0 * (1.0 - (double) simplifiedCount / originalCount);
        return new SimplificationStats(originalCount, simplifiedCount, reductionPercent);
    }

    public static class SimplificationStats {
        public final int originalPoints;
        public final int simplifiedPoints;
        public final double reductionPercent;

        SimplificationStats(int original, int simplified, double reduction) {
            this.originalPoints = original;
            this.simplifiedPoints = simplified;
            this.reductionPercent = reduction;
        }

        @Override
        public String toString() {
            return String.format("%d → %d points (%.1f%% reduction)",
                    originalPoints, simplifiedPoints, reductionPercent);
        }
    }
}