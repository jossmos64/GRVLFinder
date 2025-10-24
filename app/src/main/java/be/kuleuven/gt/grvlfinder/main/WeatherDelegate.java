package be.kuleuven.gt.grvlfinder.main;

import android.app.Activity;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator;
import be.kuleuven.gt.grvlfinder.weather.api.WeatherCallback;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;
import be.kuleuven.gt.grvlfinder.weather.service.WeatherService;
import be.kuleuven.gt.grvlfinder.weather.ui.WeatherLegendView;
import be.kuleuven.gt.grvlfinder.weather.ui.dialog.WeatherWarningDialog;

/**
 * Handles weather fetching and weather-based scoring updates
 * FIXED: Proper UI thread handling and null checks
 */
public class WeatherDelegate {

    private static final String TAG = "WeatherDelegate";
    private static final double WEATHER_REFETCH_DISTANCE_KM = 5.0;

    private final Activity activity;
    private final MudAwareScoreCalculator scoreCalculator;
    private final DataManager dataManager;
    private final WeatherService weatherService;
    private final MapView map;

    private GeoPoint lastWeatherFetchLocation = null;
    private LinearLayout weatherLegendView;
    private boolean hasLoadedWeatherOnce = false;

    public WeatherDelegate(Activity activity, MudAwareScoreCalculator scoreCalculator,
                           DataManager dataManager, MapView map) {
        this.activity = activity;
        this.scoreCalculator = scoreCalculator;
        this.dataManager = dataManager;
        this.weatherService = new WeatherService();
        this.map = map;

        Log.d(TAG, "WeatherDelegate created");
    }

    /**
     * CRITICAL: Must be called AFTER UIManager.setupUI() creates the weather legend view
     */
    public void setWeatherLegendView(LinearLayout weatherLegendView) {
        this.weatherLegendView = weatherLegendView;

        if (weatherLegendView != null) {
            Log.d(TAG, "✓ Weather legend view successfully set");
            // Set initial "not loaded yet" state
            WeatherLegendView.setNotLoadedYet(weatherLegendView);
        } else {
            Log.e(TAG, "❌ Weather legend view is NULL!");
        }
    }

    public void fetchWeatherForViewport(BoundingBox bbox) {
        Log.d(TAG, "fetchWeatherForViewport called");

        setWeatherLegendLoading(true);
        hasLoadedWeatherOnce = true;

        GeoPoint centerPoint = DataManager.calculateCenter(bbox);

        weatherService.fetchWeatherForViewport(bbox, new WeatherCallback() {
            @Override
            public void onWeatherDataReceived(WeatherCondition condition) {
                Log.d(TAG, "Weather data received: " + condition.getRainyDaysCount() + " rainy days");

                lastWeatherFetchLocation = centerPoint;
                scoreCalculator.setWeatherCondition(condition);

                // Update legend (callback already runs on main thread)
                updateWeatherLegend(condition);

                if (condition.isMuddy()) {
                    activity.runOnUiThread(() -> {
                        Toast.makeText(activity,
                                "⚠️ " + condition.getRainyDaysCount() + " rainy days detected - dirt roads may be muddy",
                                Toast.LENGTH_LONG).show();
                    });
                }

                dataManager.rescoreRoadsWithWeather();

                Log.d(TAG, "Weather updated: muddy=" + condition.isMuddy());
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Weather fetch failed: " + error);
                updateWeatherLegend(null);
            }
        });
    }

    public void checkAndRefetchWeatherIfNeeded(GeoPoint currentLocation) {
        if (shouldRefetchWeather(currentLocation)) {
            Log.d(TAG, "Location changed significantly - fetching fresh weather data");
            fetchWeatherForLocation(currentLocation);
        }
    }

    private void fetchWeatherForLocation(GeoPoint location) {
        Log.d(TAG, "Fetching weather for location: " + location.getLatitude() + ", " + location.getLongitude());

        setWeatherLegendLoading(true);

        weatherService.fetchWeatherCondition(location, new WeatherCallback() {
            @Override
            public void onWeatherDataReceived(WeatherCondition condition) {
                lastWeatherFetchLocation = location;
                scoreCalculator.setWeatherCondition(condition);

                updateWeatherLegend(condition);
                animateWeatherLegend();

                activity.runOnUiThread(() -> {
                    if (condition.isMuddy()) {
                        Toast.makeText(activity,
                                "Weather updated: " + condition.getRainyDaysCount() +
                                        " rainy days - dirt roads may be muddy",
                                Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(activity,
                                "Weather updated: Good conditions",
                                Toast.LENGTH_SHORT).show();
                    }
                });

                dataManager.rescoreRoadsWithWeather();

                Log.d(TAG, "Weather updated for new location: " +
                        condition.getRainyDaysCount() + " rainy days");
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Weather fetch failed: " + error);
                updateWeatherLegend(null);
            }
        });
    }

    private boolean shouldRefetchWeather(GeoPoint currentLocation) {
        if (lastWeatherFetchLocation == null) {
            return true;
        }

        double distanceKm = lastWeatherFetchLocation.distanceToAsDouble(currentLocation) / 1000.0;
        Log.d(TAG, String.format("Distance from last weather fetch: %.2f km", distanceKm));

        return distanceKm >= WEATHER_REFETCH_DISTANCE_KM;
    }

    public void showWeatherDialog() {
        WeatherCondition condition = scoreCalculator.getCurrentWeatherCondition();

        if (condition != null) {
            // Have weather data, show it immediately
            WeatherWarningDialog.show(activity, condition);
        } else if (hasLoadedWeatherOnce) {
            // Weather was fetched but might be null due to error
            Toast.makeText(activity, "Weather data unavailable - retrying...", Toast.LENGTH_SHORT).show();
            BoundingBox bbox = map.getBoundingBox();
            fetchWeatherForViewport(bbox);
        } else {
            // Never fetched weather, fetch it now
            Toast.makeText(activity, "Fetching weather data...", Toast.LENGTH_SHORT).show();
            BoundingBox bbox = map.getBoundingBox();
            fetchWeatherForViewport(bbox);

            // Show dialog after 2 seconds
            new android.os.Handler().postDelayed(() -> {
                WeatherCondition cond = scoreCalculator.getCurrentWeatherCondition();
                if (cond != null) {
                    WeatherWarningDialog.show(activity, cond);
                } else {
                    Toast.makeText(activity,
                            "Weather data could not be retrieved. Please try 'Find Gravel' first.",
                            Toast.LENGTH_LONG).show();
                }
            }, 2000);
        }
    }

    private void setWeatherLegendLoading(boolean loading) {
        if (weatherLegendView != null) {
            WeatherLegendView.setLoading(weatherLegendView, loading);
            Log.d(TAG, "Weather legend set to loading: " + loading);
        } else {
            Log.e(TAG, "❌ Cannot set loading state - weather legend view is NULL!");
        }
    }

    /**
     * FIXED: No need for runOnUiThread - callbacks already run on main thread
     */
    private void updateWeatherLegend(WeatherCondition condition) {
        if (weatherLegendView != null) {
            WeatherLegendView.updateWeatherStatus(weatherLegendView, condition);
            Log.d(TAG, "✓ Weather legend updated successfully");
        } else {
            Log.e(TAG, "❌ Cannot update weather legend - view is NULL!");
        }
    }

    private void animateWeatherLegend() {
        if (weatherLegendView != null) {
            WeatherLegendView.animateUpdate(weatherLegendView);
        }
    }

    public boolean hasLoadedWeather() {
        return hasLoadedWeatherOnce;
    }
}