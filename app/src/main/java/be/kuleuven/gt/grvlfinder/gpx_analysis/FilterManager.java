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
    private Runnable callback;
    private BikeTypeManager bikeTypeManager;

    public void setFilterCallback(Runnable callback) {
        this.callback = callback;
    }

    public void setBikeTypeManager(BikeTypeManager bikeTypeManager) {
        this.bikeTypeManager = bikeTypeManager;
    }

    public void setButtons(ToggleButton green, ToggleButton yellow, ToggleButton red,
                           ToggleButton blue) {
        this.btnGreen = green;
        this.btnYellow = yellow;
        this.btnRed = red;
        this.btnBlue = blue;

        // Initialize status - handle null buttons gracefully
        this.showGreen = (green != null) ? green.isChecked() : true;
        this.showYellow = (yellow != null) ? yellow.isChecked() : true;
        this.showRed = (red != null) ? red.isChecked() : true;
        this.showBlue = (blue != null) ? blue.isChecked() : true;

        // Listen to toggles
        CompoundButton.OnCheckedChangeListener listener = (buttonView, isChecked) -> {
            updateFromButtons();
            android.util.Log.d("FilterManager", "Filter changed: " +
                    "green=" + showGreen +
                    ", yellow=" + showYellow +
                    ", red=" + showRed +
                    ", blue=" + showBlue);
            if (callback != null) {
                callback.run();
            }
        };

        if (btnGreen != null) {
            btnGreen.setOnCheckedChangeListener(listener);
            android.util.Log.d("FilterManager", "Green button listener attached");
        }
        if (btnYellow != null) {
            btnYellow.setOnCheckedChangeListener(listener);
            android.util.Log.d("FilterManager", "Yellow button listener attached");
        }
        if (btnRed != null) {
            btnRed.setOnCheckedChangeListener(listener);
            android.util.Log.d("FilterManager", "Red button listener attached");
        }
        if (btnBlue != null) {
            btnBlue.setOnCheckedChangeListener(listener);
            android.util.Log.d("FilterManager", "Blue button listener attached");
        }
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
                    shouldShow = showBlue && shouldShowBlueCategory();
                    break;
            }

            if (shouldShow) {
                filtered.add(pr);
            }
        }
        return filtered;
    }

    private boolean shouldShowBlueCategory() {
        if (bikeTypeManager == null) {
            return true;
        }

        BikeType currentType = bikeTypeManager.getCurrentBikeType();
        return currentType == BikeType.GRAVEL_BIKE ||
                currentType == BikeType.GRAVEL_BIKEPACKING;
    }

    public static RoadCategory categorizeRoad(int score, PolylineResult road, BikeTypeManager bikeTypeManager) {
        boolean useBlueCategory = false;
        if (bikeTypeManager != null) {
            BikeType currentType = bikeTypeManager.getCurrentBikeType();
            useBlueCategory = currentType == BikeType.GRAVEL_BIKE ||
                    currentType == BikeType.GRAVEL_BIKEPACKING;
        }

        if (useBlueCategory && isAsphaltRoad(road)) {
            return RoadCategory.BLUE;
        }

        if (score >= 20) return RoadCategory.GREEN;
        if (score >= 10) return RoadCategory.YELLOW;
        return RoadCategory.RED;
    }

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

    public enum RoadCategory {
        GREEN,
        YELLOW,
        RED,
        BLUE
    }

    public boolean isShowGreen() { return showGreen; }
    public boolean isShowYellow() { return showYellow; }
    public boolean isShowRed() { return showRed; }
    public boolean isShowBlue() { return showBlue; }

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