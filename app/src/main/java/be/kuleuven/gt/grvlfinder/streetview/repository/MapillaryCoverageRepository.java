package be.kuleuven.gt.grvlfinder.streetview.repository;

import android.util.Log;
import android.util.Base64;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * Repository for fetching Mapillary coverage tiles via Netlify proxy
 * Uses vector tiles to show where street view imagery is available
 */
public class MapillaryCoverageRepository {
    private static final String TAG = "MapillaryCoverageRepo";
    private static final String PROXY_BASE_URL = "https://grvlfinderbackend.netlify.app/api/mapillary-api-proxy";

    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 20000;

    public interface CoverageCallback {
        void onCoverageLoaded(List<List<GeoPoint>> lines, List<GeoPoint> points);
        void onError(String error);
    }

    /**
     * Fetch coverage data for a bounding box
     */
    public void fetchCoverageInBoundingBox(BoundingBox bbox, CoverageCallback callback) {
        new Thread(() -> {
            try {
                // Calculate tile coordinates for the bounding box
                int zoom = calculateOptimalZoom(bbox);
                List<TileCoordinate> tiles = getTilesForBoundingBox(bbox, zoom);

                Log.d(TAG, "Fetching " + tiles.size() + " tiles at zoom " + zoom);

                List<List<GeoPoint>> allLines = new ArrayList<>();
                List<GeoPoint> allPoints = new ArrayList<>();

                // Fetch each tile
                for (TileCoordinate tile : tiles) {
                    try {
                        byte[] tileData = fetchTile(tile.z, tile.x, tile.y);
                        if (tileData != null) {
                            parseTileData(tileData, allLines, allPoints);
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to fetch tile " + tile + ": " + e.getMessage());
                    }
                }

                Log.d(TAG, "Parsed " + allLines.size() + " lines and " + allPoints.size() + " points");

                callback.onCoverageLoaded(allLines, allPoints);

            } catch (Exception e) {
                Log.e(TAG, "Error fetching coverage", e);
                callback.onError(e.getMessage());
            }
        }).start();
    }

    /**
     * Fetch a single vector tile via proxy
     */
    private byte[] fetchTile(int z, int x, int y) throws Exception {
        String url = PROXY_BASE_URL +
                "?endpoint=tiles" +
                "&zoom=" + z +
                "&x=" + x +
                "&y=" + y;

        Log.d(TAG, "Fetching tile via proxy: " + z + "/" + x + "/" + y);

        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);

            int responseCode = conn.getResponseCode();
            if (responseCode != 200) {
                Log.w(TAG, "Tile fetch returned code: " + responseCode);
                return null;
            }

            // Check if response is base64 encoded
            String contentType = conn.getHeaderField("Content-Type");
            if (contentType != null && contentType.contains("json")) {
                // Response is JSON with base64 encoded data
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();

                // Decode base64 response
                return Base64.decode(response.toString(), Base64.DEFAULT);
            } else {
                // Direct binary response
                InputStream input = conn.getInputStream();
                byte[] data = readAllBytes(input);
                input.close();
                return data;
            }
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /**
     * Parse vector tile data to extract lines and points
     * This is a simplified parser - for production, use a proper MVT library
     */
    private void parseTileData(byte[] data, List<List<GeoPoint>> lines, List<GeoPoint> points) {
        try {
            // For now, we'll use a simplified approach
            // In production, you'd want to use a proper MVT parser library
            // like https://github.com/wdtinc/mapbox-vector-tile-java

            // This is a placeholder - the actual implementation would need
            // a proper Mapbox Vector Tile decoder
            Log.d(TAG, "Tile data size: " + data.length + " bytes");

            // TODO: Implement proper MVT parsing
            // For now, return empty to avoid crashes
            // You would need to add an MVT parsing library to properly decode this

        } catch (Exception e) {
            Log.e(TAG, "Error parsing tile data", e);
        }
    }

    /**
     * Calculate optimal zoom level for the bounding box
     */
    private int calculateOptimalZoom(BoundingBox bbox) {
        double latSpan = bbox.getLatNorth() - bbox.getLatSouth();
        double lonSpan = bbox.getLonEast() - bbox.getLonWest();
        double maxSpan = Math.max(latSpan, lonSpan);

        // Mapillary tiles work best between zoom 6-14
        if (maxSpan > 0.5) return 8;
        if (maxSpan > 0.1) return 10;
        if (maxSpan > 0.05) return 12;
        return 14;
    }

    /**
     * Get tile coordinates that cover a bounding box
     */
    private List<TileCoordinate> getTilesForBoundingBox(BoundingBox bbox, int zoom) {
        List<TileCoordinate> tiles = new ArrayList<>();

        int xMin = lon2tile(bbox.getLonWest(), zoom);
        int xMax = lon2tile(bbox.getLonEast(), zoom);
        int yMin = lat2tile(bbox.getLatNorth(), zoom);
        int yMax = lat2tile(bbox.getLatSouth(), zoom);

        for (int x = xMin; x <= xMax; x++) {
            for (int y = yMin; y <= yMax; y++) {
                tiles.add(new TileCoordinate(zoom, x, y));
            }
        }

        return tiles;
    }

    private int lon2tile(double lon, int zoom) {
        return (int) Math.floor((lon + 180.0) / 360.0 * (1 << zoom));
    }

    private int lat2tile(double lat, int zoom) {
        double latRad = Math.toRadians(lat);
        return (int) Math.floor((1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI) / 2.0 * (1 << zoom));
    }

    private byte[] readAllBytes(InputStream input) throws Exception {
        byte[] buffer = new byte[8192];
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        int bytesRead;
        while ((bytesRead = input.read(buffer)) != -1) {
            output.write(buffer, 0, bytesRead);
        }
        return output.toByteArray();
    }

    private static class TileCoordinate {
        int z, x, y;

        TileCoordinate(int z, int x, int y) {
            this.z = z;
            this.x = x;
            this.y = y;
        }

        @Override
        public String toString() {
            return z + "/" + x + "/" + y;
        }
    }
}