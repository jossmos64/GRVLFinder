package be.kuleuven.gt.grvlfinder.weather.api;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Callback interface for weather API responses
 */
public interface WeatherCallback {
    void onWeatherDataReceived(WeatherCondition condition);
    void onError(String error);
}