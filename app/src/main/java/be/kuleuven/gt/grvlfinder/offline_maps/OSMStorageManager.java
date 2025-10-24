package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Manages offline OSM map storage
 */
public class OSMStorageManager {
    private static final String TAG = "OSMStorageManager";
    private static final String OSM_DIR = "offline_maps";
    private static final String TEMP_DIR = "temp";

    public static File getMapsDirectory(Context context) {
        File dir = new File(context.getFilesDir(), OSM_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
            Log.d(TAG, "Created maps directory: " + dir.getAbsolutePath());
        }
        return dir;
    }

    public static File getTempDirectory(Context context) {
        File dir = new File(getMapsDirectory(context), TEMP_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static File getRegionFile(Context context, String regionId) {
        return new File(getMapsDirectory(context), regionId + ".mbtiles");
    }

    public static boolean isRegionDownloaded(Context context, String regionId) {
        File file = getRegionFile(context, regionId);
        boolean exists = file.exists() && file.length() > 1000000;
        Log.d(TAG, "Region " + regionId + " downloaded: " + exists);
        return exists;
    }

    public static List<String> getDownloadedRegions(Context context) {
        List<String> regions = new ArrayList<>();
        File mapsDir = getMapsDirectory(context);

        File[] files = mapsDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().endsWith(".mbtiles")) {
                    String regionId = file.getName().replace(".mbtiles", "");
                    regions.add(regionId);
                }
            }
        }

        Log.d(TAG, "Found " + regions.size() + " downloaded regions");
        return regions;
    }

    public static boolean deleteRegion(Context context, String regionId) {
        File file = getRegionFile(context, regionId);
        if (file.exists()) {
            boolean deleted = file.delete();
            Log.d(TAG, "Deleted region " + regionId + ": " + deleted);
            return deleted;
        }
        return false;
    }

    public static void deleteAllRegions(Context context) {
        File mapsDir = getMapsDirectory(context);
        File[] files = mapsDir.listFiles();

        int count = 0;
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().endsWith(".mbtiles")) {
                    if (file.delete()) {
                        count++;
                    }
                }
            }
        }

        Log.d(TAG, "Deleted " + count + " regions");
    }

    public static long getTotalSize(Context context) {
        File mapsDir = getMapsDirectory(context);
        File[] files = mapsDir.listFiles();

        long totalSize = 0;
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().endsWith(".mbtiles")) {
                    totalSize += file.length();
                }
            }
        }

        return totalSize;
    }

    public static long getRegionSize(Context context, String regionId) {
        File file = getRegionFile(context, regionId);
        return file.exists() ? file.length() : 0;
    }

    /**
     * Get size of directory recursively
     */
    public static long getDirectorySize(File directory) {
        long size = 0;
        if (directory.isDirectory()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        size += getDirectorySize(file);
                    } else {
                        size += file.length();
                    }
                }
            }
        }
        return size;
    }

    /**
     * Delete directory recursively
     */
    public static void deleteDirectory(File directory) {
        if (directory.isDirectory()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        deleteDirectory(file);
                    } else {
                        file.delete();
                    }
                }
            }
        }
        directory.delete();
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    public static void cleanupTempFiles(Context context) {
        File tempDir = getTempDirectory(context);
        File[] files = tempDir.listFiles();

        int count = 0;
        if (files != null) {
            for (File file : files) {
                if (file.delete()) {
                    count++;
                }
            }
        }

        if (count > 0) {
            Log.d(TAG, "Cleaned up " + count + " temporary files");
        }
    }

    public static long getAvailableSpace(Context context) {
        File dir = getMapsDirectory(context);
        return dir.getUsableSpace();
    }

    public static boolean hasEnoughSpace(Context context, long requiredBytes) {
        long available = getAvailableSpace(context);
        long buffer = 100 * 1024 * 1024; // 100MB buffer
        return available > (requiredBytes + buffer);
    }
}