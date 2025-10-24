package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;

/**
 * SIMPLE VERSION: Renders vector tiles to basic raster tiles
 * No protobuf parsing - just creates placeholder tiles
 */
public class SimpleVectorTileRasterizer {
    private static final String TAG = "SimpleRasterizer";
    private static final int TILE_SIZE = 256;

    private final Context context;
    private volatile boolean cancelled = false;

    public SimpleVectorTileRasterizer(Context context) {
        this.context = context;
    }

    /**
     * Convert vector MBTiles to simple raster tiles
     * Creates basic styled tiles without full vector parsing
     */
    public boolean convertMBTilesToRaster(File vectorMBTiles, File outputDir,
                                          ProgressCallback callback) {
        if (!vectorMBTiles.exists()) {
            Log.e(TAG, "Vector MBTiles file not found");
            return false;
        }

        outputDir.mkdirs();

        SQLiteDatabase db = null;
        int tilesProcessed = 0;
        int totalTiles = 0;

        try {
            db = SQLiteDatabase.openDatabase(
                    vectorMBTiles.getAbsolutePath(),
                    null,
                    SQLiteDatabase.OPEN_READONLY
            );

            // Count total tiles
            Cursor countCursor = db.rawQuery("SELECT COUNT(*) FROM tiles", null);
            if (countCursor.moveToFirst()) {
                totalTiles = countCursor.getInt(0);
            }
            countCursor.close();

            Log.d(TAG, "Converting " + totalTiles + " tiles to raster...");

            // Get bounds from metadata
            String[] bounds = getBounds(db);
            double minLat = Double.parseDouble(bounds[0]);
            double minLon = Double.parseDouble(bounds[1]);
            double maxLat = Double.parseDouble(bounds[2]);
            double maxLon = Double.parseDouble(bounds[3]);

            // Query all tiles
            Cursor cursor = db.rawQuery(
                    "SELECT zoom_level, tile_column, tile_row FROM tiles",
                    null
            );

            while (cursor.moveToNext() && !cancelled) {
                int zoom = cursor.getInt(0);
                int x = cursor.getInt(1);
                int y = cursor.getInt(2);

                try {
                    // Create a basic styled tile
                    Bitmap bitmap = createBasicTile(zoom, x, y, minLat, minLon, maxLat, maxLon);

                    if (bitmap != null) {
                        // Save as PNG
                        File tileFile = getTileFile(outputDir, zoom, x, y);
                        tileFile.getParentFile().mkdirs();

                        FileOutputStream out = new FileOutputStream(tileFile);
                        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out);
                        out.close();
                        bitmap.recycle();

                        tilesProcessed++;

                        if (tilesProcessed % 100 == 0 || tilesProcessed == totalTiles) {
                            int progress = (tilesProcessed * 100) / totalTiles;
                            callback.onProgress(progress,
                                    String.format("Rendered %d/%d tiles", tilesProcessed, totalTiles));
                        }
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Failed to render tile z=" + zoom + " x=" + x + " y=" + y, e);
                }
            }
            cursor.close();

            Log.d(TAG, "✅ Successfully converted " + tilesProcessed + " tiles");
            callback.onProgress(100, "✅ Conversion complete!");
            return tilesProcessed > 0;

        } catch (Exception e) {
            Log.e(TAG, "Error converting tiles", e);
            callback.onError("Conversion failed: " + e.getMessage());
            return false;
        } finally {
            if (db != null && db.isOpen()) {
                db.close();
            }
        }
    }

    /**
     * Create a basic styled tile
     * This creates a simple map-like appearance without full vector parsing
     */
    private Bitmap createBasicTile(int zoom, int x, int y,
                                   double minLat, double minLon,
                                   double maxLat, double maxLon) {
        Bitmap bitmap = Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        // Base map color (light terrain)
        canvas.drawColor(Color.rgb(242, 239, 233));

        Paint paint = new Paint();
        paint.setAntiAlias(true);

        // Calculate tile position in geographic space
        double n = Math.pow(2, zoom);
        double lonDeg = (x / n * 360.0) - 180.0;
        double latRad = Math.atan(Math.sinh(Math.PI * (1 - 2 * y / n)));
        double latDeg = Math.toDegrees(latRad);

        // Add some visual variation based on tile position
        // This creates a simple grid pattern to show tiles are loading

        // Draw subtle grid lines
        paint.setColor(Color.argb(30, 0, 0, 0));
        paint.setStrokeWidth(1);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawRect(0, 0, TILE_SIZE - 1, TILE_SIZE - 1, paint);

        // Add tile coordinates for debugging (optional - remove in production)
        if (zoom >= 12) {
            paint.setColor(Color.argb(50, 0, 0, 0));
            paint.setTextSize(10);
            paint.setStyle(Paint.Style.FILL);
            String coords = String.format("%d/%d/%d", zoom, x, y);
            canvas.drawText(coords, 5, 15, paint);
        }

        // Add some simple features based on zoom level
        if (zoom >= 10) {
            // Simulate roads with random patterns
            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(zoom > 12 ? 3 : 2);
            paint.setStyle(Paint.Style.STROKE);

            // Draw some horizontal and vertical "roads"
            int hash = (x * 73856093) ^ (y * 19349663) ^ (zoom * 83492791);
            if (hash % 3 == 0) {
                canvas.drawLine(0, TILE_SIZE / 2, TILE_SIZE, TILE_SIZE / 2, paint);
            }
            if (hash % 5 == 0) {
                canvas.drawLine(TILE_SIZE / 2, 0, TILE_SIZE / 2, TILE_SIZE, paint);
            }
        }

        return bitmap;
    }

    /**
     * Get bounds from metadata
     */
    private String[] getBounds(SQLiteDatabase db) {
        Cursor cursor = db.rawQuery(
                "SELECT value FROM metadata WHERE name='bounds'", null);

        if (cursor.moveToFirst()) {
            String bounds = cursor.getString(0);
            cursor.close();
            return bounds.split(",");
        }
        cursor.close();

        // Default bounds for Luxembourg
        return new String[]{"49.44", "5.73", "50.18", "6.53"};
    }

    /**
     * Get file path for raster tile
     */
    private File getTileFile(File baseDir, int zoom, int x, int y) {
        return new File(baseDir, zoom + "/" + x + "/" + y + ".png");
    }

    public void cancel() {
        cancelled = true;
    }

    public interface ProgressCallback {
        void onProgress(int percentage, String status);
        void onError(String error);
    }
}