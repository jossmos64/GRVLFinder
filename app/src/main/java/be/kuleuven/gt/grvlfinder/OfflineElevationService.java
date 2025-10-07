package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.util.Log;
import org.osmdroid.util.GeoPoint;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;

/**
 * Offline elevation service using SRTM HGT files from assets
 */
public class OfflineElevationService {
    private static final String TAG = "OfflineElevationService";

    private Context context;
    private File cacheDir;
    private Map<String, SRTMTile> loadedTiles = new HashMap<>();

    // SRTM3 = 1201x1201 points per tile (3 arc-seconds)
    private static final int SRTM3_SIZE = 1201;

    public OfflineElevationService(Context context) {
        this.context = context;
        this.cacheDir = new File(context.getFilesDir(), "srtm_cache");
        if (!cacheDir.exists()) {
            cacheDir.mkdirs();
        }
    }

    /**
     * Get elevation for a single point
     */
    public double getElevation(GeoPoint point) {
        try {
            String tileName = getTileName(point.getLatitude(), point.getLongitude());

            // Load tile if not already loaded
            SRTMTile tile = loadedTiles.get(tileName);
            if (tile == null) {
                tile = loadTile(tileName);
                if (tile != null) {
                    loadedTiles.put(tileName, tile);
                    Log.d(TAG, "Loaded tile: " + tileName);
                }
            }

            if (tile == null) {
                Log.w(TAG, "No tile available for: " + tileName);
                return 0.0;
            }

            return tile.getElevation(point.getLatitude(), point.getLongitude());

        } catch (Exception e) {
            Log.e(TAG, "Error getting elevation", e);
            return 0.0;
        }
    }

    /**
     * Get tile name for coordinates
     * Example: N50E004.hgt for lat=50.5, lon=4.5
     */
    private String getTileName(double lat, double lon) {
        int latInt = (int) Math.floor(lat);
        int lonInt = (int) Math.floor(lon);

        String latStr = (latInt >= 0 ? "N" : "S") + String.format("%02d", Math.abs(latInt));
        String lonStr = (lonInt >= 0 ? "E" : "W") + String.format("%03d", Math.abs(lonInt));

        return latStr + lonStr + ".hgt";
    }

    /**
     * Load SRTM tile - first try cache, then assets
     */
    private SRTMTile loadTile(String tileName) {
        // Try to load from cache first
        File cachedFile = new File(cacheDir, tileName);
        if (cachedFile.exists()) {
            try {
                return new SRTMTile(cachedFile);
            } catch (Exception e) {
                Log.w(TAG, "Failed to load cached tile, trying assets", e);
            }
        }

        // Try to load from assets
        try {
            return loadTileFromAssets(tileName);
        } catch (Exception e) {
            Log.e(TAG, "Failed to load tile from assets: " + tileName, e);
            return null;
        }
    }

    /**
     * Load tile from assets and cache it
     */
    private SRTMTile loadTileFromAssets(String tileName) throws IOException {
        String assetPath = "srtm_tiles/" + tileName;

        Log.d(TAG, "Loading tile from assets: " + assetPath);

        InputStream is = null;
        FileOutputStream fos = null;

        try {
            // Open from assets
            is = context.getAssets().open(assetPath);

            // Cache file for faster future access
            File cachedFile = new File(cacheDir, tileName);
            fos = new FileOutputStream(cachedFile);

            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                fos.write(buffer, 0, bytesRead);
            }

            fos.flush();
            fos.close();
            is.close();

            Log.d(TAG, "Cached tile: " + tileName);

            // Now load from cache
            return new SRTMTile(cachedFile);

        } finally {
            if (is != null) {
                try { is.close(); } catch (IOException e) { }
            }
            if (fos != null) {
                try { fos.close(); } catch (IOException e) { }
            }
        }
    }

    /**
     * Clear all cached tiles from memory
     */
    public void clearCache() {
        loadedTiles.clear();
    }

    /**
     * SRTM Tile data structure
     */
    private static class SRTMTile {
        private short[][] elevations;
        private int baseLat;
        private int baseLon;

        public SRTMTile(File file) throws IOException {
            // Read HGT file
            FileInputStream fis = new FileInputStream(file);
            byte[] buffer = new byte[(int) file.length()];
            fis.read(buffer);
            fis.close();

            // Parse filename to get base coordinates
            String name = file.getName();
            char latHemi = name.charAt(0);
            char lonHemi = name.charAt(3);
            baseLat = Integer.parseInt(name.substring(1, 3));
            baseLon = Integer.parseInt(name.substring(4, 7));

            if (latHemi == 'S') baseLat = -baseLat;
            if (lonHemi == 'W') baseLon = -baseLon;

            // Parse elevation data
            elevations = new short[SRTM3_SIZE][SRTM3_SIZE];

            ByteBuffer bb = ByteBuffer.wrap(buffer);
            bb.order(ByteOrder.BIG_ENDIAN);

            for (int row = 0; row < SRTM3_SIZE; row++) {
                for (int col = 0; col < SRTM3_SIZE; col++) {
                    elevations[row][col] = bb.getShort();
                }
            }

            Log.d(TAG, "Loaded tile: " + name + " (base: " + baseLat + "," + baseLon + ")");
        }

        /**
         * Get elevation at specific coordinates using bilinear interpolation
         */
        public double getElevation(double lat, double lon) {
            // Calculate position within tile (0.0 to 1.0)
            double latFraction = lat - baseLat;
            double lonFraction = lon - baseLon;

            // Convert to array indices
            double row = (1.0 - latFraction) * (SRTM3_SIZE - 1);
            double col = lonFraction * (SRTM3_SIZE - 1);

            int row0 = (int) Math.floor(row);
            int col0 = (int) Math.floor(col);
            int row1 = Math.min(row0 + 1, SRTM3_SIZE - 1);
            int col1 = Math.min(col0 + 1, SRTM3_SIZE - 1);

            // Bilinear interpolation
            double rowFrac = row - row0;
            double colFrac = col - col0;

            double elev00 = elevations[row0][col0];
            double elev01 = elevations[row0][col1];
            double elev10 = elevations[row1][col0];
            double elev11 = elevations[row1][col1];

            // Handle void data (-32768)
            if (elev00 == -32768 || elev01 == -32768 ||
                    elev10 == -32768 || elev11 == -32768) {
                // Return nearest valid value or 0
                if (elev00 != -32768) return elev00;
                if (elev01 != -32768) return elev01;
                if (elev10 != -32768) return elev10;
                if (elev11 != -32768) return elev11;
                return 0.0;
            }

            double elev0 = elev00 * (1 - colFrac) + elev01 * colFrac;
            double elev1 = elev10 * (1 - colFrac) + elev11 * colFrac;

            return elev0 * (1 - rowFrac) + elev1 * rowFrac;
        }
    }
}