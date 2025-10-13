package be.kuleuven.gt.grvlfinder.weather.ui;

import android.content.Context;
import android.widget.LinearLayout;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Facade for weather legend view operations
 */
public class WeatherLegendView {
    private final WeatherLegendBuilder builder;
    private final WeatherLegendUpdater updater;

    public WeatherLegendView(Context context) {
        this.builder = new WeatherLegendBuilder(context);
        this.updater = new WeatherLegendUpdater(context);
    }

    /**
     * Create a new weather legend view
     */
    public static LinearLayout create(Context context) {
        WeatherLegendBuilder builder = new WeatherLegendBuilder(context);
        return builder.build();
    }

    /**
     * Update weather status
     */
    public static void updateWeatherStatus(LinearLayout weatherView, WeatherCondition condition) {
        if (weatherView == null) return;
        WeatherLegendUpdater updater = new WeatherLegendUpdater(weatherView.getContext());
        updater.updateStatus(weatherView, condition);
    }

    /**
     * Set loading state
     */
    public static void setLoading(LinearLayout weatherView, boolean loading) {
        if (weatherView == null) return;
        WeatherLegendUpdater updater = new WeatherLegendUpdater(weatherView.getContext());
        if (loading) {
            updater.setLoading(weatherView);
        }
    }

    /**
     * Set "not loaded yet" state
     */
    public static void setNotLoadedYet(LinearLayout weatherView) {
        if (weatherView == null) return;
        WeatherLegendUpdater updater = new WeatherLegendUpdater(weatherView.getContext());
        updater.setNotLoadedYet(weatherView);
    }

    /**
     * Animate update
     */
    public static void animateUpdate(LinearLayout weatherView) {
        if (weatherView == null) return;
        WeatherLegendUpdater updater = new WeatherLegendUpdater(weatherView.getContext());
        updater.animateUpdate(weatherView);
    }
}