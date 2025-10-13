package be.kuleuven.gt.grvlfinder.weather;

import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.gpx_analysis.ScoreCalculator;
import be.kuleuven.gt.grvlfinder.weather.analyzer.WeatherScoreCalculator;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Enhanced score calculator that considers weather conditions
 * Extends the base ScoreCalculator with weather-aware adjustments
 */
public class WeatherAwareScoreCalculator extends ScoreCalculator {
    private static final String TAG = "WeatherAwareScoreCalc";

    private WeatherCondition currentWeatherCondition;
    private boolean weatherDataEnabled = true;
    private final WeatherScoreCalculator weatherScoreCalculator;

    public WeatherAwareScoreCalculator(Map<String, Integer> weights) {
        super(weights);
        this.weatherScoreCalculator = new WeatherScoreCalculator();
    }

    public void setWeatherCondition(WeatherCondition condition) {
        this.currentWeatherCondition = condition;
        if (condition != null) {
            Log.d(TAG, "Weather condition set: " + condition.getRainyDaysCount() +
                    " rainy days, muddy=" + condition.isMuddy());
        }
    }

    public void setWeatherDataEnabled(boolean enabled) {
        this.weatherDataEnabled = enabled;
    }

    public boolean isWeatherDataEnabled() {
        return weatherDataEnabled;
    }

    public WeatherCondition getCurrentWeatherCondition() {
        return currentWeatherCondition;
    }

    @Override
    public int calculateScore(Map<String, String> tags, List<GeoPoint> points) {
        int baseScore = super.calculateScore(tags, points);
        return applyWeatherPenalty(baseScore, tags, -1);
    }

    @Override
    public int calculateScoreWithSlope(Map<String, String> tags, List<GeoPoint> points,
                                       double maxSlopePercent) {
        int baseScore = super.calculateScoreWithSlope(tags, points, maxSlopePercent);
        return applyWeatherPenalty(baseScore, tags, maxSlopePercent);
    }

    private int applyWeatherPenalty(int baseScore, Map<String, String> tags, double slope) {
        if (!weatherDataEnabled || currentWeatherCondition == null ||
                !currentWeatherCondition.isMuddy()) {
            return baseScore;
        }

        String surface = tags.get("surface");
        int weatherPenalty = weatherScoreCalculator.calculatePenalty(
                currentWeatherCondition, surface);

        if (weatherPenalty < 0) {
            if (slope >= 0) {
                Log.d(TAG, String.format("Weather penalty for %s with %.1f%% slope: %d",
                        surface, slope, weatherPenalty));
            } else {
                Log.d(TAG, String.format("Weather penalty for %s: %d (rainy days: %d)",
                        surface, weatherPenalty, currentWeatherCondition.getRainyDaysCount()));
            }
        }

        return Math.max(0, baseScore + weatherPenalty);
    }

    public String getWeatherWarning(Map<String, String> tags) {
        if (!weatherDataEnabled || currentWeatherCondition == null) {
            return null;
        }

        String surface = tags.get("surface");
        return weatherScoreCalculator.getWarningForSurface(currentWeatherCondition, surface);
    }

    public boolean hasWeatherData() {
        return currentWeatherCondition != null;
    }

    public String getWeatherSummary() {
        if (currentWeatherCondition == null) {
            return "No weather data available";
        }

        if (!weatherDataEnabled) {
            return "Weather analysis disabled";
        }

        return currentWeatherCondition.getDetailedReport();
    }
}