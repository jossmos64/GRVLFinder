package be.kuleuven.gt.grvlfinder.maps;

import org.mapsforge.core.model.BoundingBox;
import org.mapsforge.core.model.LatLong;
import org.osmdroid.util.GeoPoint;

/**
 * Compatibility wrapper to work with both osmdroid and Mapsforge maps
 */
public class MapCompatibilityWrapper {
    private final BaseMapActivity activity;

    public MapCompatibilityWrapper(BaseMapActivity activity) {
        this.activity = activity;
    }

    /**
     * Get bounding box (works for both map types)
     */
    public org.osmdroid.util.BoundingBox getBoundingBox() {
        if (activity.osmdroidMap != null) {
            return activity.osmdroidMap.getBoundingBox();
        } else if (activity.mapsforgeMap != null) {
            BoundingBox mfBox = activity.mapsforgeMap.getBoundingBox();
            return new org.osmdroid.util.BoundingBox(
                    mfBox.maxLatitude,
                    mfBox.maxLongitude,
                    mfBox.minLatitude,
                    mfBox.minLongitude
            );
        }
        // Default fallback
        return new org.osmdroid.util.BoundingBox(51.0, 6.0, 49.0, 2.0);
    }

    /**
     * Get map center
     */
    public GeoPoint getCenter() {
        return activity.getCurrentCenter();
    }

    /**
     * Set map center (works for both)
     */
    public void setCenter(GeoPoint point) {
        if (activity.osmdroidMap != null) {
            activity.osmdroidMap.getController().setCenter(point);
        } else if (activity.mapsforgeMap != null) {
            activity.mapsforgeMap.setCenter(new LatLong(point.getLatitude(), point.getLongitude()));
        }
    }

    /**
     * Set zoom level
     */
    public void setZoom(double zoom) {
        if (activity.osmdroidMap != null) {
            activity.osmdroidMap.getController().setZoom(zoom);
        } else if (activity.mapsforgeMap != null) {
            activity.mapsforgeMap.setZoomLevel((byte) Math.round(zoom));
        }
    }

    /**
     * Invalidate/refresh map
     */
    public void invalidate() {
        if (activity.osmdroidMap != null) {
            activity.osmdroidMap.invalidate();
        } else if (activity.mapsforgeMap != null) {
            // Mapsforge automatically redraws
        }
    }

    /**
     * Check if using offline mode
     */
    public boolean isOfflineMode() {
        return activity.isUsingMapsforgeOffline();
    }
}