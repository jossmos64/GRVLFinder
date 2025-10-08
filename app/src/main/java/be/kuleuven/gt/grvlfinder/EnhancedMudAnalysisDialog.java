package be.kuleuven.gt.grvlfinder;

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
 * Dialog for displaying ENHANCED Mud Susceptibility Analysis results
 * Shows comprehensive soil properties from 16 GeoTIFF files
 */
public class EnhancedMudAnalysisDialog {
    private static final String TAG = "EnhancedMudDialog";

    /**
     * Show enhanced mud analysis dialog with comprehensive soil data
     */
    public static void show(Context context, EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis) {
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
        title.setText("Enhanced Mud Analysis");
        title.setTextSize(22f);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Comprehensive Soil & Weather Data");
        subtitle.setTextSize(12f);
        subtitle.setTextColor(Color.parseColor("#666666"));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dpToPx(context, 4), 0, 0);
        container.addView(subtitle);

        addSpacing(context, container, 16);

        // Risk level indicator card
        LinearLayout riskCard = createEnhancedRiskCard(context, analysis);
        container.addView(riskCard);

        addSpacing(context, container, 24);

        // MSI component breakdown
        LinearLayout componentsCard = createComponentsCard(context, analysis);
        container.addView(componentsCard);

        addSpacing(context, container, 24);

        // Detailed soil properties
        if (analysis.soilData != null) {
            LinearLayout soilCard = createSoilPropertiesCard(context, analysis.soilData);
            container.addView(soilCard);
            addSpacing(context, container, 24);
        }

        // Detailed report
        TextView reportText = new TextView(context);
        reportText.setText(analysis.detailedReport);
        reportText.setTextSize(13f);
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
                        "  - 16 GeoTIFF rasters (offline)\n" +
                        "  - Clay, silt, sand fractions\n" +
                        "  - Bulk density & coarse fragments\n" +
                        "  - Organic carbon content\n" +
                        "  - Volumetric water capacity\n" +
                        "• Weather: Open-Meteo © Open-Meteo (CC-BY 4.0)\n" +
                        "• Elevation: SRTM (Public Domain)\n" +
                        "• Map: © OpenStreetMap contributors (ODbL 1.0)"
        );
        attribution.setTextSize(10f);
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
        loadingText.setText("Analyzing Mud Risk...\n\nReading soil properties from\n16 offline GeoTIFF files");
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
            window.setLayout(dpToPx(context, 320), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
        return dialog;
    }

    /**
     * Create enhanced risk level card
     */
    private static LinearLayout createEnhancedRiskCard(Context context,
                                                       EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dpToPx(context, 20), dpToPx(context, 20),
                dpToPx(context, 20), dpToPx(context, 20));

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(analysis.getRiskColor());
        bg.setCornerRadius(dpToPx(context, 12));
        bg.setAlpha(30);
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
        msiValue.setText(String.format("MSI: %.3f / 1.00",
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
     * Create MSI components breakdown card
     */
    private static LinearLayout createComponentsCard(Context context,
                                                     EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dpToPx(context, 12));
        bg.setStroke(dpToPx(context, 2), Color.parseColor("#E0E0E0"));
        card.setBackground(bg);

        TextView header = new TextView(context);
        header.setText("MSI COMPONENT BREAKDOWN");
        header.setTextSize(12f);
        header.setTextColor(Color.parseColor("#666666"));
        header.setTypeface(null, Typeface.BOLD);
        header.setGravity(Gravity.CENTER);
        card.addView(header);

        addSpacing(context, card, 12);

        // Add component bars
        addComponentBar(context, card, "Fine Particles (35%)",
                analysis.fineParticleFactor, Color.parseColor("#8B4513"));
        addComponentBar(context, card, "Moisture Retention (25%)",
                analysis.moistureIndex, Color.parseColor("#4169E1"));
        addComponentBar(context, card, "Recent Rainfall (15%)",
                analysis.rainfallFactor, Color.parseColor("#1E90FF"));
        addComponentBar(context, card, "Poor Drainage (15%)",
                analysis.terrainFactor, Color.parseColor("#32CD32"));
        addComponentBar(context, card, "Organic Matter (10%)",
                analysis.organicFactor, Color.parseColor("#228B22"));

        return card;
    }

    /**
     * Add a component progress bar
     */
    private static void addComponentBar(Context context, LinearLayout parent,
                                        String label, double value, int color) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dpToPx(context, 4), 0, dpToPx(context, 4));

        // Label with value
        LinearLayout labelRow = new LinearLayout(context);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView labelText = new TextView(context);
        labelText.setText(label);
        labelText.setTextSize(11f);
        labelText.setTextColor(Color.parseColor("#333333"));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        labelText.setLayoutParams(labelParams);
        labelRow.addView(labelText);

        TextView valueText = new TextView(context);
        valueText.setText(String.format("%.1f%%", value * 100));
        valueText.setTextSize(11f);
        valueText.setTextColor(Color.parseColor("#666666"));
        valueText.setTypeface(null, Typeface.BOLD);
        labelRow.addView(valueText);

        row.addView(labelRow);

        // Progress bar
        LinearLayout barBg = new LinearLayout(context);
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 8));
        barParams.setMargins(0, dpToPx(context, 4), 0, 0);
        barBg.setLayoutParams(barParams);

        android.graphics.drawable.GradientDrawable bgDrawable =
                new android.graphics.drawable.GradientDrawable();
        bgDrawable.setColor(Color.parseColor("#E0E0E0"));
        bgDrawable.setCornerRadius(dpToPx(context, 4));
        barBg.setBackground(bgDrawable);

        // Fill
        LinearLayout barFill = new LinearLayout(context);
        LinearLayout.LayoutParams fillParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, (float) value);
        barFill.setLayoutParams(fillParams);

        android.graphics.drawable.GradientDrawable fillDrawable =
                new android.graphics.drawable.GradientDrawable();
        fillDrawable.setColor(color);
        fillDrawable.setCornerRadius(dpToPx(context, 4));
        barFill.setBackground(fillDrawable);

        barBg.addView(barFill);
        row.addView(barBg);

        parent.addView(row);
    }

    /**
     * Create soil properties detail card
     */
    private static LinearLayout createSoilPropertiesCard(Context context, EnhancedSoilData soil) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.parseColor("#FFF8E1"));
        bg.setCornerRadius(dpToPx(context, 12));
        bg.setStroke(dpToPx(context, 2), Color.parseColor("#FFD54F"));
        card.setBackground(bg);

        TextView header = new TextView(context);
        header.setText("🔬 DETAILED SOIL PROPERTIES");
        header.setTextSize(12f);
        header.setTextColor(Color.parseColor("#F57C00"));
        header.setTypeface(null, Typeface.BOLD);
        card.addView(header);

        addSpacing(context, card, 12);

        // Texture
        addSoilProperty(context, card, "Texture Class", soil.textureClass);
        addSoilProperty(context, card, "Clay", String.format("%.1f%%", soil.clayPercent));
        addSoilProperty(context, card, "Silt", String.format("%.1f%%", soil.siltPercent));
        addSoilProperty(context, card, "Sand", String.format("%.1f%%", soil.sandPercent));

        if (soil.coarseFragmentsPercent > 1.0) {
            addSoilProperty(context, card, "Coarse Fragments",
                    String.format("%.1f%% (improves drainage)", soil.coarseFragmentsPercent));
        }

        addSpacing(context, card, 8);

        // Physical properties
        addSoilProperty(context, card, "Bulk Density",
                String.format("%.2f g/cm³", soil.bulkDensity));
        addSoilProperty(context, card, "Organic Carbon (0-5cm)",
                String.format("%.2f g/kg", soil.organicCarbon0_5));
        addSoilProperty(context, card, "Organic Carbon (5-15cm)",
                String.format("%.2f g/kg", soil.organicCarbon5_15));

        addSpacing(context, card, 8);

        // Water retention
        double awc = soil.getAvailableWaterCapacity();
        addSoilProperty(context, card, "Field Capacity",
                String.format("%.3f cm³/cm³", soil.volWater33kPa));
        addSoilProperty(context, card, "Wilting Point",
                String.format("%.3f cm³/cm³", soil.volWater1500kPa));
        addSoilProperty(context, card, "Available Water",
                String.format("%.3f cm³/cm³", awc));

        return card;
    }

    /**
     * Add a soil property row
     */
    private static void addSoilProperty(Context context, LinearLayout parent,
                                        String label, String value) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dpToPx(context, 2), 0, dpToPx(context, 2));

        TextView labelText = new TextView(context);
        labelText.setText(label + ":");
        labelText.setTextSize(11f);
        labelText.setTextColor(Color.parseColor("#666666"));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        labelText.setLayoutParams(labelParams);
        row.addView(labelText);

        TextView valueText = new TextView(context);
        valueText.setText(value);
        valueText.setTextSize(11f);
        valueText.setTextColor(Color.parseColor("#333333"));
        valueText.setTypeface(null, Typeface.BOLD);
        row.addView(valueText);

        parent.addView(row);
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
        if (msi >= 0.66) {
            fillColor = Color.parseColor("#DC143C"); // Very High - Red
        } else if (msi >= 0.46) {
            fillColor = Color.parseColor("#FF4500"); // High - Orange-red
        } else if (msi >= 0.26) {
            fillColor = Color.parseColor("#FFA500"); // Moderate - Orange
        } else {
            fillColor = Color.parseColor("#228B22"); // Low - Green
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