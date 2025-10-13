package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;

public class MemoryOptimizedGpxAnalysisDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public static void show(Context context, MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        org.osmdroid.config.Configuration.getInstance().load(
                context,
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
        );

        BottomSheetDialog dialog = new BottomSheetDialog(context);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("📊");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Route Analysis");
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Optimized for " + analysis.analyzedForBikeType.getDisplayName());
        subtitle.setTextSize(14f);
        subtitle.setTextColor(ACCENT_COLOR);
        subtitle.setTypeface(Typeface.DEFAULT_BOLD);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dpToPx(context, 4), 0, 0);
        container.addView(subtitle);

        addSpacing(container, context, 16);

        // Basic metrics card
        LinearLayout metricsCard = createMetricsCard(context, analysis);
        container.addView(metricsCard);
        addSpacing(container, context, 12);

        // Quality breakdown card
        LinearLayout qualityCard = createQualityBreakdownCard(context, analysis);
        container.addView(qualityCard);
        addSpacing(container, context, 12);

        // Route quality map
        LinearLayout mapCard = createRouteMapCard(context, analysis);
        container.addView(mapCard);
        addSpacing(container, context, 12);

        // Elevation card (if available)
        if (analysis.hasElevationData) {
            LinearLayout elevationCard = createElevationCard(context, analysis);
            container.addView(elevationCard);
            addSpacing(container, context, 12);
        }

        // Assessment card
        LinearLayout assessmentCard = createAssessmentCard(context, analysis);
        container.addView(assessmentCard);
        addSpacing(container, context, 12);

        // Action buttons
        addActionButtons(container, context, analysis);

        scroll.addView(container);
        dialog.setContentView(scroll);

        dialog.setOnShowListener(d -> resumeMapViews(container));
        dialog.setOnDismissListener(d -> pauseMapViews(container));

        dialog.show();
    }

    public static void showWithElevation(Context context,
                                         MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                         List<GeoPoint> routePoints) {
        org.osmdroid.config.Configuration.getInstance().load(
                context,
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
        );

        BottomSheetDialog dialog = new BottomSheetDialog(context);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("📊");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Route Analysis");
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Optimized for " + analysis.analyzedForBikeType.getDisplayName());
        subtitle.setTextSize(14f);
        subtitle.setTextColor(ACCENT_COLOR);
        subtitle.setTypeface(Typeface.DEFAULT_BOLD);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dpToPx(context, 4), 0, 0);
        container.addView(subtitle);

        addSpacing(container, context, 16);

        // Basic metrics card
        LinearLayout metricsCard = createMetricsCard(context, analysis);
        container.addView(metricsCard);
        addSpacing(container, context, 12);

        // Elevation profile (if route points available)
        if (routePoints != null && !routePoints.isEmpty()) {
            LinearLayout elevationProfileCard = createElevationProfileCard(context, routePoints, analysis);
            container.addView(elevationProfileCard);
            addSpacing(container, context, 12);
        }

        // Quality breakdown card
        LinearLayout qualityCard = createQualityBreakdownCard(context, analysis);
        container.addView(qualityCard);
        addSpacing(container, context, 12);

        // Route quality map
        LinearLayout mapCard = createRouteMapCard(context, analysis);
        container.addView(mapCard);
        addSpacing(container, context, 12);

        // Elevation card (if available)
        if (analysis.hasElevationData) {
            LinearLayout elevationCard = createElevationCard(context, analysis);
            container.addView(elevationCard);
            addSpacing(container, context, 12);
        }

        // Assessment card
        LinearLayout assessmentCard = createAssessmentCard(context, analysis);
        container.addView(assessmentCard);
        addSpacing(container, context, 12);

        // Action buttons
        addActionButtons(container, context, analysis);

        scroll.addView(container);
        dialog.setContentView(scroll);

        dialog.setOnShowListener(d -> resumeMapViews(container));
        dialog.setOnDismissListener(d -> pauseMapViews(container));

        dialog.show();
    }

    private static LinearLayout createMetricsCard(Context context, MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("Route Metrics");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        // Distance
        addMetricRow(context, content, "Total Distance",
                String.format(Locale.US, "%.2f km", analysis.totalDistance), TEXT_COLOR);

        addSpacing(content, context, 8);

        // Coverage
        addMetricRow(context, content, "Data Coverage",
                String.format(Locale.US, "%.1f%%", analysis.dataCoveragePercentage),
                getCoverageColor(analysis.dataCoveragePercentage));

        addSpacing(content, context, 8);

        card.addView(content);
        return card;
    }

    private static LinearLayout createQualityBreakdownCard(Context context, MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("Road Quality Breakdown");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        // Excellent roads
        addQualitySegment(context, content, "Excellent Roads",
                analysis.greenDistance, analysis.greenPercentage,
                Color.parseColor("#4CAF50"),
                "Perfect for " + analysis.analyzedForBikeType.getDisplayName());

        addSpacing(content, context, 8);

        // Decent roads
        addQualitySegment(context, content, "Decent Roads",
                analysis.yellowDistance, analysis.yellowPercentage,
                Color.parseColor("#FF9800"),
                "Acceptable quality");

        addSpacing(content, context, 8);

        // Not suitable
        addQualitySegment(context, content, "Not Suitable",
                analysis.redDistance, analysis.redPercentage,
                Color.parseColor("#F44336"),
                "Asphalt or poor surface");

        addSpacing(content, context, 8);

        // No road match
        addQualitySegment(context, content, "No Road Match",
                analysis.unknownDistance, analysis.unknownPercentage,
                Color.parseColor("#9E9E9E"),
                "No surface data available");

        card.addView(content);
        return card;
    }

    private static void addQualitySegment(Context context, LinearLayout parent,
                                          String label, double distance, double percentage,
                                          int color, String description) {
        // Label and distance row
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setWeightSum(1.0f);

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(14f);
        labelView.setTypeface(Typeface.DEFAULT_BOLD);
        labelView.setTextColor(color);
        labelView.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.6f));

        TextView distanceView = new TextView(context);
        distanceView.setText(String.format(Locale.US, "%.2f km", distance));
        distanceView.setTextSize(14f);
        distanceView.setTypeface(Typeface.DEFAULT_BOLD);
        distanceView.setTextColor(color);
        distanceView.setGravity(Gravity.END);
        distanceView.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.4f));

        headerRow.addView(labelView);
        headerRow.addView(distanceView);
        parent.addView(headerRow);

        // Progress bar container with percentage text overlay
        android.widget.FrameLayout progressContainer = new android.widget.FrameLayout(context);
        LinearLayout.LayoutParams containerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 32));
        containerParams.topMargin = dpToPx(context, 6);
        progressContainer.setLayoutParams(containerParams);

        // Background bar
        LinearLayout barBg = new LinearLayout(context);
        barBg.setOrientation(LinearLayout.HORIZONTAL);
        android.widget.FrameLayout.LayoutParams barBgParams = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 32));
        barBg.setLayoutParams(barBgParams);

        GradientDrawable barBgDrawable = new GradientDrawable();
        barBgDrawable.setCornerRadius(dpToPx(context, 8));
        barBgDrawable.setColor(Color.parseColor("#E0E0E0"));
        barBg.setBackground(barBgDrawable);

        // Filled bar (weighted to show percentage)
        View filledBar = new View(context);
        GradientDrawable filledDrawable = new GradientDrawable();
        filledDrawable.setCornerRadius(dpToPx(context, 8));
        filledDrawable.setColor(color);
        filledBar.setBackground(filledDrawable);

        LinearLayout.LayoutParams fillParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, (float) percentage / 100f);
        filledBar.setLayoutParams(fillParams);

        // Empty space to fill remainder
        View emptyBar = new View(context);
        LinearLayout.LayoutParams emptyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, (float) (100 - percentage) / 100f);
        emptyBar.setLayoutParams(emptyParams);

        barBg.addView(filledBar);
        barBg.addView(emptyBar);

        // Percentage text overlay (centered on bar)
        TextView percentageText = new TextView(context);
        percentageText.setText(String.format(Locale.US, "%.1f%%", percentage));
        percentageText.setTextSize(13f);
        percentageText.setTypeface(Typeface.DEFAULT_BOLD);
        percentageText.setTextColor(percentage > 30 ? Color.WHITE : color);
        percentageText.setGravity(Gravity.CENTER);
        percentageText.setShadowLayer(2, 0, 0, Color.parseColor("#80000000"));

        android.widget.FrameLayout.LayoutParams textParams = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        percentageText.setLayoutParams(textParams);

        progressContainer.addView(barBg);
        progressContainer.addView(percentageText);
        parent.addView(progressContainer);

        // Description
        TextView descView = new TextView(context);
        descView.setText(description);
        descView.setTextSize(12f);
        descView.setTextColor(Color.parseColor("#666666"));
        descView.setPadding(0, dpToPx(context, 4), 0, 0);
        parent.addView(descView);
    }

    private static LinearLayout createRouteMapCard(Context context, MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("Interactive Route Map");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        MapView routeMapView = new MapView(context);
        LinearLayout.LayoutParams mapParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 300));
        routeMapView.setLayoutParams(mapParams);

        routeMapView.setTileSource(TileSourceFactory.MAPNIK);
        routeMapView.setMultiTouchControls(true);
        routeMapView.setBuiltInZoomControls(true);
        routeMapView.getController().setZoom(16.0);

        // Add route segments
        if (analysis.routeSegments != null && !analysis.routeSegments.isEmpty()) {
            double minLat = Double.MAX_VALUE, maxLat = Double.MIN_VALUE;
            double minLon = Double.MAX_VALUE, maxLon = Double.MIN_VALUE;
            boolean boundsSet = false;

            for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : analysis.routeSegments) {
                if (segment.points == null || segment.points.isEmpty()) continue;

                Polyline segmentLine = new Polyline();
                segmentLine.setPoints(segment.points);
                segmentLine.setWidth(8.0f);

                if (segment.qualityScore >= 20) {
                    segmentLine.setColor(Color.parseColor("#DD228B22"));
                } else if (segment.qualityScore >= 10) {
                    segmentLine.setColor(Color.parseColor("#DDFFA500"));
                } else if (segment.qualityScore >= 0) {
                    segmentLine.setColor(Color.parseColor("#CCDC143C"));
                } else {
                    segmentLine.setColor(Color.parseColor("#9E9E9E"));
                }

                segmentLine.setOnClickListener((polyline, mapView, eventPos) -> {
                    showSegmentDetails(context, segment);
                    return true;
                });

                routeMapView.getOverlays().add(segmentLine);

                for (GeoPoint point : segment.points) {
                    double lat = point.getLatitude();
                    double lon = point.getLongitude();

                    if (!boundsSet) {
                        minLat = maxLat = lat;
                        minLon = maxLon = lon;
                        boundsSet = true;
                    } else {
                        minLat = Math.min(minLat, lat);
                        maxLat = Math.max(maxLat, lat);
                        minLon = Math.min(minLon, lon);
                        maxLon = Math.max(maxLon, lon);
                    }
                }
            }

            if (boundsSet) {
                double latSpan = maxLat - minLat;
                double lonSpan = maxLon - minLon;
                double latPadding = Math.max(latSpan * 0.2, 0.001);
                double lonPadding = Math.max(lonSpan * 0.2, 0.001);

                BoundingBox routeBounds = new BoundingBox(
                        maxLat + latPadding, maxLon + lonPadding,
                        minLat - latPadding, minLon - lonPadding
                );

                routeMapView.post(() -> {
                    routeMapView.zoomToBoundingBox(routeBounds, false, 100);
                    routeMapView.invalidate();
                });
            }
        }

        content.addView(routeMapView);
        card.addView(content);
        return card;
    }

    private static LinearLayout createElevationProfileCard(Context context, List<GeoPoint> routePoints,
                                                           MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("Elevation Profile");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        int pointsWithElevation = 0;
        for (GeoPoint p : routePoints) {
            if (p.getAltitude() != 0.0) pointsWithElevation++;
        }

        if (pointsWithElevation < routePoints.size() / 2) {
            TextView warning = new TextView(context);
            warning.setText("⚠️ Limited elevation data. Download SRTM tiles for this region.");
            warning.setTextSize(13f);
            warning.setTextColor(Color.parseColor("#F57C00"));
            warning.setTypeface(Typeface.DEFAULT_BOLD);

            GradientDrawable warningBg = new GradientDrawable();
            warningBg.setColor(Color.parseColor("#FFF3E0"));
            warningBg.setCornerRadius(dpToPx(context, 8));
            warning.setBackground(warningBg);
            warning.setPadding(dpToPx(context, 12), dpToPx(context, 8),
                    dpToPx(context, 12), dpToPx(context, 8));

            content.addView(warning);
            card.addView(content);
            return card;
        }

        PremiumElevationGraphView graphView = new PremiumElevationGraphView(context);
        LinearLayout.LayoutParams graphParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 200));
        graphView.setLayoutParams(graphParams);
        graphView.setTouchEnabled(true);

        graphView.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });

        if (analysis.routeSegments != null && !analysis.routeSegments.isEmpty()) {
            List<PolylineResult> roadResults = convertSegmentsToPolylineResults(analysis.routeSegments);
            graphView.updateRoute(new ArrayList<>(routePoints), roadResults);
        } else {
            graphView.updateRoute(new ArrayList<>(routePoints));
        }

        content.addView(graphView);

        PremiumElevationGraphView.ElevationStats stats = graphView.getStats();
        if (stats != null) {
            addSpacing(content, context, 8);

            LinearLayout statsRow = new LinearLayout(context);
            statsRow.setOrientation(LinearLayout.HORIZONTAL);
            statsRow.setWeightSum(2f);

            LinearLayout gainLossBox = createStatBox(context, "↗ Gain / ↘ Loss",
                    String.format(Locale.US, "%.0fm / %.0fm", stats.elevationGain, stats.elevationLoss));
            statsRow.addView(gainLossBox);

            LinearLayout maxMinBox = createStatBox(context, "Max / Min",
                    String.format(Locale.US, "%.0fm / %.0fm", stats.maxElevation, stats.minElevation));
            statsRow.addView(maxMinBox);

            content.addView(statsRow);
        }

        card.addView(content);
        return card;
    }

    private static LinearLayout createStatBox(Context context, String label, String value) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dpToPx(context, 8), dpToPx(context, 8),
                dpToPx(context, 8), dpToPx(context, 8));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        box.setLayoutParams(params);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F5F5F5"));
        bg.setCornerRadius(dpToPx(context, 8));
        box.setBackground(bg);

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(11f);
        labelView.setTextColor(Color.parseColor("#666666"));
        labelView.setGravity(Gravity.CENTER);
        box.addView(labelView);

        TextView valueView = new TextView(context);
        valueView.setText(value);
        valueView.setTextSize(14f);
        valueView.setTextColor(TEXT_COLOR);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setGravity(Gravity.CENTER);
        valueView.setPadding(0, dpToPx(context, 4), 0, 0);
        box.addView(valueView);

        return box;
    }

    private static LinearLayout createElevationCard(Context context, MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("Elevation Analysis");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        // Max slope row
        LinearLayout slopeRow = new LinearLayout(context);
        slopeRow.setOrientation(LinearLayout.HORIZONTAL);
        slopeRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView slopeLabel = new TextView(context);
        slopeLabel.setText("Steepest Slope:");
        slopeLabel.setTextSize(14f);
        slopeLabel.setTextColor(Color.parseColor("#666666"));
        slopeLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView slopeValue = new TextView(context);
        slopeValue.setText(String.format(Locale.US, "%.1f%%", analysis.maxSlope));
        slopeValue.setTextSize(24f);
        slopeValue.setTypeface(Typeface.DEFAULT_BOLD);
        slopeValue.setTextColor(getSlopeColor(analysis.maxSlope));
        slopeValue.setGravity(Gravity.END);

        slopeRow.addView(slopeLabel);
        slopeRow.addView(slopeValue);
        content.addView(slopeRow);

        addSpacing(content, context, 8);

        // Assessment
        TextView assessment = new TextView(context);
        assessment.setText(analysis.getElevationAssessment());
        assessment.setTextSize(13f);
        assessment.setTextColor(Color.parseColor("#666666"));
        content.addView(assessment);

        // Steepest point map
        if (analysis.steepestPoint != null) {
            addSpacing(content, context, 12);
            addSteepestPointMap(content, context, analysis);
        }

        // Warnings
        if (analysis.analyzedForBikeType.name().contains("BIKEPACKING") && analysis.maxSlope > 8.0) {
            addSpacing(content, context, 12);
            TextView warning = createSlopeWarning(context, analysis.maxSlope);
            content.addView(warning);
        }

        card.addView(content);
        return card;
    }

    private static void addSteepestPointMap(LinearLayout parent, Context context,
                                            MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        TextView mapLabel = new TextView(context);
        mapLabel.setText("📍 Steepest Climb Location");
        mapLabel.setTextSize(13f);
        mapLabel.setTypeface(Typeface.DEFAULT_BOLD);
        mapLabel.setTextColor(TEXT_COLOR);
        parent.addView(mapLabel);

        addSpacing(parent, context, 8);

        MapView elevationMapView = new MapView(context);
        LinearLayout.LayoutParams mapParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 200));
        elevationMapView.setLayoutParams(mapParams);

        elevationMapView.setTileSource(TileSourceFactory.MAPNIK);
        elevationMapView.setMultiTouchControls(true);
        elevationMapView.setBuiltInZoomControls(true);
        elevationMapView.getController().setZoom(16.0);
        elevationMapView.getController().setCenter(analysis.steepestPoint);

        Marker steepestMarker = new Marker(elevationMapView);
        steepestMarker.setPosition(analysis.steepestPoint);
        steepestMarker.setTitle(String.format(Locale.US, "Steepest: %.1f%%", analysis.maxSlope));
        steepestMarker.setIcon(context.getResources().getDrawable(android.R.drawable.ic_dialog_alert));
        elevationMapView.getOverlays().add(steepestMarker);

        if (analysis.routeSegments != null) {
            for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : analysis.routeSegments) {
                if (segment.points == null || segment.points.isEmpty()) continue;

                for (GeoPoint point : segment.points) {
                    double distance = analysis.steepestPoint.distanceToAsDouble(point);
                    if (distance < 500) {
                        Polyline contextLine = new Polyline();
                        contextLine.setPoints(segment.points);
                        contextLine.setWidth(6.0f);
                        contextLine.setColor(Color.parseColor("#FF5722"));
                        elevationMapView.getOverlays().add(contextLine);
                        break;
                    }
                }
            }
        }

        parent.addView(elevationMapView);

        if (!analysis.steepestLocationDescription.equals("Unknown")) {
            addSpacing(parent, context, 4);
            TextView locationText = new TextView(context);
            locationText.setText("📍 " + analysis.steepestLocationDescription);
            locationText.setTextSize(12f);
            locationText.setTextColor(Color.parseColor("#666666"));
            parent.addView(locationText);
        }
    }

    private static TextView createSlopeWarning(Context context, double maxSlope) {
        TextView warning = new TextView(context);
        warning.setTextSize(13f);
        warning.setTypeface(Typeface.DEFAULT_BOLD);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 8));

        if (maxSlope > 15.0) {
            warning.setText("⚠️ EXTREME: Very steep slopes! Consider alternative route for bikepacking.");
            warning.setTextColor(Color.parseColor("#D32F2F"));
            bg.setColor(Color.parseColor("#FFEBEE"));
        } else if (maxSlope > 12.0) {
            warning.setText("⚠️ WARNING: Steep slopes may be challenging with bikepacking gear.");
            warning.setTextColor(Color.parseColor("#F57C00"));
            bg.setColor(Color.parseColor("#FFF3E0"));
        } else {
            warning.setText("ℹ️ NOTE: Moderate slopes - manageable with proper gearing.");
            warning.setTextColor(TEXT_COLOR);
            bg.setColor(Color.parseColor("#E8F5E9"));
        }

        warning.setBackground(bg);
        warning.setPadding(dpToPx(context, 12), dpToPx(context, 8),
                dpToPx(context, 12), dpToPx(context, 8));

        return warning;
    }

    private static LinearLayout createAssessmentCard(Context context, MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("✅ Route Assessment");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        TextView assessmentText = new TextView(context);
        assessmentText.setText(analysis.getQualityAssessment());
        assessmentText.setTextSize(15f);
        assessmentText.setLineSpacing(dpToPx(context, 4), 1.2f);

        if (analysis.greenPercentage >= 60) {
            assessmentText.setTextColor(Color.parseColor("#2E7D32"));
        } else if (analysis.greenPercentage + analysis.yellowPercentage >= 70) {
            assessmentText.setTextColor(Color.parseColor("#F57C00"));
        } else {
            assessmentText.setTextColor(Color.parseColor("#C62828"));
        }

        content.addView(assessmentText);
        card.addView(content);
        return card;
    }

    private static void addActionButtons(LinearLayout container, Context context,
                                         MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        LinearLayout buttonRow = new LinearLayout(context);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setWeightSum(2f);

        Button shareButton = createModernButton(context, "Share Analysis", true);
        shareButton.setOnClickListener(v -> shareAnalysis(context, analysis));
        shareButton.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button exportButton = createModernButton(context, "Export Report", false);
        exportButton.setOnClickListener(v -> {
            android.widget.Toast.makeText(context, "Export feature coming soon!",
                    android.widget.Toast.LENGTH_SHORT).show();
        });
        exportButton.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams marginParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        marginParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        shareButton.setLayoutParams(marginParams);

        LinearLayout.LayoutParams marginParams2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        marginParams2.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        exportButton.setLayoutParams(marginParams2);

        buttonRow.addView(shareButton);
        buttonRow.addView(exportButton);

        LinearLayout.LayoutParams buttonRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonRow.setLayoutParams(buttonRowParams);

        container.addView(buttonRow);
    }

    private static void addMetricRow(Context context, LinearLayout parent,
                                     String label, String value, int valueColor) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView labelView = new TextView(context);
        labelView.setText(label + ":");
        labelView.setTextSize(14f);
        labelView.setTextColor(Color.parseColor("#666666"));
        labelView.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueView = new TextView(context);
        valueView.setText(value);
        valueView.setTextSize(16f);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(valueColor);
        valueView.setGravity(Gravity.END);

        row.addView(labelView);
        row.addView(valueView);
        parent.addView(row);
    }

    private static void showSegmentDetails(Context context, MemoryOptimizedGpxEvaluator.RouteSegmentResult segment) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(context);
        builder.setTitle("Segment Details");

        StringBuilder details = new StringBuilder();
        details.append("Quality: ").append(segment.qualityDescription).append("\n");
        details.append("Score: ").append(segment.qualityScore).append("\n");
        details.append("Distance: ").append(String.format(Locale.US, "%.0fm", segment.distance)).append("\n");
        details.append("Surface: ").append(segment.surfaceType).append("\n");
        if (segment.slope >= 0) {
            details.append("Max Slope: ").append(String.format(Locale.US, "%.1f%%", segment.slope));
        }

        builder.setMessage(details.toString());
        builder.setPositiveButton("OK", null);
        builder.show();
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

    private static List<PolylineResult> convertSegmentsToPolylineResults(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> segments) {
        List<PolylineResult> results = new ArrayList<>();

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : segments) {
            if (segment.points != null && !segment.points.isEmpty()) {
                Map<String, String> tags = new HashMap<>();
                tags.put("surface", segment.surfaceType);

                PolylineResult polyline = new PolylineResult(
                        segment.points,
                        segment.qualityScore,
                        tags
                );

                if (segment.slope >= 0) {
                    polyline.setMaxSlope(segment.slope);
                }

                results.add(polyline);
            }
        }

        return results;
    }

    private static void resumeMapViews(ViewGroup container) {
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child instanceof MapView) {
                ((MapView) child).onResume();
            } else if (child instanceof ViewGroup) {
                resumeMapViews((ViewGroup) child);
            }
        }
    }

    private static void pauseMapViews(ViewGroup container) {
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child instanceof MapView) {
                ((MapView) child).onPause();
            } else if (child instanceof ViewGroup) {
                pauseMapViews((ViewGroup) child);
            }
        }
    }

    private static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(CARD_BG);
        background.setCornerRadius(dpToPx(context, 16));
        background.setStroke(dpToPx(context, 1), Color.parseColor("#E0E0E0"));
        card.setBackground(background);

        return card;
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

    private static int getCoverageColor(double coverage) {
        if (coverage >= 80) return Color.parseColor("#4CAF50");
        else if (coverage >= 60) return Color.parseColor("#8BC34A");
        else if (coverage >= 40) return Color.parseColor("#FF9800");
        else return Color.parseColor("#F44336");
    }

    private static int getSlopeColor(double slope) {
        if (slope > 15.0) return Color.parseColor("#D32F2F");
        else if (slope > 12.0) return Color.parseColor("#F57C00");
        else if (slope > 8.0) return Color.parseColor("#FFA000");
        else if (slope > 5.0) return Color.parseColor("#1976D2");
        else return Color.parseColor("#4CAF50");
    }
}