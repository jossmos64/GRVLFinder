package be.kuleuven.gt.grvlfinder.mud_analysis;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import be.kuleuven.gt.grvlfinder.R;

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

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_enhanced_mud_analysis, null);

        // Populate main dialog
        populateHeaderData(view, analysis);
        populateRiskCard(view, analysis);
        populateComponentsCard(view, analysis);
        populateSoilPropertiesCard(view, analysis);
        populateDetailedReport(view, analysis);

        // Setup close button
        Button closeBtn = view.findViewById(R.id.close_button);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);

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

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_loading, null);
        dialog.setContentView(view);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
        return dialog;
    }

    /**
     * Populate header data (emoji)
     */
    private static void populateHeaderData(View view, EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis) {
        TextView headerEmoji = view.findViewById(R.id.header_emoji);
        headerEmoji.setText(analysis.getRiskEmoji());
    }

    /**
     * Populate risk level card
     */
    private static void populateRiskCard(View view, EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis) {
        View riskCard = view.findViewById(R.id.risk_card);

        // Set risk category text and color
        TextView riskCategory = riskCard.findViewById(R.id.risk_category);
        riskCategory.setText(analysis.riskCategory.toUpperCase());
        riskCategory.setTextColor(analysis.getRiskColor());

        // Set MSI value
        TextView msiValue = riskCard.findViewById(R.id.msi_value);
        msiValue.setText(String.format("MSI: %.3f / 1.00", analysis.mudSusceptibilityIndex));

        // Set background color with alpha
        LinearLayout container = riskCard.findViewById(R.id.risk_card_container);
        GradientDrawable bg = (GradientDrawable) container.getBackground();
        bg.setColor(analysis.getRiskColor());
        bg.setAlpha(30);

        // Update MSI bar
        updateMSIBar(riskCard, analysis.mudSusceptibilityIndex);
    }

    /**
     * Update MSI visual bar
     */
    private static void updateMSIBar(View riskCard, double msi) {
        View msiFill = riskCard.findViewById(R.id.msi_bar_fill);

        // Set width based on MSI value
        ViewGroup.LayoutParams params = msiFill.getLayoutParams();
        params.width = (int) (dpToPx(msiFill.getContext(), 250) * msi);
        msiFill.setLayoutParams(params);

        // Set color based on MSI value
        int fillColor = getMSIColor(msi);
        GradientDrawable bg = (GradientDrawable) msiFill.getBackground();
        bg.setColor(fillColor);
    }

    /**
     * Get color based on MSI value
     */
    private static int getMSIColor(double msi) {
        if (msi >= 0.66) {
            return Color.parseColor("#DC143C"); // Very High - Red
        } else if (msi >= 0.46) {
            return Color.parseColor("#FF4500"); // High - Orange-red
        } else if (msi >= 0.26) {
            return Color.parseColor("#FFA500"); // Moderate - Orange
        } else {
            return Color.parseColor("#228B22"); // Low - Green
        }
    }

    /**
     * Populate components card with MSI breakdown
     */
    private static void populateComponentsCard(View view, EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis) {
        View componentsCard = view.findViewById(R.id.components_card);

        setComponentBar(componentsCard.findViewById(R.id.component_fine_particles),
                "Fine Particles (35%)", analysis.fineParticleFactor, R.color.component_fine_particles);

        setComponentBar(componentsCard.findViewById(R.id.component_moisture),
                "Moisture Retention (25%)", analysis.moistureIndex, R.color.component_moisture);

        setComponentBar(componentsCard.findViewById(R.id.component_rainfall),
                "Recent Rainfall (15%)", analysis.rainfallFactor, R.color.component_rainfall);

        setComponentBar(componentsCard.findViewById(R.id.component_terrain),
                "Poor Drainage (15%)", analysis.terrainFactor, R.color.component_terrain);

        setComponentBar(componentsCard.findViewById(R.id.component_organic),
                "Organic Matter (10%)", analysis.organicFactor, R.color.component_organic);
    }

    /**
     * Set component bar data
     */
    private static void setComponentBar(View componentView, String label, double value, int colorRes) {
        TextView labelText = componentView.findViewById(R.id.component_label);
        TextView valueText = componentView.findViewById(R.id.component_value);
        View fillBar = componentView.findViewById(R.id.component_fill);

        labelText.setText(label);
        valueText.setText(String.format("%.1f%%", value * 100));

        // Update fill width
        ViewGroup.LayoutParams params = fillBar.getLayoutParams();
        params.width = (int) (fillBar.getContext().getResources().getDisplayMetrics().widthPixels * value * 0.85f);
        fillBar.setLayoutParams(params);

        // Set fill color
        Context context = componentView.getContext();
        GradientDrawable bg = (GradientDrawable) fillBar.getBackground();
        bg.setColor(context.getResources().getColor(colorRes));
    }

    /**
     * Populate soil properties card
     */
    private static void populateSoilPropertiesCard(View view, EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis) {
        if (analysis.soilData == null) {
            view.findViewById(R.id.soil_properties_card).setVisibility(View.GONE);
            view.findViewById(R.id.soil_spacer).setVisibility(View.GONE);
            return;
        }

        view.findViewById(R.id.soil_properties_card).setVisibility(View.VISIBLE);
        view.findViewById(R.id.soil_spacer).setVisibility(View.VISIBLE);

        View soilCard = view.findViewById(R.id.soil_properties_card);
        EnhancedSoilData soil = analysis.soilData;

        // Texture properties
        setSoilProperty(soilCard.findViewById(R.id.prop_texture_class),
                "Texture Class", soil.textureClass);
        setSoilProperty(soilCard.findViewById(R.id.prop_clay),
                "Clay", String.format("%.1f%%", soil.clayPercent));
        setSoilProperty(soilCard.findViewById(R.id.prop_silt),
                "Silt", String.format("%.1f%%", soil.siltPercent));
        setSoilProperty(soilCard.findViewById(R.id.prop_sand),
                "Sand", String.format("%.1f%%", soil.sandPercent));

        // Coarse fragments (conditional)
        View coarseFragView = soilCard.findViewById(R.id.prop_coarse_fragments);
        if (soil.coarseFragmentsPercent > 1.0) {
            coarseFragView.setVisibility(View.VISIBLE);
            setSoilProperty(coarseFragView, "Coarse Fragments",
                    String.format("%.1f%% (improves drainage)", soil.coarseFragmentsPercent));
        } else {
            coarseFragView.setVisibility(View.GONE);
        }

        // Physical properties
        setSoilProperty(soilCard.findViewById(R.id.prop_bulk_density),
                "Bulk Density", String.format("%.2f g/cm³", soil.bulkDensity));
        setSoilProperty(soilCard.findViewById(R.id.prop_organic_carbon_0_5),
                "Organic Carbon (0-5cm)", String.format("%.2f g/kg", soil.organicCarbon0_5));
        setSoilProperty(soilCard.findViewById(R.id.prop_organic_carbon_5_15),
                "Organic Carbon (5-15cm)", String.format("%.2f g/kg", soil.organicCarbon5_15));

        // Water retention
        double awc = soil.getAvailableWaterCapacity();
        setSoilProperty(soilCard.findViewById(R.id.prop_field_capacity),
                "Field Capacity", String.format("%.3f cm³/cm³", soil.volWater33kPa));
        setSoilProperty(soilCard.findViewById(R.id.prop_wilting_point),
                "Wilting Point", String.format("%.3f cm³/cm³", soil.volWater1500kPa));
        setSoilProperty(soilCard.findViewById(R.id.prop_available_water),
                "Available Water", String.format("%.3f cm³/cm³", awc));
    }

    /**
     * Set soil property values
     */
    private static void setSoilProperty(View propertyView, String label, String value) {
        TextView labelText = propertyView.findViewById(R.id.property_label);
        TextView valueText = propertyView.findViewById(R.id.property_value);

        labelText.setText(label + ":");
        valueText.setText(value);
    }

    /**
     * Populate detailed report text
     */
    private static void populateDetailedReport(View view, EnhancedMudIndexCalculator.EnhancedMudAnalysis analysis) {
        TextView reportText = view.findViewById(R.id.detailed_report);
        reportText.setText(analysis.detailedReport);
    }

    /**
     * Convert dp to pixels
     */
    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}