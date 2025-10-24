package be.kuleuven.gt.grvlfinder.strava.repository;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.strava.auth.StravaAuthManager;
import be.kuleuven.gt.grvlfinder.strava.cache.StravaCacheManager;
import be.kuleuven.gt.grvlfinder.strava.config.StravaConfig;
import be.kuleuven.gt.grvlfinder.strava.model.StravaRoute;
import be.kuleuven.gt.grvlfinder.strava.network.StravaApiClient;
import be.kuleuven.gt.grvlfinder.strava.network.StravaCallback;

/**
 * Repository layer for Strava data.
 * Coordinates between API client, cache, and auth manager.
 * Implements caching strategy per Strava API compliance requirements.
 */
public class StravaRepository {
    private static final String TAG = "StravaRepository";

    private final StravaAuthManager authManager;
    private final StravaCacheManager cacheManager;
    private final StravaApiClient apiClient;

    public StravaRepository(Context context) {
        this.authManager = new StravaAuthManager(context);
        this.cacheManager = new StravaCacheManager(
                context.getSharedPreferences(StravaConfig.PREFS_NAME, Context.MODE_PRIVATE));
        this.apiClient = new StravaApiClient();
    }

    /**
     * Fetch user's Strava routes (with caching)
     */
    public void fetchUserRoutes(StravaCallback<List<StravaRoute>> callback) {
        // Try cache first (COMPLIANCE: 7-day window)
        String cachedRoutes = cacheManager.getCachedData("user_routes");
        if (cachedRoutes != null) {
            try {
                List<StravaRoute> routeList = parseRouteList(cachedRoutes);
                Log.d(TAG, "Returning " + routeList.size() + " cached routes");
                callback.onSuccess(routeList);
                return;
            } catch (Exception e) {
                Log.w(TAG, "Cache parse error, fetching fresh", e);
            }
        }

        // Fetch from API
        authManager.ensureValidToken(new StravaCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                String accessToken = authManager.getAccessToken();
                apiClient.makeGetRequest(StravaConfig.ENDPOINT_ATHLETE_ROUTES,
                        accessToken, new StravaCallback<String>() {
                            @Override
                            public void onSuccess(String response) {
                                try {
                                    List<StravaRoute> routeList = parseRouteList(response);

                                    // Cache for 7 days (COMPLIANCE)
                                    cacheManager.cacheData("user_routes", response);

                                    Log.d(TAG, "Fetched " + routeList.size() + " routes from API");
                                    callback.onSuccess(routeList);
                                } catch (Exception e) {
                                    Log.e(TAG, "Error parsing routes", e);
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

    /**
     * Download GPX data for a specific route (with caching)
     */
    public void downloadRouteGpx(String routeId, StravaCallback<String> callback) {
        // Try cache first (COMPLIANCE)
        String cachedGpx = cacheManager.getCachedData("route_gpx_" + routeId);
        if (cachedGpx != null) {
            Log.d(TAG, "Returning cached GPX for route " + routeId);
            callback.onSuccess(cachedGpx);
            return;
        }

        // Fetch from API
        authManager.ensureValidToken(new StravaCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                String endpoint = String.format(StravaConfig.ENDPOINT_ROUTE_EXPORT_GPX, routeId);
                String accessToken = authManager.getAccessToken();

                apiClient.makeGetRequest(endpoint, accessToken, new StravaCallback<String>() {
                    @Override
                    public void onSuccess(String gpxData) {
                        // Cache GPX for 7 days (COMPLIANCE)
                        cacheManager.cacheData("route_gpx_" + routeId, gpxData);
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

    /**
     * Parse JSON array of routes into list of StravaRoute objects
     */
    private List<StravaRoute> parseRouteList(String jsonString) throws Exception {
        JSONArray routes = new JSONArray(jsonString);
        List<StravaRoute> routeList = new ArrayList<>();

        for (int i = 0; i < routes.length(); i++) {
            routeList.add(new StravaRoute(routes.getJSONObject(i)));
        }

        return routeList;
    }

    /**
     * Clear all cached data (COMPLIANCE: Section 6)
     */
    public void clearAllData() {
        cacheManager.clearAllCache();
        authManager.logout();
        Log.d(TAG, "Cleared all Strava data per API agreement");
    }

    public StravaAuthManager getAuthManager() {
        return authManager;
    }
}