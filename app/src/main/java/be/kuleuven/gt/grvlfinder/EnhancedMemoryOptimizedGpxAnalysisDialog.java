package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.RotateAnimation;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class EnhancedMemoryOptimizedGpxAnalysisDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;
    private static final int RED_COLOR = Color.parseColor("#DC143C");
    private static final int YELLOW_COLOR = Color.parseColor("#FFA500");
    private static final int GREEN_COLOR = Color.parseColor("#228B22");

    public static void show(Context context, MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        org.osmdroid.config.Configuration.getInstance().load(
                context,
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
        );

        BottomSheetDialog dialog = new BottomSheetDialog(context);

        // FIXED: Proper full-screen dialog that scrolls well
        dialog.setOnShowListener(dialogInterface -> {
            BottomSheetDialog d = (BottomSheetDialog) dialogInterface;
            View bottomSheet = d.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
                // Make it full height
                ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
                layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT;
                bottomSheet.setLayoutParams(layoutParams);
            }
        });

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

        // IMPROVED: Intelligent segment details section
        createIntelligentSegmentDetailsSection(context, container, analysis);

        // Assessment card
        LinearLayout assessmentCard = createAssessmentCard(context, analysis);
        container.addView(assessmentCard);
        addSpacing(container, context, 12);

        // Action buttons
        addActionButtons(container, context, analysis, dialog);

        scroll.addView(container);
        dialog.setContentView(scroll);

        dialog.setOnShowListener(d -> resumeMapViews(container));
        dialog.setOnDismissListener(d -> pauseMapViews(container));

        dialog.show();
    }

    /**
     * IMPROVED: Intelligent segment filtering based on bike type
     * Only shows segments that are actually problematic for the selected bike type
     */
    private static void createIntelligentSegmentDetailsSection(Context context, LinearLayout parent,
                                                               MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {

        // Filter segments based on bike type - NO LIMIT, show ALL problematic ones
        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematicSegments =
                filterProblematicSegments(analysis.routeSegments, analysis.analyzedForBikeType);

        if (problematicSegments.isEmpty()) {
            // No problematic segments - show success message
            LinearLayout successCard = createCard(context);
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
            parent.addView(successCard);
            return;
        }

        // Group problematic segments by severity - SHOW ALL, NO LIMIT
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

        parent.addView(sectionHeader);
        addSpacing(parent, context, 12);

        // Show ALL red segments (most problematic)
        if (!redSegments.isEmpty()) {
            LinearLayout redSection = createIntelligentSegmentSection(
                    context, "🔴 Critical Issues", redSegments, RED_COLOR, analysis);
            parent.addView(redSection);
            addSpacing(parent, context, 12);
        }

        // Show ALL yellow segments
        if (!yellowSegments.isEmpty()) {
            LinearLayout yellowSection = createIntelligentSegmentSection(
                    context, "🟡 Moderate Issues", yellowSegments, YELLOW_COLOR, analysis);
            parent.addView(yellowSection);
            addSpacing(parent, context, 12);
        }
    }

    /**
     * Filter segments based on bike type - only show problematic ones
     * THEN merge consecutive similar segments to avoid fragmenting one road into many pieces
     */
    private static List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> filterProblematicSegments(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> allSegments, BikeType bikeType) {

        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematic = new ArrayList<>();

        int totalSegments = allSegments.size();
        int problematicCount = 0;

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : allSegments) {
            if (isProblematicForBikeType(segment, bikeType)) {
                problematic.add(segment);
                problematicCount++;

                android.util.Log.d("GpxDialog", String.format("PROBLEMATIC: surface=%s, score=%d, distance=%.0fm",
                        segment.surfaceType, segment.qualityScore, segment.distance));
            } else {
                android.util.Log.d("GpxDialog", String.format("FILTERED OUT: surface=%s, score=%d, distance=%.0fm",
                        segment.surfaceType, segment.qualityScore, segment.distance));
            }
        }

        android.util.Log.d("GpxDialog", String.format("Bike type: %s - Found %d/%d problematic segments before merging",
                bikeType.name(), problematicCount, totalSegments));

        // MERGE consecutive segments with same surface and similar score
        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> merged = mergeConsecutiveSegments(problematic);

        android.util.Log.d("GpxDialog", String.format("After merging: %d segments", merged.size()));

        return merged;
    }

    /**
     * Merge consecutive segments that are really the same road
     * This prevents showing "Gravel Road" 15 times in a row
     */
    private static List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> mergeConsecutiveSegments(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> segments) {

        if (segments.isEmpty()) return segments;

        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> merged = new ArrayList<>();

        MemoryOptimizedGpxEvaluator.RouteSegmentResult current = segments.get(0);
        List<GeoPoint> currentPoints = new ArrayList<>(current.points);
        double currentDistance = current.distance;

        for (int i = 1; i < segments.size(); i++) {
            MemoryOptimizedGpxEvaluator.RouteSegmentResult next = segments.get(i);

            // Check if segments should be merged (same surface, similar score, consecutive)
            boolean sameSurface = current.surfaceType.equals(next.surfaceType);
            boolean similarScore = Math.abs(current.qualityScore - next.qualityScore) <= 5;
            boolean consecutive = isConsecutive(currentPoints, next.points);

            if (sameSurface && similarScore && consecutive) {
                // Merge: add points and distance
                currentPoints.addAll(next.points);
                currentDistance += next.distance;
            } else {
                // Finalize current merged segment
                MemoryOptimizedGpxEvaluator.RouteSegmentResult mergedSegment =
                        new MemoryOptimizedGpxEvaluator.RouteSegmentResult(currentPoints, current.qualityScore);
                mergedSegment.distance = currentDistance;
                mergedSegment.surfaceType = current.surfaceType;
                mergedSegment.qualityDescription = current.qualityDescription;
                merged.add(mergedSegment);

                // Start new segment
                current = next;
                currentPoints = new ArrayList<>(next.points);
                currentDistance = next.distance;
            }
        }

        // Add final segment
        MemoryOptimizedGpxEvaluator.RouteSegmentResult mergedSegment =
                new MemoryOptimizedGpxEvaluator.RouteSegmentResult(currentPoints, current.qualityScore);
        mergedSegment.distance = currentDistance;
        mergedSegment.surfaceType = current.surfaceType;
        mergedSegment.qualityDescription = current.qualityDescription;
        merged.add(mergedSegment);

        return merged;
    }

    /**
     * Check if two segment point lists are consecutive (end of first touches start of second)
     */
    private static boolean isConsecutive(List<GeoPoint> points1, List<GeoPoint> points2) {
        if (points1.isEmpty() || points2.isEmpty()) return false;

        GeoPoint end1 = points1.get(points1.size() - 1);
        GeoPoint start2 = points2.get(0);

        // Check if they're within 50 meters (they should be touching)
        return end1.distanceToAsDouble(start2) < 50.0;
    }

    /**
     * Determine if a segment is problematic for a specific bike type
     * STRICT: Only show segments that are UNSUITABLE for the bike type
     */
    private static boolean isProblematicForBikeType(MemoryOptimizedGpxEvaluator.RouteSegmentResult segment,
                                                    BikeType bikeType) {
        // Unknown segments (score < 0) are not shown - they're just missing data
        if (segment.qualityScore < 0) {
            return false;
        }

        String surface = segment.surfaceType.toLowerCase();

        // Identify surface categories
        boolean isPaved = surface.contains("asphalt") || surface.contains("paved") ||
                surface.contains("concrete") ||
                surface.contains("paving_stones") || surface.contains("cobblestone");
        boolean isUnpaved = surface.contains("gravel") || surface.contains("dirt") ||
                surface.contains("ground") || surface.contains("earth") ||
                surface.contains("unpaved") || surface.contains("compacted") ||
                surface.contains("fine_gravel") || surface.contains("pebblestone");

        // IMPORTANT: If surface is "unknown", consider it as potentially problematic
        boolean isUnknown = surface.equals("unknown") || (!isPaved && !isUnpaved);

        // Calculate max slope for this segment
        double maxSlope = calculateMaxSlopeForSegment(segment.points);

        switch (bikeType) {
            case RACE_ROAD:
            case RACE_BIKEPACKING:
                // Road bikes: Show unpaved/gravel roads AND unknown roads with poor scores
                // Don't show paved roads - those are always OK for road bikes
                return (isUnpaved || isUnknown) && segment.qualityScore < 20;

            case GRAVEL_BIKE:
            case GRAVEL_BIKEPACKING:
                // Gravel bikes:
                // - Show unpaved segments with poor quality
                // - Show unknown segments with poor quality
                // - Show paved/asphalt ONLY if very steep (>12%)
                // - Show ALL red segments (score < 10) that aren't paved (truly bad roads)

                if (isPaved) {
                    // For paved roads, only show if very steep (>12%)
                    return maxSlope > 12.0;
                } else {
                    // For unpaved/unknown, show if poor quality OR extremely bad score
                    return ((isUnpaved || isUnknown) && segment.qualityScore < 20) ||
                            (segment.qualityScore < 10);
                }

            case CUSTOM:
                // Custom: show all non-excellent segments
                return segment.qualityScore < 20;

            default:
                return segment.qualityScore < 20;
        }
    }

    /**
     * Calculate maximum slope for a segment
     */
    private static double calculateMaxSlopeForSegment(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            return 0.0;
        }

        double maxSlope = 0.0;

        for (int i = 1; i < points.size(); i++) {
            GeoPoint p1 = points.get(i - 1);
            GeoPoint p2 = points.get(i);

            double elevationDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
            double horizontalDist = p1.distanceToAsDouble(p2);

            if (horizontalDist > 5.0) { // Ignore very short segments
                double slope = (elevationDiff / horizontalDist) * 100.0;
                if (slope > maxSlope) {
                    maxSlope = slope;
                }
            }
        }

        return maxSlope;
    }

    /**
     * Get explanation text for filtering logic
     */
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

    /**
     * Create section with intelligent segment cards (with road names) - SHOWS ALL SEGMENTS
     */
    private static LinearLayout createIntelligentSegmentSection(Context context, String title,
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

        // SHOW ALL SEGMENTS - NO LIMIT
        for (int i = 0; i < segments.size(); i++) {
            MemoryOptimizedGpxEvaluator.RouteSegmentResult segment = segments.get(i);
            String roadName = getRoadNameForSegment(segment, analysis);

            LinearLayout segmentCard = createEnhancedSegmentCard(context, segment, roadName, accentColor);
            section.addView(segmentCard);

            if (i < segments.size() - 1) {
                addSpacing(section, context, 8);
            }
        }

        return section;
    }

    /**
     * Get road name for a segment from OSM data
     * Tries to extract actual road names from nearby OSM ways
     */
    private static String getRoadNameForSegment(MemoryOptimizedGpxEvaluator.RouteSegmentResult segment,
                                                MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        // Try to find matching road name from the segment's midpoint
        if (segment.points == null || segment.points.isEmpty()) {
            return formatSurfaceName(segment.surfaceType);
        }

        // For now, format based on surface type and distance
        String surfaceName = formatSurfaceName(segment.surfaceType);

        // Add distance to distinguish segments
        if (segment.distance >= 1000) {
            return String.format(Locale.US, "%s (%.1f km)", surfaceName, segment.distance / 1000.0);
        } else {
            return String.format(Locale.US, "%s (%.0f m)", surfaceName, segment.distance);
        }
    }

    /**
     * Format surface type into readable name
     */
    private static String formatSurfaceName(String surface) {
        if (surface == null || surface.equals("unknown")) {
            return "Unknown Road";
        }

        surface = surface.toLowerCase();

        // Map common surface types to nice names
        if (surface.contains("asphalt") || surface.equals("paved")) {
            return "Paved Road";
        } else if (surface.contains("concrete")) {
            return "Concrete Road";
        } else if (surface.contains("gravel")) {
            return "Gravel Road";
        } else if (surface.contains("compacted")) {
            return "Compacted Road";
        } else if (surface.contains("fine_gravel")) {
            return "Fine Gravel";
        } else if (surface.contains("dirt") || surface.contains("ground") || surface.contains("earth")) {
            return "Dirt Road";
        } else if (surface.contains("unpaved")) {
            return "Unpaved Road";
        } else {
            // Capitalize first letter
            return surface.substring(0, 1).toUpperCase() + surface.substring(1) + " Road";
        }
    }

    /**
     * ENHANCED: Create segment card with elevation graph and detailed stats
     */
    private static LinearLayout createEnhancedSegmentCard(Context context,
                                                          MemoryOptimizedGpxEvaluator.RouteSegmentResult segment,
                                                          String roadName, int accentColor) {
        LinearLayout card = createCard(context);
        card.setTag("collapsed");

        // Header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));
        header.setGravity(Gravity.CENTER_VERTICAL);

        ImageView arrow = new ImageView(context);
        arrow.setImageResource(android.R.drawable.arrow_down_float);
        arrow.setColorFilter(accentColor);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(
                dpToPx(context, 24), dpToPx(context, 24));
        arrowParams.setMargins(0, 0, dpToPx(context, 12), 0);
        arrow.setLayoutParams(arrowParams);
        header.addView(arrow);

        LinearLayout infoLayout = new LinearLayout(context);
        infoLayout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        infoLayout.setLayoutParams(infoParams);

        TextView segmentTitle = new TextView(context);
        segmentTitle.setText(roadName);
        segmentTitle.setTextSize(15f);
        segmentTitle.setTypeface(Typeface.DEFAULT_BOLD);
        segmentTitle.setTextColor(TEXT_COLOR);
        infoLayout.addView(segmentTitle);

        TextView segmentInfo = new TextView(context);
        segmentInfo.setText(String.format(Locale.US, "%.0fm • %s",
                segment.distance, segment.surfaceType));
        segmentInfo.setTextSize(12f);
        segmentInfo.setTextColor(Color.parseColor("#666666"));
        segmentInfo.setPadding(0, dpToPx(context, 2), 0, 0);
        infoLayout.addView(segmentInfo);

        header.addView(infoLayout);

        TextView badge = new TextView(context);
        badge.setText("Score: " + segment.qualityScore);
        badge.setTextSize(11f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(Color.WHITE);
        badge.setPadding(dpToPx(context, 8), dpToPx(context, 4),
                dpToPx(context, 8), dpToPx(context, 4));

        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dpToPx(context, 12));
        badgeBg.setColor(accentColor);
        badge.setBackground(badgeBg);

        header.addView(badge);
        card.addView(header);

        // Details (initially hidden)
        LinearLayout details = new LinearLayout(context);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setVisibility(View.GONE);
        details.setPadding(dpToPx(context, 16), 0, dpToPx(context, 16), dpToPx(context, 16));

        View divider = new View(context);
        divider.setBackgroundColor(Color.parseColor("#E0E0E0"));
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 1)));
        details.addView(divider);

        addSpacing(details, context, 12);

        // ENHANCED: Elevation graph for this segment
        if (segment.points != null && !segment.points.isEmpty() && hasElevationData(segment.points)) {
            TextView elevationTitle = new TextView(context);
            elevationTitle.setText("📈 Elevation Profile");
            elevationTitle.setTextSize(14f);
            elevationTitle.setTypeface(Typeface.DEFAULT_BOLD);
            elevationTitle.setTextColor(TEXT_COLOR);
            details.addView(elevationTitle);

            addSpacing(details, context, 8);

            PremiumElevationGraphView elevationGraph = new PremiumElevationGraphView(context);
            LinearLayout.LayoutParams graphParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 150));
            elevationGraph.setLayoutParams(graphParams);
            elevationGraph.setTouchEnabled(false); // Disable touch for segment graphs
            elevationGraph.updateRoute(segment.points);
            details.addView(elevationGraph);

            addSpacing(details, context, 12);

            // Elevation stats
            PremiumElevationGraphView.ElevationStats stats = elevationGraph.getStats();
            if (stats != null) {
                LinearLayout statsRow = new LinearLayout(context);
                statsRow.setOrientation(LinearLayout.HORIZONTAL);
                statsRow.setWeightSum(2f);

                LinearLayout gainLossBox = createStatBox(context, "↗ Gain / ↘ Loss",
                        String.format(Locale.US, "%.0fm / %.0fm", stats.elevationGain, stats.elevationLoss));
                statsRow.addView(gainLossBox);

                LinearLayout rangeBox = createStatBox(context, "Range",
                        String.format(Locale.US, "%.0fm", stats.maxElevation - stats.minElevation));
                statsRow.addView(rangeBox);

                details.addView(statsRow);
                addSpacing(details, context, 12);
            }
        }

        // ENHANCED: Slope information with avg and max
        if (segment.points != null && segment.points.size() >= 2) {
            double[] slopeData = calculateSegmentSlopes(segment.points);
            double avgSlope = slopeData[0];
            double maxSlope = slopeData[1];

            if (maxSlope > 0) {
                LinearLayout slopeInfo = createEnhancedSlopeInfo(context, avgSlope, maxSlope);
                details.addView(slopeInfo);
                addSpacing(details, context, 8);
            }
        }

        // Map placeholder
        LinearLayout mapPlaceholder = new LinearLayout(context);
        mapPlaceholder.setOrientation(LinearLayout.VERTICAL);
        mapPlaceholder.setTag("map_placeholder");
        details.addView(mapPlaceholder);

        // Surface and distance details
        LinearLayout surfaceInfo = createDetailRow(context, "Surface", segment.surfaceType);
        details.addView(surfaceInfo);
        addSpacing(details, context, 8);

        LinearLayout distanceInfo = createDetailRow(context, "Distance",
                String.format(Locale.US, "%.0fm (%.2fkm)", segment.distance, segment.distance / 1000.0));
        details.addView(distanceInfo);

        card.addView(details);

        // Click handler
        header.setOnClickListener(v -> {
            boolean isCollapsed = "collapsed".equals(card.getTag());

            if (isCollapsed) {
                details.setVisibility(View.VISIBLE);
                card.setTag("expanded");
                rotateArrow(arrow, 0, 180);

                // Lazy load map
                LinearLayout placeholder = details.findViewWithTag("map_placeholder");
                if (placeholder != null && placeholder.getChildCount() == 0) {
                    if (segment.points != null && !segment.points.isEmpty()) {
                        MapView segmentMap = createSegmentMap(context, segment, accentColor);
                        placeholder.addView(segmentMap);
                        addSpacing(placeholder, context, 12);
                        segmentMap.onResume();
                    }
                }
            } else {
                details.setVisibility(View.GONE);
                card.setTag("collapsed");
                rotateArrow(arrow, 180, 0);
            }
        });

        return card;
    }

    /**
     * Check if segment has elevation data
     */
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

    /**
     * Calculate average and max slope for a segment
     * Returns [avgSlope, maxSlope]
     */
    private static double[] calculateSegmentSlopes(List<GeoPoint> points) {
        if (points == null || points.size() < 2) {
            return new double[]{0.0, 0.0};
        }

        double totalSlope = 0.0;
        double maxSlope = 0.0;
        int validSegments = 0;

        for (int i = 1; i < points.size(); i++) {
            GeoPoint p1 = points.get(i - 1);
            GeoPoint p2 = points.get(i);

            double elevationDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
            double horizontalDist = p1.distanceToAsDouble(p2);

            if (horizontalDist > 5.0) { // Ignore very short segments
                double slope = (elevationDiff / horizontalDist) * 100.0;
                totalSlope += slope;
                validSegments++;

                if (slope > maxSlope) {
                    maxSlope = slope;
                }
            }
        }

        double avgSlope = validSegments > 0 ? totalSlope / validSegments : 0.0;
        return new double[]{avgSlope, maxSlope};
    }

    /**
     * Create enhanced slope info with avg and max
     */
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

        // Average slope row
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

        // Max slope row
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

    // ========== EXISTING METHODS (unchanged) ==========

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

        addMetricRow(context, content, "Total Distance",
                String.format(Locale.US, "%.2f km", analysis.totalDistance), TEXT_COLOR);

        addSpacing(content, context, 8);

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

        addQualitySegment(context, content, "No Road Match",
                analysis.unknownDistance, analysis.unknownPercentage,
                Color.parseColor("#9E9E9E"), "No surface data available");

        card.addView(content);
        return card;
    }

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

        android.widget.FrameLayout progressContainer = new android.widget.FrameLayout(context);
        LinearLayout.LayoutParams containerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 32));
        containerParams.topMargin = dpToPx(context, 6);
        progressContainer.setLayoutParams(containerParams);

        LinearLayout barBg = new LinearLayout(context);
        barBg.setOrientation(LinearLayout.HORIZONTAL);
        android.widget.FrameLayout.LayoutParams barBgParams = new android.widget.FrameLayout.LayoutParams(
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

        android.widget.FrameLayout.LayoutParams textParams = new android.widget.FrameLayout.LayoutParams(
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

        if (analysis.steepestPoint != null) {
            addSpacing(content, context, 12);
            addSteepestPointMap(content, context, analysis);
        }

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
                                         MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                         BottomSheetDialog dialog) {
        LinearLayout buttonRow = new LinearLayout(context);
        buttonRow.setOrientation(LinearLayout.VERTICAL);

        // First row: Close and Share
        LinearLayout firstRow = new LinearLayout(context);
        firstRow.setOrientation(LinearLayout.HORIZONTAL);
        firstRow.setWeightSum(2f);

        Button closeButton = createModernButton(context, "Close", false);
        closeButton.setOnClickListener(v -> dialog.dismiss());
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
        buttonRow.addView(firstRow);

        // Check if there are problematic segments
        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematicSegments =
                getProblematicSegments(analysis);

        if (!problematicSegments.isEmpty()) {
            addSpacing(buttonRow, context, 12);

            // Second row: Add Warnings & Export button
            Button warningsButton = createModernButton(context, "⚠️ Add Warnings & Export GPX", true);
            warningsButton.setOnClickListener(v -> {
                dialog.dismiss();
                showWarningsAndExport(context, analysis, problematicSegments);
            });

            LinearLayout.LayoutParams warningParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            warningParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
            warningsButton.setLayoutParams(warningParams);

            buttonRow.addView(warningsButton);
        }

        container.addView(buttonRow);
    }

    /**
     * Get list of problematic segments from analysis
     */
    private static List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> getProblematicSegments(
            MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {

        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematic = new ArrayList<>();

        if (analysis.routeSegments == null) return problematic;

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : analysis.routeSegments) {
            // Include segments with poor quality (score < 20)
            if (segment.qualityScore >= 0 && segment.qualityScore < 20) {
                problematic.add(segment);
            }
        }

        return problematic;
    }

    /**
     * Show warnings configuration dialog and export
     */
    private static void showWarningsAndExport(Context context,
                                              MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                              List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematicSegments) {

        // Show warning configuration dialog
        GpxWarningManager.showWarningDialog(context, problematicSegments,
                analysis.analyzedForBikeType,
                new GpxWarningManager.WarningCallback() {
                    @Override
                    public void onWarningsConfigured(List<GpxWarningManager.SegmentWarning> warnings) {
                        // User configured warnings, now export
                        exportGpxWithWarnings(context, analysis, warnings);
                    }

                    @Override
                    public void onCancelled() {
                        Toast.makeText(context, "Export cancelled", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /**
     * Export GPX with warning waypoints
     */
    private static void exportGpxWithWarnings(Context context,
                                              MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                              List<GpxWarningManager.SegmentWarning> warnings) {

        // Reconstruct full route from segments
        List<GeoPoint> fullRoute = reconstructFullRoute(analysis.routeSegments);

        if (fullRoute.isEmpty()) {
            Toast.makeText(context, "Cannot reconstruct route", Toast.LENGTH_SHORT).show();
            return;
        }

        // Create warning waypoints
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

        // Show filename dialog
        showFilenameDialog(context, fullRoute, waypoints, analysis, warnings.size());
    }

    /**
     * Show filename input dialog
     */
    private static void showFilenameDialog(Context context, List<GeoPoint> route,
                                           List<GpxExporter.GpxWaypoint> waypoints,
                                           MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis,
                                           int warningCount) {

        android.app.Dialog dialog = new android.app.Dialog(context);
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

            // Export with warnings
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

        // Show keyboard
        input.requestFocus();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }
    }

    /**
     * Reconstruct full route from segments
     */
    private static List<GeoPoint> reconstructFullRoute(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> segments) {

        List<GeoPoint> fullRoute = new ArrayList<>();

        if (segments == null || segments.isEmpty()) {
            return fullRoute;
        }

        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : segments) {
            if (segment.points != null && !segment.points.isEmpty()) {
                // Add all points except the first (to avoid duplicates at segment boundaries)
                if (fullRoute.isEmpty()) {
                    fullRoute.addAll(segment.points);
                } else {
                    // Skip first point if it's very close to the last added point
                    List<GeoPoint> pointsToAdd = new ArrayList<>(segment.points);
                    if (!pointsToAdd.isEmpty() && !fullRoute.isEmpty()) {
                        GeoPoint lastPoint = fullRoute.get(fullRoute.size() - 1);
                        GeoPoint firstNewPoint = pointsToAdd.get(0);

                        if (lastPoint.distanceToAsDouble(firstNewPoint) < 10.0) {
                            pointsToAdd.remove(0); // Remove duplicate
                        }
                    }
                    fullRoute.addAll(pointsToAdd);
                }
            }
        }

        return fullRoute;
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