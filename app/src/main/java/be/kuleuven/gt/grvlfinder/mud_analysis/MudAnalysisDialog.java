package be.kuleuven.gt.grvlfinder.mud_analysis;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Dialog for displaying Mud Susceptibility Analysis results
 */
public class MudAnalysisDialog {
    private static final String TAG = "MudAnalysisDialog";

    /**
     * Show mud analysis dialog
     */
    public static void show(Context context, MudIndexCalculator.MudAnalysis analysis) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scrollView = new ScrollView(context);
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView headerEmoji = new TextView(context);
        headerEmoji.setText(analysis.getRiskEmoji());
        headerEmoji.setTextSize(64f);
        headerEmoji.setGravity(Gravity.CENTER);
        container.addView(headerEmoji);

        TextView title = new TextView(context);
        title.setText("Mud Susceptibility Analysis");
        title.setTextSize(22f);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        addSpacing(context, container, 16);

        // Risk level indicator
        LinearLayout riskCard = createRiskCard(context, analysis);
        container.addView(riskCard);

        addSpacing(context, container, 24);

        // Detailed report
        TextView reportText = new TextView(context);
        reportText.setText(analysis.detailedReport);
        reportText.setTextSize(14f);
        reportText.setTextColor(Color.parseColor("#333333"));
        reportText.setTypeface(Typeface.MONOSPACE);
        reportText.setLineSpacing(dpToPx(context, 4), 1.0f);
        container.addView(reportText);

        addSpacing(context, container, 24);

        // Data attribution
        TextView attribution = new TextView(context);
        attribution.setText(
                "📊 DATA SOURCES:\n\n" +
                        "• Soil: ISRIC SoilGrids © ISRIC (CC-BY 4.0)\n" +
                        "• Weather: Open-Meteo © Open-Meteo (CC-BY 4.0)\n" +
                        "• Elevation: SRTM (Public Domain)\n" +
                        "• Map: © OpenStreetMap contributors (ODbL 1.0)"
        );
        attribution.setTextSize(11f);
        attribution.setTextColor(Color.parseColor("#666666"));
        attribution.setLineSpacing(dpToPx(context, 2), 1.0f);
        container.addView(attribution);

        addSpacing(context, container, 24);

        // Close button
        Button closeBtn = createModernButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeBtn);

        scrollView.addView(container);
        dialog.setContentView(scrollView);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    /**
     * Show loading dialog while fetching data
     */
    public static Dialog showLoading(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(context, 32), dpToPx(context, 32),
                dpToPx(context, 32), dpToPx(context, 32));
        container.setGravity(Gravity.CENTER);

        TextView emoji = new TextView(context);
        emoji.setText("🌍");
        emoji.setTextSize(48f);
        emoji.setGravity(Gravity.CENTER);
        container.addView(emoji);

        addSpacing(context, container, 16);

        TextView loadingText = new TextView(context);
        loadingText.setText("Analyzing Mud Risk...\n\nFetching soil and weather data");
        loadingText.setTextSize(16f);
        loadingText.setTextColor(Color.parseColor("#475e41"));
        loadingText.setGravity(Gravity.CENTER);
        container.addView(loadingText);

        addSpacing(context, container, 16);

        ProgressBar progressBar = new ProgressBar(context);
        container.addView(progressBar);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(dpToPx(context, 300), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
        return dialog;
    }

    /**
     * Create risk level card
     */
    private static LinearLayout createRiskCard(Context context,
                                               MudIndexCalculator.MudAnalysis analysis) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dpToPx(context, 20), dpToPx(context, 20),
                dpToPx(context, 20), dpToPx(context, 20));

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(analysis.getRiskColor());
        bg.setCornerRadius(dpToPx(context, 12));
        bg.setAlpha(30); // Transparent background
        card.setBackground(bg);

        TextView riskLabel = new TextView(context);
        riskLabel.setText("MUD RISK LEVEL");
        riskLabel.setTextSize(12f);
        riskLabel.setTextColor(Color.parseColor("#666666"));
        riskLabel.setTypeface(null, Typeface.BOLD);
        riskLabel.setGravity(Gravity.CENTER);
        card.addView(riskLabel);

        TextView riskValue = new TextView(context);
        riskValue.setText(analysis.riskCategory.toUpperCase());
        riskValue.setTextSize(28f);
        riskValue.setTextColor(analysis.getRiskColor());
        riskValue.setTypeface(null, Typeface.BOLD);
        riskValue.setGravity(Gravity.CENTER);
        riskValue.setPadding(0, dpToPx(context, 4), 0, 0);
        card.addView(riskValue);

        TextView msiValue = new TextView(context);
        msiValue.setText(String.format("MSI: %.2f / 1.00",
                analysis.mudSusceptibilityIndex));
        msiValue.setTextSize(14f);
        msiValue.setTextColor(Color.parseColor("#666666"));
        msiValue.setGravity(Gravity.CENTER);
        msiValue.setPadding(0, dpToPx(context, 8), 0, 0);
        card.addView(msiValue);

        // Visual bar
        addSpacing(context, card, 12);
        LinearLayout barContainer = createMSIBar(context, analysis.mudSusceptibilityIndex);
        card.addView(barContainer);

        return card;
    }

    /**
     * Create MSI visual bar
     */
    private static LinearLayout createMSIBar(Context context, double msi) {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                dpToPx(context, 250), dpToPx(context, 20));
        container.setLayoutParams(params);

        // Background bar
        android.graphics.drawable.GradientDrawable bgBar =
                new android.graphics.drawable.GradientDrawable();
        bgBar.setColor(Color.parseColor("#E0E0E0"));
        bgBar.setCornerRadius(dpToPx(context, 10));
        container.setBackground(bgBar);

        // Filled portion
        LinearLayout fillBar = new LinearLayout(context);
        LinearLayout.LayoutParams fillParams = new LinearLayout.LayoutParams(
                (int)(dpToPx(context, 250) * msi), dpToPx(context, 20));
        fillBar.setLayoutParams(fillParams);

        android.graphics.drawable.GradientDrawable fillBg =
                new android.graphics.drawable.GradientDrawable();

        // Color gradient based on MSI
        int fillColor;
        if (msi >= 0.7) {
            fillColor = Color.parseColor("#DC143C"); // Red
        } else if (msi >= 0.5) {
            fillColor = Color.parseColor("#FF4500"); // Orange-red
        } else if (msi >= 0.3) {
            fillColor = Color.parseColor("#FFA500"); // Orange
        } else {
            fillColor = Color.parseColor("#228B22"); // Green
        }

        fillBg.setColor(fillColor);
        fillBg.setCornerRadius(dpToPx(context, 10));
        fillBar.setBackground(fillBg);

        container.addView(fillBar);

        return container;
    }

    private static Button createModernButton(Context context, String text, boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(null, Typeface.BOLD);
        button.setAllCaps(false);

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 12));

        if (isPrimary) {
            bg.setColor(Color.parseColor("#d0b58a"));
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(context, 2), Color.parseColor("#d0b58a"));
            button.setTextColor(Color.parseColor("#d0b58a"));
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    private static void addSpacing(Context context, LinearLayout parent, int dp) {
        android.view.View spacer = new android.view.View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, dp));
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}