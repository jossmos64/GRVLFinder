package be.kuleuven.gt.grvlfinder.elevation;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Centralized manager for elevation tile storage
 * FIXED: Now uses external app-specific storage
 * Path: /storage/emulated/0/Android/data/be.kuleuven.gt.grvlfinder/files/elevation_tiles/
 */
public class ElevationStorageManager {
    private static final String TAG = "ElevationStorageManager";

    // Custom directory name for elevation tiles
    private static final String TILES_DIR_NAME = "elevation_tiles";

    private static File tilesDirectory = null;
    private static Context appContext = null;

    /**
     * Initialize the storage manager (call this in Application.onCreate() or first activity)
     */
    public static void initialize(Context context) {
        if (appContext == null) {
            appContext = context.getApplicationContext();

            // FIXED: Use external files directory instead of internal
            // This creates: /storage/emulated/0/Android/data/be.kuleuven.gt.grvlfinder/files/elevation_tiles/
            File externalFilesDir = appContext.getExternalFilesDir(null);

            if (externalFilesDir != null) {
                tilesDirectory = new File(externalFilesDir, TILES_DIR_NAME);
            } else {
                // Fallback to internal storage if external is unavailable
                Log.w(TAG, "External storage unavailable, using internal storage");
                tilesDirectory = new File(appContext.getFilesDir(), TILES_DIR_NAME);
            }

            if (!tilesDirectory.exists()) {
                boolean created = tilesDirectory.mkdirs();
                Log.d(TAG, "Created tiles directory: " + tilesDirectory.getAbsolutePath() + " (success=" + created + ")");
            }

            Log.i(TAG, "✓ Initialized elevation storage at: " + tilesDirectory.getAbsolutePath());
            Log.i(TAG, "  Exists: " + tilesDirectory.exists());
            Log.i(TAG, "  Writable: " + tilesDirectory.canWrite());
            Log.i(TAG, "  Readable: " + tilesDirectory.canRead());

            logStorageStatus();
        }
    }

    /**
     * Get the tiles directory (creates if doesn't exist)
     */
    public static File getTilesDirectory(Context context) {
        if (tilesDirectory == null) {
            initialize(context);
        }

        // Ensure directory exists
        if (!tilesDirectory.exists()) {
            boolean created = tilesDirectory.mkdirs();
            Log.d(TAG, "Re-created tiles directory: " + created);
        }

        return tilesDirectory;
    }

    /**
     * Get a specific tile file
     */
    public static File getTileFile(Context context, String tileName) {
        return new File(getTilesDirectory(context), tileName);
    }

    /**
     * Check if a tile exists and is valid
     */
    public static boolean isTileAvailable(Context context, String tileName) {
        File tileFile = getTileFile(context, tileName);
        boolean exists = tileFile.exists();
        long size = exists ? tileFile.length() : 0;

        boolean valid = exists && size > 1000000; // At least 1MB

        if (!valid && exists) {
            Log.w(TAG, "Tile exists but invalid size: " + tileName + " (" + size + " bytes)");
        }

        return valid;
    }

    /**
     * Get list of all downloaded tiles
     */
    public static List<String> getDownloadedTiles(Context context) {
        List<String> tiles = new ArrayList<>();
        File[] files = getTilesDirectory(context).listFiles();

        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith(".hgt") && file.length() > 1000000) {
                    tiles.add(file.getName());
                }
            }
        }

        return tiles;
    }

    /**
     * Get total size of all tiles
     */
    public static long getTotalSize(Context context) {
        long total = 0;
        File[] files = getTilesDirectory(context).listFiles();

        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith(".hgt")) {
                    total += file.length();
                }
            }
        }

        return total;
    }

    /**
     * Delete a specific tile
     */
    public static boolean deleteTile(Context context, String tileName) {
        File tileFile = getTileFile(context, tileName);
        boolean deleted = tileFile.delete();

        if (deleted) {
            Log.d(TAG, "Deleted tile: " + tileName);
        }

        return deleted;
    }

    /**
     * Delete all tiles
     */
    public static void deleteAllTiles(Context context) {
        File[] files = getTilesDirectory(context).listFiles();
        int deleted = 0;

        if (files != null) {
            for (File file : files) {
                if (file.delete()) {
                    deleted++;
                }
            }
        }

        Log.i(TAG, "Deleted " + deleted + " tiles");
    }

    /**
     * Get storage statistics
     */
    public static StorageStats getStats(Context context) {
        List<String> tiles = getDownloadedTiles(context);
        long size = getTotalSize(context);

        return new StorageStats(tiles.size(), size, getTilesDirectory(context).getAbsolutePath());
    }

    /**
     * Log current storage status for debugging
     */
    public static void logStorageStatus() {
        if (tilesDirectory == null) {
            Log.w(TAG, "Storage not initialized");
            return;
        }

        Log.d(TAG, "=== Elevation Storage Status ===");
        Log.d(TAG, "Directory: " + tilesDirectory.getAbsolutePath());
        Log.d(TAG, "Exists: " + tilesDirectory.exists());
        Log.d(TAG, "Writable: " + tilesDirectory.canWrite());
        Log.d(TAG, "Readable: " + tilesDirectory.canRead());

        File[] files = tilesDirectory.listFiles();
        if (files != null) {
            int validTiles = 0;
            int invalidTiles = 0;
            long totalSize = 0;

            for (File file : files) {
                if (file.getName().endsWith(".hgt")) {
                    if (file.length() > 1000000) {
                        validTiles++;
                        totalSize += file.length();
                    } else {
                        invalidTiles++;
                        Log.w(TAG, "Invalid tile (too small): " + file.getName() +
                                " (" + file.length() + " bytes)");
                    }
                }
            }

            Log.d(TAG, "Total files: " + files.length);
            Log.d(TAG, "Valid tiles: " + validTiles);
            Log.d(TAG, "Invalid tiles: " + invalidTiles);
            Log.d(TAG, "Total size: " + String.format("%.1f MB", totalSize / 1024.0 / 1024.0));

            // Log first 10 tiles for debugging
            if (validTiles > 0) {
                Log.d(TAG, "Sample tiles:");
                int count = 0;
                for (File file : files) {
                    if (file.getName().endsWith(".hgt") && file.length() > 1000000 && count < 10) {
                        Log.d(TAG, "  ✓ " + file.getName() + " (" +
                                String.format("%.1f MB", file.length() / 1024.0 / 1024.0) + ")");
                        count++;
                    }
                }
            }
        } else {
            Log.w(TAG, "Directory is empty or cannot be read");
        }
        Log.d(TAG, "================================");
    }

    /**
     * Storage statistics data class
     */
    public static class StorageStats {
        public final int tileCount;
        public final long totalBytes;
        public final String directoryPath;

        public StorageStats(int tileCount, long totalBytes, String directoryPath) {
            this.tileCount = tileCount;
            this.totalBytes = totalBytes;
            this.directoryPath = directoryPath;
        }

        public String getSizeFormatted() {
            return String.format("%.1f MB", totalBytes / 1024.0 / 1024.0);
        }

        @Override
        public String toString() {
            return tileCount + " tiles (" + getSizeFormatted() + ")";
        }
    }
}