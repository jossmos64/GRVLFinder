package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.data_utils.GpxExporter;

/**
 * Builder for action buttons in GPX analysis
 */
public class GpxAnalysisActionBuilder {

    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");

    public static void buildActionButtons(Context context, LinearLayout container,
                                          MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                          List<MapView> mapViews) {

        // First row: Close and Share
        LinearLayout firstRow = new LinearLayout(context);
        firstRow.setOrientation(LinearLayout.HORIZONTAL);
        firstRow.setWeightSum(2f);

        Button closeButton = createModernButton(context, "Close", false);
        closeButton.setOnClickListener(v -> {
            if (context instanceof GpxAnalysisActivity) {
                ((GpxAnalysisActivity) context).finish();
            }
        });
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        closeParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        closeButton.setLayoutParams(closeParams);

        Button shareButton = createModernButton(context, "Share Analysis", true);
        shareButton.setOnClickListener(v -> shareAnalysis(context, analysis));
        LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        shareParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        shareButton.setLayoutParams(shareParams);

        firstRow.addView(closeButton);
        firstRow.addView(shareButton);
        container.addView(firstRow);

        // Check for problematic segments
        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematicSegments =
                getProblematicSegments(analysis);

        if (!problematicSegments.isEmpty()) {
            addSpacing(container, context, 12);

            Button warningsButton = createModernButton(context, "⚠️ Add Warnings & Export GPX", true);
            warningsButton.setOnClickListener(v ->
                    showWarningsAndExport(context, analysis, problematicSegments));

            LinearLayout.LayoutParams warningParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            warningParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
            warningsButton.setLayoutParams(warningParams);

            container.addView(warningsButton);
        }
    }

    private static List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> getProblematicSegments(
            MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {

        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematic = new ArrayList<>();

        if (analysis.routeSegments == null) return problematic;

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : analysis.routeSegments) {
            if (segment.qualityScore >= 0 && segment.qualityScore < 20) {
                problematic.add(segment);
            }
        }

        return problematic;
    }

    private static void showWarningsAndExport(Context context,
                                              MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                              List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematicSegments) {

        GpxWarningManager.showWarningDialog(context, problematicSegments,
                analysis.analyzedForBikeType,
                new GpxWarningManager.WarningCallback() {
                    @Override
                    public void onWarningsConfigured(List<GpxWarningManager.SegmentWarning> warnings) {
                        exportGpxWithWarnings(context, analysis, warnings);
                    }

                    @Override
                    public void onCancelled() {
                        Toast.makeText(context, "Export cancelled", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private static void exportGpxWithWarnings(Context context,
                                              MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                              List<GpxWarningManager.SegmentWarning> warnings) {

        List<GeoPoint> fullRoute = reconstructFullRoute(analysis.routeSegments);

        if (fullRoute.isEmpty()) {
            Toast.makeText(context, "Cannot reconstruct route", Toast.LENGTH_SHORT).show();
            return;
        }

        List<GpxExporter.GpxWaypoint> waypoints = new ArrayList<>();

        for (GpxWarningManager.SegmentWarning warning : warnings) {
            GeoPoint warningPosition = GpxWarningManager.calculateWarningPosition(
                    fullRoute, warning.segment, warning.distanceBefore);

            if (warningPosition != null) {
                GpxExporter.GpxWaypoint waypoint = new GpxExporter.GpxWaypoint(
                        warningPosition,
                        "⚠️ Warning",
                        warning.warningText
                );
                waypoints.add(waypoint);
            }
        }

        showFilenameDialog(context, fullRoute, waypoints, analysis, warnings.size());
    }

    private static void showFilenameDialog(Context context, List<GeoPoint> route,
                                           List<GpxExporter.GpxWaypoint> waypoints,
                                           MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                           int warningCount) {

        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("💾");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Save GPX with Warnings");
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText(warningCount + " warning waypoint" + (warningCount != 1 ? "s" : "") + " will be added");
        subtitle.setTextSize(14f);
        subtitle.setTextColor(Color.parseColor("#666666"));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dpToPx(context, 4), 0, dpToPx(context, 16));
        container.addView(subtitle);

        // Filename input
        EditText input = new EditText(context);
        input.setHint("Enter filename");
        input.setText("route_with_warnings");
        input.setTextSize(16f);
        input.setTextColor(Color.parseColor("#475e41"));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dpToPx(context, 8));
        bg.setStroke(dpToPx(context, 2), Color.parseColor("#d0b58a"));
        input.setBackground(bg);
        input.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));
        input.setSelectAllOnFocus(true);

        container.addView(input);

        addSpacing(container, context, 24);

        // Buttons
        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setWeightSum(2f);

        Button cancelBtn = createModernButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        Button saveBtn = createModernButton(context, "💾 Save", true);
        saveBtn.setOnClickListener(v -> {
            String filename = input.getText().toString().trim();
            if (filename.isEmpty()) {
                filename = "route_with_warnings";
            }

            GpxExporter.exportRouteWithWarnings(context, route, waypoints, filename,
                    new GpxExporter.ExportCallback() {
                        @Override
                        public void onSuccess(String message) {
                            Toast.makeText(context, "✅ " + message, Toast.LENGTH_LONG).show();
                        }

                        @Override
                        public void onError(String error) {
                            Toast.makeText(context, "❌ " + error, Toast.LENGTH_LONG).show();
                        }
                    });

            dialog.dismiss();
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonLayout.addView(cancelBtn, btnParams);
        buttonLayout.addView(saveBtn, btnParams);
        container.addView(buttonLayout);

        dialog.setContentView(container);

        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();

        input.requestFocus();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private static List<GeoPoint> reconstructFullRoute(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> segments) {

        List<GeoPoint> fullRoute = new ArrayList<>();

        if (segments == null || segments.isEmpty()) {
            return fullRoute;
        }

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : segments) {
            if (segment.points != null && !segment.points.isEmpty()) {
                if (fullRoute.isEmpty()) {
                    fullRoute.addAll(segment.points);
                } else {
                    List<GeoPoint> pointsToAdd = new ArrayList<>(segment.points);
                    if (!pointsToAdd.isEmpty() && !fullRoute.isEmpty()) {
                        GeoPoint lastPoint = fullRoute.get(fullRoute.size() - 1);
                        GeoPoint firstNewPoint = pointsToAdd.get(0);

                        if (lastPoint.distanceToAsDouble(firstNewPoint) < 10.0) {
                            pointsToAdd.remove(0);
                        }
                    }
                    fullRoute.addAll(pointsToAdd);
                }
            }
        }

        return fullRoute;
    }

    private static void shareAnalysis(Context context, MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        StringBuilder shareText = new StringBuilder();
        shareText.append("📊 GPX Route Analysis Results\n");
        shareText.append("═══════════════════════════\n\n");
        shareText.append(String.format("🚴 Bike Type: %s\n", analysis.analyzedForBikeType.getDisplayName()));
        shareText.append(String.format("📏 Total Distance: %.2f km\n", analysis.totalDistance));
        shareText.append(String.format("📊 Data Coverage: %.1f%%\n\n", analysis.dataCoveragePercentage));

        shareText.append("🛣️ Road Quality:\n");
        shareText.append(String.format("🟢 Excellent: %.2f km (%.1f%%)\n", analysis.greenDistance, analysis.greenPercentage));
        shareText.append(String.format("🟡 Decent: %.2f km (%.1f%%)\n", analysis.yellowDistance, analysis.yellowPercentage));
        shareText.append(String.format("🔴 Poor: %.2f km (%.1f%%)\n", analysis.redDistance, analysis.redPercentage));
        shareText.append(String.format("⚪ Unknown: %.2f km (%.1f%%)\n\n", analysis.unknownDistance, analysis.unknownPercentage));

        shareText.append(String.format("✅ Assessment: %s\n", analysis.getQualityAssessment()));

        if (analysis.hasElevationData) {
            shareText.append(String.format("⛰️ Elevation: %s\n", analysis.getElevationAssessment()));

            if (analysis.steepestPoint != null) {
                shareText.append(String.format("📍 Steepest climb: %.1f%% at %.6f, %.6f\n",
                        analysis.maxSlope,
                        analysis.steepestPoint.getLatitude(),
                        analysis.steepestPoint.getLongitude()));
            }
        }

        shareText.append("\n🚴 Generated by GRVL Finder");

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "GPX Route Analysis");

        context.startActivity(Intent.createChooser(shareIntent, "Share Route Analysis"));
    }

    private static Button createModernButton(Context context, String text, boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 12));

        if (isPrimary) {
            bg.setColor(ACCENT_COLOR);
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
            button.setTextColor(ACCENT_COLOR);
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    private static void addSpacing(LinearLayout parent, Context context, int dp) {
        View spacer = new View(context);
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