//package be.kuleuven.gt.grvlfinder.mud_analysis;
//
//import android.app.Dialog;
//import android.content.Context;
//import android.graphics.Color;
//import android.graphics.drawable.GradientDrawable;
//import android.util.Log;
//import android.view.LayoutInflater;
//import android.view.View;
//import android.view.ViewGroup;
//import android.view.Window;
//import android.widget.Button;
//import android.widget.LinearLayout;
//import android.widget.TextView;
//
//import be.kuleuven.gt.grvlfinder.R;
//
///**
// * Dialog for displaying ENHANCED Mud Susceptibility Analysis with OSM tag integration
// */
//public class EnhancedMudAnalysisDialogV2 {
//    private static final String TAG = "EnhancedMudDialogV2";
//
//    /**
//     * Show enhanced mud analysis dialog with OSM tag information
//     */
//    public static void show(Context context, EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis) {
//        Dialog dialog = new Dialog(context);
//        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
//
//        View view = LayoutInflater.from(context).inflate(R.layout.dialog_enhanced_mud_analysis, null);
//
//        // Populate main dialog
//        populateHeaderData(view, analysis);
//        populateRiskCard(view, analysis);
//        populateComponentsCard(view, analysis);
//        populateOsmTagsCard(view, analysis);  // NEW: OSM tag card
//        populateSoilPropertiesCard(view, analysis);
//        populateDetailedReport(view, analysis);
//
//        // Setup close button
//        Button closeBtn = view.findViewById(R.id.close_button);
//        closeBtn.setOnClickListener(v -> dialog.dismiss());
//
//        dialog.setContentView(view);
//
//        Window window = dialog.getWindow();
//        if (window != null) {
//            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
//                    ViewGroup.LayoutParams.WRAP_CONTENT);
//            window.setBackgroundDrawableResource(android.R.color.transparent);
//        }
//
//        dialog.show();
//    }
//
//    /**
//     * Show loading dialog while fetching data
//     */
//    public static Dialog showLoading(Context context) {
//        Dialog dialog = new Dialog(context);
//        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
//        dialog.setCancelable(false);
//
//        View view = LayoutInflater.from(context).inflate(R.layout.dialog_loading, null);
//        dialog.setContentView(view);
//
//        Window window = dialog.getWindow();
//        if (window != null) {
//            window.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT,
//                    ViewGroup.LayoutParams.WRAP_CONTENT);
//            window.setBackgroundDrawableResource(android.R.color.transparent);
//        }
//
//        dialog.show();
//        return dialog;
//    }
//
//    /**
//     * Populate header data (emoji)
//     */
//    private static void populateHeaderData(View view, EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis) {
//        TextView headerEmoji = view.findViewById(R.id.header_emoji);
//        headerEmoji.setText(analysis.getRiskEmoji());
//    }
//
//    /**
//     * Populate risk level card
//     */
//    private static void populateRiskCard(View view, EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis) {
//        View riskCard = view.findViewById(R.id.risk_card);
//
//        if (riskCard == null) {
//            Log.e(TAG, "risk_card view not found!");
//            return;
//        }
//
//        // Set risk category text and color
//        TextView riskCategory = riskCard.findViewById(R.id.risk_category);
//        if (riskCategory != null) {
//            riskCategory.setText(analysis.riskCategory.toUpperCase());
//            riskCategory.setTextColor(analysis.getRiskColor());
//        }
//
//        // Set MSI value
//        TextView msiValue = riskCard.findViewById(R.id.msi_value);
//        if (msiValue != null) {
//            msiValue.setText(String.format("MSI: %.3f / 1.00", analysis.mudSusceptibilityIndex));
//        }
//
//        // FIXED: Check if container exists before accessing background
//        LinearLayout container = riskCard.findViewById(R.id.risk_card_container);
//        if (container != null && container.getBackground() != null) {
//            GradientDrawable bg = (GradientDrawable) container.getBackground();
//            bg.setColor(analysis.getRiskColor());
//            bg.setAlpha(30);
//        } else {
//            // Container doesn't exist in this layout - that's OK, just skip background color
//            Log.d(TAG, "risk_card_container not found in layout - skipping background color");
//        }
//
//        // Update MSI bar
//        updateMSIBar(riskCard, analysis.mudSusceptibilityIndex);
//    }
//
//    /**
//     * Update MSI visual bar
//     */
//    private static void updateMSIBar(View riskCard, double msi) {
//        View msiFill = riskCard.findViewById(R.id.msi_bar_fill);
//
//        if (msiFill == null) {
//            Log.d(TAG, "msi_bar_fill not found - skipping MSI bar update");
//            return;
//        }
//
//        // Set width based on MSI value
//        ViewGroup.LayoutParams params = msiFill.getLayoutParams();
//        if (params != null) {
//            params.width = (int) (dpToPx(msiFill.getContext(), 250) * msi);
//            msiFill.setLayoutParams(params);
//        }
//
//        // Set color based on MSI value
//        int fillColor = getMSIColor(msi);
//
//        if (msiFill.getBackground() != null) {
//            GradientDrawable bg = (GradientDrawable) msiFill.getBackground();
//            bg.setColor(fillColor);
//        }
//    }
//
//    /**
//     * Get color based on MSI value
//     */
//    private static int getMSIColor(double msi) {
//        if (msi >= 0.66) {
//            return Color.parseColor("#DC143C"); // Very High - Red
//        } else if (msi >= 0.46) {
//            return Color.parseColor("#FF4500"); // High - Orange-red
//        } else if (msi >= 0.26) {
//            return Color.parseColor("#FFA500"); // Moderate - Orange
//        } else {
//            return Color.parseColor("#228B22"); // Low - Green
//        }
//    }
//
//    /**
//     * Populate components card with MSI breakdown (UPDATED with OSM factor)
//     */
//    private static void populateComponentsCard(View view, EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis) {
//        View componentsCard = view.findViewById(R.id.components_card);
//
//        if (componentsCard == null) {
//            Log.e(TAG, "components_card view not found!");
//            return;
//        }
//
//        // Each component with null check
//        View comp1 = componentsCard.findViewById(R.id.component_fine_particles);
//        if (comp1 != null) {
//            setComponentBar(comp1, "Fine Particles (30%)",
//                    analysis.fineParticleFactor, R.color.component_fine_particles);
//        }
//
//        View comp2 = componentsCard.findViewById(R.id.component_moisture);
//        if (comp2 != null) {
//            setComponentBar(comp2, "Road Surface (25%)",
//                    analysis.osmTagFactor, R.color.component_osm_tags);
//        }
//
//        View comp3 = componentsCard.findViewById(R.id.component_rainfall);
//        if (comp3 != null) {
//            setComponentBar(comp3, "Moisture Retention (20%)",
//                    analysis.moistureIndex, R.color.component_moisture);
//        }
//
//        View comp4 = componentsCard.findViewById(R.id.component_terrain);
//        if (comp4 != null) {
//            setComponentBar(comp4, "Recent Rainfall (15%)",
//                    analysis.rainfallFactor, R.color.component_rainfall);
//        }
//
//        View comp5 = componentsCard.findViewById(R.id.component_organic);
//        if (comp5 != null) {
//            setComponentBar(comp5, "Poor Drainage (10%)",
//                    analysis.terrainFactor, R.color.component_terrain);
//        }
//    }
//
//    /**
//     * Set component bar data
//     */
//    private static void setComponentBar(View componentView, String label, double value, int colorRes) {
//        TextView labelText = componentView.findViewById(R.id.component_label);
//        TextView valueText = componentView.findViewById(R.id.component_value);
//        View fillBar = componentView.findViewById(R.id.component_fill);
//
//        labelText.setText(label);
//        valueText.setText(String.format("%.1f%%", value * 100));
//
//        // Update fill width
//        ViewGroup.LayoutParams params = fillBar.getLayoutParams();
//        params.width = (int) (fillBar.getContext().getResources().getDisplayMetrics().widthPixels * value * 0.85f);
//        fillBar.setLayoutParams(params);
//
//        // Set fill color
//        Context context = componentView.getContext();
//        GradientDrawable bg = (GradientDrawable) fillBar.getBackground();
//        bg.setColor(context.getResources().getColor(colorRes));
//    }
//
//    /**
//     * NEW: Populate OSM tags card with surface condition information
//     */
//    private static void populateOsmTagsCard(View view, EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis) {
//        View osmCard = view.findViewById(R.id.osm_tags_card);
//        View osmSpacer = view.findViewById(R.id.osm_spacer);
//
//        if (osmCard == null) {
//            return;
//        }
//
//        if (analysis.osmRiskLevel == null || analysis.osmTags == null || analysis.osmTags.isEmpty()) {
//            osmCard.setVisibility(View.GONE);
//            if (osmSpacer != null) osmSpacer.setVisibility(View.GONE);
//            return;
//        }
//
//        osmCard.setVisibility(View.VISIBLE);
//        if (osmSpacer != null) osmSpacer.setVisibility(View.VISIBLE);
//
//        // Check if there's been significant rain
//        boolean hasSignificantRain = (analysis.weatherData != null &&
//                analysis.weatherData.getTotalPrecipitationMm() > 10.0);
//
//        // Get OSM tag values
//        String surface = analysis.osmTags.get("surface");
//        String tracktype = analysis.osmTags.get("tracktype");
//        String highway = analysis.osmTags.get("highway");
//        String smoothness = analysis.osmTags.get("smoothness");
//
//        // Surface (always shown if available)
//        View surfaceView = osmCard.findViewById(R.id.osm_surface);
//        if (surface != null && !surface.isEmpty()) {
//            surfaceView.setVisibility(View.VISIBLE);
//            TextView surfaceLabel = osmCard.findViewById(R.id.property_label_surface);
//            TextView surfaceValue = osmCard.findViewById(R.id.property_value_surface);
//            surfaceLabel.setText("Surface:");
//            surfaceValue.setText(surface);
//        } else if (highway != null && !highway.isEmpty()) {
//            // Show highway if no surface tag
//            surfaceView.setVisibility(View.VISIBLE);
//            TextView surfaceLabel = osmCard.findViewById(R.id.property_label_surface);
//            TextView surfaceValue = osmCard.findViewById(R.id.property_value_surface);
//            surfaceLabel.setText("Highway:");
//            surfaceValue.setText(highway);
//        } else {
//            surfaceView.setVisibility(View.GONE);
//        }
//
//        // Tracktype (conditional)
//        View tracktypeView = osmCard.findViewById(R.id.osm_tracktype);
//        if (tracktype != null && !tracktype.isEmpty()) {
//            tracktypeView.setVisibility(View.VISIBLE);
//            TextView tracktypeLabel = osmCard.findViewById(R.id.property_label_tracktype);
//            TextView tracktypeValue = osmCard.findViewById(R.id.property_value_tracktype);
//            tracktypeLabel.setText("Track Grade:");
//            tracktypeValue.setText(tracktype);
//        } else {
//            tracktypeView.setVisibility(View.GONE);
//        }
//
//        // Smoothness (conditional)
//        View smoothnessView = osmCard.findViewById(R.id.osm_smoothness);
//        if (smoothness != null && !smoothness.isEmpty()) {
//            smoothnessView.setVisibility(View.VISIBLE);
//            TextView smoothnessLabel = osmCard.findViewById(R.id.property_label_smoothness);
//            TextView smoothnessValue = osmCard.findViewById(R.id.property_value_smoothness);
//            smoothnessLabel.setText("Smoothness:");
//            smoothnessValue.setText(smoothness);
//        } else {
//            smoothnessView.setVisibility(View.GONE);
//        }
//
//        // Risk level summary - with rainfall note
//        TextView riskSummary = osmCard.findViewById(R.id.osm_risk_summary);
//        if (riskSummary != null && analysis.osmRiskLevel != null) {
//            String summaryText = String.format("%s %s\n%s",
//                    analysis.osmRiskLevel.emoji,
//                    analysis.osmRiskLevel.category,
//                    analysis.osmRiskLevel.description);
//
//            // Add note if dry conditions
//            if (!hasSignificantRain) {
//                summaryText += "\n\nℹ️ Note: Surface type only affects mud risk after rain (>10mm in 7 days).\nCurrent conditions: DRY - surface impact not counted.";
//            } else {
//                double rainfall = analysis.weatherData.getTotalPrecipitationMm();
//                summaryText += String.format("\n\n🌧️ Recent rain: %.1fmm - surface type IS affecting mud risk.", rainfall);
//            }
//
//            riskSummary.setText(summaryText);
//        }
//    }
//
//    /**
//     * Populate soil properties card
//     */
//    private static void populateSoilPropertiesCard(View view, EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis) {
//        if (analysis.soilData == null) {
//            view.findViewById(R.id.soil_properties_card).setVisibility(View.GONE);
//            view.findViewById(R.id.soil_spacer).setVisibility(View.GONE);
//            return;
//        }
//
//        view.findViewById(R.id.soil_properties_card).setVisibility(View.VISIBLE);
//        view.findViewById(R.id.soil_spacer).setVisibility(View.VISIBLE);
//
//        View soilCard = view.findViewById(R.id.soil_properties_card);
//        EnhancedSoilData soil = analysis.soilData;
//
//        // Texture properties
//        setSoilProperty(soilCard.findViewById(R.id.prop_texture_class),
//                "Texture Class", soil.textureClass);
//        setSoilProperty(soilCard.findViewById(R.id.prop_clay),
//                "Clay", String.format("%.1f%%", soil.clayPercent));
//        setSoilProperty(soilCard.findViewById(R.id.prop_silt),
//                "Silt", String.format("%.1f%%", soil.siltPercent));
//        setSoilProperty(soilCard.findViewById(R.id.prop_sand),
//                "Sand", String.format("%.1f%%", soil.sandPercent));
//
//        // Coarse fragments (conditional)
//        View coarseFragView = soilCard.findViewById(R.id.prop_coarse_fragments);
//        if (soil.coarseFragmentsPercent > 1.0) {
//            coarseFragView.setVisibility(View.VISIBLE);
//            setSoilProperty(coarseFragView, "Coarse Fragments",
//                    String.format("%.1f%% (improves drainage)", soil.coarseFragmentsPercent));
//        } else {
//            coarseFragView.setVisibility(View.GONE);
//        }
//
//        // Physical properties
//        setSoilProperty(soilCard.findViewById(R.id.prop_bulk_density),
//                "Bulk Density", String.format("%.2f g/cm³", soil.bulkDensity));
//        setSoilProperty(soilCard.findViewById(R.id.prop_organic_carbon_0_5),
//                "Organic Carbon (0-5cm)", String.format("%.2f g/kg", soil.organicCarbon0_5));
//        setSoilProperty(soilCard.findViewById(R.id.prop_organic_carbon_5_15),
//                "Organic Carbon (5-15cm)", String.format("%.2f g/kg", soil.organicCarbon5_15));
//
//        // Water retention
//        double awc = soil.getAvailableWaterCapacity();
//        setSoilProperty(soilCard.findViewById(R.id.prop_field_capacity),
//                "Field Capacity", String.format("%.3f cm³/cm³", soil.volWater33kPa));
//        setSoilProperty(soilCard.findViewById(R.id.prop_wilting_point),
//                "Wilting Point", String.format("%.3f cm³/cm³", soil.volWater1500kPa));
//        setSoilProperty(soilCard.findViewById(R.id.prop_available_water),
//                "Available Water", String.format("%.3f cm³/cm³", awc));
//    }
//
//    /**
//     * Set soil property values
//     */
//    private static void setSoilProperty(View propertyView, String label, String value) {
//        TextView labelText = propertyView.findViewById(R.id.property_label);
//        TextView valueText = propertyView.findViewById(R.id.property_value);
//
//        labelText.setText(label + ":");
//        valueText.setText(value);
//    }
//
//    /**
//     * Populate detailed report text
//     */
//    private static void populateDetailedReport(View view, EnhancedMudIndexCalculatorV2.EnhancedMudAnalysisV2 analysis) {
//        TextView reportText = view.findViewById(R.id.detailed_report);
//        reportText.setText(analysis.detailedReport);
//    }
//
//    /**
//     * Convert dp to pixels
//     */
//    private static int dpToPx(Context context, int dp) {
//        float density = context.getResources().getDisplayMetrics().density;
//        return Math.round(dp * density);
//    }
//}