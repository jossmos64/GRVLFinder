package be.kuleuven.gt.grvlfinder.strava.cache;

import android.content.SharedPreferences;
import android.util.Log;

/**
 * COMPLIANCE: Strava API Agreement Section 7
 * Manages data caching with mandatory 7-day maximum retention period.
 * Automatically cleans expired cache entries.
 */
public class StravaCacheManager {
    private static final String TAG = "StravaCacheManager";

    private static final String KEY_CACHE_PREFIX = "strava_cache_";
    private static final String KEY_CACHE_TIME_PREFIX = "strava_cache_time_";
    private static final long MAX_CACHE_AGE_MS = 7 * 24 * 60 * 60 * 1000; // 7 days

    private final SharedPreferences prefs;

    public StravaCacheManager(SharedPreferences prefs) {
        this.prefs = prefs;
        cleanExpiredCache();
    }

    /**
     * Store data in cache with timestamp
     */
    public void cacheData(String key, String data) {
        prefs.edit()
                .putString(KEY_CACHE_PREFIX + key, data)
                .putLong(KEY_CACHE_TIME_PREFIX + key, System.currentTimeMillis())
                .apply();
        Log.d(TAG, "Cached data: " + key);
    }

    /**
     * Retrieve cached data if within 7-day window
     */
    public String getCachedData(String key) {
        long cacheTime = prefs.getLong(KEY_CACHE_TIME_PREFIX + key, 0);
        long currentTime = System.currentTimeMillis();

        if (currentTime - cacheTime > MAX_CACHE_AGE_MS) {
            // Cache expired, remove it
            removeCacheEntry(key);
            Log.d(TAG, "Cache expired: " + key);
            return null;
        }

        return prefs.getString(KEY_CACHE_PREFIX + key, null);
    }

    /**
     * Check if cached data exists and is valid
     */
    public boolean hasCachedData(String key) {
        return getCachedData(key) != null;
    }

    /**
     * Remove specific cache entry
     */
    public void removeCacheEntry(String key) {
        prefs.edit()
                .remove(KEY_CACHE_PREFIX + key)
                .remove(KEY_CACHE_TIME_PREFIX + key)
                .apply();
    }

    /**
     * Clean all expired cache entries
     */
    public void cleanExpiredCache() {
        SharedPreferences.Editor editor = prefs.edit();
        long currentTime = System.currentTimeMillis();
        int cleanedCount = 0;

        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(KEY_CACHE_TIME_PREFIX)) {
                long cacheTime = prefs.getLong(key, 0);
                if (currentTime - cacheTime > MAX_CACHE_AGE_MS) {
                    String dataKey = key.replace(KEY_CACHE_TIME_PREFIX, KEY_CACHE_PREFIX);
                    editor.remove(key);
                    editor.remove(dataKey);
                    cleanedCount++;
                    Log.d(TAG, "Cleaned expired cache: " + dataKey);
                }
            }
        }

        editor.apply();

        if (cleanedCount > 0) {
            Log.d(TAG, "Cleaned " + cleanedCount + " expired cache entries");
        }
    }

    /**
     * Clear all cached data
     */
    public void clearAllCache() {
        SharedPreferences.Editor editor = prefs.edit();

        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(KEY_CACHE_PREFIX) || key.startsWith(KEY_CACHE_TIME_PREFIX)) {
                editor.remove(key);
            }
        }

        editor.apply();
        Log.d(TAG, "Cleared all cache");
    }

    /**
     * Get cache age in milliseconds
     */
    public long getCacheAge(String key) {
        long cacheTime = prefs.getLong(KEY_CACHE_TIME_PREFIX + key, 0);
        if (cacheTime == 0) {
            return -1;
        }
        return System.currentTimeMillis() - cacheTime;
    }
}