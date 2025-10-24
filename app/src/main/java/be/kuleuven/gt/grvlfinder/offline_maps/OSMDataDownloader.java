package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * FIXED VERSION: More reliable chunking with better rate limiting
 */
public class OSMDataDownloader {
    private static final String TAG = "OSMDataDownloader";
    private static final String OVERPASS_URL = "https://overpass-api.de/api/interpreter";

    // Larger chunks to reduce number of requests (about 25km x 25km)
    private static final double MAX_CHUNK_SIZE = 0.25;

    private final Context context;
    private volatile boolean cancelled = false;

    public OSMDataDownloader(Context context) {
        this.context = context;
    }

    /**
     * Download OSM road data - always uses chunking for reliability
     */
    public boolean downloadRegionData(OSMRegionProvider.Region region,
                                      ProgressCallback callback) {
        cancelled = false;

        try {
            callback.onProgress(0, "Preparing download...");

            // Create database
            java.io.File dbFile = new java.io.File(
                    OSMStorageManager.getMapsDirectory(context),
                    region.id + "_osm_data.db"
            );

            if (dbFile.exists()) {
                dbFile.delete();
            }

            SQLiteDatabase db = createDatabase(dbFile);

            // Always use chunking for reliability
            return downloadInChunks(db, region, callback, dbFile);

        } catch (Exception e) {
            Log.e(TAG, "Error downloading OSM data for " + region.name, e);
            callback.onProgress(0, "Error: " + e.getMessage());
            return false;
        }
    }

    /**
     * Download region in small chunks
     */
    private boolean downloadInChunks(SQLiteDatabase db,
                                     OSMRegionProvider.Region region,
                                     ProgressCallback callback,
                                     java.io.File dbFile) {
        try {
            double latRange = region.maxLat - region.minLat;
            double lonRange = region.maxLon - region.minLon;

            // Calculate grid - use larger chunks
            int latChunks = (int) Math.ceil(latRange / MAX_CHUNK_SIZE);
            int lonChunks = (int) Math.ceil(lonRange / MAX_CHUNK_SIZE);
            int totalChunks = latChunks * lonChunks;

            Log.d(TAG, String.format("Region: %.2f x %.2f degrees", latRange, lonRange));
            Log.d(TAG, String.format("Splitting into %dx%d grid (%d chunks)",
                    latChunks, lonChunks, totalChunks));

            double latStep = latRange / latChunks;
            double lonStep = lonRange / lonChunks;

            int chunksDone = 0;
            int totalRoads = 0;
            int failedChunks = 0;

            db.beginTransaction();

            try {
                for (int i = 0; i < latChunks && !cancelled; i++) {
                    for (int j = 0; j < lonChunks && !cancelled; j++) {
                        double minLat = region.minLat + (i * latStep);
                        double maxLat = Math.min(region.minLat + ((i + 1) * latStep), region.maxLat);
                        double minLon = region.minLon + (j * lonStep);
                        double maxLon = Math.min(region.minLon + ((j + 1) * lonStep), region.maxLon);

                        chunksDone++;
                        int progress = 10 + (chunksDone * 85 / totalChunks);
                        callback.onProgress(progress,
                                String.format("Downloading %d/%d (%.1f%%)",
                                        chunksDone, totalChunks,
                                        (chunksDone * 100.0 / totalChunks)));

                        try {
                            int roads = downloadSingleChunk(db, minLat, maxLat, minLon, maxLon);
                            totalRoads += roads;
                            Log.d(TAG, String.format("Chunk %d/%d: %d roads",
                                    chunksDone, totalChunks, roads));
                        } catch (Exception e) {
                            failedChunks++;
                            Log.w(TAG, "Chunk " + chunksDone + " failed: " + e.getMessage());

                            // Allow up to 40% failures - some chunks will timeout but that's ok
                            if (failedChunks > totalChunks * 0.4) {
                                throw new Exception("Too many failed chunks (" + failedChunks + "/" + totalChunks + ")");
                            }

                            // Exponential backoff after failures
                            if (failedChunks % 3 == 0) {
                                Log.d(TAG, "Multiple failures detected, waiting longer...");
                                Thread.sleep(10000); // Wait 10 seconds after every 3 failures
                            }
                        }

                        // Much longer delay to avoid overwhelming Overpass API
                        if (chunksDone < totalChunks) {
                            Thread.sleep(5000); // 5 seconds between chunks
                        }
                    }
                }

                if (!cancelled && totalRoads > 0) {
                    // Store metadata
                    ContentValues meta = new ContentValues();
                    meta.put("key", "road_count");
                    meta.put("value", String.valueOf(totalRoads));
                    db.insert("metadata", null, meta);

                    db.setTransactionSuccessful();
                    callback.onProgress(100, "Complete! " + totalRoads + " roads");

                    Log.d(TAG, String.format("✅ Downloaded %d roads (%d failed chunks)",
                            totalRoads, failedChunks));
                    return true;
                } else if (cancelled) {
                    return false;
                } else {
                    throw new Exception("No roads downloaded");
                }

            } finally {
                db.endTransaction();
                db.close();

                if (cancelled || totalRoads == 0) {
                    dbFile.delete();
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "Error downloading chunks", e);
            callback.onProgress(0, "Failed: " + e.getMessage());
            return false;
        }
    }

    /**
     * Download a single small chunk
     */
    private int downloadSingleChunk(SQLiteDatabase db,
                                    double minLat, double maxLat,
                                    double minLon, double maxLon) throws Exception {

        String query = buildChunkQuery(minLat, maxLat, minLon, maxLon);
        String jsonData = executeOverpassQuery(query);

        if (cancelled) {
            return 0;
        }

        return parseAndStoreData(db, jsonData);
    }

    /**
     * Build Overpass query for a small chunk
     */
    private String buildChunkQuery(double minLat, double maxLat,
                                   double minLon, double maxLon) {
        String bbox = minLat + "," + minLon + "," + maxLat + "," + maxLon;

        // Simplified query - just get gravel-relevant roads
        return "[out:json][timeout:25][bbox:" + bbox + "];" +
                "(" +
                "  way[\"surface\"~\"gravel|unpaved|compacted|fine_gravel|ground|dirt\"];" +
                "  way[\"tracktype\"~\"grade2|grade3|grade4|grade5\"];" +
                "  way[\"highway\"=\"track\"];" +
                ");" +
                "out geom;";
    }

    /**
     * Execute Overpass query with retry logic
     */
    private String executeOverpassQuery(String query) throws Exception {
        int maxRetries = 2;
        Exception lastException = null;

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                return executeQueryOnce(query);
            } catch (Exception e) {
                lastException = e;
                Log.w(TAG, "Attempt " + attempt + " failed: " + e.getMessage());

                if (attempt < maxRetries) {
                    Thread.sleep(3000); // Wait before retry
                }
            }
        }

        throw lastException;
    }

    /**
     * Execute single query attempt
     */
    private String executeQueryOnce(String query) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(OVERPASS_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "GRVLFinder/2.0");
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");

            // Properly encode the query
            String postData = "data=" + java.net.URLEncoder.encode(query, "UTF-8");
            byte[] postDataBytes = postData.getBytes(StandardCharsets.UTF_8);

            conn.setFixedLengthStreamingMode(postDataBytes.length);
            conn.connect();

            try (java.io.OutputStream os = conn.getOutputStream()) {
                os.write(postDataBytes);
                os.flush();
            }

            int status = conn.getResponseCode();

            if (status == 429) {
                throw new Exception("Rate limited - wait and try again");
            }

            if (status >= 400) {
                InputStream errorStream = conn.getErrorStream();
                if (errorStream != null) {
                    BufferedReader br = new BufferedReader(
                            new InputStreamReader(errorStream, StandardCharsets.UTF_8));
                    StringBuilder errorMsg = new StringBuilder();
                    String line;
                    int lines = 0;
                    while ((line = br.readLine()) != null && lines++ < 5) {
                        errorMsg.append(line);
                    }
                    Log.e(TAG, "Server error: " + errorMsg.toString());
                }
                throw new Exception("HTTP " + status);
            }

            InputStream is = conn.getInputStream();
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }

            return sb.toString();

        } finally {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Exception ignored) {}
            }
        }
    }

    /**
     * Parse JSON and store in database
     */
    private int parseAndStoreData(SQLiteDatabase db, String jsonText) throws Exception {
        JSONObject root = new JSONObject(jsonText);
        JSONArray elements = root.optJSONArray("elements");

        if (elements == null || elements.length() == 0) {
            return 0;
        }

        int roadCount = 0;

        for (int i = 0; i < elements.length(); i++) {
            if (cancelled) {
                break;
            }

            JSONObject el = elements.getJSONObject(i);
            if (!"way".equals(el.optString("type", ""))) {
                continue;
            }

            long wayId = el.getLong("id");
            JSONObject tags = el.optJSONObject("tags");
            JSONArray geometry = el.optJSONArray("geometry");

            if (tags == null || geometry == null || geometry.length() < 2) {
                continue;
            }

            // Check if way already exists (deduplication)
            android.database.Cursor cursor = db.rawQuery(
                    "SELECT id FROM ways WHERE id = ?",
                    new String[]{String.valueOf(wayId)});
            boolean exists = cursor.moveToFirst();
            cursor.close();

            if (exists) {
                continue;
            }

            // Store way
            ContentValues wayValues = new ContentValues();
            wayValues.put("id", wayId);
            wayValues.put("tags", tagsToString(tags));
            db.insert("ways", null, wayValues);

            // Store nodes
            for (int j = 0; j < geometry.length(); j++) {
                JSONObject node = geometry.getJSONObject(j);

                ContentValues nodeValues = new ContentValues();
                nodeValues.put("way_id", wayId);
                nodeValues.put("node_order", j);
                nodeValues.put("lat", node.getDouble("lat"));
                nodeValues.put("lon", node.getDouble("lon"));
                db.insert("way_nodes", null, nodeValues);
            }

            roadCount++;
        }

        return roadCount;
    }

    /**
     * Create SQLite database schema
     */
    private SQLiteDatabase createDatabase(java.io.File dbFile) {
        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(dbFile, null);

        db.execSQL("CREATE TABLE IF NOT EXISTS ways (" +
                "id INTEGER PRIMARY KEY, " +
                "tags TEXT)");

        db.execSQL("CREATE TABLE IF NOT EXISTS way_nodes (" +
                "way_id INTEGER, " +
                "node_order INTEGER, " +
                "lat REAL, " +
                "lon REAL, " +
                "FOREIGN KEY(way_id) REFERENCES ways(id))");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_way_nodes_way_id ON way_nodes(way_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_way_nodes_lat ON way_nodes(lat)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_way_nodes_lon ON way_nodes(lon)");

        db.execSQL("CREATE TABLE IF NOT EXISTS metadata (" +
                "key TEXT PRIMARY KEY, " +
                "value TEXT)");

        return db;
    }

    /**
     * Convert tags JSON to string format
     */
    private String tagsToString(JSONObject tags) throws Exception {
        StringBuilder sb = new StringBuilder();
        JSONArray names = tags.names();

        if (names != null) {
            for (int i = 0; i < names.length(); i++) {
                String key = names.getString(i);
                String value = tags.optString(key);

                if (sb.length() > 0) {
                    sb.append("|");
                }
                sb.append(key).append("=").append(value);
            }
        }

        return sb.toString();
    }

    public void cancel() {
        cancelled = true;
    }

    public interface ProgressCallback {
        void onProgress(int percentage, String status);
    }
}