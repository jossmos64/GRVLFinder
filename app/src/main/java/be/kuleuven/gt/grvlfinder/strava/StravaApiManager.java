package be.kuleuven.gt.grvlfinder.strava;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * STRAVA API COMPLIANCE NOTICE:
 * This implementation follows Strava API Agreement requirements:
 * - Data cached for max 7 days
 * - No competitive use with Strava platform
 * - Proper attribution and branding
 * - User data privacy respected
 * - No data aggregation or resale
 */
public class StravaApiManager {
    private static final String TAG = "StravaApiManager";

    private static final String CLIENT_ID = "178588";
    private static final String REDIRECT_URI = "http://localhost/exchange_token";
    private static final String BASE_URL = "https://www.strava.com/api/v3";
    private static final String AUTH_URL = "https://www.strava.com/oauth/authorize";
    private static final String BACKEND_TOKEN_URL = "https://grvlfinderbackend.netlify.app/api/strava-token-exchange";

    private static final String PREFS_NAME = "strava_prefs";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_EXPIRES_AT = "expires_at";

    // COMPLIANCE: Data retention - max 7 days per Strava API Agreement Section 7
    private static final String KEY_CACHE_PREFIX = "strava_cache_";
    private static final String KEY_CACHE_TIME_PREFIX = "strava_cache_time_";
    private static final long MAX_CACHE_AGE_MS = 7 * 24 * 60 * 60 * 1000; // 7 days

    private Context context;
    private SharedPreferences prefs;

    public interface StravaCallback<T> {
        void onSuccess(T result);
        void onError(String error);
    }

    public static class StravaRoute {
        public String id;
        public String name;
        public String description;
        public double distance;
        public double elevationGain;
        public String type;
        public boolean isPrivate;
        public String createdAt;
        public String updatedAt;

        public StravaRoute(JSONObject json) throws Exception {
            this.id = String.valueOf(json.getLong("id"));
            this.name = json.optString("name", "Unnamed Route");
            this.description = json.optString("description", "");
            this.distance = json.optDouble("distance", 0);
            this.elevationGain = json.optDouble("elevation_gain", 0);
            this.type = json.optString("type", "");
            this.isPrivate = json.optBoolean("private", true);
            this.createdAt = json.optString("created_at", "");
            this.updatedAt = json.optString("updated_at", "");
        }

        @Override
        public String toString() {
            return name + " (" + String.format("%.1f km", distance / 1000) +
                    (isPrivate ? " - Private" : " - Public") + ")";
        }
    }

    public StravaApiManager(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        // COMPLIANCE: Clean up expired cache on initialization
        cleanExpiredCache();
    }

    /**
     * COMPLIANCE: Section 7 - Data must not be cached longer than 7 days
     */
    private void cleanExpiredCache() {
        SharedPreferences.Editor editor = prefs.edit();
        long currentTime = System.currentTimeMillis();

        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(KEY_CACHE_TIME_PREFIX)) {
                long cacheTime = prefs.getLong(key, 0);
                if (currentTime - cacheTime > MAX_CACHE_AGE_MS) {
                    String dataKey = key.replace(KEY_CACHE_TIME_PREFIX, KEY_CACHE_PREFIX);
                    editor.remove(key);
                    editor.remove(dataKey);
                    Log.d(TAG, "Cleaned expired cache: " + dataKey);
                }
            }
        }
        editor.apply();
    }

    /**
     * COMPLIANCE: Cache data with timestamp for 7-day expiration
     */
    private void cacheData(String key, String data) {
        prefs.edit()
                .putString(KEY_CACHE_PREFIX + key, data)
                .putLong(KEY_CACHE_TIME_PREFIX + key, System.currentTimeMillis())
                .apply();
    }

    /**
     * COMPLIANCE: Retrieve cached data only if within 7-day window
     */
    private String getCachedData(String key) {
        long cacheTime = prefs.getLong(KEY_CACHE_TIME_PREFIX + key, 0);
        if (System.currentTimeMillis() - cacheTime > MAX_CACHE_AGE_MS) {
            // Cache expired, remove it
            prefs.edit()
                    .remove(KEY_CACHE_PREFIX + key)
                    .remove(KEY_CACHE_TIME_PREFIX + key)
                    .apply();
            return null;
        }
        return prefs.getString(KEY_CACHE_PREFIX + key, null);
    }

    public boolean isAuthenticated() {
        String token = prefs.getString(KEY_ACCESS_TOKEN, null);
        long expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0);
        boolean isValid = token != null && System.currentTimeMillis() < (expiresAt * 1000);

        Log.d(TAG, "Token check: valid=" + isValid);
        return isValid;
    }

    public Intent createAuthIntent() {
        // COMPLIANCE: Request only necessary scopes
        String scope = "read,activity:read_all";
        String authUrl = AUTH_URL +
                "?client_id=" + CLIENT_ID +
                "&redirect_uri=" + Uri.encode(REDIRECT_URI) +
                "&response_type=code" +
                "&approval_prompt=force" +
                "&scope=" + scope;

        Log.d(TAG, "Creating auth intent");
        return new Intent(Intent.ACTION_VIEW, Uri.parse(authUrl));
    }

    public void handleAuthCallback(Uri uri, StravaCallback<Boolean> callback) {
        Log.d(TAG, "Handling auth callback");

        String code = uri.getQueryParameter("code");
        String error = uri.getQueryParameter("error");

        if (error != null) {
            Log.e(TAG, "Authorization error: " + error);
            callback.onError("Authorization denied: " + error);
            return;
        }

        if (code == null) {
            Log.e(TAG, "No authorization code received");
            callback.onError("No authorization code received");
            return;
        }

        Log.d(TAG, "Exchanging code for token");
        exchangeCodeForToken(code, callback);
    }

    private void exchangeCodeForToken(String code, StravaCallback<Boolean> callback) {
        new Thread(() -> {
            try {
                URL url = new URL(BACKEND_TOKEN_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);

                JSONObject requestBody = new JSONObject();
                requestBody.put("code", code);
                requestBody.put("grant_type", "authorization_code");

                OutputStream os = conn.getOutputStream();
                os.write(requestBody.toString().getBytes("UTF-8"));
                os.close();

                int responseCode = conn.getResponseCode();

                if (responseCode == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();

                    JSONObject tokenResponse = new JSONObject(response.toString());

                    String accessToken = tokenResponse.getString("access_token");
                    String refreshToken = tokenResponse.getString("refresh_token");
                    long expiresAt = tokenResponse.getLong("expires_at");

                    prefs.edit()
                            .putString(KEY_ACCESS_TOKEN, accessToken)
                            .putString(KEY_REFRESH_TOKEN, refreshToken)
                            .putLong(KEY_EXPIRES_AT, expiresAt)
                            .apply();

                    Log.d(TAG, "Token exchange successful");
                    callback.onSuccess(true);
                } else {
                    String errorResponse = readErrorStream(conn);
                    Log.e(TAG, "Token exchange failed: " + responseCode);
                    callback.onError("Failed to exchange token: " + errorResponse);
                }

            } catch (Exception e) {
                Log.e(TAG, "Error exchanging token", e);
                callback.onError("Error exchanging token: " + e.getMessage());
            }
        }).start();
    }

    private void refreshToken(StravaCallback<Boolean> callback) {
        String refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null);
        if (refreshToken == null) {
            callback.onError("No refresh token available");
            return;
        }

        new Thread(() -> {
            try {
                URL url = new URL(BACKEND_TOKEN_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);

                JSONObject requestBody = new JSONObject();
                requestBody.put("grant_type", "refresh_token");
                requestBody.put("refresh_token", refreshToken);

                OutputStream os = conn.getOutputStream();
                os.write(requestBody.toString().getBytes("UTF-8"));
                os.close();

                int responseCode = conn.getResponseCode();

                if (responseCode == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();

                    JSONObject tokenResponse = new JSONObject(response.toString());

                    String accessToken = tokenResponse.getString("access_token");
                    String newRefreshToken = tokenResponse.getString("refresh_token");
                    long expiresAt = tokenResponse.getLong("expires_at");

                    prefs.edit()
                            .putString(KEY_ACCESS_TOKEN, accessToken)
                            .putString(KEY_REFRESH_TOKEN, newRefreshToken)
                            .putLong(KEY_EXPIRES_AT, expiresAt)
                            .apply();

                    callback.onSuccess(true);
                } else {
                    String errorResponse = readErrorStream(conn);
                    logout();
                    callback.onError("Session expired - please login again");
                }

            } catch (Exception e) {
                callback.onError("Error refreshing token: " + e.getMessage());
            }
        }).start();
    }

    public void fetchUserRoutes(StravaCallback<List<StravaRoute>> callback) {
        // COMPLIANCE: Check cache first (7-day window)
        String cachedRoutes = getCachedData("user_routes");
        if (cachedRoutes != null) {
            try {
                JSONArray routes = new JSONArray(cachedRoutes);
                List<StravaRoute> routeList = new ArrayList<>();
                for (int i = 0; i < routes.length(); i++) {
                    routeList.add(new StravaRoute(routes.getJSONObject(i)));
                }
                Log.d(TAG, "Returning cached routes");
                callback.onSuccess(routeList);
                return;
            } catch (Exception e) {
                Log.w(TAG, "Cache parse error, fetching fresh", e);
            }
        }

        ensureValidToken(new StravaCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                makeApiCall("/athlete/routes?per_page=50", new StravaCallback<String>() {
                    @Override
                    public void onSuccess(String response) {
                        try {
                            JSONArray routes = new JSONArray(response);
                            List<StravaRoute> routeList = new ArrayList<>();

                            for (int i = 0; i < routes.length(); i++) {
                                routeList.add(new StravaRoute(routes.getJSONObject(i)));
                            }

                            // COMPLIANCE: Cache for 7 days
                            cacheData("user_routes", response);

                            Log.d(TAG, "Fetched " + routeList.size() + " routes");
                            callback.onSuccess(routeList);
                        } catch (Exception e) {
                            callback.onError("Error parsing routes: " + e.getMessage());
                        }
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    public void downloadRouteGpx(String routeId, StravaCallback<String> callback) {
        // COMPLIANCE: Check cache first
        String cachedGpx = getCachedData("route_gpx_" + routeId);
        if (cachedGpx != null) {
            Log.d(TAG, "Returning cached GPX for route " + routeId);
            callback.onSuccess(cachedGpx);
            return;
        }

        ensureValidToken(new StravaCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                makeApiCall("/routes/" + routeId + "/export_gpx", new StravaCallback<String>() {
                    @Override
                    public void onSuccess(String gpxData) {
                        // COMPLIANCE: Cache GPX for 7 days
                        cacheData("route_gpx_" + routeId, gpxData);
                        callback.onSuccess(gpxData);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    private void ensureValidToken(StravaCallback<Boolean> callback) {
        if (isAuthenticated()) {
            callback.onSuccess(true);
        } else {
            refreshToken(callback);
        }
    }

    private void makeApiCall(String endpoint, StravaCallback<String> callback) {
        new Thread(() -> {
            try {
                String accessToken = prefs.getString(KEY_ACCESS_TOKEN, null);
                if (accessToken == null) {
                    callback.onError("No access token available");
                    return;
                }

                String fullUrl = BASE_URL + endpoint;

                URL url = new URL(fullUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Authorization", "Bearer " + accessToken);
                conn.setRequestProperty("Accept", "application/json, text/plain, */*");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);

                int responseCode = conn.getResponseCode();

                if (responseCode == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                        if (endpoint.contains("export_gpx")) {
                            response.append("\n");
                        }
                    }
                    reader.close();

                    callback.onSuccess(response.toString());
                } else if (responseCode == 401) {
                    callback.onError("Authentication failed - please login again");
                } else if (responseCode == 404) {
                    callback.onError("Route not found or not accessible");
                } else {
                    String errorResponse = readErrorStream(conn);
                    callback.onError("API call failed: " + responseCode);
                }

            } catch (Exception e) {
                callback.onError("Network error: " + e.getMessage());
            }
        }).start();
    }

    private String readErrorStream(HttpURLConnection conn) {
        try {
            if (conn.getErrorStream() != null) {
                BufferedReader errorReader = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
                StringBuilder errorResponse = new StringBuilder();
                String line;
                while ((line = errorReader.readLine()) != null) {
                    errorResponse.append(line);
                }
                errorReader.close();
                return errorResponse.toString();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error reading error stream", e);
        }
        return "Unknown error";
    }

    /**
     * COMPLIANCE: Section 6 - Delete all user data on logout
     */
    public void logout() {
        Log.d(TAG, "Logging out - clearing all Strava data per API agreement");

        // Clear tokens
        prefs.edit().clear().apply();

        // COMPLIANCE: Clear all cached data
        cleanExpiredCache();
    }

    /**
     * COMPLIANCE: Section 6 - User revoked access, delete all their data
     */
    public void handleUserRevocation(String userId) {
        Log.d(TAG, "User revoked access - deleting all data per API agreement");
        logout();
    }
}