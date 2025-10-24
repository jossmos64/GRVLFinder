package be.kuleuven.gt.grvlfinder.main;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.app_needs.LegendView;
import be.kuleuven.gt.grvlfinder.bike_type.BikeType;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.FilterManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.maps.HybridOverlayManager;
import be.kuleuven.gt.grvlfinder.weather.ui.WeatherLegendView;

/**
 * UIManager - Original with HybridOverlayManager for Mapsforge support
 */
public class UIManager {

    public interface RoadClickListener {
        void onRoadClicked(PolylineResult road, GeoPoint tapLocation);
    }

    private final Activity activity;
    private final MapView map;
    private final BikeTypeManager bikeTypeManager;
    private final FilterManager filterManager;
    private final HybridOverlayManager overlayManager;

    private Button findButton, exportButton, undoButton;
    private Button streetViewSequenceButton, streetViewSingleButton;
    private LinearLayout streetViewModeContainer;

    private View legendView;
    private LinearLayout weatherLegendView;

    private List<Polyline> currentPolylines = new ArrayList<>();

    private static final String PREF_WEATHER_INFLUENCE = "weather_influence_enabled";
    private android.widget.Switch weatherInfluenceSwitch;
    private boolean weatherInfluenceEnabled = true;
    public interface WeatherInfluenceListener {
        void onWeatherInfluenceChanged(boolean enabled);
    }
    private WeatherInfluenceListener weatherInfluenceListener;

    public UIManager(Activity activity, MapView map,
                     BikeTypeManager bikeTypeManager, FilterManager filterManager,
                     HybridOverlayManager overlayManager) {
        this.activity = activity;
        this.map = map;
        this.bikeTypeManager = bikeTypeManager;
        this.filterManager = filterManager;
        this.overlayManager = overlayManager;
    }

    public void setupUI() {
        bindButtons();
        setupLegend();
        setupOSMAttribution();
        updateUIForBikeType();
    }

    private void bindButtons() {
        findButton = activity.findViewById(R.id.findButton);
        exportButton = activity.findViewById(R.id.exportButton);
        undoButton = activity.findViewById(R.id.undoButton);

        streetViewSequenceButton = activity.findViewById(R.id.streetViewSequenceButton);
        streetViewSingleButton = activity.findViewById(R.id.streetViewSingleButton);
        streetViewModeContainer = activity.findViewById(R.id.streetViewModeContainer);
    }

    private void setupLegend() {
        LinearLayout legendContainer = activity.findViewById(R.id.legendContainer);
        if (legendContainer != null) {
            legendView = LegendView.create(activity);
            legendContainer.addView(legendView);
            LegendView.updateForBikeType(legendView, bikeTypeManager.getCurrentBikeType());

            setupFilterButtonsFromLegend(legendView);

            // --- WEATHER INFLUENCE SETUP ---
            weatherInfluenceSwitch = legendView.findViewById(R.id.weatherInfluenceSwitch);
            if (weatherInfluenceSwitch != null) {
                SharedPreferences prefs = android.preference.PreferenceManager.getDefaultSharedPreferences(activity);
                boolean enabled = prefs.getBoolean(PREF_WEATHER_INFLUENCE, true);
                weatherInfluenceSwitch.setChecked(enabled);
                weatherInfluenceEnabled = enabled;
                weatherInfluenceSwitch.setOnCheckedChangeListener((button, isChecked) -> {
                    setWeatherInfluenceEnabled(isChecked);
                });

                // === FORCEER DE GROENE KLEUR ===
                int colorGreen = Color.parseColor("#475e41");
                int colorGreenTransparent = Color.parseColor("#80475e41"); // 50% transparant
                int colorGray = Color.parseColor("#BDBDBD");
                int colorGrayLight = Color.parseColor("#F1F1F1");

                // Maak de ColorStateList voor de 'thumb' (het bolletje)
                ColorStateList thumbTintList = new ColorStateList(
                        new int[][] {
                                new int[] { android.R.attr.state_checked }, // 'aan' status
                                new int[] {}  // default 'uit' status
                        },
                        new int[] {
                                colorGreen,
                                colorGrayLight
                        }
                );
                weatherInfluenceSwitch.setThumbTintList(thumbTintList);

                // Maak de ColorStateList voor de 'track' (de rail)
                ColorStateList trackTintList = new ColorStateList(
                        new int[][] {
                                new int[] { android.R.attr.state_checked }, // 'aan' status
                                new int[] {}  // default 'uit' status
                        },
                        new int[] {
                                colorGreenTransparent,
                                colorGray
                        }
                );
                weatherInfluenceSwitch.setTrackTintList(trackTintList);
                // === EINDE STYLING ===
            }

            weatherLegendView = WeatherLegendView.create(activity);
            legendContainer.addView(weatherLegendView);
        }
    }

    private void setupFilterButtonsFromLegend(View legendView) {
        ToggleButton btnGreen = legendView.findViewById(R.id.btnGreen);
        ToggleButton btnYellow = legendView.findViewById(R.id.btnYellow);
        ToggleButton btnRed = legendView.findViewById(R.id.btnRed);
        ToggleButton btnBlue = legendView.findViewById(R.id.btnBlue);

        filterManager.setButtons(btnGreen, btnYellow, btnRed, btnBlue);
        updateBlueButtonVisibility();
    }

    public void setFilterCallback(Runnable callback) {
        filterManager.setFilterCallback(callback);
    }

    private void setupOSMAttribution() {
        TextView osmAttribution = activity.findViewById(R.id.osmAttribution);
        if (osmAttribution != null) {
            osmAttribution.setOnClickListener(v -> {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.openstreetmap.org/copyright"));
                activity.startActivity(browserIntent);
            });
        }
    }

    public void updateUIForBikeType() {
        BikeType currentType = bikeTypeManager.getCurrentBikeType();

        if (findButton != null) {
            findButton.setText(BikeTypeMessageProvider.getFindButtonText(currentType));
        }

        if (legendView != null) {
            LegendView.updateForBikeType(legendView, currentType);
        }

        updateBlueButtonVisibility();
    }

    private void updateBlueButtonVisibility() {
        if (legendView == null) return;

        ToggleButton btnBlue = legendView.findViewById(R.id.btnBlue);
        if (btnBlue == null) return;

        BikeType currentType = bikeTypeManager.getCurrentBikeType();
        boolean shouldShowBlue = currentType == BikeType.GRAVEL_BIKE ||
                currentType == BikeType.GRAVEL_BIKEPACKING;

        btnBlue.setVisibility(shouldShowBlue ? View.VISIBLE : View.GONE);

        TextView blueLabel = legendView.findViewById(R.id.blueLabel);
        if (blueLabel != null) {
            blueLabel.setVisibility(shouldShowBlue ? View.VISIBLE : View.GONE);
        }
    }

    /**
     * Draw polylines - uses HybridOverlayManager for Mapsforge, original method for osmdroid
     */
    public void drawResults(List<PolylineResult> results, boolean makeClickable,
                            RoadClickListener clickListener) {

        // Clear overlays
        overlayManager.clearOverlays();

        if (map != null) {
            for (Polyline p : currentPolylines) {
                map.getOverlays().remove(p);
            }
        }
        currentPolylines.clear();

        if (results == null || results.isEmpty()) {
            if (map != null) {
                map.invalidate();
            }
            return;
        }

        // If Mapsforge mode, use HybridOverlayManager to draw on top
        if (overlayManager.isMapsforgeMode()) {
            android.util.Log.d("UIManager", "Drawing " + results.size() + " roads on Mapsforge (on top)");

            for (PolylineResult pr : results) {
                // Use PolylineRenderer to create the polyline (gets color, etc.)
                // But we can't use it directly since it needs a MapView
                // So we extract the points and add via HybridOverlayManager
                List<GeoPoint> points = pr.getPoints();
                if (points != null && points.size() >= 2) {
                    // Get the color from PolylineRenderer logic
                    int color = getColorFromScore(pr.getScore());
                    overlayManager.addPolyline(points, color, 8.0f);
                }
            }
            return;
        }

        // Original osmdroid drawing
        if (map == null) {
            return;
        }

        for (PolylineResult pr : results) {
            Polyline pl = PolylineRenderer.createPolyline(pr, bikeTypeManager);

            if (makeClickable && clickListener != null) {
                pl.setOnClickListener((polyline, mapView, eventPos) -> {
                    clickListener.onRoadClicked(pr, eventPos);
                    return true;
                });
            } else {
                pl.setOnClickListener(null);
            }

            map.getOverlays().add(pl);
            currentPolylines.add(pl);
        }

        map.invalidate();
    }

    /**
     * Get color from score (same logic as PolylineRenderer)
     */
    private int getColorFromScore(int score) {
        if (score >= 80) {
            return android.graphics.Color.rgb(34, 139, 34); // Forest Green
        } else if (score >= 60) {
            return android.graphics.Color.rgb(50, 205, 50); // Lime Green
        } else if (score >= 40) {
            return android.graphics.Color.rgb(255, 215, 0); // Gold
        } else if (score >= 20) {
            return android.graphics.Color.rgb(255, 140, 0); // Dark Orange
        } else {
            return android.graphics.Color.rgb(220, 20, 60); // Crimson
        }
    }

    // Street View Mode Buttons Control
    public void showStreetViewModeButtons(boolean show) {
        if (streetViewModeContainer != null) {
            streetViewModeContainer.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    public void setStreetViewSequenceMode(boolean isSequence) {
        if (streetViewSequenceButton != null) {
            if (isSequence) {
                streetViewSequenceButton.setBackgroundTintList(
                        android.content.res.ColorStateList.valueOf(
                                android.graphics.Color.parseColor("#4CAF50")));
            } else {
                streetViewSequenceButton.setBackgroundTintList(
                        android.content.res.ColorStateList.valueOf(
                                android.graphics.Color.parseColor("#d0b58a")));
            }
        }

        if (streetViewSingleButton != null) {
            if (!isSequence) {
                streetViewSingleButton.setBackgroundTintList(
                        android.content.res.ColorStateList.valueOf(
                                android.graphics.Color.parseColor("#4CAF50")));
            } else {
                streetViewSingleButton.setBackgroundTintList(
                        android.content.res.ColorStateList.valueOf(
                                android.graphics.Color.parseColor("#d0b58a")));
            }
        }
    }

    public void setStreetViewButtonHighlighted(boolean highlighted) {
        // No longer needed - handled by menu system
    }

    public LinearLayout getWeatherLegendView() {
        return weatherLegendView;
    }

    public boolean isWeatherInfluenceEnabled() {
        return weatherInfluenceEnabled;
    }

    public void setWeatherInfluenceEnabled(boolean enabled) {
        weatherInfluenceEnabled = enabled;
        SharedPreferences prefs = android.preference.PreferenceManager.getDefaultSharedPreferences(activity);
        prefs.edit().putBoolean(PREF_WEATHER_INFLUENCE, enabled).apply();
        if (weatherInfluenceListener != null) {
            weatherInfluenceListener.onWeatherInfluenceChanged(enabled);
        }
    }

    public void setWeatherInfluenceListener(WeatherInfluenceListener listener) {
        this.weatherInfluenceListener = listener;
        if (listener != null) {
            listener.onWeatherInfluenceChanged(weatherInfluenceEnabled);
        }
    }

    // UI State Methods
    public void showToast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }

    public void showToastLong(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }

    public void setFindButtonEnabled(boolean enabled) {
        if (findButton != null) {
            findButton.setEnabled(enabled);
        }
    }

    public void setDrawExploreButtonText(String text) {
        // No longer used - Draw/Explore is in Tools menu
    }

    // Click listener setters
    public void setOnFindClickListener(Runnable listener) {
        if (findButton != null) {
            findButton.setOnClickListener(v -> listener.run());
        }
    }

    public void setOnExportClickListener(Runnable listener) {
        if (exportButton != null) {
            exportButton.setOnClickListener(v -> listener.run());
        }
    }

    public void setOnUndoClickListener(Runnable listener) {
        if (undoButton != null) {
            undoButton.setOnClickListener(v -> listener.run());
        }
    }

    public void setOnStreetViewSequenceClickListener(Runnable listener) {
        if (streetViewSequenceButton != null) {
            streetViewSequenceButton.setOnClickListener(v -> listener.run());
        }
    }

    public void setOnStreetViewSingleClickListener(Runnable listener) {
        if (streetViewSingleButton != null) {
            streetViewSingleButton.setOnClickListener(v -> listener.run());
        }
    }

    // Legacy setters (no-op for backwards compatibility)
    public void setOnCriteriaClickListener(Runnable listener) {}
    public void setOnBikeTypeClickListener(Runnable listener) {}
    public void setOnStreetViewClickListener(Runnable listener) {}
    public void setOnWeatherClickListener(Runnable listener) {}
    public void setOnMudAnalysisClickListener(Runnable listener) {}
    public void setOnFavoritesClickListener(Runnable listener) {}
    public void setOnDrawExploreClickListener(Runnable listener) {}
    public void setOnTutorialClickListener(Runnable listener) {}
    public void setOnGpxAnalyzerClickListener(Runnable listener) {}
}