package be.kuleuven.gt.grvlfinder.elevation;

import android.content.Context;
import android.util.Log;
import org.osmdroid.util.GeoPoint;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline elevation service using downloaded SRTM HGT files
 * FIXED: Now uses external storage for better compatibility
 */
public class OfflineElevationService {
    private static final String TAG = "OfflineElevationService";

    private Context context;
    private File tilesDir;
    private Map<String, SRTMTile> loadedTiles = new HashMap<>();

    // SRTM3 = 1201x1201 points per tile (3 arc-seconds)
    private static final int SRTM3_SIZE = 1201;

    public OfflineElevationService(Context context) {
        this.context = context;
        // FIXED: Use ElevationStorageManager for centralized storage
        this.tilesDir = ElevationStorageManager.getTilesDirectory(context);

        Log.d(TAG, "=== OfflineElevationService Initialized ===");
        Log.d(TAG, "Tiles directory: " + tilesDir.getAbsolutePath());
        Log.d(TAG, "Directory exists: " + tilesDir.exists());
        Log.d(TAG, "Available tiles: " + getAvailableTilesCount());

        // Log detailed storage info
        ElevationStorageManager.logStorageStatus();

        // List all files in directory for debugging
        File[] files = tilesDir.listFiles();
        if (files != null && files.length > 0) {
            Log.d(TAG, "Files in directory:");
            for (File f : files) {
                Log.d(TAG, "  - " + f.getName() + " (" + f.length() + " bytes)");
            }
        } else {
            Log.w(TAG, "No files found in tiles directory!");
        }
        Log.d(TAG, "========================================");
    }

    /**
     * Get elevation for a single point
     */
    public double getElevation(GeoPoint point) {
        try {
            String tileName = getTileName(point.getLatitude(), point.getLongitude());
            Log.d(TAG, "Getting elevation for " + point.getLatitude() + "," +
                    point.getLongitude() + " -> tile: " + tileName);

            // Load tile if not already loaded
            SRTMTile tile = loadedTiles.get(tileName);
            if (tile == null) {
                tile = loadTile(tileName);
                if (tile != null) {
                    loadedTiles.put(tileName, tile);
                    Log.d(TAG, "✓ Loaded and cached tile: " + tileName);
                }
            } else {
                Log.d(TAG, "✓ Using cached tile: " + tileName);
            }

            if (tile == null) {
                Log.w(TAG, "✗ No tile available for: " + tileName + " at " +
                        point.getLatitude() + "," + point.getLongitude());
                return 0.0;
            }

            double elevation = tile.getElevation(point.getLatitude(), point.getLongitude());
            Log.d(TAG, "✓ Elevation: " + elevation + "m");
            return elevation;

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
     * Load SRTM tile from downloaded files directory
     */
    private SRTMTile loadTile(String tileName) {
        // Use ElevationStorageManager to get tile file
        File tileFile = ElevationStorageManager.getTileFile(context, tileName);

        Log.d(TAG, "Loading tile: " + tileName);
        Log.d(TAG, "  Path: " + tileFile.getAbsolutePath());
        Log.d(TAG, "  Exists: " + tileFile.exists());

        if (tileFile.exists()) {
            Log.d(TAG, "  Size: " + tileFile.length() + " bytes");
            Log.d(TAG, "  Readable: " + tileFile.canRead());
        }

        if (!tileFile.exists()) {
            Log.w(TAG, "✗ Tile not found: " + tileFile.getAbsolutePath());
            Log.w(TAG, "Please download this tile using the elevation setup screen");

            // List what IS available
            List<String> available = ElevationStorageManager.getDownloadedTiles(context);
            if (!available.isEmpty()) {
                Log.d(TAG, "Available tiles: " + available);
            }
            return null;
        }

        if (tileFile.length() < 1000000) {
            Log.w(TAG, "✗ Tile file too small (corrupted?): " + tileName +
                    " (" + tileFile.length() + " bytes)");
            return null;
        }

        try {
            Log.d(TAG, "✓ Loading tile from: " + tileFile.getAbsolutePath());
            SRTMTile tile = new SRTMTile(tileFile);
            Log.d(TAG, "✓ Successfully loaded tile: " + tileName);
            return tile;
        } catch (Exception e) {
            Log.e(TAG, "✗ Failed to load tile: " + tileName, e);
            return null;
        }
    }

    /**
     * Check if a specific tile is available
     */
    public boolean isTileAvailable(String tileName) {
        return ElevationStorageManager.isTileAvailable(context, tileName);
    }

    /**
     * Check if tile for coordinates is available
     */
    public boolean isTileAvailable(double lat, double lon) {
        String tileName = getTileName(lat, lon);
        return isTileAvailable(tileName);
    }

    /**
     * Get count of available tiles
     */
    public int getAvailableTilesCount() {
        return ElevationStorageManager.getDownloadedTiles(context).size();
    }

    /**
     * Clear all cached tiles from memory (not from disk)
     */
    public void clearCache() {
        loadedTiles.clear();
        Log.d(TAG, "Cleared tile cache from memory");
    }

    /**
     * Get tiles directory for debugging
     */
    public File getTilesDirectory() {
        return tilesDir;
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

            Log.d("SRTMTile", "✓ Loaded tile: " + name + " (base: " + baseLat + "," + baseLon + ")");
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