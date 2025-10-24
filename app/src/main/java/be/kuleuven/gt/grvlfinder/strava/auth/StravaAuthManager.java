package be.kuleuven.gt.grvlfinder.strava.auth;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import be.kuleuven.gt.grvlfinder.strava.config.StravaConfig;
import be.kuleuven.gt.grvlfinder.strava.network.StravaCallback;

/**
 * Handles Strava OAuth authentication flow.
 * Manages access tokens, refresh tokens, and token expiration.
 */
public class StravaAuthManager {
    private static final String TAG = "StravaAuthManager";

    private final SharedPreferences prefs;
    private final TokenStorage tokenStorage;

    public StravaAuthManager(Context context) {
        this.prefs = context.getSharedPreferences(StravaConfig.PREFS_NAME, Context.MODE_PRIVATE);
        this.tokenStorage = new TokenStorage(prefs);
    }

    /**
     * Check if user has a valid access token
     */
    public boolean isAuthenticated() {
        String token = tokenStorage.getAccessToken();
        long expiresAt = tokenStorage.getExpiresAt();
        boolean isValid = token != null && System.currentTimeMillis() < (expiresAt * 1000);

        Log.d(TAG, "Token check: valid=" + isValid);
        return isValid;
    }

    /**
     * Create intent to launch Strava OAuth authorization
     */
    public Intent createAuthIntent() {
        String scope = "read,activity:read_all";
        String authUrl = StravaConfig.AUTH_URL +
                "?client_id=" + StravaConfig.CLIENT_ID +
                "&redirect_uri=" + Uri.encode(StravaConfig.REDIRECT_URI) +
                "&response_type=code" +
                "&approval_prompt=force" +
                "&scope=" + scope;

        Log.d(TAG, "Creating auth intent");
        return new Intent(Intent.ACTION_VIEW, Uri.parse(authUrl));
    }

    /**
     * Handle OAuth callback from Strava
     */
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

    /**
     * Exchange authorization code for access token
     */
    private void exchangeCodeForToken(String code, StravaCallback<Boolean> callback) {
        new Thread(() -> {
            try {
                URL url = new URL(StravaConfig.BACKEND_TOKEN_URL);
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
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();

                    JSONObject tokenResponse = new JSONObject(response.toString());
                    tokenStorage.saveTokens(
                            tokenResponse.getString("access_token"),
                            tokenResponse.getString("refresh_token"),
                            tokenResponse.getLong("expires_at")
                    );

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

    /**
     * Refresh expired access token
     */
    public void refreshToken(StravaCallback<Boolean> callback) {
        String refreshToken = tokenStorage.getRefreshToken();
        if (refreshToken == null) {
            callback.onError("No refresh token available");
            return;
        }

        new Thread(() -> {
            try {
                URL url = new URL(StravaConfig.BACKEND_TOKEN_URL);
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
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();

                    JSONObject tokenResponse = new JSONObject(response.toString());
                    tokenStorage.saveTokens(
                            tokenResponse.getString("access_token"),
                            tokenResponse.getString("refresh_token"),
                            tokenResponse.getLong("expires_at")
                    );

                    callback.onSuccess(true);
                } else {
                    logout();
                    callback.onError("Session expired - please login again");
                }

            } catch (Exception e) {
                callback.onError("Error refreshing token: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Clear all authentication data
     */
    public void logout() {
        Log.d(TAG, "Logging out - clearing all Strava data per API agreement");
        tokenStorage.clearTokens();
    }

    /**
     * Ensure token is valid, refresh if necessary
     */
    public void ensureValidToken(StravaCallback<Boolean> callback) {
        if (isAuthenticated()) {
            callback.onSuccess(true);
        } else {
            refreshToken(callback);
        }
    }

    public String getAccessToken() {
        return tokenStorage.getAccessToken();
    }

    private String readErrorStream(HttpURLConnection conn) {
        try {
            if (conn.getErrorStream() != null) {
                BufferedReader errorReader = new BufferedReader(
                        new InputStreamReader(conn.getErrorStream()));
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
}