package be.kuleuven.gt.grvlfinder.segments.storage;

import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.utils.FavoriteSegmentGpxUtil;

/**
 * Handles all file I/O operations for favorite segments.
 * Manages GPX file storage and retrieval.
 */
public class SegmentStorage {
    private static final String TAG = "SegmentStorage";

    private final File storageDir;
    private final Map<String, FavoriteSegment> segmentCache;

    public SegmentStorage(File storageDir) {
        this.storageDir = storageDir;
        this.segmentCache = new HashMap<>();
    }

    /**
     * Save a segment to GPX file
     */
    public void saveSegment(FavoriteSegment segment) throws Exception {
        String filename = segment.getId() + ".gpx";
        File gpxFile = new File(storageDir, filename);

        String gpxContent = FavoriteSegmentGpxUtil.generateGpx(segment);
        try (FileOutputStream fos = new FileOutputStream(gpxFile)) {
            fos.write(gpxContent.getBytes(StandardCharsets.UTF_8));
        }

        segmentCache.put(segment.getId(), segment);
        Log.d(TAG, "Saved segment: " + segment.getName());
    }

    /**
     * Delete a segment's GPX file
     */
    public boolean deleteSegment(String segmentId) {
        File gpxFile = new File(storageDir, segmentId + ".gpx");
        boolean deleted = gpxFile.exists() && gpxFile.delete();

        if (deleted) {
            segmentCache.remove(segmentId);
            Log.d(TAG, "Deleted segment file: " + segmentId);
        }

        return deleted;
    }

    /**
     * Load all segments from storage directory
     */
    public List<FavoriteSegment> loadAllSegments() {
        List<FavoriteSegment> segments = new ArrayList<>();
        File[] files = storageDir.listFiles((dir, name) -> name.endsWith(".gpx"));

        if (files == null || files.length == 0) {
            Log.d(TAG, "No saved segments found");
            return segments;
        }

        for (File file : files) {
            try {
                FavoriteSegment segment = FavoriteSegmentGpxUtil.parseGpx(file);
                if (segment != null) {
                    segments.add(segment);
                    segmentCache.put(segment.getId(), segment);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading segment: " + file.getName(), e);
            }
        }

        return segments;
    }

    /**
     * Get a segment by ID from cache
     */
    public FavoriteSegment getSegmentById(String segmentId) {
        return segmentCache.get(segmentId);
    }

    /**
     * Get all cached segments
     */
    public List<FavoriteSegment> getAllSegments() {
        return new ArrayList<>(segmentCache.values());
    }

    /**
     * Check if a segment exists in storage
     */
    public boolean segmentExists(String segmentId) {
        return segmentCache.containsKey(segmentId);
    }

    /**
     * Clear the cache (useful for refresh operations)
     */
    public void clearCache() {
        segmentCache.clear();
    }
}