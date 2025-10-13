package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import be.kuleuven.gt.grvlfinder.bike_type.BikeType;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PremiumElevationGraphView;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builder class for creating GPX analysis cards
 */
public class GpxAnalysisCardBuilder {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;
    private static final int GREEN_COLOR = Color.parseColor("#228B22");
    private static final int YELLOW_COLOR = Color.parseColor("#FFA500");
    private static final int RED_COLOR = Color.parseColor("#DC143C");

    public static void buildMetricsCard(Context context, LinearLayout container,
                                        MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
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

        addMetricRow(context, content, "Total Distance",
                String.format(Locale.US, "%.2f km", analysis.totalDistance), TEXT_COLOR);

        addSpacing(content, context, 8);

        addMetricRow(context, content, "Data Coverage",
                String.format(Locale.US, "%.1f%%", analysis.dataCoveragePercentage),
                getCoverageColor(analysis.dataCoveragePercentage));

        card.addView(content);
        container.addView(card);
    }

    public static void buildQualityBreakdownCard(Context context, LinearLayout container,
                                                 MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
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

        addQualitySegment(context, content, "Excellent Roads",
                analysis.greenDistance, analysis.greenPercentage,
                GREEN_COLOR, "Perfect for " + analysis.analyzedForBikeType.getDisplayName());

        addSpacing(content, context, 8);

        addQualitySegment(context, content, "Decent Roads",
                analysis.yellowDistance, analysis.yellowPercentage,
                YELLOW_COLOR, "Acceptable quality");

        addSpacing(content, context, 8);

        addQualitySegment(context, content, "Not Suitable",
                analysis.redDistance, analysis.redPercentage,
                RED_COLOR, "Poor surface quality");

        addSpacing(content, context, 8);

        // ⭐ ADD ASPHALT SECTION FOR GRAVEL BIKES ⭐
        if (analysis.asphaltDistance > 0) {
            addQualitySegment(context, content, "Asphalt Roads",
                    analysis.asphaltDistance, analysis.asphaltPercentage,
                    Color.parseColor("#757575"), "Paved roads (not ideal for gravel)");

            addSpacing(content, context, 8);
        }

        // ⭐ CHANGED COLOR TO BLUE ⭐
        addQualitySegment(context, content, "No Road Match",
                analysis.unknownDistance, analysis.unknownPercentage,
                Color.parseColor("#2196F3"), "No surface data available");

        card.addView(content);
        container.addView(card);
    }

    public static MapView buildRouteMapCard(Context context, LinearLayout container,
                                            MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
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

        // ⭐ CHECK IF WE'RE ANALYZING FOR GRAVEL ⭐
        boolean isGravelBike = analysis.analyzedForBikeType == BikeType.GRAVEL_BIKE ||
                analysis.analyzedForBikeType == BikeType.GRAVEL_BIKEPACKING;

        if (analysis.routeSegments != null && !analysis.routeSegments.isEmpty()) {
            double minLat = Double.MAX_VALUE, maxLat = Double.MIN_VALUE;
            double minLon = Double.MAX_VALUE, maxLon = Double.MIN_VALUE;
            boolean boundsSet = false;

            for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : analysis.routeSegments) {
                if (segment.points == null || segment.points.isEmpty()) continue;

                Polyline segmentLine = new Polyline();
                segmentLine.setPoints(segment.points);
                segmentLine.setWidth(8.0f);

                // ⭐ UPDATED COLOR LOGIC WITH ASPHALT AND BLUE UNKNOWN ⭐
                int segmentColor;
                if (segment.qualityScore >= 20) {
                    segmentColor = Color.parseColor("#DD228B22"); // Green
                } else if (segment.qualityScore >= 10) {
                    segmentColor = Color.parseColor("#DDFFA500"); // Yellow
                } else if (segment.qualityScore >= 0) {
                    // Check if it's asphalt when analyzing for gravel
                    if (isGravelBike && isAsphaltSurface(segment.surfaceType)) {
                        segmentColor = Color.parseColor("#CC757575"); // Gray for asphalt
                    } else {
                        segmentColor = Color.parseColor("#CCDC143C"); // Red
                    }
                } else {
                    segmentColor = Color.parseColor("#CC2196F3"); // ⭐ BLUE for unknown
                }

                segmentLine.setColor(segmentColor);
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
        container.addView(card);

        return routeMapView;
    }

    private static boolean isAsphaltSurface(String surface) {
        if (surface == null) return false;

        String surfaceLower = surface.toLowerCase();
        return surfaceLower.equals("asphalt") ||
                surfaceLower.equals("paved") ||
                surfaceLower.equals("concrete") ||
                surfaceLower.equals("concrete:plates") ||
                surfaceLower.equals("paving_stones");
    }

    // In GpxAnalysisCardBuilder.java - Update the buildElevationCard method

    public static MapView buildElevationCard(Context context, LinearLayout container,
                                             MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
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

        TextView assessment = new TextView(context);
        assessment.setText(analysis.getElevationAssessment());
        assessment.setTextSize(13f);
        assessment.setTextColor(Color.parseColor("#666666"));
        content.addView(assessment);

        MapView elevationMapView = null;

        if (analysis.routeSegments != null && !analysis.routeSegments.isEmpty()) {
            // Reconstruct full route from segments
            List<GeoPoint> fullRoute = new ArrayList<>();
            for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : analysis.routeSegments) {
                if (segment.points != null && !segment.points.isEmpty()) {
                    fullRoute.addAll(segment.points);
                }
            }

            if (!fullRoute.isEmpty()) {
                addSpacing(content, context, 12);

                PremiumElevationGraphView graphView = new PremiumElevationGraphView(context);
                LinearLayout.LayoutParams graphParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 200));
                graphView.setLayoutParams(graphParams);
                graphView.setTouchEnabled(true);

                // Convert RouteSegmentResults to PolylineResults for quality coloring
                List<PolylineResult> polylineResults = convertToPolylineResults(analysis.routeSegments);

                // Update with BOTH route points AND quality data
                graphView.updateRoute(fullRoute, polylineResults);

                content.addView(graphView);

                addSpacing(content, context, 8);

                PremiumElevationGraphView.ElevationStats stats = graphView.getStats();
                if (stats != null) {
                    LinearLayout statsRow = new LinearLayout(context);
                    statsRow.setOrientation(LinearLayout.HORIZONTAL);
                    statsRow.setWeightSum(2f);

                    // Gain/Loss box
                    LinearLayout gainLossBox = createStatBox(context, "↗ Gain / ↘ Loss",
                            String.format(Locale.US, "%.0fm / %.0fm", stats.elevationGain, stats.elevationLoss));
                    statsRow.addView(gainLossBox);

                    // Max/Min box
                    LinearLayout maxMinBox = createStatBox(context, "Max / Min",
                            String.format(Locale.US, "%.0fm / %.0fm", stats.maxElevation, stats.minElevation));
                    statsRow.addView(maxMinBox);

                    content.addView(statsRow);
                }
            }
        }

        if (analysis.steepestPoint != null) {
            addSpacing(content, context, 12);
            elevationMapView = addSteepestPointMap(content, context, analysis);
        }

        if (analysis.analyzedForBikeType.name().contains("BIKEPACKING") && analysis.maxSlope > 8.0) {
            addSpacing(content, context, 12);
            TextView warning = createSlopeWarning(context, analysis.maxSlope);
            content.addView(warning);
        }

        card.addView(content);
        container.addView(card);

        return elevationMapView;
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

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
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

    public static void buildAssessmentCard(Context context, LinearLayout container,
                                           MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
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
        container.addView(card);
    }

    // Helper methods
    private static void addQualitySegment(Context context, LinearLayout parent,
                                          String label, double distance, double percentage,
                                          int color, String description) {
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

        FrameLayout progressContainer = new FrameLayout(context);
        LinearLayout.LayoutParams containerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 32));
        containerParams.topMargin = dpToPx(context, 6);
        progressContainer.setLayoutParams(containerParams);

        LinearLayout barBg = new LinearLayout(context);
        barBg.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams barBgParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 32));
        barBg.setLayoutParams(barBgParams);

        GradientDrawable barBgDrawable = new GradientDrawable();
        barBgDrawable.setCornerRadius(dpToPx(context, 8));
        barBgDrawable.setColor(Color.parseColor("#E0E0E0"));
        barBg.setBackground(barBgDrawable);

        View filledBar = new View(context);
        GradientDrawable filledDrawable = new GradientDrawable();
        filledDrawable.setCornerRadius(dpToPx(context, 8));
        filledDrawable.setColor(color);
        filledBar.setBackground(filledDrawable);

        LinearLayout.LayoutParams fillParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, (float) percentage / 100f);
        filledBar.setLayoutParams(fillParams);

        View emptyBar = new View(context);
        LinearLayout.LayoutParams emptyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, (float) (100 - percentage) / 100f);
        emptyBar.setLayoutParams(emptyParams);

        barBg.addView(filledBar);
        barBg.addView(emptyBar);

        TextView percentageText = new TextView(context);
        percentageText.setText(String.format(Locale.US, "%.1f%%", percentage));
        percentageText.setTextSize(13f);
        percentageText.setTypeface(Typeface.DEFAULT_BOLD);
        percentageText.setTextColor(percentage > 30 ? Color.WHITE : color);
        percentageText.setGravity(Gravity.CENTER);
        percentageText.setShadowLayer(2, 0, 0, Color.parseColor("#80000000"));

        FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        percentageText.setLayoutParams(textParams);

        progressContainer.addView(barBg);
        progressContainer.addView(percentageText);
        parent.addView(progressContainer);

        TextView descView = new TextView(context);
        descView.setText(description);
        descView.setTextSize(12f);
        descView.setTextColor(Color.parseColor("#666666"));
        descView.setPadding(0, dpToPx(context, 4), 0, 0);
        parent.addView(descView);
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

    private static MapView addSteepestPointMap(LinearLayout parent, Context context,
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

        return elevationMapView;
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

    /**
     * Convert RouteSegmentResults to PolylineResults for elevation graph quality coloring
     */
    private static List<PolylineResult> convertToPolylineResults(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> segments) {
        List<PolylineResult> results = new ArrayList<>();

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : segments) {
            if (segment.points != null && !segment.points.isEmpty()) {
                // Create minimal tags map with surface info
                Map<String, String> tags = new HashMap<>();
                tags.put("surface", segment.surfaceType);

                // Create PolylineResult with segment's quality score
                PolylineResult polyline = new PolylineResult(
                        segment.points,
                        segment.qualityScore,
                        tags
                );

                results.add(polyline);
            }
        }

        return results;
    }

    // Public method for other builders to create cards
    public static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(CARD_BG);
        background.setCornerRadius(dpToPx(context, 16));
        background.setStroke(dpToPx(context, 1), Color.parseColor("#E0E0E0"));
        card.setBackground(background);

        return card;
    }
}