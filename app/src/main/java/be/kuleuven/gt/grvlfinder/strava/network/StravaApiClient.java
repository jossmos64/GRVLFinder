package be.kuleuven.gt.grvlfinder.strava.network;

import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

import be.kuleuven.gt.grvlfinder.strava.config.StravaConfig;

/**
 * Low-level HTTP client for Strava API calls.
 * Handles network requests and response parsing.
 */
public class StravaApiClient {
    private static final String TAG = "StravaApiClient";

    /**
     * Make GET request to Strava API
     */
    public void makeGetRequest(String endpoint, String accessToken, StravaCallback<String> callback) {
        new Thread(() -> {
            try {
                if (accessToken == null) {
                    callback.onError("No access token available");
                    return;
                }

                String fullUrl = StravaConfig.BASE_URL + endpoint;
                Log.d(TAG, "Making request to: " + endpoint);

                URL url = new URL(fullUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Authorization", "Bearer " + accessToken);
                conn.setRequestProperty("Accept", "application/json, text/plain, */*");
                conn.setConnectTimeout(StravaConfig.CONNECT_TIMEOUT);
                conn.setReadTimeout(StravaConfig.READ_TIMEOUT);

                int responseCode = conn.getResponseCode();
                Log.d(TAG, "Response code: " + responseCode);

                if (responseCode == 200) {
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;

                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                        // Preserve line breaks for GPX data
                        if (endpoint.contains("export_gpx")) {
                            response.append("\n");
                        }
                    }
                    reader.close();

                    callback.onSuccess(response.toString());
                } else {
                    handleErrorResponse(responseCode, conn, callback);
                }

            } catch (Exception e) {
                Log.e(TAG, "Network error", e);
                callback.onError("Network error: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Handle HTTP error responses
     */
    private void handleErrorResponse(int responseCode, HttpURLConnection conn,
                                     StravaCallback<String> callback) {
        String errorMessage;

        switch (responseCode) {
            case 401:
                errorMessage = "Authentication failed - please login again";
                break;
            case 403:
                errorMessage = "Access forbidden - check route permissions";
                break;
            case 404:
                errorMessage = "Route not found or not accessible";
                break;
            case 429:
                errorMessage = "Rate limit exceeded - please wait and try again";
                break;
            default:
                String errorDetail = readErrorStream(conn);
                errorMessage = "API call failed (" + responseCode + "): " + errorDetail;
                break;
        }

        Log.e(TAG, errorMessage);
        callback.onError(errorMessage);
    }

    /**
     * Read error stream from failed request
     */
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