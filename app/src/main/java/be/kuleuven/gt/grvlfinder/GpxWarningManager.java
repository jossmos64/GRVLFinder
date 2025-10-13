package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Manages warnings for problematic road segments in GPX routes
 * Allows users to add warning waypoints before critical segments
 */
public class GpxWarningManager {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    private static final double DEFAULT_WARNING_DISTANCE_METERS = 400.0;

    public static class SegmentWarning {
        public MemoryOptimizedGpxEvaluator.RouteSegmentResult segment;
        public String warningText;
        public double distanceBefore; // meters before segment to place warning
        public boolean enabled;

        public SegmentWarning(MemoryOptimizedGpxEvaluator.RouteSegmentResult segment) {
            this.segment = segment;
            this.warningText = generateDefaultWarning(segment);
            this.distanceBefore = DEFAULT_WARNING_DISTANCE_METERS;
            this.enabled = false;
        }

        private static String generateDefaultWarning(MemoryOptimizedGpxEvaluator.RouteSegmentResult segment) {
            String surface = segment.surfaceType;
            double distance = segment.distance / 1000.0; // km

            if (segment.qualityScore < 10) {
                return String.format(Locale.US, "⚠️ CRITICAL: Poor %s ahead (%.1f km)", surface, distance);
            } else {
                return String.format(Locale.US, "⚠️ Caution: Rough %s ahead (%.1f km)", surface, distance);
            }
        }
    }

    public interface WarningCallback {
        void onWarningsConfigured(List<SegmentWarning> warnings);
        void onCancelled();
    }

    /**
     * Show warning configuration dialog with MERGED consecutive segments
     */
    public static void showWarningDialog(Context context,
                                         List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> problematicSegments,
                                         BikeType bikeType,
                                         WarningCallback callback) {

        // MERGE consecutive similar segments FIRST
        List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> mergedSegments =
                mergeConsecutiveSegments(problematicSegments);

        Log.d("GpxWarningManager", "Merged " + problematicSegments.size() +
                " segments into " + mergedSegments.size() + " combined segments");

        BottomSheetDialog dialog = new BottomSheetDialog(context);

        // Full screen dialog
        dialog.setOnShowListener(dialogInterface -> {
            BottomSheetDialog d = (BottomSheetDialog) dialogInterface;
            View bottomSheet = d.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                com.google.android.material.bottomsheet.BottomSheetBehavior behavior =
                        com.google.android.material.bottomsheet.BottomSheetBehavior.from(bottomSheet);
                behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
                ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
                layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT;
                bottomSheet.setLayoutParams(layoutParams);
            }
        });

        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);
        scroll.setFillViewport(true);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("⚠️");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Add Warnings to GPX");
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText(mergedSegments.size() + " problematic section" +
                (mergedSegments.size() != 1 ? "s" : "") + " found");
        subtitle.setTextSize(14f);
        subtitle.setTextColor(Color.parseColor("#666666"));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(dpToPx(context, 16), dpToPx(context, 4), dpToPx(context, 16), 0);
        container.addView(subtitle);

        addSpacing(container, context, 16);

        // Create warning objects for MERGED segments
        List<SegmentWarning> warnings = new ArrayList<>();
        for (MemoryOptimizedGpxEvaluator.RouteSegmentResult segment : mergedSegments) {
            warnings.add(new SegmentWarning(segment));
        }

        // Quick actions with WORKING toggle functionality
        LinearLayout quickActions = new LinearLayout(context);
        quickActions.setOrientation(LinearLayout.HORIZONTAL);
        quickActions.setWeightSum(3f);

        Button selectAllBtn = createSmallButton(context, "Select All", false);
        Button selectCriticalBtn = createSmallButton(context, "Critical Only", false);
        Button deselectAllBtn = createSmallButton(context, "Deselect All", false);

        // Store checkboxes so we can toggle them
        List<CheckBox> checkboxes = new ArrayList<>();

        selectAllBtn.setOnClickListener(v -> {
            for (CheckBox cb : checkboxes) {
                cb.setChecked(true);
            }
        });

        selectCriticalBtn.setOnClickListener(v -> {
            for (int i = 0; i < checkboxes.size(); i++) {
                boolean isCritical = warnings.get(i).segment.qualityScore < 10;
                checkboxes.get(i).setChecked(isCritical);
            }
        });

        deselectAllBtn.setOnClickListener(v -> {
            for (CheckBox cb : checkboxes) {
                cb.setChecked(false);
            }
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        quickActions.addView(selectAllBtn, btnParams);
        quickActions.addView(selectCriticalBtn, btnParams);
        quickActions.addView(deselectAllBtn, btnParams);

        container.addView(quickActions);
        addSpacing(container, context, 16);

        // Warning cards for each MERGED segment
        for (int i = 0; i < warnings.size(); i++) {
            SegmentWarning warning = warnings.get(i);
            LinearLayout warningCard = createWarningCard(context, warning, i + 1, checkboxes);
            container.addView(warningCard);

            if (i < warnings.size() - 1) {
                addSpacing(container, context, 12);
            }
        }

        addSpacing(container, context, 16);

        // Action buttons
        LinearLayout buttonRow = new LinearLayout(context);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setWeightSum(2f);

        Button cancelBtn = createModernButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onCancelled();
        });

        Button saveBtn = createModernButton(context, "Save with Warnings", true);
        saveBtn.setOnClickListener(v -> {
            // Filter to only enabled warnings
            List<SegmentWarning> enabledWarnings = new ArrayList<>();
            for (SegmentWarning w : warnings) {
                if (w.enabled) {
                    enabledWarnings.add(w);
                }
            }

            if (enabledWarnings.isEmpty()) {
                Toast.makeText(context, "No warnings selected", Toast.LENGTH_SHORT).show();
                return;
            }

            dialog.dismiss();
            callback.onWarningsConfigured(enabledWarnings);
        });

        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actionParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonRow.addView(cancelBtn, actionParams);
        buttonRow.addView(saveBtn, actionParams);
        container.addView(buttonRow);

        scroll.addView(container);
        dialog.setContentView(scroll);
        dialog.show();
    }

    /**
     * Create warning card for a segment - now with checkbox reference
     */
    private static LinearLayout createWarningCard(Context context, SegmentWarning warning,
                                                  int index, List<CheckBox> checkboxList) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        // Header with checkbox
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        CheckBox checkbox = new CheckBox(context);
        checkbox.setChecked(warning.enabled);
        checkbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            warning.enabled = isChecked;
        });

        // Add checkbox to list so we can toggle it later
        checkboxList.add(checkbox);

        header.addView(checkbox);

        LinearLayout infoLayout = new LinearLayout(context);
        infoLayout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        infoLayout.setLayoutParams(infoParams);

        TextView segmentTitle = new TextView(context);
        String surfaceName = formatSurfaceName(warning.segment.surfaceType);
        segmentTitle.setText(String.format(Locale.US, "%s (%.0fm)", surfaceName, warning.segment.distance));
        segmentTitle.setTextSize(15f);
        segmentTitle.setTypeface(Typeface.DEFAULT_BOLD);
        segmentTitle.setTextColor(TEXT_COLOR);
        infoLayout.addView(segmentTitle);

        TextView segmentInfo = new TextView(context);
        segmentInfo.setText(String.format(Locale.US, "Score: %d • Warning: %dm before",
                warning.segment.qualityScore, (int)warning.distanceBefore));
        segmentInfo.setTextSize(12f);
        segmentInfo.setTextColor(Color.parseColor("#666666"));
        segmentInfo.setPadding(0, dpToPx(context, 2), 0, 0);
        infoLayout.addView(segmentInfo);

        header.addView(infoLayout);
        content.addView(header);

        addSpacing(content, context, 12);

        // Warning text (editable)
        TextView warningLabel = new TextView(context);
        warningLabel.setText("Warning Message:");
        warningLabel.setTextSize(13f);
        warningLabel.setTextColor(Color.parseColor("#666666"));
        content.addView(warningLabel);

        addSpacing(content, context, 4);

        EditText warningText = createModernEditText(context);
        warningText.setText(warning.warningText);
        warningText.setHint("Enter warning message");
        warningText.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                warning.warningText = s.toString();
            }
            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });
        content.addView(warningText);

        addSpacing(content, context, 8);

        // Distance before options
        TextView distanceLabel = new TextView(context);
        distanceLabel.setText("Warning Distance:");
        distanceLabel.setTextSize(13f);
        distanceLabel.setTextColor(Color.parseColor("#666666"));
        content.addView(distanceLabel);

        addSpacing(content, context, 4);

        LinearLayout distanceButtons = new LinearLayout(context);
        distanceButtons.setOrientation(LinearLayout.HORIZONTAL);
        distanceButtons.setWeightSum(3f);

        Button dist200 = createSmallButton(context, "200m", false);
        Button dist400 = createSmallButton(context, "400m", true);
        Button dist800 = createSmallButton(context, "800m", false);

        dist200.setOnClickListener(v -> {
            warning.distanceBefore = 200.0;
            updateDistanceButtonStates(dist200, dist400, dist800, 200.0);
        });

        dist400.setOnClickListener(v -> {
            warning.distanceBefore = 400.0;
            updateDistanceButtonStates(dist200, dist400, dist800, 400.0);
        });

        dist800.setOnClickListener(v -> {
            warning.distanceBefore = 800.0;
            updateDistanceButtonStates(dist200, dist400, dist800, 800.0);
        });

        LinearLayout.LayoutParams distParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        distParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        distanceButtons.addView(dist200, distParams);
        distanceButtons.addView(dist400, distParams);
        distanceButtons.addView(dist800, distParams);
        content.addView(distanceButtons);

        card.addView(content);
        return card;
    }

    /**
     * Update button states to show which distance is selected
     */
    private static void updateDistanceButtonStates(Button btn200, Button btn400, Button btn800, double selected) {
        updateButtonState(btn200, selected == 200.0);
        updateButtonState(btn400, selected == 400.0);
        updateButtonState(btn800, selected == 800.0);
    }

    private static void updateButtonState(Button button, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(button.getContext(), 8));

        if (selected) {
            bg.setColor(ACCENT_COLOR);
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(button.getContext(), 2), ACCENT_COLOR);
            button.setTextColor(ACCENT_COLOR);
        }

        button.setBackground(bg);
    }

    /**
     * Calculate warning waypoint position (X meters before segment start)
     */
    public static GeoPoint calculateWarningPosition(List<GeoPoint> fullRoute,
                                                    MemoryOptimizedGpxEvaluator.RouteSegmentResult segment,
                                                    double distanceBefore) {
        if (segment.points == null || segment.points.isEmpty()) {
            return null;
        }

        GeoPoint segmentStart = segment.points.get(0);

        // Find segment start in full route
        int startIndex = findClosestPointIndex(fullRoute, segmentStart);
        if (startIndex <= 0) {
            return segmentStart; // Can't go back, use segment start
        }

        // Walk backwards along route until we've covered distanceBefore meters
        double distanceCovered = 0.0;
        int currentIndex = startIndex;

        while (currentIndex > 0 && distanceCovered < distanceBefore) {
            GeoPoint current = fullRoute.get(currentIndex);
            GeoPoint previous = fullRoute.get(currentIndex - 1);

            double segmentDist = previous.distanceToAsDouble(current);

            if (distanceCovered + segmentDist >= distanceBefore) {
                // Warning point is somewhere between previous and current
                double remaining = distanceBefore - distanceCovered;
                double ratio = remaining / segmentDist;

                double lat = current.getLatitude() - ratio * (current.getLatitude() - previous.getLatitude());
                double lon = current.getLongitude() - ratio * (current.getLongitude() - previous.getLongitude());

                return new GeoPoint(lat, lon);
            }

            distanceCovered += segmentDist;
            currentIndex--;
        }

        // If we ran out of route, use the earliest point we found
        return fullRoute.get(Math.max(0, currentIndex));
    }

    private static int findClosestPointIndex(List<GeoPoint> route, GeoPoint target) {
        int closestIndex = 0;
        double minDistance = Double.MAX_VALUE;

        for (int i = 0; i < route.size(); i++) {
            double distance = route.get(i).distanceToAsDouble(target);
            if (distance < minDistance) {
                minDistance = distance;
                closestIndex = i;
            }
        }

        return closestIndex;
    }

    private static String formatSurfaceName(String surface) {
        if (surface == null || surface.equals("unknown")) {
            return "Unknown Road";
        }

        surface = surface.toLowerCase();

        if (surface.contains("asphalt") || surface.equals("paved")) {
            return "Paved Road";
        } else if (surface.contains("concrete")) {
            return "Concrete Road";
        } else if (surface.contains("gravel")) {
            return "Gravel Road";
        } else if (surface.contains("compacted")) {
            return "Compacted Road";
        } else if (surface.contains("dirt") || surface.contains("ground")) {
            return "Dirt Road";
        } else if (surface.contains("unpaved")) {
            return "Unpaved Road";
        } else {
            return surface.substring(0, 1).toUpperCase() + surface.substring(1) + " Road";
        }
    }

    private static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(CARD_BG);
        background.setCornerRadius(dpToPx(context, 12));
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

    private static Button createSmallButton(Context context, String text, boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(13f);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 8));

        if (isPrimary) {
            bg.setColor(ACCENT_COLOR);
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
            button.setTextColor(ACCENT_COLOR);
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 12), dpToPx(context, 8),
                dpToPx(context, 12), dpToPx(context, 8));

        return button;
    }

    private static EditText createModernEditText(Context context) {
        EditText editText = new EditText(context);
        editText.setTextSize(14f);
        editText.setTextColor(TEXT_COLOR);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dpToPx(context, 8));
        bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
        editText.setBackground(bg);

        editText.setPadding(dpToPx(context, 12), dpToPx(context, 10),
                dpToPx(context, 12), dpToPx(context, 10));

        return editText;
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

    /**
     * MERGE consecutive segments that are really the same road
     * This prevents showing "Gravel Road" 15 times in a row in the warning dialog
     */
    private static List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> mergeConsecutiveSegments(
            List<MemoryOptimizedGpxEvaluator.RouteSegmentResult> segments) {

        if (segments == null || segments.isEmpty()) return new ArrayList<>();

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
        if (points1 == null || points1.isEmpty() || points2 == null || points2.isEmpty()) {
            return false;
        }

        GeoPoint end1 = points1.get(points1.size() - 1);
        GeoPoint start2 = points2.get(0);

        // Check if they're within 50 meters (they should be touching)
        return end1.distanceToAsDouble(start2) < 50.0;
    }
}