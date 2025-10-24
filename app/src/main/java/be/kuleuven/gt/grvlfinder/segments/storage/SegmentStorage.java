package be.kuleuven.gt.grvlfinder.segments.storage;

import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.utils.FavoriteSegmentGpxUtil;

/**
 * Handles all file I/O operations for favorite segments.
 * Enhanced with better error handling and validation.
 */
public class SegmentStorage {
    private static final String TAG = "SegmentStorage";

    private final File storageDir;
    private final Map<String, FavoriteSegment> segmentCache;

    public SegmentStorage(File storageDir) {
        this.storageDir = storageDir;
        this.segmentCache = new HashMap<>();

        // Ensure storage directory exists
        ensureStorageDirectoryExists();
    }

    private void ensureStorageDirectoryExists() {
        if (!storageDir.exists()) {
            Log.w(TAG, "Storage directory doesn't exist, creating: " + storageDir.getAbsolutePath());
            boolean created = storageDir.mkdirs();
            if (!created) {
                Log.e(TAG, "FAILED to create storage directory!");
            } else {
                Log.d(TAG, "✅ Storage directory created successfully");
            }
        }

        // Verify permissions
        if (!storageDir.canWrite()) {
            Log.e(TAG, "❌ Storage directory is NOT writable: " + storageDir.getAbsolutePath());
        } else {
            Log.d(TAG, "✅ Storage directory is writable");
        }

        if (!storageDir.canRead()) {
            Log.e(TAG, "❌ Storage directory is NOT readable");
        } else {
            Log.d(TAG, "✅ Storage directory is readable");
        }
    }

    /**
     * Save a segment to GPX file
     */
    public void saveSegment(FavoriteSegment segment) throws Exception {
        Log.d(TAG, "=== SAVE SEGMENT START ===");
        Log.d(TAG, "Segment: " + (segment != null ? segment.getName() : "null"));

        if (segment == null) {
            throw new IllegalArgumentException("Segment cannot be null");
        }

        if (segment.getId() == null || segment.getId().trim().isEmpty()) {
            throw new IllegalArgumentException("Segment ID cannot be null or empty");
        }

        if (segment.getName() == null || segment.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Segment name cannot be null or empty");
        }

        if (segment.getPoints() == null || segment.getPoints().size() < 2) {
            throw new IllegalArgumentException("Segment must have at least 2 points, has: " +
                    (segment.getPoints() != null ? segment.getPoints().size() : 0));
        }

        // Ensure directory exists before each save
        ensureStorageDirectoryExists();

        if (!storageDir.exists() || !storageDir.canWrite()) {
            throw new IOException("Storage directory is not accessible: " + storageDir.getAbsolutePath());
        }

        String filename = segment.getId() + ".gpx";
        File gpxFile = new File(storageDir, filename);

        Log.d(TAG, "Saving to: " + gpxFile.getAbsolutePath());
        Log.d(TAG, "Parent dir exists: " + storageDir.exists());
        Log.d(TAG, "Parent dir writable: " + storageDir.canWrite());

        try {
            // Generate GPX content
            String gpxContent = FavoriteSegmentGpxUtil.generateGpx(segment);

            if (gpxContent == null || gpxContent.isEmpty()) {
                throw new IOException("Generated GPX content is empty");
            }

            Log.d(TAG, "Generated GPX content: " + gpxContent.length() + " characters");

            // Write to file with proper resource handling
            FileOutputStream fos = null;
            try {
                fos = new FileOutputStream(gpxFile);
                fos.write(gpxContent.getBytes(StandardCharsets.UTF_8));
                fos.flush();

                Log.d(TAG, "✅ Wrote " + gpxContent.length() + " bytes to file");

            } finally {
                if (fos != null) {
                    try {
                        fos.close();
                    } catch (IOException e) {
                        Log.e(TAG, "Error closing file stream", e);
                    }
                }
            }

            // Verify file was created and has content
            if (!gpxFile.exists()) {
                throw new IOException("File was not created: " + gpxFile.getAbsolutePath());
            }

            long fileSize = gpxFile.length();
            if (fileSize == 0) {
                throw new IOException("Created file is empty");
            }

            Log.d(TAG, "✅ File created successfully: " + fileSize + " bytes");

            // Add to cache
            segmentCache.put(segment.getId(), segment);

            Log.i(TAG, "✅ Successfully saved segment: " + segment.getName() +
                    " (" + segment.getPoints().size() + " points, " + fileSize + " bytes)");
            Log.d(TAG, "=== SAVE SEGMENT COMPLETE ===");

        } catch (IOException e) {
            Log.e(TAG, "❌ IOException saving segment", e);

            // Clean up partial file if it exists
            if (gpxFile.exists()) {
                boolean deleted = gpxFile.delete();
                Log.d(TAG, "Cleaned up partial file: " + deleted);
            }

            throw new Exception("Failed to save segment file: " + e.getMessage(), e);
        } catch (Exception e) {
            Log.e(TAG, "❌ Unexpected exception saving segment", e);
            throw new Exception("Unexpected error: " + e.getMessage(), e);
        }
    }

    /**
     * Delete a segment's GPX file
     */
    public boolean deleteSegment(String segmentId) {
        if (segmentId == null || segmentId.trim().isEmpty()) {
            Log.e(TAG, "Invalid segment ID for deletion");
            return false;
        }

        File gpxFile = new File(storageDir, segmentId + ".gpx");

        if (!gpxFile.exists()) {
            Log.w(TAG, "Segment file doesn't exist: " + gpxFile.getAbsolutePath());
            segmentCache.remove(segmentId);
            return false;
        }

        boolean deleted = gpxFile.delete();

        if (deleted) {
            segmentCache.remove(segmentId);
            Log.i(TAG, "✅ Successfully deleted segment file: " + segmentId);
        } else {
            Log.e(TAG, "❌ Failed to delete segment file: " + gpxFile.getAbsolutePath());
        }

        return deleted;
    }

    /**
     * Load all segments from storage directory
     */
    public List<FavoriteSegment> loadAllSegments() {
        Log.d(TAG, "=== LOAD ALL SEGMENTS START ===");
        List<FavoriteSegment> segments = new ArrayList<>();

        if (!storageDir.exists()) {
            Log.w(TAG, "Storage directory doesn't exist: " + storageDir.getAbsolutePath());
            return segments;
        }

        File[] files = storageDir.listFiles((dir, name) -> name.endsWith(".gpx"));

        if (files == null) {
            Log.w(TAG, "Failed to list files in storage directory");
            return segments;
        }

        if (files.length == 0) {
            Log.d(TAG, "No saved segments found in: " + storageDir.getAbsolutePath());
            return segments;
        }

        Log.d(TAG, "Found " + files.length + " GPX files to load");

        int successCount = 0;
        for (File file : files) {
            try {
                Log.d(TAG, "Loading: " + file.getName() + " (" + file.length() + " bytes)");
                FavoriteSegment segment = FavoriteSegmentGpxUtil.parseGpx(file);

                if (segment != null) {
                    segments.add(segment);
                    segmentCache.put(segment.getId(), segment);
                    successCount++;
                    Log.d(TAG, "✅ Loaded: " + segment.getName() + " (" + segment.getPoints().size() + " points)");
                } else {
                    Log.w(TAG, "❌ Parser returned null for: " + file.getName());
                }
            } catch (Exception e) {
                Log.e(TAG, "❌ Error loading: " + file.getName(), e);
            }
        }

        Log.i(TAG, "✅ Successfully loaded " + successCount + " out of " + files.length + " segments");
        Log.d(TAG, "=== LOAD ALL SEGMENTS COMPLETE ===");
        return segments;
    }

    /**
     * Get a segment by ID from cache
     */
    public FavoriteSegment getSegmentById(String segmentId) {
        if (segmentId == null) {
            return null;
        }

        FavoriteSegment segment = segmentCache.get(segmentId);

        // If not in cache, try to load from file
        if (segment == null) {
            File gpxFile = new File(storageDir, segmentId + ".gpx");
            if (gpxFile.exists()) {
                try {
                    segment = FavoriteSegmentGpxUtil.parseGpx(gpxFile);
                    if (segment != null) {
                        segmentCache.put(segmentId, segment);
                        Log.d(TAG, "Loaded segment from file: " + segmentId);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error loading segment by ID: " + segmentId, e);
                }
            }
        }

        return segment;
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
        if (segmentId == null) {
            return false;
        }

        if (segmentCache.containsKey(segmentId)) {
            return true;
        }

        File gpxFile = new File(storageDir, segmentId + ".gpx");
        return gpxFile.exists();
    }

    /**
     * Clear the cache (useful for refresh operations)
     */
    public void clearCache() {
        segmentCache.clear();
        Log.d(TAG, "Segment cache cleared");
    }

    /**
     * Get storage directory path for debugging
     */
    public String getStorageDirectoryPath() {
        return storageDir.getAbsolutePath();
    }

    /**
     * Get count of files in storage
     */
    public int getFileCount() {
        if (!storageDir.exists()) {
            return 0;
        }

        File[] files = storageDir.listFiles((dir, name) -> name.endsWith(".gpx"));
        return files != null ? files.length : 0;
    }

    /**
     * Diagnostic method to check storage health
     */
    public String getStorageDiagnostics() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== STORAGE DIAGNOSTICS ===\n");
        sb.append("Directory: ").append(storageDir.getAbsolutePath()).append("\n");
        sb.append("Exists: ").append(storageDir.exists()).append("\n");
        sb.append("Is Directory: ").append(storageDir.isDirectory()).append("\n");
        sb.append("Can Read: ").append(storageDir.canRead()).append("\n");
        sb.append("Can Write: ").append(storageDir.canWrite()).append("\n");
        sb.append("File Count: ").append(getFileCount()).append("\n");
        sb.append("Cache Size: ").append(segmentCache.size()).append("\n");
        return sb.toString();
    }
}