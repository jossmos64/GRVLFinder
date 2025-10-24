package be.kuleuven.gt.grvlfinder.maps;

import android.Manifest;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.datastore.MapDataStore;
import org.mapsforge.map.datastore.MultiMapDataStore;
import org.mapsforge.map.layer.cache.TileCache;
import org.mapsforge.map.layer.renderer.TileRendererLayer;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.rendertheme.InternalRenderTheme;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import be.kuleuven.gt.grvlfinder.offline_maps.OfflineDataManager;
import be.kuleuven.gt.grvlfinder.offline_maps.OSMStorageManager;

/**
 * FIXED: BaseMapActivity with proper initialization and compatibility
 * Now correctly handles osmdroid's List<Overlay> return type
 */
public abstract class BaseMapActivity extends AppCompatActivity {
    private static final String TAG = "BaseMapActivity";
    protected static final int REQUEST_PERMISSIONS_REQUEST_CODE = 1;

    protected org.osmdroid.views.MapView osmdroidMap;
    protected MapView mapsforgeMap;

    protected SharedPreferences prefs;
    protected OfflineDataManager offlineDataManager;
    protected MyLocationNewOverlay locationOverlay;
    protected org.osmdroid.views.MapView map;

    private TileRendererLayer tileRendererLayer;
    private boolean isOfflineMode = false;
    private ViewGroup mapContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Initialize libraries
        Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this));
        AndroidGraphicFactory.createInstance(getApplication());

        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        offlineDataManager = new OfflineDataManager(this);

        requestPermissionsIfNecessary();
    }

    /**
     * FIXED: Initialize map with proper container reference
     */
    protected void initializeMap(ViewGroup container) {
        if (container == null) {
            Log.e(TAG, "❌ Map container is null!");
            return;
        }

        this.mapContainer = container;
        configureMapTileSource();
    }

    /**
     * CRITICAL: Configure map based on downloaded files
     */
    protected void configureMapTileSource() {
        if (offlineDataManager == null) {
            offlineDataManager = new OfflineDataManager(this);
        }

        boolean shouldUseOffline = offlineDataManager.isOfflineMode();

        if (shouldUseOffline) {
            // If multiple active regions are selected, load them all together
            java.util.Set<String> active = offlineDataManager.getActiveRegionIds();
            if (active != null && !active.isEmpty()) {
                if (active.size() == 1) {
                    String only = active.iterator().next();
                    if (hasRegionMapFile(only)) {
                        Log.d(TAG, "🗺️ Switching to OFFLINE map (single active): " + only);
                        switchToMapsforge(only);
                        return;
                    }
                } else {
                    Log.d(TAG, "🗺️ Switching to OFFLINE map (multiple active): " + active);
                    switchToMapsforgeMulti(active);
                    return;
                }
            }

            // Prefer user-selected region when available
            String regionId = offlineDataManager.getPreferredRegionId();

            if (regionId != null && hasRegionMapFile(regionId)) {
                Log.d(TAG, "🗺️ Switching to OFFLINE map (preferred): " + regionId);
                switchToMapsforge(regionId);
                return;
            }

            // Fallback to first detected region
            regionId = findDownloadedRegion();

            if (regionId != null) {
                Log.d(TAG, "🗺️ Switching to OFFLINE map: " + regionId);
                switchToMapsforge(regionId);
                return;
            } else {
                Log.w(TAG, "⚠️ Offline mode enabled but no .map file found");
            }
        }

        Log.d(TAG, "🌐 Online mode: Using OSM tiles");
        switchToOsmdroid();
    }

    /**
     * Switch to Mapsforge (OFFLINE vector map)
     */
    private void switchToMapsforge(String regionId) {
        File mapFile = new File(OSMStorageManager.getMapsDirectory(this), regionId + ".map");

        if (!mapFile.exists()) {
            Log.e(TAG, "Map file doesn't exist: " + mapFile.getAbsolutePath());
            switchToOsmdroid();
            return;
        }

        try {
            // Save position if switching from osmdroid
            double lat = 50.0, lon = 10.0;
            byte zoom = 8;

            if (osmdroidMap != null) {
                GeoPoint center = (GeoPoint) osmdroidMap.getMapCenter();
                lat = center.getLatitude();
                lon = center.getLongitude();
                zoom = (byte) osmdroidMap.getZoomLevelDouble();

                // Remove osmdroid
                mapContainer.removeView(osmdroidMap);
                osmdroidMap.onDetach();
                osmdroidMap = null;
            }

            // Create Mapsforge map
            if (mapsforgeMap == null) {
                mapsforgeMap = new MapView(this);
                mapsforgeMap.setClickable(true);
                mapsforgeMap.getMapScaleBar().setVisible(true);
                mapsforgeMap.setBuiltInZoomControls(false);

                mapContainer.addView(mapsforgeMap);
            }

            // Load map file
            MapDataStore mapDataStore = new MapFile(mapFile);

            TileCache tileCache = AndroidUtil.createTileCache(
                    this,
                    "mapcache",
                    mapsforgeMap.getModel().displayModel.getTileSize(),
                    1f,
                    mapsforgeMap.getModel().frameBufferModel.getOverdrawFactor()
            );

            // Remove old layer
            if (tileRendererLayer != null) {
                mapsforgeMap.getLayerManager().getLayers().remove(tileRendererLayer);
                tileRendererLayer.onDestroy();
            }

            // Create new rendering layer
            tileRendererLayer = new TileRendererLayer(
                    tileCache,
                    mapDataStore,
                    mapsforgeMap.getModel().mapViewPosition,
                    AndroidGraphicFactory.INSTANCE
            );

            tileRendererLayer.setXmlRenderTheme(InternalRenderTheme.DEFAULT);
            mapsforgeMap.getLayerManager().getLayers().add(tileRendererLayer);

            // Set position
            mapsforgeMap.setCenter(new LatLong(lat, lon));
            mapsforgeMap.setZoomLevel(zoom);

            isOfflineMode = true;
            Log.d(TAG, "✅ OFFLINE map loaded: " + mapFile.getName());
            Log.d(TAG, "   File size: " + OSMStorageManager.formatSize(mapFile.length()));

        } catch (Exception e) {
            Log.e(TAG, "Failed to load Mapsforge map", e);
            switchToOsmdroid();
        }
    }

    /**
     * Switch to Mapsforge with multiple .map files combined.
     */
    private void switchToMapsforgeMulti(java.util.Set<String> regionIds) {
        try {
            // Save position if switching from osmdroid
            double lat = 50.0, lon = 10.0;
            byte zoom = 8;

            if (osmdroidMap != null) {
                GeoPoint center = (GeoPoint) osmdroidMap.getMapCenter();
                lat = center.getLatitude();
                lon = center.getLongitude();
                zoom = (byte) osmdroidMap.getZoomLevelDouble();

                mapContainer.removeView(osmdroidMap);
                osmdroidMap.onDetach();
                osmdroidMap = null;
            }

            // Create Mapsforge map
            if (mapsforgeMap == null) {
                mapsforgeMap = new MapView(this);
                mapsforgeMap.setClickable(true);
                mapsforgeMap.getMapScaleBar().setVisible(true);
                mapsforgeMap.setBuiltInZoomControls(false);

                mapContainer.addView(mapsforgeMap);
            }

            // Build MultiMapDataStore
            MultiMapDataStore multi = new MultiMapDataStore(MultiMapDataStore.DataPolicy.RETURN_ALL);
            File mapsDir = OSMStorageManager.getMapsDirectory(this);
            int added = 0;
            for (String id : regionIds) {
                File mapFile = new File(mapsDir, id + ".map");
                if (mapFile.exists() && mapFile.length() > 100 * 1024) {
                    multi.addMapDataStore(new MapFile(mapFile), false, false);
                    added++;
                }
            }

            if (added == 0) {
                Log.w(TAG, "No valid .map files found for active regions, falling back to online.");
                switchToOsmdroid();
                return;
            }

            TileCache tileCache = AndroidUtil.createTileCache(
                    this,
                    "mapcache",
                    mapsforgeMap.getModel().displayModel.getTileSize(),
                    1f,
                    mapsforgeMap.getModel().frameBufferModel.getOverdrawFactor()
            );

            if (tileRendererLayer != null) {
                mapsforgeMap.getLayerManager().getLayers().remove(tileRendererLayer);
                tileRendererLayer.onDestroy();
            }

            tileRendererLayer = new TileRendererLayer(
                    tileCache,
                    multi,
                    mapsforgeMap.getModel().mapViewPosition,
                    AndroidGraphicFactory.INSTANCE
            );
            tileRendererLayer.setXmlRenderTheme(InternalRenderTheme.DEFAULT);
            mapsforgeMap.getLayerManager().getLayers().add(tileRendererLayer);

            mapsforgeMap.setCenter(new LatLong(lat, lon));
            mapsforgeMap.setZoomLevel(zoom);

            isOfflineMode = true;
            Log.d(TAG, "✅ OFFLINE map loaded (multi): " + regionIds);

        } catch (Exception e) {
            Log.e(TAG, "Failed to load Mapsforge multi-map", e);
            switchToOsmdroid();
        }
    }

    /**
     * Switch to osmdroid (ONLINE raster tiles)
     */
    private void switchToOsmdroid() {
        double lat = 50.0, lon = 10.0;
        double zoom = 8.0;

        if (mapsforgeMap != null) {
            LatLong center = mapsforgeMap.getModel().mapViewPosition.getCenter();
            lat = center.latitude;
            lon = center.longitude;
            zoom = mapsforgeMap.getModel().mapViewPosition.getZoomLevel();

            // Remove Mapsforge
            if (tileRendererLayer != null) {
                mapsforgeMap.getLayerManager().getLayers().remove(tileRendererLayer);
                tileRendererLayer.onDestroy();
                tileRendererLayer = null;
            }

            mapContainer.removeView(mapsforgeMap);
            mapsforgeMap.destroyAll();
            mapsforgeMap = null;
        }

        // Create osmdroid map
        if (osmdroidMap == null) {
            osmdroidMap = new org.osmdroid.views.MapView(this);
            osmdroidMap.setTileSource(TileSourceFactory.MAPNIK);
            osmdroidMap.setMultiTouchControls(true);
            osmdroidMap.setBuiltInZoomControls(false);

            // Add location overlay
            locationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), osmdroidMap);
            locationOverlay.enableMyLocation();
            osmdroidMap.getOverlays().add(locationOverlay);

            mapContainer.addView(osmdroidMap);
        }

        // Set position
        osmdroidMap.getController().setZoom(zoom);
        osmdroidMap.getController().setCenter(new GeoPoint(lat, lon));

        // CRITICAL: Set map reference for compatibility
        map = osmdroidMap;

        isOfflineMode = false;
        Log.d(TAG, "✅ ONLINE map active");
    }

    /**
     * Find any downloaded .map file
     */
    private String findDownloadedRegion() {
        File mapsDir = OSMStorageManager.getMapsDirectory(this);
        File[] files = mapsDir.listFiles();

        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith(".map") && file.length() > 100 * 1024) {
                    String regionId = file.getName().replace(".map", "");
                    Log.d(TAG, "Found map: " + regionId + " (" +
                            OSMStorageManager.formatSize(file.length()) + ")");
                    return regionId;
                }
            }
        }

        return null;
    }

    /**
     * Check that the .map file for a given region id exists and looks valid.
     */
    private boolean hasRegionMapFile(String regionId) {
        if (regionId == null || regionId.trim().isEmpty()) return false;
        File mapFile = new File(OSMStorageManager.getMapsDirectory(this), regionId + ".map");
        return mapFile.exists() && mapFile.length() > 100 * 1024; // >100KB sanity check
    }

    /**
     * FIXED: Get currently active map view (compatibility method)
     */
    protected org.osmdroid.views.MapView getMapView() {
        return osmdroidMap;
    }

    /**
     * NEW: Get bounding box from active map (works for both types)
     */
    public org.osmdroid.util.BoundingBox getBoundingBox() {
        if (osmdroidMap != null) {
            return osmdroidMap.getBoundingBox();
        } else if (mapsforgeMap != null) {
            org.mapsforge.core.model.BoundingBox mfBox = mapsforgeMap.getBoundingBox();
            return new org.osmdroid.util.BoundingBox(
                    mfBox.maxLatitude,
                    mfBox.maxLongitude,
                    mfBox.minLatitude,
                    mfBox.minLongitude
            );
        }
        // Default fallback (centered on Belgium)
        return new org.osmdroid.util.BoundingBox(51.5, 6.4, 49.5, 2.5);
    }

    /**
     * NEW: Check if currently using Mapsforge offline mode
     */
    public boolean isUsingMapsforgeOffline() {
        return isOfflineMode && mapsforgeMap != null;
    }

    /**
     * NEW: Invalidate/refresh map (works for both types)
     */
    public void invalidateMap() {
        if (osmdroidMap != null) {
            osmdroidMap.invalidate();
        } else if (mapsforgeMap != null) {
            // Mapsforge automatically redraws, but we can force it
            mapsforgeMap.getLayerManager().redrawLayers();
        }
    }

    /**
     * FIXED: Get overlays list (only works for osmdroid)
     * Returns List<Overlay> which is the correct type
     */
    public List<Overlay> getOverlays() {
        if (osmdroidMap != null) {
            return osmdroidMap.getOverlays();
        }
        // Return empty list if using Mapsforge (overlays work differently)
        return new ArrayList<>();
    }

    /**
     * NEW: Get current map center (works for both map types)
     */
    public GeoPoint getCurrentCenter() {
        if (osmdroidMap != null) {
            return (GeoPoint) osmdroidMap.getMapCenter();
        } else if (mapsforgeMap != null) {
            LatLong center = mapsforgeMap.getModel().mapViewPosition.getCenter();
            return new GeoPoint(center.latitude, center.longitude);
        }
        return new GeoPoint(50.0, 10.0); // Default
    }

    /**
     * NEW: Get current zoom level (works for both map types)
     */
    public double getCurrentZoom() {
        if (osmdroidMap != null) {
            return osmdroidMap.getZoomLevelDouble();
        } else if (mapsforgeMap != null) {
            return mapsforgeMap.getModel().mapViewPosition.getZoomLevel();
        }
        return 8.0; // Default
    }

    private void requestPermissionsIfNecessary() {
        String[] permissions = {
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.INTERNET
        };

        List<String> listPermissionsNeeded = new ArrayList<>();
        for (String perm : permissions) {
            if (ContextCompat.checkSelfPermission(this, perm) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED) {
                listPermissionsNeeded.add(perm);
            }
        }

        if (!listPermissionsNeeded.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    listPermissionsNeeded.toArray(new String[0]),
                    REQUEST_PERMISSIONS_REQUEST_CODE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (osmdroidMap != null) {
            osmdroidMap.onResume();
        }
        if (locationOverlay != null) {
            locationOverlay.enableMyLocation();
        }
        // Reconfigure in case settings changed
        configureMapTileSource();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (osmdroidMap != null) {
            osmdroidMap.onPause();
        }
        if (locationOverlay != null) {
            locationOverlay.disableMyLocation();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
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