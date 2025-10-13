package be.kuleuven.gt.grvlfinder.mud_analysis;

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
 * Enhanced offline soil service that reads ALL soil properties from GeoTIFF files
 *
 * Reads from assets/soil_tiles/:
 * - Texture: clay, silt, sand (0-5cm and 5-15cm)
 * - Bulk density (0-5cm and 5-15cm)
 * - Coarse fragments (0-5cm and 5-15cm)
 * - Organic carbon (0-5cm and 5-15cm)
 * - Volumetric water at -33 kPa (field capacity)
 * - Volumetric water at -1500 kPa (wilting point)
 */
public class EnhancedOfflineSoilService {
    private static final String TAG = "EnhancedSoilService";

    private Context context;
    private File cacheDir;
    private Map<String, SoilTile> loadedTiles = new HashMap<>();

    // File mappings for all 16 GeoTIFF files
    private static final Map<String, String> SOIL_FILES = new HashMap<String, String>() {{
        // 0-5cm depth
        put("clay_0-5", "clay_0-5cm_mean.tif");
        put("silt_0-5", "silt_0-5cm_mean.tif");
        put("sand_0-5", "sand_0-5cm_mean.tif");
        put("bulk_0-5", "bulk_0-5cm_mean.tif");
        put("coarse_0-5", "coarse_0-5cm_mean.tif");
        put("organic_0-5", "soil_organic0-5.tif");
        put("water_33kpa_0-5", "vol_water_-33kpa0-5.tif");
        put("water_1500kpa_0-5", "vol_water_-1500kpa0-5.tif");

        // 5-15cm depth
        put("clay_5-15", "clay_5-15cm_mean.tif");
        put("silt_5-15", "silt_5-15cm_mean.tif");
        put("sand_5-15", "sand_5-15cm_mean.tif");
        put("bulk_5-15", "bulk_5-15cm_mean.tif");
        put("coarse_5-15", "coarse5-15.tif");
        put("organic_5-15", "soil_organic5-15.tif");
        put("water_33kpa_5-15", "vol_water_-33kpa5-15.tif");
        put("water_1500kpa_5-15", "vol_water_-1500kpa5-15.tif");
    }};

    public EnhancedOfflineSoilService(Context context) {
        this.context = context;
        this.cacheDir = new File(context.getFilesDir(), "soil_cache_enhanced");
        if (!cacheDir.exists()) {
            cacheDir.mkdirs();
        }
    }

    /**
     * Get complete enhanced soil data for a location
     */
    public EnhancedSoilData getEnhancedSoilData(GeoPoint point) {
        try {
            EnhancedSoilData data = new EnhancedSoilData();
            data.location = point;

            // Read 0-5cm depth properties
            data.clayPercent = readSoilProperty(point, "clay_0-5") / 10.0; // g/kg to %
            data.siltPercent = readSoilProperty(point, "silt_0-5") / 10.0;
            data.sandPercent = readSoilProperty(point, "sand_0-5") / 10.0;
            data.bulkDensity = readSoilProperty(point, "bulk_0-5") / 100.0; // cg/cm³ to g/cm³
            data.coarseFragmentsPercent = readSoilProperty(point, "coarse_0-5") / 10.0;
            data.organicCarbon0_5 = readSoilProperty(point, "organic_0-5") / 10.0; // dg/kg to g/kg
            data.volWater33kPa = readSoilProperty(point, "water_33kpa_0-5") / 100.0; // % to fraction
            data.volWater1500kPa = readSoilProperty(point, "water_1500kpa_0-5") / 100.0;

            // Read 5-15cm depth properties (for organic carbon comparison)
            data.organicCarbon5_15 = readSoilProperty(point, "organic_5-15") / 10.0;

            // Calculate derived values
            data.calculateDerivedValues();

            Log.d(TAG, String.format("✓ Enhanced soil data: %s", data.toString()));

            return data;

        } catch (Exception e) {
            Log.e(TAG, "Error reading enhanced soil data", e);
            return null;
        }
    }

    /**
     * Read a specific soil property from GeoTIFF
     */
    private double readSoilProperty(GeoPoint point, String propertyKey) throws Exception {
        String filename = SOIL_FILES.get(propertyKey);
        if (filename == null) {
            throw new Exception("Unknown property: " + propertyKey);
        }

        String tileKey = propertyKey;

        SoilTile tile = loadedTiles.get(tileKey);
        if (tile == null) {
            tile = loadTile(filename, propertyKey);
            if (tile != null) {
                loadedTiles.put(tileKey, tile);
                Log.d(TAG, "Loaded soil tile: " + propertyKey);
            }
        }

        if (tile == null) {
            throw new Exception("No tile available for: " + propertyKey);
        }

        return tile.getValue(point.getLatitude(), point.getLongitude());
    }

    /**
     * Load tile from cache or assets
     */
    private SoilTile loadTile(String filename, String propertyKey) {
        // Try cache first
        File cachedFile = new File(cacheDir, filename);
        if (cachedFile.exists()) {
            try {
                return new SoilTile(cachedFile, propertyKey);
            } catch (Exception e) {
                Log.w(TAG, "Failed to load cached tile, trying assets", e);
            }
        }

        // Load from assets
        try {
            return loadTileFromAssets(filename, propertyKey);
        } catch (Exception e) {
            Log.e(TAG, "Failed to load tile: " + filename, e);
            return null;
        }
    }

    /**
     * Load tile from assets and cache it
     */
    private SoilTile loadTileFromAssets(String filename, String propertyKey) throws IOException {
        String assetPath = "soil_tiles/" + filename;

        Log.d(TAG, "Loading soil tile from assets: " + assetPath);

        InputStream is = null;
        FileOutputStream fos = null;

        try {
            is = context.getAssets().open(assetPath);

            File cachedFile = new File(cacheDir, filename);
            fos = new FileOutputStream(cachedFile);

            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                fos.write(buffer, 0, bytesRead);
            }

            fos.flush();
            fos.close();
            is.close();

            Log.d(TAG, "Cached soil tile: " + filename);

            return new SoilTile(cachedFile, propertyKey);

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
     * Soil GeoTIFF tile reader with TILED format support
     */
    private static class SoilTile {
        private float[][] values;
        private double minLat, maxLat, minLon, maxLon;
        private int width, height;
        private String property;
        private double noDataValue = -9999.0;

        public SoilTile(File file, String property) throws IOException {
            this.property = property;

            Log.d(TAG, "Parsing GeoTIFF: " + file.getName() + " (" + file.length() + " bytes)");

            byte[] fileData = new byte[(int) file.length()];
            FileInputStream fis = new FileInputStream(file);
            fis.read(fileData);
            fis.close();

            byte[] header = new byte[8];
            System.arraycopy(fileData, 0, header, 0, 8);

            ByteOrder byteOrder = (header[0] == 'I' && header[1] == 'I') ?
                    ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;

            ByteBuffer buffer = ByteBuffer.wrap(fileData);
            buffer.order(byteOrder);

            parseTIFF(buffer);

            Log.d(TAG, String.format("Loaded %s: %dx%d, bounds: %.4f,%.4f to %.4f,%.4f",
                    property, width, height, minLon, minLat, maxLon, maxLat));
        }

        private void parseTIFF(ByteBuffer buffer) throws IOException {
            buffer.position(4);
            int ifdOffset = buffer.getInt();

            buffer.position(ifdOffset);
            int numEntries = buffer.getShort() & 0xFFFF;

            Log.d(TAG, "IFD at offset " + ifdOffset + " with " + numEntries + " entries");

            int imageWidth = 0, imageHeight = 0;
            int stripOffset = 0;
            int tileWidth = 0, tileHeight = 0;
            int[] tileOffsets = null;
            int[] tileByteCounts = null;
            boolean isTiled = false;
            double[] pixelScale = null;
            double[] tiePoint = null;

            for (int i = 0; i < numEntries; i++) {
                int entryPos = buffer.position();
                int tag = buffer.getShort() & 0xFFFF;
                int type = buffer.getShort() & 0xFFFF;
                int count = buffer.getInt();
                int valueOffset = buffer.position();

                switch (tag) {
                    case 256: // ImageWidth
                        imageWidth = readIntValue(buffer, type);
                        break;
                    case 257: // ImageLength
                        imageHeight = readIntValue(buffer, type);
                        break;
                    case 273: // StripOffsets
                        stripOffset = buffer.getInt();
                        break;
                    case 322: // TileWidth
                        tileWidth = readIntValue(buffer, type);
                        isTiled = true;
                        break;
                    case 323: // TileLength
                        tileHeight = readIntValue(buffer, type);
                        break;
                    case 324: // TileOffsets
                        tileOffsets = readIntArray(buffer, type, count, valueOffset);
                        break;
                    case 325: // TileByteCounts
                        tileByteCounts = readIntArray(buffer, type, count, valueOffset);
                        break;
                    case 33550: // ModelPixelScaleTag
                        int psOffset = (count * 8 > 4) ? buffer.getInt() : valueOffset;
                        pixelScale = readDoubleArray(buffer, count, psOffset);
                        break;
                    case 33922: // ModelTiepointTag
                        int tpOffset = (count * 8 > 4) ? buffer.getInt() : valueOffset;
                        tiePoint = readDoubleArray(buffer, count, tpOffset);
                        break;
                    case 42113: // GDAL_NODATA
                        int ndOffset = (count > 4) ? buffer.getInt() : valueOffset;
                        String noDataStr = readString(buffer, ndOffset, count);
                        try {
                            noDataValue = Double.parseDouble(noDataStr);
                        } catch (NumberFormatException e) {
                            noDataValue = -9999.0;
                        }
                        break;
                    default:
                        buffer.position(valueOffset + 4);
                        break;
                }

                buffer.position(entryPos + 12);
            }

            this.width = imageWidth;
            this.height = imageHeight;

            Log.d(TAG, String.format("Image dimensions: %d x %d", width, height));

            if (pixelScale != null && tiePoint != null) {
                double originX = tiePoint[3];
                double originY = tiePoint[4];
                double scaleX = pixelScale[0];
                double scaleY = pixelScale[1];

                this.minLon = originX;
                this.maxLon = originX + (width * scaleX);
                this.maxLat = originY;
                this.minLat = originY - (height * scaleY);

                Log.d(TAG, String.format("GeoTIFF bounds: lon[%.4f, %.4f] lat[%.4f, %.4f]",
                        minLon, maxLon, minLat, maxLat));
            } else {
                Log.w(TAG, "No GeoTIFF tags found, using default bounds");
                this.minLon = 2.5;
                this.maxLon = 6.5;
                this.minLat = 49.5;
                this.maxLat = 51.5;
            }

            // Read raster data
            if (isTiled && tileOffsets != null && tileByteCounts != null) {
                Log.d(TAG, String.format("Reading TILED raster: %d tiles, tile size %dx%d",
                        tileOffsets.length, tileWidth, tileHeight));

                readTiledData(buffer, tileOffsets, tileByteCounts, tileWidth, tileHeight);

            } else if (stripOffset > 0) {
                Log.d(TAG, "Reading STRIPED raster data from offset " + stripOffset);

                values = new float[height][width];
                buffer.position(stripOffset);

                for (int row = 0; row < height; row++) {
                    for (int col = 0; col < width; col++) {
                        values[row][col] = buffer.getFloat();
                    }
                }
            } else {
                throw new IOException("No raster data found (neither tiled nor striped)");
            }

            Log.d(TAG, "Raster data loaded successfully");
        }

        private void readTiledData(ByteBuffer buffer, int[] tileOffsets, int[] tileByteCounts,
                                   int tileWidth, int tileHeight) {
            values = new float[height][width];

            int tilesAcross = (width + tileWidth - 1) / tileWidth;
            int tilesDown = (height + tileHeight - 1) / tileHeight;

            Log.d(TAG, String.format("Tile layout: %d across, %d down", tilesAcross, tilesDown));

            for (int tileY = 0; tileY < tilesDown; tileY++) {
                for (int tileX = 0; tileX < tilesAcross; tileX++) {
                    int tileIndex = tileY * tilesAcross + tileX;

                    if (tileIndex >= tileOffsets.length) {
                        Log.w(TAG, "Tile index out of bounds: " + tileIndex);
                        continue;
                    }

                    int tileOffset = tileOffsets[tileIndex];
                    buffer.position(tileOffset);

                    for (int ty = 0; ty < tileHeight; ty++) {
                        int imageY = tileY * tileHeight + ty;
                        if (imageY >= height) break;

                        for (int tx = 0; tx < tileWidth; tx++) {
                            int imageX = tileX * tileWidth + tx;

                            float value = buffer.getFloat();

                            if (imageX < width && imageY < height) {
                                values[imageY][imageX] = value;
                            }
                        }
                    }
                }
            }
        }

        private int readIntValue(ByteBuffer buffer, int type) {
            if (type == 3) {
                return buffer.getShort() & 0xFFFF;
            } else {
                return buffer.getInt();
            }
        }

        private int[] readIntArray(ByteBuffer buffer, int type, int count, int offset) {
            if (count == 1) {
                int value = (type == 3) ? (buffer.getShort() & 0xFFFF) : buffer.getInt();
                return new int[] { value };
            }

            int savedPos = buffer.position();
            int arrayOffset = buffer.getInt();
            buffer.position(arrayOffset);

            int[] result = new int[count];
            for (int i = 0; i < count; i++) {
                result[i] = (type == 3) ? (buffer.getShort() & 0xFFFF) : buffer.getInt();
            }

            buffer.position(savedPos);
            return result;
        }

        private double[] readDoubleArray(ByteBuffer buffer, int count, int offset) {
            int savedPos = buffer.position();
            buffer.position(offset);

            double[] result = new double[count];
            for (int i = 0; i < count; i++) {
                result[i] = buffer.getDouble();
            }

            buffer.position(savedPos);
            return result;
        }

        private String readString(ByteBuffer buffer, int offset, int length) {
            int savedPos = buffer.position();
            buffer.position(offset);

            byte[] strBytes = new byte[length];
            buffer.get(strBytes);

            buffer.position(savedPos);

            String str = new String(strBytes).trim();
            int nullPos = str.indexOf('\0');
            if (nullPos >= 0) {
                str = str.substring(0, nullPos);
            }

            return str;
        }

        public double getValue(double lat, double lon) {
            if (lat < minLat || lat > maxLat || lon < minLon || lon > maxLon) {
                Log.w(TAG, String.format("Point %.4f,%.4f outside tile bounds", lat, lon));
                return 0.0;
            }

            double colExact = (lon - minLon) / (maxLon - minLon) * (width - 1);
            double rowExact = (maxLat - lat) / (maxLat - minLat) * (height - 1);

            int col0 = (int) Math.floor(colExact);
            int row0 = (int) Math.floor(rowExact);
            int col1 = Math.min(col0 + 1, width - 1);
            int row1 = Math.min(row0 + 1, height - 1);

            if (row0 < 0 || row0 >= height || col0 < 0 || col0 >= width) {
                return 0.0;
            }

            float v00 = values[row0][col0];
            float v01 = values[row0][col1];
            float v10 = values[row1][col0];
            float v11 = values[row1][col1];

            if (isNoData(v00) || isNoData(v01) || isNoData(v10) || isNoData(v11)) {
                if (!isNoData(v00)) return v00;
                if (!isNoData(v01)) return v01;
                if (!isNoData(v10)) return v10;
                if (!isNoData(v11)) return v11;
                return 0.0;
            }

            double colFrac = colExact - col0;
            double rowFrac = rowExact - row0;

            double v0 = v00 * (1 - colFrac) + v01 * colFrac;
            double v1 = v10 * (1 - colFrac) + v11 * colFrac;

            return v0 * (1 - rowFrac) + v1 * rowFrac;
        }

        private boolean isNoData(float value) {
            return Math.abs(value - noDataValue) < 0.1 || Float.isNaN(value) ||
                    value < -9000 || value > 100000;
        }
    }
}