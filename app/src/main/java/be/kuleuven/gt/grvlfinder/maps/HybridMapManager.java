package be.kuleuven.gt.grvlfinder.maps;

import android.content.Context;
import android.util.Log;
import android.view.ViewGroup;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.datastore.MapDataStore;
import org.mapsforge.map.layer.cache.TileCache;
import org.mapsforge.map.layer.renderer.TileRendererLayer;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.rendertheme.InternalRenderTheme;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import java.io.File;
import be.kuleuven.gt.grvlfinder.offline_maps.OfflineDataManager;
import be.kuleuven.gt.grvlfinder.offline_maps.OSMStorageManager;

/**
 * Manages switching between online (osmdroid) and offline (Mapsforge) maps
 */
public class HybridMapManager {
    private static final String TAG = "HybridMapManager";

    private final Context context;
    private final ViewGroup mapContainer;
    private final OfflineDataManager offlineDataManager;

    private org.osmdroid.views.MapView osmdroidMap;
    private MapView mapsforgeMap;
    private TileRendererLayer tileRendererLayer;

    private boolean isOfflineMode = false;

    public HybridMapManager(Context context, ViewGroup mapContainer) {
        this.context = context;
        this.mapContainer = mapContainer;
        this.offlineDataManager = new OfflineDataManager(context);

        // Initialize Mapsforge graphics
        AndroidGraphicFactory.createInstance(context.getApplicationContext());
    }

    /**
     * Initialize with online map (default)
     */
    public org.osmdroid.views.MapView initializeOnlineMap() {
        if (osmdroidMap == null) {
            osmdroidMap = new org.osmdroid.views.MapView(context);
            osmdroidMap.setTileSource(TileSourceFactory.MAPNIK);
            osmdroidMap.setMultiTouchControls(true);
            osmdroidMap.setBuiltInZoomControls(false);

            mapContainer.addView(osmdroidMap);

            // Default position
            osmdroidMap.getController().setZoom(6.0);
            osmdroidMap.getController().setCenter(new GeoPoint(50.0, 10.0));

            Log.d(TAG, "✅ Online map initialized");
        }

        isOfflineMode = false;
        return osmdroidMap;
    }

    /**
     * Switch to offline Mapsforge map
     */
    public boolean switchToOfflineMap(String regionId) {
        File mapFile = new File(OSMStorageManager.getMapsDirectory(context),
                regionId + ".map");

        if (!mapFile.exists() || mapFile.length() < 1024 * 1024) {
            Log.e(TAG, "Map file not found: " + mapFile.getAbsolutePath());
            return false;
        }

        try {
            // Save current position if online map is active
            double lat = 50.0, lon = 10.0;
            double zoom = 6.0;

            if (osmdroidMap != null) {
                GeoPoint center = (GeoPoint) osmdroidMap.getMapCenter();
                lat = center.getLatitude();
                lon = center.getLongitude();
                zoom = osmdroidMap.getZoomLevelDouble();

                // Remove online map
                mapContainer.removeView(osmdroidMap);
                osmdroidMap.onDetach();
                osmdroidMap = null;
            }

            // Create Mapsforge map
            if (mapsforgeMap == null) {
                mapsforgeMap = new MapView(context);
                mapsforgeMap.setClickable(true);
                mapsforgeMap.getMapScaleBar().setVisible(true);
                mapsforgeMap.setBuiltInZoomControls(false);

                mapContainer.addView(mapsforgeMap);
            }

            // Load map file
            MapDataStore mapDataStore = new MapFile(mapFile);

            TileCache tileCache = AndroidUtil.createTileCache(
                    context,
                    "mapcache",
                    mapsforgeMap.getModel().displayModel.getTileSize(),
                    1f,
                    mapsforgeMap.getModel().frameBufferModel.getOverdrawFactor()
            );

            // Clear existing layer
            if (tileRendererLayer != null) {
                mapsforgeMap.getLayerManager().getLayers().remove(tileRendererLayer);
                tileRendererLayer.onDestroy();
            }

            tileRendererLayer = new TileRendererLayer(
                    tileCache,
                    mapDataStore,
                    mapsforgeMap.getModel().mapViewPosition,
                    AndroidGraphicFactory.INSTANCE
            );

            tileRendererLayer.setXmlRenderTheme(InternalRenderTheme.DEFAULT);
            mapsforgeMap.getLayerManager().getLayers().add(tileRendererLayer);

            // Restore position
            mapsforgeMap.setCenter(new LatLong(lat, lon));
            mapsforgeMap.setZoomLevel((byte) Math.round(zoom));

            isOfflineMode = true;
            Log.d(TAG, "✅ Switched to offline map: " + regionId);
            return true;

        } catch (Exception e) {
            Log.e(TAG, "Error loading offline map", e);
            return false;
        }
    }

    /**
     * Switch back to online map
     */
    public void switchToOnlineMap() {
        // Save position if offline map is active
        double lat = 50.0, lon = 10.0;
        double zoom = 6.0;

        if (mapsforgeMap != null) {
            LatLong center = mapsforgeMap.getModel().mapViewPosition.getCenter();
            lat = center.latitude;
            lon = center.longitude;
            zoom = mapsforgeMap.getModel().mapViewPosition.getZoomLevel();

            // Remove offline map
            if (tileRendererLayer != null) {
                mapsforgeMap.getLayerManager().getLayers().remove(tileRendererLayer);
                tileRendererLayer.onDestroy();
                tileRendererLayer = null;
            }

            mapContainer.removeView(mapsforgeMap);
            mapsforgeMap.destroyAll();
            mapsforgeMap = null;
        }

        // Create online map
        osmdroidMap = new org.osmdroid.views.MapView(context);
        osmdroidMap.setTileSource(TileSourceFactory.MAPNIK);
        osmdroidMap.setMultiTouchControls(true);
        osmdroidMap.setBuiltInZoomControls(false);
        osmdroidMap.setUseDataConnection(true);

        mapContainer.addView(osmdroidMap);

        // Restore position
        osmdroidMap.getController().setZoom(zoom);
        osmdroidMap.getController().setCenter(new GeoPoint(lat, lon));

        isOfflineMode = false;
        Log.d(TAG, "✅ Switched to online map");
    }

    /**
     * Get current map (either osmdroid or mapsforge)
     */
    public org.osmdroid.views.MapView getOsmdroidMap() {
        return osmdroidMap;
    }

    public MapView getMapsforgeMap() {
        return mapsforgeMap;
    }

    public boolean isOfflineMode() {
        return isOfflineMode;
    }

    /**
     * Cleanup
     */
    public void destroy() {
        if (osmdroidMap != null) {
            osmdroidMap.onDetach();
        }

        if (mapsforgeMap != null) {
            if (tileRendererLayer != null) {
                tileRendererLayer.onDestroy();
            }
            mapsforgeMap.destroyAll();
        }

        AndroidGraphicFactory.clearResourceMemoryCache();
    }
}