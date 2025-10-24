package be.kuleuven.gt.grvlfinder.weather.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.TextView;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Updates weather legend view with current conditions
 * FIXED: Added comprehensive null checks and logging
 */
public class WeatherLegendUpdater {
    private static final String TAG = "WeatherLegendUpdater";
    private final Context context;

    public WeatherLegendUpdater(Context context) {
        this.context = context;
    }

    /**
     * Update weather status display
     */
    public void updateStatus(LinearLayout weatherView, WeatherCondition condition) {
        if (weatherView == null) {
            Log.e(TAG, "❌ updateStatus called with NULL weatherView!");
            return;
        }

        TextView weatherIcon = weatherView.findViewById(android.R.id.icon);
        TextView weatherText = weatherView.findViewById(android.R.id.text1);
        TextView statusDot = weatherView.findViewById(android.R.id.text2);

        // Null check for child views
        if (weatherIcon == null || weatherText == null || statusDot == null) {
            Log.e(TAG, "❌ Child views not found in weather legend! icon=" + (weatherIcon != null) +
                    ", text=" + (weatherText != null) + ", dot=" + (statusDot != null));
            return;
        }

        if (condition == null) {
            Log.d(TAG, "Updating to NO DATA state");
            updateNoDataState(weatherView, weatherIcon, weatherText, statusDot);
        } else if (condition.isMuddy()) {
            Log.d(TAG, "Updating to MUDDY state (" + condition.getRainyDaysCount() + " rainy days)");
            updateMuddyState(weatherView, weatherIcon, weatherText, statusDot, condition);
        } else {
            Log.d(TAG, "Updating to GOOD state");
            updateGoodState(weatherView, weatherIcon, weatherText, statusDot);
        }
    }

    /**
     * Set loading state
     */
    public void setLoading(LinearLayout weatherView) {
        if (weatherView == null) {
            Log.e(TAG, "❌ setLoading called with NULL weatherView!");
            return;
        }

        Log.d(TAG, "Setting LOADING state");

        TextView weatherText = weatherView.findViewById(android.R.id.text1);
        TextView weatherIcon = weatherView.findViewById(android.R.id.icon);
        TextView statusDot = weatherView.findViewById(android.R.id.text2);

        if (weatherIcon == null || weatherText == null || statusDot == null) {
            Log.e(TAG, "❌ Child views not found in setLoading!");
            return;
        }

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
        if (weatherView == null) {
            Log.e(TAG, "❌ setNotLoadedYet called with NULL weatherView!");
            return;
        }

        Log.d(TAG, "Setting NOT LOADED YET state");

        TextView weatherIcon = weatherView.findViewById(android.R.id.icon);
        TextView weatherText = weatherView.findViewById(android.R.id.text1);
        TextView statusDot = weatherView.findViewById(android.R.id.text2);

        if (weatherIcon == null || weatherText == null || statusDot == null) {
            Log.e(TAG, "❌ Child views not found in setNotLoadedYet!");
            return;
        }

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
        if (weatherView == null) {
            Log.w(TAG, "⚠️ animateUpdate called with NULL weatherView - skipping animation");
            return;
        }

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

        Log.d(TAG, "✓ NO DATA state applied");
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

        Log.d(TAG, "✓ MUDDY state applied with " + condition.getRainyDaysCount() + " rainy days");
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

        Log.d(TAG, "✓ GOOD state applied");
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