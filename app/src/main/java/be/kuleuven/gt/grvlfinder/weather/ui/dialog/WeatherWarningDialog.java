package be.kuleuven.gt.grvlfinder.weather.ui.dialog;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

public class WeatherWarningDialog {

    public static void show(Context context, WeatherCondition condition) {
        if (condition == null) {
            showError(context, "No weather data available");
            return;
        }

        WeatherDialogBuilder builder = new WeatherDialogBuilder(context, condition);
        Dialog dialog = builder.build();
        dialog.show();
    }

    public static void showError(Context context, String error) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(32, 32, 32, 32);
        layout.setBackgroundColor(Color.WHITE);

        TextView icon = new TextView(context);
        icon.setText("❌");
        icon.setTextSize(48);
        icon.setGravity(Gravity.CENTER);
        layout.addView(icon);

        TextView title = new TextView(context);
        title.setText("Weather Data Unavailable");
        title.setTextSize(18);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 16, 0, 8);
        layout.addView(title);

        TextView message = new TextView(context);
        message.setText(error);
        message.setTextSize(14);
        message.setGravity(Gravity.CENTER);
        layout.addView(message);

        layout.addView(createSpacing(context, 24));
        layout.addView(createCloseButton(context, dialog));

        dialog.setContentView(layout);
        dialog.show();
    }

    public static void showNotLoadedYet(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(32, 32, 32, 32);
        layout.setBackgroundColor(Color.WHITE);

        TextView icon = new TextView(context);
        icon.setText("🔍");
        icon.setTextSize(64);
        icon.setGravity(Gravity.CENTER);
        layout.addView(icon);

        TextView title = new TextView(context);
        title.setText("Weather Data Not Loaded");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#424242"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 16, 0, 8);
        layout.addView(title);

        TextView message = new TextView(context);
        message.setText("Press the \"Find Gravel\" button to load weather data for your current map area.");
        message.setTextSize(14);
        message.setTextColor(Color.parseColor("#757575"));
        message.setGravity(Gravity.CENTER);
        message.setPadding(16, 8, 16, 8);
        layout.addView(message);

        layout.addView(createSpacing(context, 16));

        MaterialCardView infoCard = new MaterialCardView(context);
        infoCard.setCardElevation(4);
        infoCard.setRadius(16);
        infoCard.setCardBackgroundColor(Color.WHITE);

        LinearLayout infoContent = new LinearLayout(context);
        infoContent.setOrientation(LinearLayout.VERTICAL);
        infoContent.setPadding(20, 16, 20, 16);

        TextView infoText = new TextView(context);
        infoText.setText("💡 Weather data helps identify muddy road conditions after rain");
        infoText.setTextSize(12);
        infoText.setTextColor(Color.parseColor("#616161"));
        infoText.setGravity(Gravity.CENTER);
        infoContent.addView(infoText);

        infoCard.addView(infoContent);
        layout.addView(infoCard);

        layout.addView(createSpacing(context, 24));
        layout.addView(createCloseButton(context, dialog));

        dialog.setContentView(layout);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static TextView createCloseButton(Context context, Dialog dialog) {
        TextView button = new TextView(context);
        button.setText("Close");
        button.setTextSize(16);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.CENTER);
        button.setPadding(0, 16, 0, 16);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#2196F3"));
        bg.setCornerRadius(24);
        button.setBackground(bg);

        button.setOnClickListener(v -> dialog.dismiss());

        return button;
    }

    private static View createSpacing(Context context, int dp) {
        View spacer = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (int)(dp * context.getResources().getDisplayMetrics().density)
        );
        spacer.setLayoutParams(params);
        return spacer;
    }
}