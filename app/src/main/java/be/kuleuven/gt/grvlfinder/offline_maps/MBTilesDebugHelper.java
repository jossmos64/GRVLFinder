package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import java.io.File;

/**
 * Diagnostic helper for debugging MBTiles issues
 */
public class MBTilesDebugHelper {
    private static final String TAG = "MBTilesDebug";

    /**
     * Verify and diagnose MBTiles file
     */
    public static void diagnoseMBTiles(Context context, String regionId) {
        File mbtilesFile = new File(OSMStorageManager.getMapsDirectory(context),
                regionId + ".mbtiles");

        Log.d(TAG, "=== MBTiles Diagnostics for " + regionId + " ===");

        if (!mbtilesFile.exists()) {
            Log.e(TAG, "❌ File does not exist: " + mbtilesFile.getAbsolutePath());
            return;
        }

        Log.d(TAG, "✅ File exists");
        Log.d(TAG, "   Path: " + mbtilesFile.getAbsolutePath());
        Log.d(TAG, "   Size: " + OSMStorageManager.formatSize(mbtilesFile.length()));
        Log.d(TAG, "   Readable: " + mbtilesFile.canRead());

        // Check file header
        try {
            java.io.FileInputStream fis = new java.io.FileInputStream(mbtilesFile);
            byte[] header = new byte[16];
            int read = fis.read(header);
            fis.close();

            if (read >= 16) {
                String headerStr = new String(header, 0, 15, "UTF-8");
                if (headerStr.startsWith("SQLite format 3")) {
                    Log.d(TAG, "✅ Valid SQLite file");
                } else {
                    Log.e(TAG, "❌ Invalid file format (not SQLite)");
                    return;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "❌ Error reading file header", e);
            return;
        }

        // Try to open database
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(
                    mbtilesFile.getAbsolutePath(),
                    null,
                    SQLiteDatabase.OPEN_READONLY
            );

            Log.d(TAG, "✅ Database opened successfully");

            // Check metadata table
            Cursor metaCursor = db.rawQuery(
                    "SELECT name, value FROM metadata", null);

            Log.d(TAG, "--- Metadata ---");
            while (metaCursor.moveToNext()) {
                String name = metaCursor.getString(0);
                String value = metaCursor.getString(1);
                Log.d(TAG, "   " + name + ": " + value);
            }
            metaCursor.close();

            // Check tiles table
            Cursor tilesCursor = db.rawQuery(
                    "SELECT COUNT(*) FROM tiles", null);

            if (tilesCursor.moveToFirst()) {
                int tileCount = tilesCursor.getInt(0);
                Log.d(TAG, "--- Tiles ---");
                Log.d(TAG, "   Total tiles: " + tileCount);

                if (tileCount == 0) {
                    Log.e(TAG, "❌ No tiles in database!");
                } else {
                    Log.d(TAG, "✅ Database contains tiles");
                }
            }
            tilesCursor.close();

            // Check zoom levels
            Cursor zoomCursor = db.rawQuery(
                    "SELECT DISTINCT zoom_level FROM tiles ORDER BY zoom_level", null);

            StringBuilder zooms = new StringBuilder("   Zoom levels: ");
            while (zoomCursor.moveToNext()) {
                zooms.append(zoomCursor.getInt(0)).append(" ");
            }
            Log.d(TAG, zooms.toString());
            zoomCursor.close();

            // Sample a tile
            Cursor sampleCursor = db.rawQuery(
                    "SELECT zoom_level, tile_column, tile_row, length(tile_data) " +
                            "FROM tiles LIMIT 1", null);

            if (sampleCursor.moveToFirst()) {
                Log.d(TAG, "--- Sample Tile ---");
                Log.d(TAG, "   Zoom: " + sampleCursor.getInt(0));
                Log.d(TAG, "   Column: " + sampleCursor.getInt(1));
                Log.d(TAG, "   Row: " + sampleCursor.getInt(2));
                Log.d(TAG, "   Size: " + sampleCursor.getInt(3) + " bytes");
            }
            sampleCursor.close();

            Log.d(TAG, "=== Diagnostics Complete ===");

        } catch (Exception e) {
            Log.e(TAG, "❌ Error examining database", e);
            e.printStackTrace();
        } finally {
            if (db != null && db.isOpen()) {
                db.close();
            }
        }
    }

    /**
     * List all MBTiles files
     */
    public static void listAllMBTiles(Context context) {
        File mapsDir = OSMStorageManager.getMapsDirectory(context);
        File[] files = mapsDir.listFiles();

        Log.d(TAG, "=== Offline Map Data ===");
        Log.d(TAG, "Directory: " + mapsDir.getAbsolutePath());

        if (files == null || files.length == 0) {
            Log.d(TAG, "❌ No files found");
            return;
        }

        int rasterTileCount = 0;
        int roadDataCount = 0;
        int mbtilesCount = 0;

        for (File file : files) {
            if (file.isDirectory() && file.getName().endsWith("_tiles")) {
                rasterTileCount++;
                long size = getDirectorySize(file);
                Log.d(TAG, "🗺️ " + file.getName() + " (raster tiles, " +
                        OSMStorageManager.formatSize(size) + ")");
            } else if (file.getName().endsWith("_osm_data.db")) {
                roadDataCount++;
                Log.d(TAG, "🛣️ " + file.getName() + " (road data, " +
                        OSMStorageManager.formatSize(file.length()) + ")");
            } else if (file.getName().endsWith(".mbtiles")) {
                mbtilesCount++;
                Log.d(TAG, "📦 " + file.getName() + " (vector tiles, " +
                        OSMStorageManager.formatSize(file.length()) + ")");
            }
        }

        Log.d(TAG, "Summary: " + rasterTileCount + " raster tile sets, " +
                roadDataCount + " road databases, " + mbtilesCount + " vector MBTiles");

        if (rasterTileCount == 0 && roadDataCount == 0 && mbtilesCount == 0) {
            Log.d(TAG, "❌ No offline map data found");
        }
    }

    private static long getDirectorySize(File directory) {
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
}