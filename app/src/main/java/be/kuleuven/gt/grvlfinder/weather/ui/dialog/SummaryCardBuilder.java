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

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

public class SummaryCardBuilder {
    private final Context context;
    private final WeatherCondition condition;

    public SummaryCardBuilder(Context context, WeatherCondition condition) {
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
        cardTitle.setText("Precipitation Summary");
        cardTitle.setTextSize(16);
        cardTitle.setTypeface(null, Typeface.BOLD);
        cardTitle.setTextColor(Color.parseColor("#212121"));
        content.addView(cardTitle);

        content.addView(createSpacing(16));

        LinearLayout statsRow = new LinearLayout(context);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout rainyDaysBox = createStatBox(
                String.valueOf(condition.getRainyDaysCount()),
                "Rainy Days",
                condition.isMuddy() ? "#FF6B35" : "#4CAF50"
        );
        statsRow.addView(rainyDaysBox);

        View spacer = new View(context);
        LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(
                0, 1, 1.0f
        );
        spacer.setLayoutParams(spacerParams);
        statsRow.addView(spacer);

        LinearLayout precipBox = createStatBox(
                String.format("%.1f mm", condition.getTotalPrecipitationMm()),
                "Total Rain",
                "#2196F3"
        );
        statsRow.addView(precipBox);

        content.addView(statsRow);
        card.addView(content);
        return card;
    }

    private LinearLayout createStatBox(String value, String label, String color) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(16, 16, 16, 16);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(color + "20"));
        bg.setCornerRadius(12);
        box.setBackground(bg);

        TextView valueText = new TextView(context);
        valueText.setText(value);
        valueText.setTextSize(24);
        valueText.setTypeface(null, Typeface.BOLD);
        valueText.setTextColor(Color.parseColor(color));
        valueText.setGravity(Gravity.CENTER);
        box.addView(valueText);

        TextView labelText = new TextView(context);
        labelText.setText(label);
        labelText.setTextSize(12);
        labelText.setTextColor(Color.parseColor("#757575"));
        labelText.setGravity(Gravity.CENTER);
        labelText.setPadding(0, 4, 0, 0);
        box.addView(labelText);

        return box;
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