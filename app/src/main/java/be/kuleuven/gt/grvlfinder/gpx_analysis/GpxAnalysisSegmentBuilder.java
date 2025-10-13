package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.RotateAnimation;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.bike_type.BikeType;

/**
 * Builder for segment details section with intelligent filtering
 */
public class GpxAnalysisSegmentBuilder {

    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int RED_COLOR = Color.parseColor("#DC143C");
    private static final int YELLOW_COLOR = Color.parseColor("#FFA500");
    private static final int GREEN_COLOR = Color.parseColor("#228B22");

    public static List<MapView> buildSegmentDetailsSection(
            Context context, LinearLayout container,
            MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {

        List<MapView> mapViews = new ArrayList<>();

        // Filter segments based on bike type
        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematicSegments =
                filterProblematicSegments(analysis.routeSegments, analysis.analyzedForBikeType);

        if (problematicSegments.isEmpty()) {
            // Show success message
            LinearLayout successCard = GpxAnalysisCardBuilder.createCard(context);
            LinearLayout content = new LinearLayout(context);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                    dpToPx(context, 16), dpToPx(context, 16));

            TextView successIcon = new TextView(context);
            successIcon.setText("✅");
            successIcon.setTextSize(48f);
            successIcon.setGravity(Gravity.CENTER);
            content.addView(successIcon);

            TextView successText = new TextView(context);
            successText.setText("Excellent Route!\n\nNo problematic segments found for " +
                    analysis.analyzedForBikeType.getDisplayName());
            successText.setTextSize(16f);
            successText.setTextColor(TEXT_COLOR);
            successText.setGravity(Gravity.CENTER);
            successText.setPadding(0, dpToPx(context, 8), 0, 0);
            content.addView(successText);

            successCard.addView(content);
            container.addView(successCard);
            return mapViews;
        }

        // Group by severity
        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> redSegments = new ArrayList<>();
        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> yellowSegments = new ArrayList<>();

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : problematicSegments) {
            if (segment.qualityScore < 10) {
                redSegments.add(segment);
            } else if (segment.qualityScore < 20) {
                yellowSegments.add(segment);
            }
        }

        // Section header
        LinearLayout sectionHeader = new LinearLayout(context);
        sectionHeader.setOrientation(LinearLayout.VERTICAL);
        sectionHeader.setPadding(0, dpToPx(context, 8), 0, dpToPx(context, 8));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("⚠️ Problematic Segments");
        sectionTitle.setTextSize(18f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        sectionHeader.addView(sectionTitle);

        TextView sectionSubtitle = new TextView(context);
        sectionSubtitle.setText(getFilterExplanation(analysis.analyzedForBikeType));
        sectionSubtitle.setTextSize(12f);
        sectionSubtitle.setTextColor(Color.parseColor("#666666"));
        sectionSubtitle.setPadding(0, dpToPx(context, 4), 0, 0);
        sectionHeader.addView(sectionSubtitle);

        container.addView(sectionHeader);
        addSpacing(container, context, 12);

        // Red segments
        if (!redSegments.isEmpty()) {
            LinearLayout redSection = createSegmentSection(
                    context, "🔴 Critical Issues", redSegments, RED_COLOR, analysis);
            container.addView(redSection);
            addSpacing(container, context, 12);

            mapViews.addAll(extractMapViews(redSection));
        }

        // Yellow segments
        if (!yellowSegments.isEmpty()) {
            LinearLayout yellowSection = createSegmentSection(
                    context, "🟡 Moderate Issues", yellowSegments, YELLOW_COLOR, analysis);
            container.addView(yellowSection);
            addSpacing(container, context, 12);

            mapViews.addAll(extractMapViews(yellowSection));
        }

        return mapViews;
    }

    private static LinearLayout createSegmentSection(
            Context context, String title,
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> segments,
            int accentColor,
            MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {

        LinearLayout section = new LinearLayout(context);
        section.setOrientation(LinearLayout.VERTICAL);

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText(title + " (" + segments.size() + ")");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(accentColor);
        sectionTitle.setPadding(dpToPx(context, 8), 0, 0, dpToPx(context, 8));
        section.addView(sectionTitle);

        for (int i = 0; i < segments.size(); i++) {
            MemoryOptimizedGpxEvaluator.RouteSegmentResult segment = segments.get(i);
            String roadName = getRoadNameForSegment(segment);

            View segmentCard = createSegmentCard(context, segment, roadName, accentColor);
            section.addView(segmentCard);

            if (i < segments.size() - 1) {
                addSpacing(section, context, 8);
            }
        }

        return section;
    }

    private static View createSegmentCard(Context context,
                                          MemoryOptimizedGpxEvaluator.RouteSegmentResult segment,
                                          String roadName, int accentColor) {
        View cardView = LayoutInflater.from(context).inflate(
                R.layout.item_segment_card, null, false);

        LinearLayout segmentCard = cardView.findViewById(R.id.segmentCard);
        LinearLayout segmentHeader = cardView.findViewById(R.id.segmentHeader);
        LinearLayout segmentDetails = cardView.findViewById(R.id.segmentDetails);
        ImageView arrowIcon = cardView.findViewById(R.id.arrowIcon);
        TextView segmentTitle = cardView.findViewById(R.id.segmentTitle);
        TextView segmentInfo = cardView.findViewById(R.id.segmentInfo);
        TextView segmentBadge = cardView.findViewById(R.id.segmentBadge);

        // Set initial state
        segmentCard.setTag("collapsed");

        // Configure header
        arrowIcon.setColorFilter(accentColor);
        segmentTitle.setText(roadName);
        segmentInfo.setText(String.format(Locale.US, "%.0fm • %s",
                segment.distance, segment.surfaceType));

        segmentBadge.setText("Score: " + segment.qualityScore);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dpToPx(context, 12));
        badgeBg.setColor(accentColor);
        segmentBadge.setBackground(badgeBg);

        // Click handler for expand/collapse
        segmentHeader.setOnClickListener(v -> {
            boolean isCollapsed = "collapsed".equals(segmentCard.getTag());

            if (isCollapsed) {
                segmentDetails.setVisibility(View.VISIBLE);
                segmentCard.setTag("expanded");
                rotateArrow(arrowIcon, 0, 180);

                // Lazy load details
                buildSegmentDetails(context, segmentDetails, segment, accentColor);
            } else {
                segmentDetails.setVisibility(View.GONE);
                segmentCard.setTag("collapsed");
                rotateArrow(arrowIcon, 180, 0);
            }
        });

        return cardView;
    }

    // In GpxAnalysisSegmentBuilder.java

    private static void buildSegmentDetails(Context context, LinearLayout detailsContainer,
                                            MemoryOptimizedGpxEvaluator.RouteSegmentResult segment,
                                            int accentColor) {
        // FIXED: Check if already built by looking for specific child views
        if (detailsContainer.findViewById(R.id.elevationGraphContainer) != null) {
            View elevContainer = detailsContainer.findViewById(R.id.elevationGraphContainer);
            if (elevContainer != null && elevContainer.getVisibility() == View.VISIBLE) {
                return; // Already built
            }
        }

        // Get references to containers from XML
        LinearLayout elevationGraphContainer = detailsContainer.findViewById(R.id.elevationGraphContainer);
        LinearLayout slopeInfoContainer = detailsContainer.findViewById(R.id.slopeInfoContainer);
        LinearLayout mapPlaceholder = detailsContainer.findViewById(R.id.mapPlaceholder);
        LinearLayout surfaceInfoContainer = detailsContainer.findViewById(R.id.surfaceInfoContainer);

        // CRITICAL: Clear existing content first
        if (elevationGraphContainer != null) {
            // Don't clear elevationGraphContainer itself - it contains the graph view
            LinearLayout statsContainer = detailsContainer.findViewById(R.id.elevationStatsContainer);
            if (statsContainer != null) {
                statsContainer.removeAllViews();
            }
        }
        if (slopeInfoContainer != null) slopeInfoContainer.removeAllViews();
        if (mapPlaceholder != null) mapPlaceholder.removeAllViews();
        if (surfaceInfoContainer != null) surfaceInfoContainer.removeAllViews();

        // Elevation graph
        if (segment.points != null && !segment.points.isEmpty() && hasElevationData(segment.points)) {
            if (elevationGraphContainer != null) {
                elevationGraphContainer.setVisibility(View.VISIBLE);

                PremiumElevationGraphView elevationGraph = detailsContainer.findViewById(R.id.elevationGraph);
                if (elevationGraph != null) {
                    elevationGraph.setTouchEnabled(false);
                    elevationGraph.updateRoute(segment.points);

                    // Elevation stats
                    LinearLayout elevationStatsContainer = detailsContainer.findViewById(R.id.elevationStatsContainer);
                    PremiumElevationGraphView.ElevationStats stats = elevationGraph.getStats();
                    if (stats != null && elevationStatsContainer != null) {
                        // Clear and add new stats
                        elevationStatsContainer.removeAllViews();

                        LinearLayout gainLossBox = createStatBox(context, "↗ Gain / ↘ Loss",
                                String.format(Locale.US, "%.0fm / %.0fm", stats.elevationGain, stats.elevationLoss));
                        elevationStatsContainer.addView(gainLossBox);

                        LinearLayout rangeBox = createStatBox(context, "Range",
                                String.format(Locale.US, "%.0fm", stats.maxElevation - stats.minElevation));
                        elevationStatsContainer.addView(rangeBox);
                    }
                }
            }
        } else {
            // Hide elevation container if no data
            if (elevationGraphContainer != null) {
                elevationGraphContainer.setVisibility(View.GONE);
            }
        }

        // Slope information
        if (segment.points != null && segment.points.size() >= 2) {
            double[] slopeData = calculateSegmentSlopes(segment.points);
            double avgSlope = slopeData[0];
            double maxSlope = slopeData[1];

            if (maxSlope > 0 && slopeInfoContainer != null) {
                slopeInfoContainer.setVisibility(View.VISIBLE);
                slopeInfoContainer.removeAllViews();
                LinearLayout slopeInfo = createEnhancedSlopeInfo(context, avgSlope, maxSlope);
                slopeInfoContainer.addView(slopeInfo);
            } else if (slopeInfoContainer != null) {
                slopeInfoContainer.setVisibility(View.GONE);
            }
        }

        // Map - ALWAYS create it
        if (segment.points != null && !segment.points.isEmpty() && mapPlaceholder != null) {
            mapPlaceholder.removeAllViews(); // Clear first
            MapView segmentMap = createSegmentMap(context, segment, accentColor);
            mapPlaceholder.addView(segmentMap);
            segmentMap.onResume();

            addSpacing(mapPlaceholder, context, 12);
        }

        // Surface and distance info - ALWAYS show
        if (surfaceInfoContainer != null) {
            surfaceInfoContainer.removeAllViews(); // Clear first

            surfaceInfoContainer.addView(createDetailRow(context, "Surface", segment.surfaceType));
            addSpacing(surfaceInfoContainer, context, 8);
            surfaceInfoContainer.addView(createDetailRow(context, "Distance",
                    String.format(Locale.US, "%.0fm (%.2fkm)", segment.distance, segment.distance / 1000.0)));
        }

        Log.d("SegmentBuilder", "Built segment details - elevation: " +
                (elevationGraphContainer != null && elevationGraphContainer.getVisibility() == View.VISIBLE) +
                ", slope: " + (slopeInfoContainer != null && slopeInfoContainer.getVisibility() == View.VISIBLE) +
                ", map: " + (mapPlaceholder != null && mapPlaceholder.getChildCount() > 0) +
                ", surface: " + (surfaceInfoContainer != null && surfaceInfoContainer.getChildCount() > 0));
    }

    // Helper methods
    private static List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> filterProblematicSegments(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> allSegments, BikeType bikeType) {

        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematic = new ArrayList<>();

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : allSegments) {
            if (isProblematicForBikeType(segment, bikeType)) {
                problematic.add(segment);
            }
        }

        return mergeConsecutiveSegments(problematic);
    }

    private static List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> mergeConsecutiveSegments(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> segments) {

        if (segments.isEmpty()) return segments;

        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> merged = new ArrayList<>();

        MemoryOptimizedGpxEvaluator.RouteSegmentResult current = segments.get(0);
        List<GeoPoint> currentPoints = new ArrayList<>(current.points);
        double currentDistance = current.distance;

        for (int i = 1; i < segments.size(); i++) {
            MemoryOptimizedGpxEvaluator.RouteSegmentResult next = segments.get(i);

            boolean sameSurface = current.surfaceType.equals(next.surfaceType);
            boolean similarScore = Math.abs(current.qualityScore - next.qualityScore) <= 5;
            boolean consecutive = isConsecutive(currentPoints, next.points);

            if (sameSurface && similarScore && consecutive) {
                currentPoints.addAll(next.points);
                currentDistance += next.distance;
            } else {
                MemoryOptimizedGpxEvaluator.RouteSegmentResult mergedSegment =
                        new MemoryOptimizedGpxEvaluator.RouteSegmentResult(currentPoints, current.qualityScore);
                mergedSegment.distance = currentDistance;
                mergedSegment.surfaceType = current.surfaceType;
                mergedSegment.qualityDescription = current.qualityDescription;
                merged.add(mergedSegment);

                current = next;
                currentPoints = new ArrayList<>(next.points);
                currentDistance = next.distance;
            }
        }

        MemoryOptimizedGpxEvaluator.RouteSegmentResult mergedSegment =
                new MemoryOptimizedGpxEvaluator.RouteSegmentResult(currentPoints, current.qualityScore);
        mergedSegment.distance = currentDistance;
        mergedSegment.surfaceType = current.surfaceType;
        mergedSegment.qualityDescription = current.qualityDescription;
        merged.add(mergedSegment);

        return merged;
    }

    private static boolean isConsecutive(List<GeoPoint> points1, List<GeoPoint> points2) {
        if (points1.isEmpty() || points2.isEmpty()) return false;

        GeoPoint end1 = points1.get(points1.size() - 1);
        GeoPoint start2 = points2.get(0);

        return end1.distanceToAsDouble(start2) < 50.0;
    }

    private static boolean isProblematicForBikeType(
            MemoryOptimizedGpxEvaluator.RouteSegmentResult segment, BikeType bikeType) {

        if (segment.qualityScore < 0) return false;

        String surface = segment.surfaceType.toLowerCase();
        boolean isPaved = surface.contains("asphalt") || surface.contains("paved") ||
                surface.contains("concrete") || surface.contains("paving_stones");
        boolean isUnpaved = surface.contains("gravel") || surface.contains("dirt") ||
                surface.contains("ground") || surface.contains("unpaved");
        boolean isUnknown = surface.equals("unknown") || (!isPaved && !isUnpaved);

        double maxSlope = calculateMaxSlopeForSegment(segment.points);

        switch (bikeType) {
            case RACE_ROAD:
            case RACE_BIKEPACKING:
                return (isUnpaved || isUnknown) && segment.qualityScore < 20;

            case GRAVEL_BIKE:
            case GRAVEL_BIKEPACKING:
                if (isPaved) {
                    return maxSlope > 12.0;
                } else {
                    return ((isUnpaved || isUnknown) && segment.qualityScore < 20) ||
                            (segment.qualityScore < 10);
                }

            case CUSTOM:
                return segment.qualityScore < 20;

            default:
                return segment.qualityScore < 20;
        }
    }

    private static double calculateMaxSlopeForSegment(List<GeoPoint> points) {
        // ✅ Use centralized method
        double[] slopes = SlopeUtils.calculateSlopes(points);
        return slopes[1]; // maxSlope is at index 1
    }

    private static String getFilterExplanation(BikeType bikeType) {
        switch (bikeType) {
            case RACE_ROAD:
            case RACE_BIKEPACKING:
                return "Showing unpaved sections that may slow you down";
            case GRAVEL_BIKE:
            case GRAVEL_BIKEPACKING:
                return "Showing poor quality gravel/dirt and very steep paved sections (>12%)";
            case CUSTOM:
                return "Showing all non-excellent segments";
            default:
                return "Showing segments requiring attention";
        }
    }

    private static String getRoadNameForSegment(MemoryOptimizedGpxEvaluator.RouteSegmentResult segment) {
        String surfaceName = formatSurfaceName(segment.surfaceType);

        if (segment.distance >= 1000) {
            return String.format(Locale.US, "%s (%.1f km)", surfaceName, segment.distance / 1000.0);
        } else {
            return String.format(Locale.US, "%s (%.0f m)", surfaceName, segment.distance);
        }
    }

    private static String formatSurfaceName(String surface) {
        if (surface == null || surface.equals("unknown")) return "Unknown Road";

        surface = surface.toLowerCase();

        if (surface.contains("asphalt") || surface.equals("paved")) return "Paved Road";
        else if (surface.contains("concrete")) return "Concrete Road";
        else if (surface.contains("gravel")) return "Gravel Road";
        else if (surface.contains("compacted")) return "Compacted Road";
        else if (surface.contains("dirt") || surface.contains("ground")) return "Dirt Road";
        else if (surface.contains("unpaved")) return "Unpaved Road";
        else return surface.substring(0, 1).toUpperCase() + surface.substring(1) + " Road";
    }

    private static boolean hasElevationData(List<GeoPoint> points) {
        if (points == null || points.isEmpty()) return false;

        int nonZeroCount = 0;
        for (GeoPoint p : points) {
            if (p.getAltitude() != 0.0) {
                nonZeroCount++;
            }
        }

        return nonZeroCount > points.size() / 2;
    }

    private static double[] calculateSegmentSlopes(List<GeoPoint> points) {
        return SlopeUtils.calculateSlopes(points);
    }

    private static LinearLayout createEnhancedSlopeInfo(Context context, double avgSlope, double maxSlope) {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);

        TextView slopeTitle = new TextView(context);
        slopeTitle.setText("📐 Slope Analysis");
        slopeTitle.setTextSize(14f);
        slopeTitle.setTypeface(Typeface.DEFAULT_BOLD);
        slopeTitle.setTextColor(TEXT_COLOR);
        container.addView(slopeTitle);

        addSpacing(container, context, 8);

        // Average slope
        LinearLayout avgRow = new LinearLayout(context);
        avgRow.setOrientation(LinearLayout.HORIZONTAL);
        avgRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView avgLabel = new TextView(context);
        avgLabel.setText("Average Slope:");
        avgLabel.setTextSize(14f);
        avgLabel.setTextColor(Color.parseColor("#666666"));
        avgLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView avgValue = new TextView(context);
        avgValue.setText(String.format(Locale.US, "%.1f%%", avgSlope));
        avgValue.setTextSize(16f);
        avgValue.setTypeface(Typeface.DEFAULT_BOLD);
        avgValue.setTextColor(getSlopeColor(avgSlope));
        avgValue.setGravity(Gravity.END);

        avgRow.addView(avgLabel);
        avgRow.addView(avgValue);
        container.addView(avgRow);

        addSpacing(container, context, 6);

        // Max slope
        LinearLayout maxRow = new LinearLayout(context);
        maxRow.setOrientation(LinearLayout.HORIZONTAL);
        maxRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView maxLabel = new TextView(context);
        maxLabel.setText("Steepest Slope:");
        maxLabel.setTextSize(14f);
        maxLabel.setTextColor(Color.parseColor("#666666"));
        maxLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView maxValue = new TextView(context);
        maxValue.setText(String.format(Locale.US, "%.1f%%", maxSlope));
        maxValue.setTextSize(16f);
        maxValue.setTypeface(Typeface.DEFAULT_BOLD);
        maxValue.setTextColor(getSlopeColor(maxSlope));
        maxValue.setGravity(Gravity.END);

        maxRow.addView(maxLabel);
        maxRow.addView(maxValue);
        container.addView(maxRow);

        // Warning for steep slopes
        if (maxSlope > 12.0) {
            addSpacing(container, context, 8);

            LinearLayout warningBox = new LinearLayout(context);
            warningBox.setOrientation(LinearLayout.VERTICAL);
            warningBox.setPadding(dpToPx(context, 12), dpToPx(context, 8),
                    dpToPx(context, 12), dpToPx(context, 8));

            GradientDrawable warningBg = new GradientDrawable();
            warningBg.setColor(Color.parseColor("#FFEBEE"));
            warningBg.setCornerRadius(dpToPx(context, 8));
            warningBox.setBackground(warningBg);

            TextView warning = new TextView(context);
            warning.setText("⚠️ Very steep - may be challenging");
            warning.setTextSize(12f);
            warning.setTextColor(Color.parseColor("#D32F2F"));
            warning.setTypeface(Typeface.DEFAULT_BOLD);
            warningBox.addView(warning);

            container.addView(warningBox);
        }

        return container;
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

    private static MapView createSegmentMap(Context context,
                                            MemoryOptimizedGpxEvaluator.RouteSegmentResult segment,
                                            int lineColor) {
        MapView mapView = new MapView(context);
        LinearLayout.LayoutParams mapParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 200));
        mapView.setLayoutParams(mapParams);

        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.setBuiltInZoomControls(false);

        if (segment.points != null && !segment.points.isEmpty()) {
            Polyline segmentLine = new Polyline();
            segmentLine.setPoints(segment.points);
            segmentLine.setWidth(10.0f);
            segmentLine.setColor(lineColor);
            mapView.getOverlays().add(segmentLine);

            Marker startMarker = new Marker(mapView);
            startMarker.setPosition(segment.points.get(0));
            startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            startMarker.setTitle("Start");
            startMarker.setIcon(context.getResources().getDrawable(android.R.drawable.ic_menu_mylocation));
            mapView.getOverlays().add(startMarker);

            Marker endMarker = new Marker(mapView);
            endMarker.setPosition(segment.points.get(segment.points.size() - 1));
            endMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            endMarker.setTitle("End");
            endMarker.setIcon(context.getResources().getDrawable(android.R.drawable.ic_menu_compass));
            mapView.getOverlays().add(endMarker);

            double minLat = Double.MAX_VALUE, maxLat = Double.MIN_VALUE;
            double minLon = Double.MAX_VALUE, maxLon = Double.MIN_VALUE;

            for (GeoPoint point : segment.points) {
                minLat = Math.min(minLat, point.getLatitude());
                maxLat = Math.max(maxLat, point.getLatitude());
                minLon = Math.min(minLon, point.getLongitude());
                maxLon = Math.max(maxLon, point.getLongitude());
            }

            double latPadding = (maxLat - minLat) * 0.2;
            double lonPadding = (maxLon - minLon) * 0.2;

            BoundingBox bbox = new BoundingBox(
                    maxLat + latPadding, maxLon + lonPadding,
                    minLat - latPadding, minLon - lonPadding
            );

            mapView.post(() -> {
                mapView.zoomToBoundingBox(bbox, false, 100);
                mapView.invalidate();
            });
        }

        return mapView;
    }

    private static LinearLayout createDetailRow(Context context, String label, String value) {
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
        valueView.setTextSize(14f);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(TEXT_COLOR);
        valueView.setGravity(Gravity.END);

        row.addView(labelView);
        row.addView(valueView);

        return row;
    }

    private static List<MapView> extractMapViews(ViewGroup parent) {
        List<MapView> mapViews = new ArrayList<>();
        extractMapViewsRecursive(parent, mapViews);
        return mapViews;
    }

    private static void extractMapViewsRecursive(ViewGroup parent, List<MapView> mapViews) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof MapView) {
                mapViews.add((MapView) child);
            } else if (child instanceof ViewGroup) {
                extractMapViewsRecursive((ViewGroup) child, mapViews);
            }
        }
    }

    private static void rotateArrow(ImageView arrow, float fromDegrees, float toDegrees) {
        RotateAnimation rotate = new RotateAnimation(
                fromDegrees, toDegrees,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
        );
        rotate.setDuration(200);
        rotate.setFillAfter(true);
        arrow.startAnimation(rotate);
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

    private static int getSlopeColor(double slope) {
        if (slope > 15.0) return Color.parseColor("#D32F2F");
        else if (slope > 12.0) return Color.parseColor("#F57C00");
        else if (slope > 8.0) return Color.parseColor("#FFA000");
        else if (slope > 5.0) return Color.parseColor("#1976D2");
        else return Color.parseColor("#4CAF50");
    }
}