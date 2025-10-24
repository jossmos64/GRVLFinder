package be.kuleuven.gt.grvlfinder.maps;

import android.graphics.Color;
import android.util.Log;

import org.mapsforge.core.graphics.Paint;
import org.mapsforge.core.graphics.Style;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.layer.overlay.Polyline;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * FIXED: Hybrid overlay manager that draws polylines on BOTH osmdroid and Mapsforge
 * Works the same way for both - just draws the offline road data as polylines
 */
public class HybridOverlayManager {
    private static final String TAG = "HybridOverlayManager";

    private final MapView osmdroidMap;
    private final org.mapsforge.map.android.view.MapView mapsforgeMap;
    private final boolean isMapsforgeMode;

    private final List<Object> activeOverlays = new ArrayList<>();

    /**
     * Create overlay manager for the active map type
     */
    public HybridOverlayManager(MapView osmdroidMap,
                                org.mapsforge.map.android.view.MapView mapsforgeMap) {
        this.osmdroidMap = osmdroidMap;
        this.mapsforgeMap = mapsforgeMap;
        this.isMapsforgeMode = (mapsforgeMap != null && osmdroidMap == null);

        if (isMapsforgeMode) {
            Log.d(TAG, "✅ Initialized in Mapsforge mode - will draw offline road data");
        } else {
            Log.d(TAG, "✅ Initialized in osmdroid mode");
        }
    }

    /**
     * Draw road results on the map (works for both osmdroid and Mapsforge)
     */
    public void drawRoads(List<PolylineResult> roads) {
        clearOverlays();

        if (roads == null || roads.isEmpty()) {
            Log.d(TAG, "No roads to draw");
            return;
        }

        Log.d(TAG, "Drawing " + roads.size() + " roads on " +
                (isMapsforgeMode ? "Mapsforge" : "osmdroid") + " map");

        for (PolylineResult road : roads) {
            int color = scoreToColor(road.getScore());
            float width = 8.0f;
            addPolyline(road.getPoints(), color, width);
        }

        Log.d(TAG, "✅ Drew " + roads.size() + " roads");
    }

    /**
     * Add a single polyline to the appropriate map
     */
    public void addPolyline(List<GeoPoint> points, int color, float width) {
        if (points == null || points.size() < 2) {
            return;
        }

        if (isMapsforgeMode) {
            addMapsforgePolyline(points, color, width);
        } else {
            addOsmdroidPolyline(points, color, width);
        }
    }

    /**
     * Add polyline to osmdroid map
     */
    private void addOsmdroidPolyline(List<GeoPoint> points, int color, float width) {
        if (osmdroidMap == null) {
            Log.w(TAG, "Cannot add osmdroid polyline - map is null");
            return;
        }

        org.osmdroid.views.overlay.Polyline polyline =
                new org.osmdroid.views.overlay.Polyline(osmdroidMap);
        polyline.setPoints(points);
        polyline.getOutlinePaint().setColor(color);
        polyline.getOutlinePaint().setStrokeWidth(width);

        osmdroidMap.getOverlays().add(polyline);
        activeOverlays.add(polyline);
        osmdroidMap.invalidate();
    }

    /**
     * Add polyline to Mapsforge map - SAME DATA, just different rendering
     */
    private void addMapsforgePolyline(List<GeoPoint> points, int color, float width) {
        if (mapsforgeMap == null) {
            Log.w(TAG, "Cannot add Mapsforge polyline - map is null");
            return;
        }

        try {
            // Convert GeoPoints to LatLongs (Mapsforge format)
            List<LatLong> latLongs = new ArrayList<>();
            for (GeoPoint point : points) {
                latLongs.add(new LatLong(point.getLatitude(), point.getLongitude()));
            }

            // Create Mapsforge Paint
            Paint paint = AndroidGraphicFactory.INSTANCE.createPaint();
            paint.setColor(color);
            paint.setStrokeWidth(width);
            paint.setStyle(Style.STROKE);

            // Create Mapsforge Polyline
            Polyline polyline = new Polyline(paint, AndroidGraphicFactory.INSTANCE);
            polyline.setPoints(latLongs);

            // Add to Mapsforge map layers
            mapsforgeMap.getLayerManager().getLayers().add(polyline);
            activeOverlays.add(polyline);

        } catch (Exception e) {
            Log.e(TAG, "Error adding Mapsforge polyline", e);
        }
    }

    /**
     * Remove all overlays from the map
     */
    public void clearOverlays() {
        if (isMapsforgeMode && mapsforgeMap != null) {
            clearMapsforgeOverlays();
        } else if (osmdroidMap != null) {
            clearOsmdroidOverlays();
        }
        activeOverlays.clear();
    }

    /**
     * Clear osmdroid overlays
     */
    private void clearOsmdroidOverlays() {
        for (Object overlay : activeOverlays) {
            if (overlay instanceof org.osmdroid.views.overlay.Polyline) {
                osmdroidMap.getOverlays().remove(overlay);
            }
        }
        osmdroidMap.invalidate();
    }

    /**
     * Clear Mapsforge overlays
     */
    private void clearMapsforgeOverlays() {
        for (Object overlay : activeOverlays) {
            if (overlay instanceof Polyline) {
                mapsforgeMap.getLayerManager().getLayers().remove((Polyline) overlay);
            }
        }
    }

    /**
     * Check if in Mapsforge mode
     */
    public boolean isMapsforgeMode() {
        return isMapsforgeMode;
    }

    /**
     * Get number of active overlays
     */
    public int getOverlayCount() {
        return activeOverlays.size();
    }

    /**
     * Color helper - convert score to color (same for both map types)
     */
    public static int scoreToColor(int score) {
        if (score >= 80) {
            return Color.rgb(34, 139, 34); // Forest Green
        } else if (score >= 60) {
            return Color.rgb(50, 205, 50); // Lime Green
        } else if (score >= 40) {
            return Color.rgb(255, 215, 0); // Gold
        } else if (score >= 20) {
            return Color.rgb(255, 140, 0); // Dark Orange
        } else {
            return Color.rgb(220, 20, 60); // Crimson
        }
    }
}