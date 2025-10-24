package be.kuleuven.gt.grvlfinder.weather.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import be.kuleuven.gt.grvlfinder.R;

/**
 * Builder for creating weather legend view components
 */
public class WeatherLegendBuilder {
    private final Context context;

    public WeatherLegendBuilder(Context context) {
        this.context = context;
    }

    /**
     * Create the main weather legend layout
     */
    public LinearLayout build() {
        LinearLayout weatherLayout = createMainLayout();

        LinearLayout iconContainer = createIconContainer();
        weatherLayout.addView(iconContainer);

        LinearLayout textContainer = createTextContainer();
        weatherLayout.addView(textContainer);

        TextView statusDot = createStatusDot();
        weatherLayout.addView(statusDot);

        return weatherLayout;
    }

    private LinearLayout createMainLayout() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setPadding(
                dpToPx(12), dpToPx(8), dpToPx(12), dpToPx(8)
        );
        layout.setGravity(Gravity.CENTER_VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(context.getResources().getColor(R.color.weather_card_background));
        background.setCornerRadius(dpToPx(12));
        background.setStroke(dpToPx(2), context.getResources().getColor(R.color.weather_card_border));
        layout.setBackground(background);

        return layout;
    }

    private LinearLayout createIconContainer() {
        LinearLayout iconContainer = new LinearLayout(context);
        iconContainer.setOrientation(LinearLayout.VERTICAL);
        iconContainer.setGravity(Gravity.CENTER);
        iconContainer.setPadding(dpToPx(8), dpToPx(4), dpToPx(12), dpToPx(4));

        TextView weatherIcon = new TextView(context);
        weatherIcon.setText("☁️");
        weatherIcon.setTextSize(24);
        weatherIcon.setGravity(Gravity.CENTER);
        weatherIcon.setId(android.R.id.icon);
        iconContainer.addView(weatherIcon);

        return iconContainer;
    }

    private LinearLayout createTextContainer() {
        LinearLayout textContainer = new LinearLayout(context);
        textContainer.setOrientation(LinearLayout.VERTICAL);
        textContainer.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
        );
        textContainer.setLayoutParams(textParams);

        TextView weatherLabel = new TextView(context);
        weatherLabel.setText(R.string.weather_legend_label);
        weatherLabel.setTextSize(10);
        weatherLabel.setTextColor(context.getResources().getColor(R.color.weather_inactive_text));
        weatherLabel.setTypeface(null, Typeface.BOLD);
        textContainer.addView(weatherLabel);

        TextView weatherText = new TextView(context);
        weatherText.setText(R.string.weather_legend_press_find);
        weatherText.setTextSize(12);
        weatherText.setTextColor(context.getResources().getColor(R.color.weather_text_secondary));
        weatherText.setId(android.R.id.text1);
        textContainer.addView(weatherText);

        return textContainer;
    }

    private TextView createStatusDot() {
        TextView statusDot = new TextView(context);
        statusDot.setText("●");
        statusDot.setTextSize(20);
        statusDot.setTextColor(context.getResources().getColor(R.color.weather_inactive_dot));
        statusDot.setPadding(dpToPx(8), 0, dpToPx(4), 0);
        statusDot.setId(android.R.id.text2);
        return statusDot;
    }

    private int dpToPx(int dp) {
        return (int) (dp * context.getResources().getDisplayMetrics().density);
    }
}