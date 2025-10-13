package be.kuleuven.gt.grvlfinder.routing.service;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * OSRM external routing service
 */
public class OSRMRoutingService {
    private static final String TAG = "OSRMRoutingService";
    private static final String DEFAULT_BASE_URL = "https://router.project-osrm.org/route/v1/bicycle/";
    private static final int TIMEOUT_MS = 10000;

    private final Context context;
    private final ExecutorService executor;

    public OSRMRoutingService(Context context) {
        this.context = context.getApplicationContext();
        this.executor = Executors.newSingleThreadExecutor();
    }

    public interface RoutingCallback {
        void onRouteCalculated(List<GeoPoint> route);
        void onError(String error);
    }

    /**
     * Calculate route between two points
     */
    public void calculateRoute(GeoPoint start, GeoPoint end, RoutingCallback callback) {
        executor.execute(() -> {
            try {
                List<GeoPoint> route = fetchRouteSync(start, end);
                if (callback != null) {
                    callback.onRouteCalculated(route);
                }
            } catch (Exception e) {
                Log.e(TAG, "Routing error", e);
                if (callback != null) {
                    callback.onError(e.getMessage());
                }
            }
        });
    }

    /**
     * Fetch route synchronously
     */
    private List<GeoPoint> fetchRouteSync(GeoPoint start, GeoPoint end) throws Exception {
        String baseUrl = getBaseUrl();
        String apiKeyParam = getApiKeyParam();

        String coords = String.format("%f,%f;%f,%f",
                start.getLongitude(), start.getLatitude(),
                end.getLongitude(), end.getLatitude());

        String urlStr = baseUrl + coords + "?overview=full&geometries=geojson" + apiKeyParam;

        Log.d(TAG, "Requesting route from OSRM");

        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(TIMEOUT_MS);

        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            response.append(line);
        }
        reader.close();

        return parseRouteResponse(response.toString(), start, end);
    }

    /**
     * Parse OSRM JSON response
     */
    private List<GeoPoint> parseRouteResponse(String json, GeoPoint start, GeoPoint end) {
        try {
            JSONObject root = new JSONObject(json);
            JSONArray routes = root.optJSONArray("routes");

            if (routes == null || routes.length() == 0) {
                Log.w(TAG, "No routes in response");
                return createFallbackRoute(start, end);
            }

            JSONArray coordinates = routes.getJSONObject(0)
                    .getJSONObject("geometry")
                    .getJSONArray("coordinates");

            List<GeoPoint> route = new ArrayList<>();
            for (int i = 0; i < coordinates.length(); i++) {
                JSONArray coord = coordinates.getJSONArray(i);
                double lon = coord.getDouble(0);
                double lat = coord.getDouble(1);
                route.add(new GeoPoint(lat, lon));
            }

            Log.d(TAG, "Parsed route with " + route.size() + " points");
            return route;

        } catch (Exception e) {
            Log.e(TAG, "Error parsing response", e);
            return createFallbackRoute(start, end);
        }
    }

    /**
     * Create simple fallback route
     */
    private List<GeoPoint> createFallbackRoute(GeoPoint start, GeoPoint end) {
        List<GeoPoint> fallback = new ArrayList<>();
        fallback.add(start);
        fallback.add(end);
        return fallback;
    }

    private String getBaseUrl() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String base = prefs.getString("routing_base_url", DEFAULT_BASE_URL);
        return base.endsWith("/") ? base : base + "/";
    }

    private String getApiKeyParam() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getString("routing_api_key_param", "");
    }

    public void shutdown() {
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
    }
}