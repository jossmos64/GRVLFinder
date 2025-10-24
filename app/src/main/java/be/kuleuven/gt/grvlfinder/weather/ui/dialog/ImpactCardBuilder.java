package be.kuleuven.gt.grvlfinder.weather.ui.dialog;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

public class ImpactCardBuilder {
    private final Context context;
    private final WeatherCondition condition;

    public ImpactCardBuilder(Context context, WeatherCondition condition) {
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
        cardTitle.setText("Road Impact");
        cardTitle.setTextSize(16);
        cardTitle.setTypeface(null, Typeface.BOLD);
        cardTitle.setTextColor(Color.parseColor("#212121"));
        content.addView(cardTitle);

        content.addView(createSpacing(12));

        content.addView(createImpactItem("Dirt/Earth Roads",
                condition.isMuddy() ? "High mud risk" : "Good conditions",
                condition.isMuddy() ? "🔴" : "🟢"));

        content.addView(createSpacing(8));

        content.addView(createImpactItem("Gravel Roads",
                condition.isMuddy() ? "Moderate mud risk" : "Good conditions",
                condition.isMuddy() ? "🟠" : "🟢"));

        content.addView(createSpacing(8));

        content.addView(createImpactItem("Paved Roads",
                "No impact", "🟢"));

        card.addView(content);
        return card;
    }

    private LinearLayout createImpactItem(String title, String status, String indicator) {
        LinearLayout item = new LinearLayout(context);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);

        TextView indicatorText = new TextView(context);
        indicatorText.setText(indicator);
        indicatorText.setTextSize(16);
        item.addView(indicatorText);

        LinearLayout textContainer = new LinearLayout(context);
        textContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
        );
        textParams.setMargins(12, 0, 0, 0);
        textContainer.setLayoutParams(textParams);

        TextView titleText = new TextView(context);
        titleText.setText(title);
        titleText.setTextSize(14);
        titleText.setTypeface(null, Typeface.BOLD);
        titleText.setTextColor(Color.parseColor("#424242"));
        textContainer.addView(titleText);

        TextView statusText = new TextView(context);
        statusText.setText(status);
        statusText.setTextSize(12);
        statusText.setTextColor(Color.parseColor("#757575"));
        textContainer.addView(statusText);

        item.addView(textContainer);
        return item;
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