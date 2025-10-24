package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * FIXED: Queries offline OSM database correctly
 */
public class OfflineOverpassProvider {
    private static final String TAG = "OfflineOverpassProvider";

    private final Context context;

    public OfflineOverpassProvider(Context context) {
        this.context = context;
    }

    /**
     * Query offline database for roads in bounding box
     */
    public List<PolylineResult> queryRoads(BoundingBox bbox, String regionId) {
        List<PolylineResult> results = new ArrayList<>();

        File dbFile = findDatabaseForRegion(regionId);
        if (dbFile == null || !dbFile.exists()) {
            Log.w(TAG, "No offline database found for region: " + regionId);
            return results;
        }

        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(
                    dbFile.getAbsolutePath(),
                    null,
                    SQLiteDatabase.OPEN_READONLY
            );

            results = queryOSMDatabase(db, bbox);

        } catch (Exception e) {
            Log.e(TAG, "Error querying offline database", e);
        } finally {
            if (db != null && db.isOpen()) {
                db.close();
            }
        }

        Log.d(TAG, "Found " + results.size() + " roads in offline database");
        return results;
    }

    /**
     * Find database file for region
     */
    private File findDatabaseForRegion(String regionId) {
        File osmDataFile = new File(
                OSMStorageManager.getMapsDirectory(context),
                regionId + "_osm_data.db"
        );

        if (osmDataFile.exists()) {
            Log.d(TAG, "Found OSM data database: " + osmDataFile.getName());
            return osmDataFile;
        }

        return null;
    }

    /**
     * Query OSM database for roads in bbox
     */
    private List<PolylineResult> queryOSMDatabase(SQLiteDatabase db, BoundingBox bbox) {
        List<PolylineResult> results = new ArrayList<>();

        // Query ways that have nodes in the bounding box
        String query = "SELECT DISTINCT w.id, w.tags " +
                "FROM ways w " +
                "JOIN way_nodes wn ON w.id = wn.way_id " +
                "WHERE wn.lat BETWEEN ? AND ? " +
                "AND wn.lon BETWEEN ? AND ?";

        String[] args = {
                String.valueOf(bbox.getLatSouth()),
                String.valueOf(bbox.getLatNorth()),
                String.valueOf(bbox.getLonWest()),
                String.valueOf(bbox.getLonEast())
        };

        Cursor wayCursor = null;
        try {
            wayCursor = db.rawQuery(query, args);

            while (wayCursor.moveToNext()) {
                long wayId = wayCursor.getLong(0);
                String tagsStr = wayCursor.getString(1);

                // Get all nodes for this way
                List<GeoPoint> points = getWayNodes(db, wayId);

                if (points.size() < 2) {
                    continue;
                }

                Map<String, String> tags = parseTags(tagsStr);

                PolylineResult result = new PolylineResult(points, 0, tags);
                results.add(result);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error querying ways", e);
        } finally {
            if (wayCursor != null) {
                wayCursor.close();
            }
        }

        return results;
    }

    /**
     * Get all nodes for a way
     */
    private List<GeoPoint> getWayNodes(SQLiteDatabase db, long wayId) {
        List<GeoPoint> points = new ArrayList<>();

        String query = "SELECT lat, lon FROM way_nodes " +
                "WHERE way_id = ? ORDER BY node_order";

        String[] args = {String.valueOf(wayId)};

        Cursor cursor = null;
        try {
            cursor = db.rawQuery(query, args);

            while (cursor.moveToNext()) {
                double lat = cursor.getDouble(0);
                double lon = cursor.getDouble(1);
                GeoPoint point = new GeoPoint(lat, lon);
                point.setAltitude(0.0); // Will be filled by elevation service
                points.add(point);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error querying way nodes", e);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }

        return points;
    }

    /**
     * Parse tags from string format
     */
    private Map<String, String> parseTags(String tagsStr) {
        Map<String, String> tags = new HashMap<>();

        if (tagsStr == null || tagsStr.isEmpty()) {
            return tags;
        }

        try {
            // Format: "key1=value1|key2=value2"
            String[] pairs = tagsStr.split("\\|");
            for (String pair : pairs) {
                String[] kv = pair.split("=", 2);
                if (kv.length == 2) {
                    tags.put(kv[0], kv[1]);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error parsing tags: " + tagsStr, e);
        }

        return tags;
    }

    /**
     * Check if offline data exists for region
     */
    public boolean hasOfflineDataForRegion(String regionId) {
        File dbFile = findDatabaseForRegion(regionId);
        if (dbFile == null || !dbFile.exists()) {
            return false;
        }

        // Verify database has data
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(
                    dbFile.getAbsolutePath(),
                    null,
                    SQLiteDatabase.OPEN_READONLY
            );

            Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM ways", null);
            if (cursor.moveToFirst()) {
                int count = cursor.getInt(0);
                cursor.close();
                return count > 0;
            }
            cursor.close();

        } catch (Exception e) {
            Log.e(TAG, "Error checking database", e);
            return false;
        } finally {
            if (db != null && db.isOpen()) {
                db.close();
            }
        }

        return false;
    }

    /**
     * Get road count for region
     */
    public int getRoadCount(String regionId) {
        File dbFile = findDatabaseForRegion(regionId);
        if (dbFile == null || !dbFile.exists()) {
            return 0;
        }

        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(
                    dbFile.getAbsolutePath(),
                    null,
                    SQLiteDatabase.OPEN_READONLY
            );

            Cursor cursor = db.rawQuery("SELECT value FROM metadata WHERE key='road_count'", null);
            if (cursor.moveToFirst()) {
                int count = Integer.parseInt(cursor.getString(0));
                cursor.close();
                return count;
            }
            cursor.close();

        } catch (Exception e) {
            Log.e(TAG, "Error getting road count", e);
        } finally {
            if (db != null && db.isOpen()) {
                db.close();
            }
        }

        return 0;
    }

    /**
     * Get all regions with offline data
     */
    public List<String> getAvailableRegions() {
        List<String> regions = new ArrayList<>();
        File mapsDir = OSMStorageManager.getMapsDirectory(context);

        File[] files = mapsDir.listFiles();
        if (files != null) {
            for (File file : files) {
                String name = file.getName();
                if (name.endsWith("_osm_data.db")) {
                    String regionId = name.replace("_osm_data.db", "");
                    regions.add(regionId);
                }
            }
        }

        return regions;
    }
}