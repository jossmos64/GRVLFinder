package be.kuleuven.gt.grvlfinder.routing.display;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.util.Log;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.routing.utils.RouteSimplifier;

/**
 * OPTIMIZED: Manages visual display of routes on map with performance enhancements
 * - Douglas-Peucker simplification (70-95% point reduction)
 * - Chunked rendering for long routes
 * - Optimized paint settings
 */
public class RouteDisplayManager {
    private static final String TAG = "RouteDisplayManager";

    private static final int ROUTE_COLOR = Color.BLUE;
    private static final float ROUTE_WIDTH = 8.0f;
    private static final int SNAP_MARKER_DURATION_MS = 1000;

    // Performance tuning
    private static final int MAX_CHUNK_SIZE = 3000; // Points per polyline chunk
    private static final boolean ENABLE_ANTIALIASING = false; // Faster rendering

    private final MapView mapView;
    private final Context context;
    private final Handler handler;

    private List<Polyline> routePolylines; // Multiple polylines for chunked rendering
    private Marker startMarker;
    private Marker endMarker;

    public RouteDisplayManager(MapView mapView) {
        this.mapView = mapView;
        this.context = mapView.getContext();
        this.handler = new Handler();
        this.routePolylines = new ArrayList<>();
    }

    /**
     * OPTIMIZED: Update route display with simplification and chunking
     * Handles routes of any length efficiently
     */
    public void updateRouteDisplay(List<GeoPoint> route) {
        clearOverlays();

        if (route == null || route.isEmpty()) {
            mapView.invalidate();
            return;
        }

        long startTime = System.currentTimeMillis();

        // Step 1: Simplify using Douglas-Peucker with zoom-aware tolerance
        double zoom = mapView.getZoomLevelDouble();
        double latitude = route.get(route.size() / 2).getLatitude();
        double tolerance = RouteSimplifier.calculateZoomAwareTolerance(zoom, latitude);

        List<GeoPoint> simplified = RouteSimplifier.simplifyDouglasPeucker(route, tolerance);

        // Step 2: Chunk into manageable segments for rendering
        List<List<GeoPoint>> chunks = RouteSimplifier.chunkRoute(simplified, MAX_CHUNK_SIZE);

        // Step 3: Create optimized polylines for each chunk
        for (List<GeoPoint> chunk : chunks) {
            Polyline polyline = createOptimizedPolyline(chunk);
            routePolylines.add(polyline);
            mapView.getOverlays().add(polyline);
        }

        long duration = System.currentTimeMillis() - startTime;
        Log.d(TAG, String.format("Drew route: %d → %d points in %d chunks (%dms)",
                route.size(), simplified.size(), chunks.size(), duration));

        mapView.invalidate();
    }

    /**
     * Create polyline with optimized paint settings for performance
     */
    private Polyline createOptimizedPolyline(List<GeoPoint> points) {
        Polyline polyline = new Polyline();
        polyline.setPoints(new ArrayList<>(points));
        polyline.setColor(ROUTE_COLOR);
        polyline.setWidth(ROUTE_WIDTH);

        // Optimize paint for performance
        Paint paint = polyline.getOutlinePaint();
        paint.setAntiAlias(ENABLE_ANTIALIASING); // Disable for speed
        paint.setDither(false);
        paint.setStrokeJoin(Paint.Join.ROUND); // Smoother joins
        paint.setStrokeCap(Paint.Cap.ROUND);

        return polyline;
    }

    /**
     * OPTIMIZED: Update route preview during dragging with aggressive simplification
     * Uses higher tolerance for ultra-fast rendering during interaction
     */
    public void updateRoutePreview(List<GeoPoint> route) {
        clearOverlays();

        if (route == null || route.isEmpty()) {
            mapView.invalidate();
            return;
        }

        // Use aggressive simplification for preview (2-3x normal tolerance)
        double zoom = mapView.getZoomLevelDouble();
        double latitude = route.get(route.size() / 2).getLatitude();

        List<GeoPoint> simplified = RouteSimplifier.simplifyForPreview(route, zoom, latitude);

        // Single polyline for preview (should be small enough after aggressive simplification)
        Polyline polyline = createOptimizedPolyline(simplified);
        polyline.setColor(Color.parseColor("#80" + Integer.toHexString(ROUTE_COLOR).substring(2))); // Semi-transparent

        routePolylines.add(polyline);
        mapView.getOverlays().add(polyline);
        mapView.invalidate();

        Log.d(TAG, String.format("Preview: %d → %d points", route.size(), simplified.size()));
    }

    /**
     * Show temporary snap indicator
     */
    public void showSnapMarker(GeoPoint point) {
        Marker snapMarker = createMarker(
                point,
                null,
                android.R.drawable.presence_online
        );
        snapMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);

        mapView.getOverlays().add(snapMarker);
        mapView.invalidate();

        // Remove after delay
        handler.postDelayed(() -> {
            mapView.getOverlays().remove(snapMarker);
            mapView.invalidate();
        }, SNAP_MARKER_DURATION_MS);
    }

    /**
     * Update polyline color
     */
    public void setRouteColor(int color) {
        for (Polyline polyline : routePolylines) {
            polyline.setColor(color);
        }
        mapView.invalidate();
    }

    /**
     * Clear all route overlays (but not route point markers)
     */
    public void clearOverlays() {
        for (Polyline polyline : routePolylines) {
            mapView.getOverlays().remove(polyline);
        }
        routePolylines.clear();

        if (startMarker != null) {
            mapView.getOverlays().remove(startMarker);
            startMarker = null;
        }
        if (endMarker != null) {
            mapView.getOverlays().remove(endMarker);
            endMarker = null;
        }
    }

    private Marker createMarker(GeoPoint position, String title, int iconResId) {
        Marker marker = new Marker(mapView);
        marker.setPosition(position);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        if (title != null) {
            marker.setTitle(title);
        }
        marker.setIcon(context.getResources().getDrawable(iconResId));
        return marker;
    }

    /**
     * Get current simplification stats for debugging
     */
    public String getPerformanceStats() {
        int totalPoints = 0;
        for (Polyline polyline : routePolylines) {
            totalPoints += polyline.getActualPoints().size();
        }
        return String.format("%d polylines, %d total points", routePolylines.size(), totalPoints);
    }
}