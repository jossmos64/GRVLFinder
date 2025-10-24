package be.kuleuven.gt.grvlfinder.strava.auth;

import android.content.SharedPreferences;

/**
 * Secure storage for Strava authentication tokens.
 * Handles access tokens, refresh tokens, and expiration times.
 */
public class TokenStorage {
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_EXPIRES_AT = "expires_at";

    private final SharedPreferences prefs;

    public TokenStorage(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    /**
     * Save authentication tokens
     */
    public void saveTokens(String accessToken, String refreshToken, long expiresAt) {
        prefs.edit()
                .putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .putLong(KEY_EXPIRES_AT, expiresAt)
                .apply();
    }

    /**
     * Get current access token
     */
    public String getAccessToken() {
        return prefs.getString(KEY_ACCESS_TOKEN, null);
    }

    /**
     * Get refresh token
     */
    public String getRefreshToken() {
        return prefs.getString(KEY_REFRESH_TOKEN, null);
    }

    /**
     * Get token expiration timestamp (seconds)
     */
    public long getExpiresAt() {
        return prefs.getLong(KEY_EXPIRES_AT, 0);
    }

    /**
     * Clear all stored tokens
     */
    public void clearTokens() {
        prefs.edit()
                .remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_EXPIRES_AT)
                .apply();
    }

    /**
     * Check if tokens exist
     */
    public boolean hasTokens() {
        return getAccessToken() != null && getRefreshToken() != null;
    }
}