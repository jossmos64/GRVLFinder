package be.kuleuven.gt.grvlfinder.data_utils;

import android.content.Context;

/**
 * Checks if SRTM zones are already downloaded
 * Single Responsibility: Zone availability verification
 */
public class SRTMZoneChecker implements IZoneChecker {
    private final Context context;

    public SRTMZoneChecker(Context context) {
        this.context = context;
    }

    /**
     * Check if a zone is already downloaded
     * Conservative approach: returns false to ensure coverage
     */
    @Override
    public boolean isZoneDownloaded(String zoneCode) {
        // Conservative: re-download to ensure coverage
        // This matches the original behavior
        return false;
    }

    // Future enhancement: implement actual checking
    // public boolean isZoneDownloaded(String zoneCode) {
    //     File tilesDir = ElevationStorageManager.getTilesDirectory(context);
    //     File[] files = tilesDir.listFiles();
    //     if (files == null) return false;
    //
    //     for (File file : files) {
    //         if (file.getName().startsWith(zoneCode) && file.getName().endsWith(".hgt")) {
    //             return true;
    //         }
    //     }
    //     return false;
    // }
}