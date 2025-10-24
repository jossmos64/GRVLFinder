package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.Log;
import org.osmdroid.views.MapView;
import java.io.File;
import java.util.List;

public class OfflineDataManager {
    private static final String TAG = "OfflineDataManager";
    private static final String PREF_USE_OFFLINE_ROAD_DATA = "use_offline_road_data";
    private static final String PREF_USE_OFFLINE_MODE = "use_offline_mode";
    private static final String PREF_AUTO_SWITCH_OFFLINE = "auto_switch_offline";

    private final Context context;
    private final SharedPreferences prefs;

    public OfflineDataManager(Context context) {
        this.context = context;
        this.prefs = PreferenceManager.getDefaultSharedPreferences(context);
    }

    // ==================== ROAD DATA SETTINGS ====================

    public void setUseOfflineRoadData(boolean enabled) {
        prefs.edit().putBoolean(PREF_USE_OFFLINE_ROAD_DATA, enabled).apply();
        Log.d(TAG, "Offline road data " + (enabled ? "enabled" : "disabled"));
    }

    public boolean shouldUseOfflineRoadData() {
        return prefs.getBoolean(PREF_USE_OFFLINE_ROAD_DATA, false);
    }

    // ==================== MAP TILES SETTINGS ====================

    public void setOfflineMode(boolean enabled) {
        prefs.edit().putBoolean(PREF_USE_OFFLINE_MODE, enabled).apply();
        Log.d(TAG, "Offline mode " + (enabled ? "enabled (cached tiles only)" : "disabled"));
    }

    public boolean isOfflineMode() {
        return prefs.getBoolean(PREF_USE_OFFLINE_MODE, false);
    }

    public void setAutoSwitchToOffline(boolean enabled) {
        prefs.edit().putBoolean(PREF_AUTO_SWITCH_OFFLINE, enabled).apply();
    }

    public boolean isAutoSwitchEnabled() {
        return prefs.getBoolean(PREF_AUTO_SWITCH_OFFLINE, true);
    }

    // ==================== DATA AVAILABILITY ====================

    public boolean hasOfflineRoadData() {
        OfflineOverpassProvider provider = new OfflineOverpassProvider(context);
        return !provider.getAvailableRegions().isEmpty();
    }

    public long getTileCacheSize() {
        File tileCache = new File(context.getCacheDir(), "osmdroid/tiles");
        return OSMStorageManager.getDirectorySize(tileCache);
    }

    public int getCachedTileCount() {
        File tileCache = new File(context.getCacheDir(), "osmdroid/tiles");
        return countFiles(tileCache);
    }

    private int countFiles(File dir) {
        int count = 0;
        if (dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File file : files) {
                    count += file.isDirectory() ? countFiles(file) : 1;
                }
            }
        }
        return count;
    }

    // ==================== STATUS ====================

    public OfflineDataStatus getStatus() {
        OfflineOverpassProvider roadProvider = new OfflineOverpassProvider(context);
        List<String> roadRegions = roadProvider.getAvailableRegions();

        long roadDataSize = 0;
        File mapsDir = OSMStorageManager.getMapsDirectory(context);
        File[] files = mapsDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith("_osm_data.db")) {
                    roadDataSize += file.length();
                }
            }
        }

        long tileCacheSize = getTileCacheSize();
        int cachedTiles = getCachedTileCount();

        return new OfflineDataStatus(
                roadRegions.size(),
                roadDataSize,
                tileCacheSize,
                cachedTiles,
                shouldUseOfflineRoadData(),
                isOfflineMode()
        );
    }

    // ==================== COMPATIBILITY METHODS (DEPRECATED) ====================

    @Deprecated
    public boolean shouldUseOfflineMaps() {
        return shouldUseOfflineRoadData();
    }

    @Deprecated
    public void setUseOfflineMaps(boolean enabled) {
        setUseOfflineRoadData(enabled);
    }

    @Deprecated
    public boolean shouldUseOfflineMapTiles() {
        return isOfflineMode();
    }

    @Deprecated
    public void setUseOfflineMapTiles(boolean enabled) {
        setOfflineMode(enabled);
    }

    /**
     * COMPATIBILITY: Configure map view
     * NOTE: osmdroid 6.1.x doesn't have setUseDataConnection()
     * We control this through tile source instead
     */
    @Deprecated
    public boolean configureMapView(MapView mapView) {
        if (isOfflineMode()) {
            // In offline mode, map should use cached tiles
            // This is handled by BaseMapActivity.configureMapTileSource()
            Log.d(TAG, "📴 Offline mode active");
            return true;
        } else {
            Log.d(TAG, "🌐 Online mode active");
            return false;
        }
    }

    @Deprecated
    public boolean configureMapViewForLocation(MapView mapView, double lat, double lon) {
        return configureMapView(mapView);
    }

    // ==================== STATUS CLASS ====================

    public static class OfflineDataStatus {
        public final int roadDataRegionsCount;
        public final long roadDataSize;
        public final long tileCacheSize;
        public final int cachedTileCount;
        public final boolean offlineRoadDataEnabled;
        public final boolean offlineModeEnabled;

        // COMPATIBILITY: Legacy field names
        @Deprecated public final int mapTileRegionsCount;
        @Deprecated public final long mapTilesSize;
        @Deprecated public final boolean offlineTilesEnabled;

        public OfflineDataStatus(int roadDataRegionsCount, long roadDataSize,
                                 long tileCacheSize, int cachedTileCount,
                                 boolean offlineRoadDataEnabled, boolean offlineModeEnabled) {
            this.roadDataRegionsCount = roadDataRegionsCount;
            this.roadDataSize = roadDataSize;
            this.tileCacheSize = tileCacheSize;
            this.cachedTileCount = cachedTileCount;
            this.offlineRoadDataEnabled = offlineRoadDataEnabled;
            this.offlineModeEnabled = offlineModeEnabled;

            // COMPATIBILITY: Map old names to new values
            this.mapTileRegionsCount = roadDataRegionsCount;
            this.mapTilesSize = tileCacheSize;
            this.offlineTilesEnabled = offlineModeEnabled;
        }

        public long getTotalSize() {
            return roadDataSize + tileCacheSize;
        }

        public String getFormattedTotalSize() {
            return OSMStorageManager.formatSize(getTotalSize());
        }

        public boolean hasAnyOfflineData() {
            return roadDataRegionsCount > 0 || cachedTileCount > 0;
        }

        public boolean isFullyOffline() {
            return offlineRoadDataEnabled && roadDataRegionsCount > 0 && offlineModeEnabled;
        }
    }
}