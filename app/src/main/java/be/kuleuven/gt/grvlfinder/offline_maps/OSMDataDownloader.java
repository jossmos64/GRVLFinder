package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import crosby.binary.osmosis.OsmosisReader;
import org.openstreetmap.osmosis.core.container.v0_6.EntityContainer;
import org.openstreetmap.osmosis.core.domain.v0_6.Entity;
import org.openstreetmap.osmosis.core.domain.v0_6.Node;
import org.openstreetmap.osmosis.core.domain.v0_6.Tag;
import org.openstreetmap.osmosis.core.domain.v0_6.Way;
import org.openstreetmap.osmosis.core.domain.v0_6.WayNode;
import org.openstreetmap.osmosis.core.task.v0_6.Sink;

/**
 * MEMORY-OPTIMIZED: Uses LRU cache + aggressive cleanup for large files
 */
public class OSMDataDownloader {
    private static final String TAG = "OSMDataDownloader";
    private static final int BUFFER_SIZE = 8192;
    private static final int CONNECT_TIMEOUT = 30000;
    private static final int READ_TIMEOUT = 60000;
    private static final int BATCH_SIZE = 5000;
    private static final int COORD_BATCH_SIZE = 500; // Reduced for memory
    private static final int MAX_CACHE_SIZE = 10000; // LRU cache limit

    private final Context context;
    private volatile boolean cancelled = false;

    public OSMDataDownloader(Context context) {
        this.context = context;
    }

    public boolean downloadRegionData(OSMRegionProvider.Region region,
                                      ProgressCallback callback) {
        cancelled = false;

        try {
            callback.onProgress(0, "Starting download from Geofabrik...");

            File pbfFile = new File(
                    OSMStorageManager.getTempDirectory(context),
                    region.id + ".osm.pbf"
            );

            if (!downloadPBFFile(region.roadDataUrl, pbfFile, callback)) {
                return false;
            }

            if (cancelled) {
                pbfFile.delete();
                return false;
            }

            callback.onProgress(50, "Processing OSM data...");

            File dbFile = new File(
                    OSMStorageManager.getMapsDirectory(context),
                    region.id + "_osm_data.db"
            );

            if (dbFile.exists()) {
                dbFile.delete();
            }

            boolean success = parsePBFToDatabase(pbfFile, dbFile, callback);

            pbfFile.delete();

            return success;

        } catch (Exception e) {
            Log.e(TAG, "Error downloading OSM data for " + region.name, e);
            callback.onProgress(0, "Error: " + e.getMessage());
            return false;
        }
    }

    private boolean downloadPBFFile(String urlString, File outputFile,
                                    ProgressCallback callback) {
        HttpURLConnection conn = null;

        try {
            Log.d(TAG, "Downloading from: " + urlString);

            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            conn.setRequestProperty("User-Agent", "GRVLFinder/2.0");
            conn.setInstanceFollowRedirects(true);

            int responseCode = conn.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.e(TAG, "HTTP " + responseCode + " from " + urlString);
                callback.onProgress(0, "Download failed: HTTP " + responseCode);
                return false;
            }

            long fileSize = conn.getContentLengthLong();
            Log.d(TAG, "Downloading PBF file: " + OSMStorageManager.formatSize(fileSize));

            if (fileSize < 1024 * 1024) {
                callback.onProgress(0, "File too small (likely error page)");
                return false;
            }

            InputStream in = new BufferedInputStream(conn.getInputStream());
            FileOutputStream out = new FileOutputStream(outputFile);

            byte[] buffer = new byte[BUFFER_SIZE];
            long totalBytes = 0;
            int bytesRead;
            long lastUpdate = System.currentTimeMillis();

            while ((bytesRead = in.read(buffer)) != -1 && !cancelled) {
                out.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;

                long now = System.currentTimeMillis();
                if (now - lastUpdate > 500) {
                    int percentage = fileSize > 0 ? (int) ((totalBytes * 50) / fileSize) : 0;
                    String status = String.format("Downloading: %s / %s",
                            OSMStorageManager.formatSize(totalBytes),
                            OSMStorageManager.formatSize(fileSize));
                    callback.onProgress(percentage, status);
                    lastUpdate = now;
                }
            }

            out.flush();
            out.close();
            in.close();

            if (cancelled) {
                outputFile.delete();
                return false;
            }

            Log.d(TAG, "✅ Downloaded " + OSMStorageManager.formatSize(totalBytes));
            callback.onProgress(50, "Download complete, processing...");
            return true;

        } catch (Exception e) {
            Log.e(TAG, "Error downloading PBF file", e);
            callback.onProgress(0, "Download error: " + e.getMessage());
            if (outputFile.exists()) {
                outputFile.delete();
            }
            return false;

        } finally {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private boolean parsePBFToDatabase(File pbfFile, File dbFile,
                                       ProgressCallback callback) {
        SQLiteDatabase db = null;
        SQLiteDatabase tempDb = null;
        File tempDbFile = new File(dbFile.getParent(), "temp_nodes_" + System.currentTimeMillis() + ".db");

        try {
            db = createDatabase(dbFile);
            tempDb = createTempNodeDatabase(tempDbFile);

            // Pass 1: Identify needed node IDs (50-60%)
            callback.onProgress(50, "Analyzing roads...");
            Set<Long> neededNodeIds = identifyNeededNodes(pbfFile, callback);

            if (cancelled || neededNodeIds.isEmpty()) {
                cleanup(tempDb, db, tempDbFile, dbFile);
                return false;
            }

            Log.d(TAG, "Need coordinates for " + neededNodeIds.size() + " nodes");

            // Pass 2: Store node coordinates in temp database (60-75%)
            callback.onProgress(60, "Loading node coordinates...");
            storeNodeCoordinates(pbfFile, neededNodeIds, tempDb, callback);

            if (cancelled) {
                cleanup(tempDb, db, tempDbFile, dbFile);
                return false;
            }

            // Pass 3: Store ways using memory-efficient lookups (75-100%)
            callback.onProgress(75, "Storing roads...");
            int roadCount = storeWaysMemoryEfficient(pbfFile, tempDb, db, callback);

            tempDb.close();
            tempDb = null;
            tempDbFile.delete();

            if (cancelled) {
                db.close();
                dbFile.delete();
                return false;
            }

            ContentValues meta = new ContentValues();
            meta.put("key", "road_count");
            meta.put("value", String.valueOf(roadCount));
            db.insert("metadata", null, meta);

            db.close();

            Log.d(TAG, String.format("✅ Stored %,d roads", roadCount));
            callback.onProgress(100, String.format("✅ %,d roads ready!", roadCount));
            return true;

        } catch (Exception e) {
            Log.e(TAG, "Error parsing PBF file", e);
            callback.onProgress(0, "Parse error: " + e.getMessage());
            cleanup(tempDb, db, tempDbFile, dbFile);
            return false;
        }
    }

    private void cleanup(SQLiteDatabase tempDb, SQLiteDatabase db, File tempDbFile, File dbFile) {
        if (tempDb != null) {
            try {
                tempDb.close();
            } catch (Exception ignored) {
            }
        }
        if (db != null) {
            try {
                db.close();
            } catch (Exception ignored) {
            }
        }
        if (tempDbFile != null && tempDbFile.exists()) {
            tempDbFile.delete();
        }
        if (dbFile != null && dbFile.exists()) {
            dbFile.delete();
        }
    }

    private SQLiteDatabase createTempNodeDatabase(File dbFile) {
        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(dbFile, null);

        db.execSQL("CREATE TABLE IF NOT EXISTS nodes (" +
                "id INTEGER PRIMARY KEY, " +
                "lat REAL NOT NULL, " +
                "lon REAL NOT NULL)");

        // Critical: Index for fast lookups
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_nodes_id ON nodes(id)");

        return db;
    }

    private Set<Long> identifyNeededNodes(File pbfFile, ProgressCallback callback) throws Exception {
        Set<Long> neededIds = new HashSet<>();
        FileInputStream input = new FileInputStream(pbfFile);
        OsmosisReader reader = new OsmosisReader(input);

        reader.setSink(new Sink() {
            private int wayCount = 0;

            @Override
            public void process(EntityContainer entityContainer) {
                if (cancelled) return;

                Entity entity = entityContainer.getEntity();
                if (entity instanceof Way) {
                    Way way = (Way) entity;
                    wayCount++;

                    if (isRelevantRoad(way)) {
                        for (WayNode wn : way.getWayNodes()) {
                            neededIds.add(wn.getNodeId());
                        }
                    }

                    if (wayCount % 5000 == 0) {
                        callback.onProgress(50 + (wayCount / 10000),
                                String.format("Analyzed %,d ways...", wayCount));
                    }
                }
            }

            @Override
            public void initialize(Map<String, Object> map) {}
            @Override
            public void complete() {}
            @Override
            public void close() {}
        });

        reader.run();
        input.close();

        return neededIds;
    }

    private void storeNodeCoordinates(File pbfFile, Set<Long> neededIds,
                                      SQLiteDatabase tempDb, ProgressCallback callback) throws Exception {
        FileInputStream input = new FileInputStream(pbfFile);
        OsmosisReader reader = new OsmosisReader(input);

        tempDb.beginTransaction();

        SQLiteStatement stmt = tempDb.compileStatement(
                "INSERT OR REPLACE INTO nodes (id, lat, lon) VALUES (?, ?, ?)");

        reader.setSink(new Sink() {
            private int nodeCount = 0;
            private int stored = 0;
            private int batchCount = 0;

            @Override
            public void process(EntityContainer entityContainer) {
                if (cancelled) return;

                Entity entity = entityContainer.getEntity();
                if (entity instanceof Node) {
                    Node node = (Node) entity;
                    nodeCount++;

                    if (neededIds.contains(node.getId())) {
                        stmt.clearBindings();
                        stmt.bindLong(1, node.getId());
                        stmt.bindDouble(2, node.getLatitude());
                        stmt.bindDouble(3, node.getLongitude());
                        stmt.executeInsert();

                        stored++;
                        batchCount++;

                        if (batchCount >= BATCH_SIZE) {
                            tempDb.setTransactionSuccessful();
                            tempDb.endTransaction();
                            tempDb.beginTransaction();
                            batchCount = 0;
                        }

                        if (stored % 50000 == 0) {
                            int progress = 60 + (stored * 15 / neededIds.size());
                            callback.onProgress(progress,
                                    String.format("Loaded %,d/%,d nodes...", stored, neededIds.size()));
                        }
                    }
                }
            }

            @Override
            public void initialize(Map<String, Object> map) {}
            @Override
            public void complete() {}
            @Override
            public void close() {}
        });

        reader.run();
        input.close();

        tempDb.setTransactionSuccessful();
        tempDb.endTransaction();
        stmt.close();

        callback.onProgress(75, "Optimizing database...");

        Log.d(TAG, "Stored coordinates for nodes in temp database");
    }

    /**
     * MEMORY-OPTIMIZED: Uses LRU cache with strict size limit
     * Processes ways in smaller batches with aggressive cache cleanup
     */
    private int storeWaysMemoryEfficient(File pbfFile, SQLiteDatabase tempDb,
                                         SQLiteDatabase db, ProgressCallback callback) throws Exception {
        FileInputStream input = new FileInputStream(pbfFile);
        OsmosisReader reader = new OsmosisReader(input);

        final int[] roadCount = {0};
        final int[] batchCount = {0};

        // LRU cache with automatic eviction
        final Map<Long, NodeCoords> coordCache = new LinkedHashMap<Long, NodeCoords>(
                MAX_CACHE_SIZE, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, NodeCoords> eldest) {
                return size() > MAX_CACHE_SIZE;
            }
        };

        db.beginTransaction();

        SQLiteStatement wayStmt = db.compileStatement(
                "INSERT INTO ways (id, tags) VALUES (?, ?)");
        SQLiteStatement nodeStmt = db.compileStatement(
                "INSERT INTO way_nodes (way_id, node_order, lat, lon) VALUES (?, ?, ?, ?)");

        reader.setSink(new Sink() {
            @Override
            public void process(EntityContainer entityContainer) {
                if (cancelled) return;

                Entity entity = entityContainer.getEntity();
                if (entity instanceof Way) {
                    Way way = (Way) entity;

                    if (isRelevantRoad(way)) {
                        try {
                            // Collect node IDs we need
                            List<Long> wayNodeIds = new ArrayList<>();
                            for (WayNode wn : way.getWayNodes()) {
                                wayNodeIds.add(wn.getNodeId());
                            }

                            // Load missing coordinates (uses LRU cache)
                            loadCoordinatesEfficient(tempDb, wayNodeIds, coordCache);

                            // Store the way
                            storeWayWithCache(wayStmt, nodeStmt, way, coordCache);

                            roadCount[0]++;
                            batchCount[0]++;

                            // Commit in batches
                            if (batchCount[0] >= BATCH_SIZE) {
                                db.setTransactionSuccessful();
                                db.endTransaction();
                                db.beginTransaction();
                                batchCount[0] = 0;
                            }

                            if (roadCount[0] % 1000 == 0) {
                                int progress = Math.min(95, 75 + (roadCount[0] / 500));
                                callback.onProgress(progress,
                                        String.format("Stored %,d roads...", roadCount[0]));
                            }
                        } catch (Exception e) {
                            Log.w(TAG, "Failed to store way " + way.getId(), e);
                        }
                    }
                }
            }

            @Override
            public void initialize(Map<String, Object> map) {}
            @Override
            public void complete() {}
            @Override
            public void close() {}
        });

        reader.run();
        input.close();

        db.setTransactionSuccessful();
        db.endTransaction();

        wayStmt.close();
        nodeStmt.close();

        return roadCount[0];
    }

    /**
     * Load coordinates efficiently using smaller batches and LRU cache
     */
    private void loadCoordinatesEfficient(SQLiteDatabase tempDb, List<Long> nodeIds,
                                          Map<Long, NodeCoords> cache) {
        // Only load nodes not in cache
        List<Long> toLoad = new ArrayList<>();
        for (Long id : nodeIds) {
            if (!cache.containsKey(id)) {
                toLoad.add(id);
            }
        }

        if (toLoad.isEmpty()) {
            return;
        }

        // Process in smaller batches to avoid memory spikes
        int batchStart = 0;
        while (batchStart < toLoad.size()) {
            int batchEnd = Math.min(batchStart + COORD_BATCH_SIZE, toLoad.size());
            List<Long> batchIds = toLoad.subList(batchStart, batchEnd);

            // Build parameterized query (safer and faster)
            String placeholders = buildPlaceholders(batchIds.size());
            String query = "SELECT id, lat, lon FROM nodes WHERE id IN (" + placeholders + ")";

            // Convert to string array for query
            String[] args = new String[batchIds.size()];
            for (int i = 0; i < batchIds.size(); i++) {
                args[i] = String.valueOf(batchIds.get(i));
            }

            // Execute query
            Cursor cursor = tempDb.rawQuery(query, args);
            try {
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(0);
                    double lat = cursor.getDouble(1);
                    double lon = cursor.getDouble(2);
                    cache.put(id, new NodeCoords(lat, lon));
                }
            } finally {
                cursor.close();
            }

            batchStart = batchEnd;
        }
    }

    /**
     * Build SQL placeholders: ?,?,?
     */
    private String buildPlaceholders(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) sb.append(",");
            sb.append("?");
        }
        return sb.toString();
    }

    /**
     * Store way using cached coordinates
     */
    private void storeWayWithCache(SQLiteStatement wayStmt, SQLiteStatement nodeStmt,
                                   Way way, Map<Long, NodeCoords> cache) {
        long wayId = way.getId();

        // Store way
        wayStmt.clearBindings();
        wayStmt.bindLong(1, wayId);
        wayStmt.bindString(2, tagsToString(way));
        wayStmt.executeInsert();

        // Store nodes using cache
        int order = 0;
        for (WayNode wayNode : way.getWayNodes()) {
            NodeCoords coords = cache.get(wayNode.getNodeId());
            if (coords != null) {
                nodeStmt.clearBindings();
                nodeStmt.bindLong(1, wayId);
                nodeStmt.bindLong(2, order++);
                nodeStmt.bindDouble(3, coords.lat);
                nodeStmt.bindDouble(4, coords.lon);
                nodeStmt.executeInsert();
            }
        }
    }

    private boolean isRelevantRoad(Way way) {
        for (Tag tag : way.getTags()) {
            String key = tag.getKey();
            String value = tag.getValue();

            if (key.equals("surface")) {
                if (value.contains("gravel") || value.contains("unpaved") ||
                        value.contains("compacted") || value.contains("fine_gravel") ||
                        value.contains("ground") || value.contains("dirt") ||
                        value.contains("earth") || value.contains("sand")) {
                    return way.getWayNodes().size() >= 2;
                }
            }

            if (key.equals("tracktype")) {
                if (value.equals("grade2") || value.equals("grade3") ||
                        value.equals("grade4") || value.equals("grade5")) {
                    return way.getWayNodes().size() >= 2;
                }
            }

            if (key.equals("highway")) {
                if (value.equals("track") || value.equals("path")) {
                    return way.getWayNodes().size() >= 2;
                }
            }
        }

        return false;
    }

    private SQLiteDatabase createDatabase(File dbFile) {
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

    private String tagsToString(Way way) {
        StringBuilder sb = new StringBuilder();

        for (Tag tag : way.getTags()) {
            if (sb.length() > 0) {
                sb.append("|");
            }
            sb.append(tag.getKey()).append("=").append(tag.getValue());
        }

        return sb.toString();
    }

    public void cancel() {
        cancelled = true;
    }

    private static class NodeCoords {
        final double lat;
        final double lon;

        NodeCoords(double lat, double lon) {
            this.lat = lat;
            this.lon = lon;
        }
    }

    public interface ProgressCallback {
        void onProgress(int percentage, String status);
    }
}