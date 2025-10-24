package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.util.Log;

import java.util.List;

/**
 * SIMPLIFIED: Removed map tile downloading
 * Now focuses only on coordinating road data downloads
 */
public class OSMTileDownloader {
    private static final String TAG = "OSMTileDownloader";

    private final Context context;

    public OSMTileDownloader(Context context) {
        this.context = context;
    }

    /**
     * "Download region" now means downloading ROAD DATA only
     * Map tiles remain online
     */
    public void downloadRegion(OSMRegionProvider.Region region, DownloadCallback callback) {
        Log.d(TAG, "Note: Downloading road data only (map tiles are online)");
        // This method is called by your UI but doesn't download tiles anymore
        // The actual road data download happens in OfflineMapsActivity
        callback.onStart(region.name + " - Road Data");
        callback.onComplete("Ready to download " + region.name);
    }

    public void cancelDownload() {
        // No-op for compatibility
    }

    /**
     * Check if region data is downloaded
     */
    public boolean isRegionDownloaded(String regionId) {
        OfflineOverpassProvider provider = new OfflineOverpassProvider(context);
        return provider.hasOfflineDataForRegion(regionId);
    }

    /**
     * Get downloaded regions (road data)
     */
    public List<String> getDownloadedRegions() {
        OfflineOverpassProvider provider = new OfflineOverpassProvider(context);
        return provider.getAvailableRegions();
    }

    /**
     * Delete region data
     */
    public boolean deleteRegion(String regionId) {
        java.io.File dbFile = new java.io.File(
                OSMStorageManager.getMapsDirectory(context),
                regionId + "_osm_data.db"
        );

        if (dbFile.exists()) {
            boolean deleted = dbFile.delete();
            Log.d(TAG, "Deleted road data for " + regionId + ": " + deleted);
            return deleted;
        }
        return false;
    }

    /**
     * Delete all regions
     */
    public void deleteAllRegions() {
        java.io.File mapsDir = OSMStorageManager.getMapsDirectory(context);
        java.io.File[] files = mapsDir.listFiles();

        if (files != null) {
            for (java.io.File file : files) {
                if (file.getName().endsWith("_osm_data.db")) {
                    file.delete();
                }
            }
        }
    }

    /**
     * Get total size of road data
     */
    public long getTotalSize() {
        long total = 0;
        java.io.File mapsDir = OSMStorageManager.getMapsDirectory(context);
        java.io.File[] files = mapsDir.listFiles();

        if (files != null) {
            for (java.io.File file : files) {
                if (file.getName().endsWith("_osm_data.db")) {
                    total += file.length();
                }
            }
        }

        return total;
    }

    /**
     * Get size of specific region
     */
    public long getRegionSize(String regionId) {
        java.io.File dbFile = new java.io.File(
                OSMStorageManager.getMapsDirectory(context),
                regionId + "_osm_data.db"
        );

        return dbFile.exists() ? dbFile.length() : 0;
    }

    public void cleanupTempFiles() {
        OSMStorageManager.cleanupTempFiles(context);
    }

    /**
     * Callback interface
     */
    public interface DownloadCallback {
        void onStart(String message);
        void onProgress(int percentage, String status);
        void onRegionFailed(String regionName);
        void onComplete(String message);
        void onError(String error);
    }
}