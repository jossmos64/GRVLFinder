package be.kuleuven.gt.grvlfinder.streetview.api;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage;

/**
 * HTTP client for Mapillary Graph API
 */
public class MapillaryApiClient {
    private static final String TAG = "MapillaryApiClient";
    private static final String API_BASE = "https://graph.mapillary.com";
    private static final String CLIENT_TOKEN = "MLY|25791462793775459|1cf1160b580e28a038b9aa552f62ca63";

    private static final int CONNECT_TIMEOUT_MS = 30000;
    private static final int READ_TIMEOUT_MS = 45000;
    private static final int MAX_IMAGES_PER_REQUEST = 2000;

    /**
     * Fetch images within a bounding box
     */
    public List<MapillaryImage> fetchImagesInBoundingBox(BoundingBox bbox) throws Exception {
        String url = buildBoundingBoxUrl(bbox);
        Log.d(TAG, "Fetching images from: " + url);

        HttpURLConnection conn = null;
        try {
            conn = createConnection(url);
            int responseCode = conn.getResponseCode();

            if (responseCode == 200) {
                String jsonResponse = readResponse(conn);
                return parseImagesResponse(jsonResponse);
            } else {
                String errorMsg = readErrorResponse(conn);
                throw new Exception("HTTP " + responseCode + ": " + errorMsg);
            }
        } catch (java.net.SocketTimeoutException e) {
            throw new Exception("Mapillary API timeout - try a shorter road segment or check your internet connection");
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private String buildBoundingBoxUrl(BoundingBox bbox) {
        return String.format(Locale.US,
                "%s/images?fields=id,thumb_256_url,thumb_1024_url,thumb_2048_url,computed_geometry,compass_angle,captured_at,sequence&bbox=%f,%f,%f,%f&limit=%d",
                API_BASE,
                bbox.getLonWest(),
                bbox.getLatSouth(),
                bbox.getLonEast(),
                bbox.getLatNorth(),
                MAX_IMAGES_PER_REQUEST
        );
    }

    private HttpURLConnection createConnection(String urlString) throws Exception {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Authorization", "OAuth " + CLIENT_TOKEN);
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        return conn;
    }

    private String readResponse(HttpURLConnection conn) throws Exception {
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            response.append(line);
        }
        reader.close();
        return response.toString();
    }

    private String readErrorResponse(HttpURLConnection conn) throws Exception {
        BufferedReader errorReader = new BufferedReader(
                new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
        StringBuilder errorResponse = new StringBuilder();
        String line;
        while ((line = errorReader.readLine()) != null) {
            errorResponse.append(line);
        }
        errorReader.close();
        return errorResponse.toString();
    }

    private List<MapillaryImage> parseImagesResponse(String jsonResponse) throws Exception {
        List<MapillaryImage> images = new ArrayList<>();
        JSONObject json = new JSONObject(jsonResponse);
        JSONArray data = json.optJSONArray("data");

        if (data != null && data.length() > 0) {
            for (int i = 0; i < data.length(); i++) {
                try {
                    JSONObject imgData = data.getJSONObject(i);
                    MapillaryImage image = parseImage(imgData);
                    if (image != null) {
                        images.add(image);
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Failed to parse image " + i, e);
                }
            }
            Log.d(TAG, "Successfully parsed " + images.size() + "/" + data.length() + " images");
        }

        return images;
    }

    private MapillaryImage parseImage(JSONObject json) {
        try {
            String id = json.getString("id");
            String thumbUrl = json.optString("thumb_256_url", null);
            String url1024 = json.optString("thumb_1024_url", null);
            String url2048 = json.optString("thumb_2048_url", null);
            String sequenceId = json.optString("sequence", "");

            JSONObject geometry = json.optJSONObject("computed_geometry");
            if (geometry != null) {
                JSONArray coordinates = geometry.optJSONArray("coordinates");
                if (coordinates != null && coordinates.length() >= 2) {
                    double lon = coordinates.getDouble(0);
                    double lat = coordinates.getDouble(1);
                    double compassAngle = json.optDouble("compass_angle", 0);
                    long capturedAt = json.optLong("captured_at", 0);

                    return new MapillaryImage(id, new GeoPoint(lat, lon),
                            thumbUrl, url1024, url2048, compassAngle, capturedAt, sequenceId);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error parsing image", e);
        }
        return null;
    }
}