package be.kuleuven.gt.grvlfinder.weather.ui.dialog;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import be.kuleuven.gt.grvlfinder.weather.model.DailyWeather;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

public class DailyBreakdownCardBuilder {
    private final Context context;
    private final WeatherCondition condition;

    public DailyBreakdownCardBuilder(Context context, WeatherCondition condition) {
        this.context = context;
        this.condition = condition;
    }

    public MaterialCardView build() {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardElevation(4);
        card.setRadius(16);
        card.setCardBackgroundColor(Color.WHITE);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(20, 20, 20, 20);

        TextView cardTitle = new TextView(context);
        cardTitle.setText("7-Day Breakdown");
        cardTitle.setTextSize(16);
        cardTitle.setTypeface(null, Typeface.BOLD);
        cardTitle.setTextColor(Color.parseColor("#212121"));
        content.addView(cardTitle);

        content.addView(createSpacing(12));

        for (DailyWeather day : condition.getDailyData()) {
            content.addView(createDayBar(day));
            content.addView(createSpacing(8));
        }

        card.addView(content);
        return card;
    }

    private LinearLayout createDayBar(DailyWeather day) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView dateText = new TextView(context);
        String shortDate = day.getDate().substring(5);
        dateText.setText(shortDate);
        dateText.setTextSize(12);
        dateText.setTextColor(Color.parseColor("#616161"));
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                80, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        dateText.setLayoutParams(dateParams);
        row.addView(dateText);

        LinearLayout barContainer = new LinearLayout(context);
        barContainer.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams barContainerParams = new LinearLayout.LayoutParams(
                0, 24, 1.0f
        );
        barContainerParams.setMargins(8, 0, 8, 0);
        barContainer.setLayoutParams(barContainerParams);

        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(Color.parseColor("#E0E0E0"));
        barBg.setCornerRadius(12);
        barContainer.setBackground(barBg);

        View fill = new View(context);
        double maxPrecip = 30.0;
        double width = Math.min(day.getPrecipitationMm() / maxPrecip, 1.0);
        LinearLayout.LayoutParams fillParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, (float)width
        );
        fill.setLayoutParams(fillParams);

        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setColor(day.isRainy() ?
                Color.parseColor("#2196F3") : Color.parseColor("#BDBDBD"));
        fillBg.setCornerRadius(12);
        fill.setBackground(fillBg);
        barContainer.addView(fill);

        View empty = new View(context);
        LinearLayout.LayoutParams emptyParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, (float)(1.0 - width)
        );
        empty.setLayoutParams(emptyParams);
        barContainer.addView(empty);

        row.addView(barContainer);

        TextView valueText = new TextView(context);
        valueText.setText(String.format("%.1f", day.getPrecipitationMm()));
        valueText.setTextSize(12);
        valueText.setTextColor(day.isRainy() ?
                Color.parseColor("#2196F3") : Color.parseColor("#9E9E9E"));
        if (day.isRainy()) {
            valueText.setTypeface(null, Typeface.BOLD);
        }
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                60, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        valueText.setLayoutParams(valueParams);
        valueText.setGravity(Gravity.END);
        row.addView(valueText);

        return row;
    }

    private View createSpacing(int dp) {
        View spacer = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (int)(dp * context.getResources().getDisplayMetrics().density)
        );
        spacer.setLayoutParams(params);
        return spacer;
    }
}