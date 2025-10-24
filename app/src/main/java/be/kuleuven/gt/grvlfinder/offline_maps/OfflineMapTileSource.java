package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.Log;
import org.osmdroid.tileprovider.tilesource.BitmapTileSourceBase;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

/**
 * Tile source that reads from downloaded .osm.pbf files
 * For osmdroid to display offline maps
 */
public class OfflineMapTileSource extends BitmapTileSourceBase {
    private static final String TAG = "OfflineMapTileSource";
    private final Context context;
    private final String regionId;

    public OfflineMapTileSource(Context context, String regionId) {
        super(regionId, 0, 18, 256, ".png");
        this.context = context;
        this.regionId = regionId;
        Log.d(TAG, "Created offline tile source for: " + regionId);
    }

    @Override
    public Drawable getDrawable(String filePath) {
        try {
            // Parse tile coordinates from path
            // Format: z/x/y.png
            String[] parts = filePath.split("/");
            if (parts.length < 3) {
                return generatePlaceholderTile();
            }

            int zoom = Integer.parseInt(parts[parts.length - 3]);
            int x = Integer.parseInt(parts[parts.length - 2]);
            int y = Integer.parseInt(parts[parts.length - 1].replace(".png", ""));

            // Try to load from cache first
            File tileFile = getTileFile(zoom, x, y);
            if (tileFile.exists()) {
                InputStream is = new FileInputStream(tileFile);
                Drawable drawable = Drawable.createFromStream(is, filePath);
                is.close();
                return drawable;
            }

            // Generate tile from .osm.pbf data
            return generateTileFromOSM(zoom, x, y);

        } catch (Exception e) {
            Log.e(TAG, "Error loading tile: " + filePath, e);
            return generatePlaceholderTile();
        }
    }

    @Override
    public String getTileRelativeFilenameString(long pMapTileIndex) {
        // Extract zoom, x, y from tile index
        final int zoom = (int) (pMapTileIndex >> 32);
        final int x = (int) ((pMapTileIndex >> 16) & 0xFFFF);
        final int y = (int) (pMapTileIndex & 0xFFFF);
        return zoom + "/" + x + "/" + y + mImageFilenameEnding;
    }

    /**
     * Get tile file from cache
     */
    private File getTileFile(int zoom, int x, int y) {
        File cacheDir = new File(context.getCacheDir(), "offline_tiles/" + regionId);
        return new File(cacheDir, zoom + "/" + x + "/" + y + ".png");
    }

    /**
     * Generate tile from OSM data
     * This is a simplified version - you'd need osmosis or similar to properly render
     */
    private Drawable generateTileFromOSM(int zoom, int x, int y) {
        // For now, return styled placeholder
        // In production, you'd use a library like graphhopper or osmosis to render
        Bitmap bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        // Base map color
        canvas.drawColor(Color.rgb(242, 239, 233));

        // Add grid
        Paint paint = new Paint();
        paint.setColor(Color.argb(30, 0, 0, 0));
        paint.setStrokeWidth(1);
        canvas.drawLine(0, 128, 256, 128, paint);
        canvas.drawLine(128, 0, 128, 256, paint);

        // Add tile info
        paint.setColor(Color.argb(100, 0, 0, 0));
        paint.setTextSize(12);
        canvas.drawText(zoom + "/" + x + "/" + y, 10, 20, paint);

        return new BitmapDrawable(context.getResources(), bitmap);
    }

    /**
     * Generate placeholder tile
     */
    private Drawable generatePlaceholderTile() {
        Bitmap bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.rgb(220, 220, 220));

        Paint paint = new Paint();
        paint.setColor(Color.GRAY);
        paint.setTextSize(14);
        canvas.drawText("No data", 100, 128, paint);

        return new BitmapDrawable(context.getResources(), bitmap);
    }

    /**
     * Check if we have offline data for this region
     */
    public boolean hasOfflineData() {
        File mapFile = new File(OSMStorageManager.getMapsDirectory(context),
                regionId + ".map");
        return mapFile.exists() && mapFile.length() > 1024 * 1024;
    }
}