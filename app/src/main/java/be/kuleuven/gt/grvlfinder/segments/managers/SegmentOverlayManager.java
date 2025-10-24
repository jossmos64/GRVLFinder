package be.kuleuven.gt.grvlfinder.segments.managers;

import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;

import java.util.HashMap;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;

/**
 * Manages map overlays for favorite segments.
 * Handles creation, visibility, and interaction of polylines on the map.
 */
public class SegmentOverlayManager {
    private static final int PURPLE_COLOR = 0xDD9370DB;
    private static final float LINE_WIDTH = 10.0f;

    private final MapView mapView;
    private final SegmentVisibilityManager visibilityManager;
    private final Map<String, Polyline> segmentOverlays;

    public interface SegmentClickListener {
        void onSegmentClicked(FavoriteSegment segment);
    }

    public SegmentOverlayManager(MapView mapView, SegmentVisibilityManager visibilityManager) {
        this.mapView = mapView;
        this.visibilityManager = visibilityManager;
        this.segmentOverlays = new HashMap<>();
    }

    /**
     * Add a segment overlay to the map
     */
    public void addSegment(FavoriteSegment segment, SegmentClickListener clickListener) {
        Polyline polyline = createPolyline(segment, clickListener);

        boolean visible = visibilityManager.isSegmentVisible(segment.getId());
        if (visible) {
            mapView.getOverlays().add(polyline);
        }

        segmentOverlays.put(segment.getId(), polyline);
    }

    /**
     * Remove a segment overlay from the map
     */
    public void removeSegment(String segmentId) {
        Polyline overlay = segmentOverlays.get(segmentId);
        if (overlay != null) {
            mapView.getOverlays().remove(overlay);
            segmentOverlays.remove(segmentId);
            mapView.invalidate();
        }
    }

    /**
     * Update visibility of a specific segment
     */
    public void updateSegmentVisibility(String segmentId) {
        Polyline overlay = segmentOverlays.get(segmentId);
        boolean visible = visibilityManager.isSegmentVisible(segmentId);

        if (overlay != null) {
            if (visible) {
                if (!mapView.getOverlays().contains(overlay)) {
                    mapView.getOverlays().add(overlay);
                }
            } else {
                mapView.getOverlays().remove(overlay);
            }
            mapView.invalidate();
        }
    }

    /**
     * Clear all segment overlays from the map
     */
    public void clearAll() {
        for (Polyline overlay : segmentOverlays.values()) {
            mapView.getOverlays().remove(overlay);
        }
        segmentOverlays.clear();
        mapView.invalidate();
    }

    /**
     * Get the polyline for a specific segment
     */
    public Polyline getOverlay(String segmentId) {
        return segmentOverlays.get(segmentId);
    }

    /**
     * Create a styled polyline for a segment
     */
    private Polyline createPolyline(FavoriteSegment segment, SegmentClickListener clickListener) {
        Polyline polyline = new Polyline();
        polyline.setPoints(segment.getPoints());
        polyline.setColor(PURPLE_COLOR);
        polyline.setWidth(LINE_WIDTH);
        polyline.setInfoWindow(null);

        if (clickListener != null) {
            polyline.setOnClickListener((line, mapView, eventPos) -> {
                clickListener.onSegmentClicked(segment);
                return true;
            });
        }

        return polyline;
    }

    /**
     * Refresh all overlays (useful after visibility changes)
     */
    public void refreshAll() {
        for (Map.Entry<String, Polyline> entry : segmentOverlays.entrySet()) {
            updateSegmentVisibility(entry.getKey());
        }
    }
}