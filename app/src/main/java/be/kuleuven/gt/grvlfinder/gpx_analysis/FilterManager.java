package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.widget.CompoundButton;
import android.widget.ToggleButton;
import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.bike_type.BikeType;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;

public class FilterManager {

    private boolean showGreen = true;
    private boolean showYellow = true;
    private boolean showRed = true;
    private boolean showBlue = true;   // for asphalt roads

    private ToggleButton btnGreen, btnYellow, btnRed, btnBlue;
    private FilterCallback callback;
    private BikeTypeManager bikeTypeManager; // NEW: Track bike type

    public interface FilterCallback {
        void onFilterChanged();
    }

    public void setFilterCallback(FilterCallback callback) {
        this.callback = callback;
    }

    // NEW: Set bike type manager to determine if blue filter should be used
    public void setBikeTypeManager(BikeTypeManager bikeTypeManager) {
        this.bikeTypeManager = bikeTypeManager;
    }

    public void setButtons(ToggleButton green, ToggleButton yellow, ToggleButton red,
                           ToggleButton blue) {
        this.btnGreen = green;
        this.btnYellow = yellow;
        this.btnRed = red;
        this.btnBlue = blue;

        // Initialize status
        this.showGreen = green.isChecked();
        this.showYellow = yellow.isChecked();
        this.showRed = red.isChecked();
        this.showBlue = blue.isChecked();

        // Listen to toggles
        CompoundButton.OnCheckedChangeListener listener = (buttonView, isChecked) -> {
            updateFromButtons();
            if (callback != null) callback.onFilterChanged();
        };

        btnGreen.setOnCheckedChangeListener(listener);
        btnYellow.setOnCheckedChangeListener(listener);
        btnRed.setOnCheckedChangeListener(listener);
        btnBlue.setOnCheckedChangeListener(listener);
    }

    private void updateFromButtons() {
        if (btnGreen != null) showGreen = btnGreen.isChecked();
        if (btnYellow != null) showYellow = btnYellow.isChecked();
        if (btnRed != null) showRed = btnRed.isChecked();
        if (btnBlue != null) showBlue = btnBlue.isChecked();
    }

    public List<PolylineResult> applyFilter(List<PolylineResult> results) {
        if (results == null) return new ArrayList<>();
        updateFromButtons();

        List<PolylineResult> filtered = new ArrayList<>();
        for (PolylineResult pr : results) {
            if (pr == null) continue;

            int score = pr.getScore();
            RoadCategory category = categorizeRoad(score, pr, bikeTypeManager);

            boolean shouldShow = false;
            switch (category) {
                case GREEN:
                    shouldShow = showGreen;
                    break;
                case YELLOW:
                    shouldShow = showYellow;
                    break;
                case RED:
                    shouldShow = showRed;
                    break;
                case BLUE:
                    // Only show blue if we're in gravel mode
                    shouldShow = showBlue && shouldShowBlueCategory();
                    break;
            }

            if (shouldShow) {
                filtered.add(pr);
            }
        }
        return filtered;
    }

    /**
     * NEW: Determine if blue category should be shown based on bike type
     */
    private boolean shouldShowBlueCategory() {
        if (bikeTypeManager == null) {
            return true; // Default to showing it if no manager
        }

        BikeType currentType = bikeTypeManager.getCurrentBikeType();
        // Only show blue (asphalt) when using gravel bikes
        return currentType == BikeType.GRAVEL_BIKE ||
                currentType == BikeType.GRAVEL_BIKEPACKING;
    }

    /**
     * Determine the category of a road based on score and surface type
     * UPDATED: Now considers bike type
     */
    public static RoadCategory categorizeRoad(int score, PolylineResult road, BikeTypeManager bikeTypeManager) {
        // Check if we should use blue category at all
        boolean useBlueCategory = false;
        if (bikeTypeManager != null) {
            BikeType currentType = bikeTypeManager.getCurrentBikeType();
            useBlueCategory = currentType == BikeType.GRAVEL_BIKE ||
                    currentType == BikeType.GRAVEL_BIKEPACKING;
        }

        // Only categorize as blue if we're in gravel mode
        if (useBlueCategory && isAsphaltRoad(road)) {
            return RoadCategory.BLUE;
        }

        // Otherwise, use score-based categorization
        if (score >= 20) return RoadCategory.GREEN;
        if (score >= 10) return RoadCategory.YELLOW;
        return RoadCategory.RED;
    }

    /**
     * Check if a road is asphalt/paved
     */
    private static boolean isAsphaltRoad(PolylineResult road) {
        if (road.getTags() == null) return false;

        String surface = road.getTags().get("surface");
        if (surface != null) {
            String surfaceLower = surface.toLowerCase();
            if (surfaceLower.equals("asphalt") ||
                    surfaceLower.equals("paved") ||
                    surfaceLower.equals("concrete") ||
                    surfaceLower.equals("concrete:plates")) {
                return true;
            }
        }

        return false;
    }

    // Enum for road categories
    public enum RoadCategory {
        GREEN,
        YELLOW,
        RED,
        BLUE   // Asphalt - only used in gravel mode
    }

    // Getters
    public boolean isShowGreen() { return showGreen; }
    public boolean isShowYellow() { return showYellow; }
    public boolean isShowRed() { return showRed; }
    public boolean isShowBlue() { return showBlue; }

    // Setters
    public void setShowGreen(boolean show) {
        this.showGreen = show;
        if (btnGreen != null) btnGreen.setChecked(show);
    }

    public void setShowYellow(boolean show) {
        this.showYellow = show;
        if (btnYellow != null) btnYellow.setChecked(show);
    }

    public void setShowRed(boolean show) {
        this.showRed = show;
        if (btnRed != null) btnRed.setChecked(show);
    }

    public void setShowBlue(boolean show) {
        this.showBlue = show;
        if (btnBlue != null) btnBlue.setChecked(show);
    }

    // Convenience methods
    public void setAllFilters(boolean green, boolean yellow, boolean red, boolean blue) {
        setShowGreen(green);
        setShowYellow(yellow);
        setShowRed(red);
        setShowBlue(blue);
    }

    public boolean hasAnyFiltersEnabled() {
        return showGreen || showYellow || showRed || showBlue;
    }
}