package be.kuleuven.gt.grvlfinder.weather.api;

import org.json.JSONArray;
import org.json.JSONObject;

import be.kuleuven.gt.grvlfinder.weather.model.DailyWeather;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Parser for Open-Meteo API responses
 */
public class WeatherResponseParser {

    /**
     * Parse JSON response into WeatherCondition model
     */
    public WeatherCondition parseResponse(String jsonStr) throws Exception {
        WeatherCondition condition = new WeatherCondition();

        JSONObject root = new JSONObject(jsonStr);
        JSONObject daily = root.getJSONObject("daily");

        JSONArray dates = daily.getJSONArray("time");
        JSONArray precipitation = daily.getJSONArray("precipitation_sum");

        for (int i = 0; i < dates.length(); i++) {
            String date = dates.getString(i);
            double precip = precipitation.isNull(i) ? 0.0 : precipitation.getDouble(i);

            DailyWeather day = new DailyWeather(date, precip);
            condition.addDailyWeather(day);
            condition.addPrecipitation(precip);

            if (day.isRainy()) {
                condition.incrementRainyDays();
            }
        }

        return condition;
    }
}