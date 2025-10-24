package be.kuleuven.gt.grvlfinder.segments.managers;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Manages visibility state for favorite segments.
 * Tracks which segments should be shown or hidden on the map.
 */
public class SegmentVisibilityManager {
    private final Map<String, Boolean> visibilityMap;

    public SegmentVisibilityManager() {
        this.visibilityMap = new HashMap<>();
    }

    /**
     * Set visibility for a specific segment
     */
    public void setSegmentVisibility(String segmentId, boolean visible) {
        visibilityMap.put(segmentId, visible);
    }

    /**
     * Check if a segment is visible
     */
    public boolean isSegmentVisible(String segmentId) {
        return visibilityMap.getOrDefault(segmentId, true);
    }

    /**
     * Remove visibility tracking for a segment
     */
    public void removeSegment(String segmentId) {
        visibilityMap.remove(segmentId);
    }

    /**
     * Set visibility for all tracked segments
     */
    public void setAllVisibility(boolean visible) {
        for (String segmentId : visibilityMap.keySet()) {
            visibilityMap.put(segmentId, visible);
        }
    }

    /**
     * Get all segment IDs being tracked
     */
    public Set<String> getAllSegmentIds() {
        return visibilityMap.keySet();
    }

    /**
     * Count visible segments
     */
    public int getVisibleCount() {
        int count = 0;
        for (Boolean visible : visibilityMap.values()) {
            if (visible) count++;
        }
        return count;
    }

    /**
     * Count hidden segments
     */
    public int getHiddenCount() {
        return visibilityMap.size() - getVisibleCount();
    }

    /**
     * Clear all visibility data
     */
    public void clear() {
        visibilityMap.clear();
    }
}