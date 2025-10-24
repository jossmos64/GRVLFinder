package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.util.Log;

/**
 * Checks if OSM regions are already downloaded
 * SIMPLIFIED: No longer implements interface
 */
public class OSMRegionChecker {
    private static final String TAG = "OSMRegionChecker";
    private final Context context;

    public OSMRegionChecker(Context context) {
        this.context = context;
    }

    /**
     * Check if a region is already downloaded and valid
     */
    public boolean isRegionDownloaded(String regionId) {
        OfflineOverpassProvider provider = new OfflineOverpassProvider(context);
        boolean downloaded = provider.hasOfflineDataForRegion(regionId);
        Log.d(TAG, "Region " + regionId + " is " + (downloaded ? "available" : "not available"));
        return downloaded;
    }

    /**
     * Validate that a downloaded file is actually usable
     */
    public boolean validateRegionFile(String regionId) {
        if (!isRegionDownloaded(regionId)) {
            return false;
        }

        // Check database has roads
        OfflineOverpassProvider provider = new OfflineOverpassProvider(context);
        int roadCount = provider.getRoadCount(regionId);
        boolean valid = roadCount > 0;

        if (!valid) {
            Log.w(TAG, "Region " + regionId + " database is empty or corrupted");
        }

        return valid;
    }
}