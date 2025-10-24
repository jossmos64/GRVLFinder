package be.kuleuven.gt.grvlfinder.weather.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Updates weather legend view with current conditions
 */
public class WeatherLegendUpdater {
    private final Context context;

    public WeatherLegendUpdater(Context context) {
        this.context = context;
    }

    /**
     * Update weather status display
     */
    public void updateStatus(LinearLayout weatherView, WeatherCondition condition) {
        if (weatherView == null) return;

        TextView weatherIcon = weatherView.findViewById(android.R.id.icon);
        TextView weatherText = weatherView.findViewById(android.R.id.text1);
        TextView statusDot = weatherView.findViewById(android.R.id.text2);

        if (condition == null) {
            updateNoDataState(weatherView, weatherIcon, weatherText, statusDot);
        } else if (condition.isMuddy()) {
            updateMuddyState(weatherView, weatherIcon, weatherText, statusDot, condition);
        } else {
            updateGoodState(weatherView, weatherIcon, weatherText, statusDot);
        }
    }

    /**
     * Set loading state
     */
    public void setLoading(LinearLayout weatherView) {
        if (weatherView == null) return;

        TextView weatherText = weatherView.findViewById(android.R.id.text1);
        TextView weatherIcon = weatherView.findViewById(android.R.id.icon);
        TextView statusDot = weatherView.findViewById(android.R.id.text2);

        weatherIcon.setText("⏳");
        weatherText.setText(R.string.weather_legend_loading);
        weatherText.setTextColor(context.getResources().getColor(R.color.weather_text_tertiary));
        statusDot.setTextColor(context.getResources().getColor(R.color.weather_inactive_dot));

        GradientDrawable background = createBackground(
                context.getResources().getColor(R.color.weather_card_background),
                context.getResources().getColor(R.color.weather_card_border)
        );
        weatherView.setBackground(background);
    }

    /**
     * Set "not loaded yet" state
     */
    public void setNotLoadedYet(LinearLayout weatherView) {
        if (weatherView == null) return;

        TextView weatherIcon = weatherView.findViewById(android.R.id.icon);
        TextView weatherText = weatherView.findViewById(android.R.id.text1);
        TextView statusDot = weatherView.findViewById(android.R.id.text2);

        weatherIcon.setText("🔍");
        weatherText.setText(R.string.weather_legend_press_find);
        weatherText.setTextSize(10);
        weatherText.setTextColor(context.getResources().getColor(R.color.weather_text_tertiary));
        statusDot.setTextColor(context.getResources().getColor(R.color.weather_inactive_dot));

        GradientDrawable background = createBackground(
                context.getResources().getColor(R.color.weather_loading_background),
                context.getResources().getColor(R.color.weather_card_border)
        );
        weatherView.setBackground(background);
    }

    /**
     * Animate update with pulse effect
     */
    public void animateUpdate(LinearLayout weatherView) {
        if (weatherView == null) return;

        weatherView.animate()
                .scaleX(1.05f)
                .scaleY(1.05f)
                .setDuration(150)
                .withEndAction(() -> {
                    weatherView.animate()
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .setDuration(150)
                            .start();
                })
                .start();
    }

    private void updateNoDataState(LinearLayout weatherView, TextView icon,
                                   TextView text, TextView dot) {
        icon.setText("☁️");
        text.setText(R.string.weather_legend_no_data);
        text.setTextColor(context.getResources().getColor(R.color.weather_inactive_text));
        dot.setTextColor(context.getResources().getColor(R.color.weather_inactive_dot));

        GradientDrawable background = createBackground(
                Color.WHITE,
                context.getResources().getColor(R.color.weather_card_border)
        );
        weatherView.setBackground(background);
    }

    private void updateMuddyState(LinearLayout weatherView, TextView icon,
                                  TextView text, TextView dot, WeatherCondition condition) {
        icon.setText("🌧️");
        text.setText(context.getString(R.string.weather_legend_muddy,
                condition.getRainyDaysCount()));
        text.setTextColor(context.getResources().getColor(R.color.weather_warning_text));
        text.setTypeface(null, Typeface.BOLD);
        dot.setTextColor(context.getResources().getColor(R.color.weather_warning_text));

        GradientDrawable background = createBackground(
                context.getResources().getColor(R.color.weather_warning_background),
                context.getResources().getColor(R.color.weather_warning_border)
        );
        weatherView.setBackground(background);
    }

    private void updateGoodState(LinearLayout weatherView, TextView icon,
                                 TextView text, TextView dot) {
        icon.setText("☀️");
        text.setText(R.string.weather_legend_good);
        text.setTextColor(context.getResources().getColor(R.color.weather_good_text));
        text.setTypeface(null, Typeface.BOLD);
        dot.setTextColor(context.getResources().getColor(R.color.weather_good_text));

        GradientDrawable background = createBackground(
                context.getResources().getColor(R.color.weather_good_background),
                context.getResources().getColor(R.color.weather_good_border)
        );
        weatherView.setBackground(background);
    }

    private GradientDrawable createBackground(int backgroundColor, int borderColor) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(backgroundColor);
        background.setCornerRadius(dpToPx(12));
        background.setStroke(dpToPx(2), borderColor);
        return background;
    }

    private int dpToPx(int dp) {
        return (int) (dp * context.getResources().getDisplayMetrics().density);
    }
}