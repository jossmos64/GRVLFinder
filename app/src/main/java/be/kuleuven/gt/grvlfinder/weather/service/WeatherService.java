package be.kuleuven.gt.grvlfinder.weather.service;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import be.kuleuven.gt.grvlfinder.weather.analyzer.WeatherAnalyzer;
import be.kuleuven.gt.grvlfinder.weather.api.WeatherApiClient;
import be.kuleuven.gt.grvlfinder.weather.api.WeatherCallback;
import be.kuleuven.gt.grvlfinder.weather.api.WeatherResponseParser;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Service for fetching and managing weather data
 */
public class WeatherService {
    private static final String TAG = "WeatherService";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final WeatherApiClient apiClient;
    private final WeatherResponseParser parser;
    private final WeatherAnalyzer analyzer;

    public WeatherService() {
        this.apiClient = new WeatherApiClient();
        this.parser = new WeatherResponseParser();
        this.analyzer = new WeatherAnalyzer();
    }

    /**
     * Fetch weather for current user location
     */
    public void fetchWeatherCondition(GeoPoint location, WeatherCallback callback) {
        if (location == null) {
            if (callback != null) {
                postError(callback, "No location provided");
            }
            return;
        }

        fetchWeatherForPoint(location, callback);
    }

    /**
     * Fetch weather for the center of a bounding box (viewport)
     */
    public void fetchWeatherForViewport(BoundingBox bbox, WeatherCallback callback) {
        if (bbox == null) {
            if (callback != null) {
                postError(callback, "No viewport provided");
            }
            return;
        }

        double centerLat = (bbox.getLatNorth() + bbox.getLatSouth()) / 2.0;
        double centerLon = (bbox.getLonEast() + bbox.getLonWest()) / 2.0;
        GeoPoint centerPoint = new GeoPoint(centerLat, centerLon);

        Log.d(TAG, "Fetching weather for viewport center: " + centerLat + ", " + centerLon);
        fetchWeatherForPoint(centerPoint, callback);
    }

    /**
     * Core weather fetching logic
     */
    private void fetchWeatherForPoint(GeoPoint location, WeatherCallback callback) {
        Log.d(TAG, "Fetching weather data for: " +
                location.getLatitude() + ", " + location.getLongitude());

        executor.execute(() -> {
            try {
                String apiUrl = apiClient.buildApiUrl(location);
                Log.d(TAG, "Weather API URL: " + apiUrl);

                String response = apiClient.fetchWeatherData(apiUrl);
                WeatherCondition condition = parser.parseResponse(response);

                condition.setLocation(location);
                analyzer.analyzeCondition(condition);

                Log.d(TAG, String.format("Weather analysis: %d rainy days, %.1f mm total, muddy=%b",
                        condition.getRainyDaysCount(),
                        condition.getTotalPrecipitationMm(),
                        condition.isMuddy()));

                if (callback != null) {
                    postSuccess(callback, condition);
                }

            } catch (Exception e) {
                Log.e(TAG, "Error fetching weather data", e);
                if (callback != null) {
                    postError(callback, "Weather fetch failed: " + e.getMessage());
                }
            }
        });
    }

    private void postSuccess(WeatherCallback callback, WeatherCondition condition) {
        new Handler(Looper.getMainLooper()).post(() ->
                callback.onWeatherDataReceived(condition));
    }

    private void postError(WeatherCallback callback, String error) {
        new Handler(Looper.getMainLooper()).post(() ->
                callback.onError(error));
    }

    /**
     * Shutdown executor service
     */
    public void shutdown() {
        executor.shutdown();
    }
}