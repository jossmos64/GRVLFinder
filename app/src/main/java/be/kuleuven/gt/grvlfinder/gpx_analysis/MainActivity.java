package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;

import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.app_needs.LegendView;
import be.kuleuven.gt.grvlfinder.app_needs.TutorialActivity;
import be.kuleuven.gt.grvlfinder.bike_type.BikeType;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeSelectionDialog;
import be.kuleuven.gt.grvlfinder.bike_type.CriteriaSettingsDialog;
import be.kuleuven.gt.grvlfinder.bike_type.CustomCriteriaDialog;
import be.kuleuven.gt.grvlfinder.bike_type.SettingsActivity;
import be.kuleuven.gt.grvlfinder.category.CategoryManager;
import be.kuleuven.gt.grvlfinder.category.CategoryManagerDialog;
import be.kuleuven.gt.grvlfinder.category.CategorySegmentsDialog;
import be.kuleuven.gt.grvlfinder.category.CategorySelectionDialog;
import be.kuleuven.gt.grvlfinder.data_utils.GpxExporter;
import be.kuleuven.gt.grvlfinder.elevation.ElevationStorageManager;
import be.kuleuven.gt.grvlfinder.elevation.GpxElevationHelper;
import be.kuleuven.gt.grvlfinder.maps.BaseMapActivity;
import be.kuleuven.gt.grvlfinder.maps.OverpassService;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAnalysisDialog;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudIndexCalculator;
import be.kuleuven.gt.grvlfinder.routing.RouteManager;
import be.kuleuven.gt.grvlfinder.segments.dialogs.AllSegmentsVisibilityDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.dialogs.FavoriteSegmentDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;
import be.kuleuven.gt.grvlfinder.segments.favorite.dialogs.FavoriteSegmentsListDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.dialogs.FavoritesVisibilityDialog;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;
import be.kuleuven.gt.grvlfinder.weather.service.WeatherService;
import be.kuleuven.gt.grvlfinder.weather.ui.WeatherLegendView;
import be.kuleuven.gt.grvlfinder.weather.model.DailyWeather;
import be.kuleuven.gt.grvlfinder.streetview.MapillaryIntegrationManager;
import be.kuleuven.gt.grvlfinder.weather.api.WeatherCallback;
import be.kuleuven.gt.grvlfinder.weather.ui.dialog.WeatherWarningDialog;
import be.kuleuven.gt.grvlfinder.streetview.overlay.SimpleCoverageOverlay;

public class MainActivity extends BaseMapActivity {

    private static final String TAG = "MainActivity";
    private static final double MAX_VIEWPORT_SPAN_DEG = 0.3;
    private static final long CACHE_TTL_MS = 60 * 1000;
    private MapillaryIntegrationManager streetViewManager;
    private Button streetViewButton;

    private Button findButton, exportButton, undoButton, criteriaButton, drawExploreButton, gpxAnalyzerButton;
    private Button weatherButton;
    private ProgressBar progressBar;

    private Map<String, Integer> weights = new HashMap<>();
    private MudAwareScoreCalculator scoreCalculator;
    private FilterManager filterManager;
    private RouteManager routeManager;

    private List<Polyline> currentPolylines = new ArrayList<>();
    private BoundingBox lastBBoxQueried = null;
    private List<PolylineResult> lastResultsCache = null;
    private long lastQueryTimeMs = 0;

    private boolean isDrawingRoute = false;
    private boolean hasLoadedRoads = false;
    private Button bikeTypeButton;
    private BikeTypeManager bikeTypeManager;
    private View legendView;
    private LinearLayout weatherLegendView;
    private Button tutorialButton;

    private boolean hasLoadedWeatherOnce = false;
    private GeoPoint lastWeatherFetchLocation = null;
    private static final double WEATHER_REFETCH_DISTANCE_KM = 5.0;

    private FavoriteSegmentManager favoriteSegmentManager;
    private Button favoritesButton, saveSegmentButton;
    private boolean isSavingFavorite = false;

    private PremiumElevationGraphView elevationGraphView;
    private FrameLayout elevationGraphContainer;
    private ImageButton closeElevationGraphButton;
    private ProgressBar elevationGraphProgress;

    private boolean isStreetViewModeActive = false;
    private boolean isStreetViewSequenceMode = false; // true = full sequence, false = single image
    private Button streetViewSequenceButton;
    private Button streetViewSingleButton;
    private SimpleCoverageOverlay coverageOverlay;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ElevationStorageManager.initialize(this);
        setContentView(R.layout.activity_main);

        initializeMap(findViewById(R.id.map));

        initializeWeights();
        initializeCoverageOverlay();
        scoreCalculator = new MudAwareScoreCalculator(weights, this);
        filterManager = new FilterManager();
        routeManager = new RouteManager(map);
        bikeTypeManager = new BikeTypeManager(prefs);

        scoreCalculator.setBikeTypeManager(bikeTypeManager);
        routeManager.setDependencies(bikeTypeManager, scoreCalculator);
        filterManager.setBikeTypeManager(bikeTypeManager);
        favoriteSegmentManager = new FavoriteSegmentManager(this, map);
        streetViewManager = new MapillaryIntegrationManager(this, map);

        bindUI();
        setupEventHandlers();
        updateUIForBikeType();
        bindElevationGraphUI();
        setupCoverageAutoRefresh();

        Button settingsButton = findViewById(R.id.settingsButton);
        settingsButton.setOnClickListener(v -> {
            startActivity(new android.content.Intent(MainActivity.this, SettingsActivity.class));
        });

        map.addMapListener(new org.osmdroid.events.MapListener() {
            @Override
            public boolean onScroll(org.osmdroid.events.ScrollEvent event) {
                return false;
            }

            @Override
            public boolean onZoom(org.osmdroid.events.ZoomEvent event) {
                return false;
            }
        });

    }

    private void bindUI() {
        findButton = findViewById(R.id.findButton);
        exportButton = findViewById(R.id.exportButton);
        undoButton = findViewById(R.id.undoButton);
        criteriaButton = findViewById(R.id.criteriaButton);
        drawExploreButton = findViewById(R.id.drawExploreButton);
        progressBar = findViewById(R.id.progressBar);
        bikeTypeButton = findViewById(R.id.bikeTypeButton);
        gpxAnalyzerButton = findViewById(R.id.gpxAnalyzerButton);
        tutorialButton = findViewById(R.id.tutorialButton);
        weatherButton = findViewById(R.id.weatherButton);
        favoritesButton = findViewById(R.id.favoritesButton);
        saveSegmentButton = findViewById(R.id.saveSegmentButton);
        streetViewButton = findViewById(R.id.streetViewButton);
        streetViewButton = findViewById(R.id.streetViewButton);
        streetViewSequenceButton = findViewById(R.id.streetViewSequenceButton);
        streetViewSingleButton = findViewById(R.id.streetViewSingleButton);

        Button mudAnalysisButton = findViewById(R.id.mudAnalysisButton);

        if (streetViewSequenceButton != null) {
            streetViewSequenceButton.setVisibility(View.GONE);
        }

        if (streetViewSingleButton != null) {
            streetViewSingleButton.setVisibility(View.GONE);
        }

        if (mudAnalysisButton != null) {
            mudAnalysisButton.setOnClickListener(v -> showMudAnalysisDialog());
        }

        if (saveSegmentButton != null) {
            saveSegmentButton.setVisibility(View.GONE);
        }

        TextView osmAttribution = findViewById(R.id.osmAttribution);
        osmAttribution.setOnClickListener(v -> {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.openstreetmap.org/copyright"));
            startActivity(browserIntent);
        });

        LinearLayout legendContainer = findViewById(R.id.legendContainer);
        if (legendContainer != null) {
            legendView = LegendView.create(this);
            legendContainer.addView(legendView);
            LegendView.updateForBikeType(legendView, bikeTypeManager.getCurrentBikeType());

            weatherLegendView = WeatherLegendView.create(this);
            legendContainer.addView(weatherLegendView);
        }

        View topButtons = findViewById(R.id.topButtonContainer);
        if (topButtons != null) {
            topButtons.bringToFront();
            topButtons.invalidate();
        }

        // Filter buttons - only 4 categories now (green, yellow, red, blue)
        ToggleButton btnGreen = findViewById(R.id.btnGreen);
        ToggleButton btnYellow = findViewById(R.id.btnYellow);
        ToggleButton btnRed = findViewById(R.id.btnRed);
        ToggleButton btnBlue = findViewById(R.id.btnBlue);      // Asphalt

        filterManager.setButtons(btnGreen, btnYellow, btnRed, btnBlue);
        filterManager.setFilterCallback(() -> updateMapFilter());

        updateBlueButtonVisibility();
    }

    private void initializeCoverageOverlay() {
        coverageOverlay = new SimpleCoverageOverlay();
        map.getOverlays().add(0, coverageOverlay); // Add at bottom layer
    }

    private void updateBlueButtonVisibility() {
        ToggleButton btnBlue = findViewById(R.id.btnBlue);
        if (btnBlue == null) return;

        BikeType currentType = bikeTypeManager.getCurrentBikeType();
        boolean shouldShowBlue = currentType == BikeType.GRAVEL_BIKE ||
                currentType == BikeType.GRAVEL_BIKEPACKING;

        btnBlue.setVisibility(shouldShowBlue ? View.VISIBLE : View.GONE);
    }

    private void bindElevationGraphUI() {
        elevationGraphView = findViewById(R.id.elevationGraphView);
        elevationGraphContainer = findViewById(R.id.elevationGraphContainer);
        closeElevationGraphButton = findViewById(R.id.closeElevationGraphButton);
        elevationGraphProgress = findViewById(R.id.elevationGraphProgress);

        if (closeElevationGraphButton != null) {
            closeElevationGraphButton.setOnClickListener(v -> hideElevationGraph());
        }

        // Connect premium elevation graph to route manager
        if (routeManager != null && elevationGraphView != null) {
            routeManager.setElevationGraphView(elevationGraphView);
        }
    }

    private void setupEventHandlers() {
        findButton.setOnClickListener(v -> handleFindGravel());
        exportButton.setOnClickListener(v -> handleExportGpx());
        undoButton.setOnClickListener(v -> routeManager.undoLastSegment());
        bikeTypeButton.setOnClickListener(v -> showBikeTypeDialog());
        gpxAnalyzerButton.setOnClickListener(v -> openGpxAnalyzer());
        tutorialButton.setOnClickListener(v -> openTutorial());
        weatherButton.setOnClickListener(v -> showWeatherDialog());

        if (streetViewButton != null) {
            streetViewButton.setOnClickListener(v -> toggleStreetViewMode());
        }

        if (streetViewSequenceButton != null) {
            streetViewSequenceButton.setOnClickListener(v -> selectSequenceMode());
        }

        if (streetViewSingleButton != null) {
            streetViewSingleButton.setOnClickListener(v -> selectSingleImageMode());
        }

        if (favoritesButton != null) {
            favoritesButton.setOnClickListener(v -> showFavoritesMenu());
        }

        if (saveSegmentButton != null) {
            saveSegmentButton.setOnClickListener(v -> handleSaveFavoriteSegment());
        }

        if (criteriaButton != null) {
            criteriaButton.setOnClickListener(v ->
                    CriteriaSettingsDialog.show(this, weights));
        }

        if (streetViewButton != null) {
            streetViewButton.setOnClickListener(v -> showStreetViewAtCurrentLocation());
        }

        drawExploreButton.setOnClickListener(v -> toggleDrawExploreMode());

        MapEventsReceiver mapReceiver = new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                if (isDrawingRoute) {
                    routeManager.addPointToRoute(p);
                }
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) { return false; }
        };
        map.getOverlays().add(new MapEventsOverlay(mapReceiver));
    }




    /**
     * Show street view at current map center or user location
     */
    private void showStreetViewAtCurrentLocation() {
        if (isStreetViewModeActive) {
            // Turn OFF street view mode
            exitStreetViewMode();
        } else {
            // Turn ON street view mode
            enterStreetViewMode();
        }
    }

    private void toggleStreetViewMode() {
        if (isStreetViewModeActive) {
            exitStreetViewMode();
        } else {
            enterStreetViewMode();
        }
    }

    private void enterStreetViewMode() {
        if (lastResultsCache == null || lastResultsCache.isEmpty()) {
            Toast.makeText(this, "Please use 'Find Gravel' first to load roads", Toast.LENGTH_LONG).show();
            return;
        }

        isStreetViewModeActive = true;

        if (streetViewButton != null) {
            streetViewButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#FF9800"))
            );
        }

        if (streetViewSequenceButton != null) {
            streetViewSequenceButton.setVisibility(View.VISIBLE);
        }
        if (streetViewSingleButton != null) {
            streetViewSingleButton.setVisibility(View.VISIBLE);
        }

        // Show coverage overlay with green dots
        if (coverageOverlay != null) {
            coverageOverlay.setVisible(true);

            Toast.makeText(this, "Loading street view coverage...", Toast.LENGTH_SHORT).show();

            coverageOverlay.updateCoverage(map, new SimpleCoverageOverlay.CoverageUpdateCallback() {
                @Override
                public void onSuccess(int imageCount) {
                    runOnUiThread(() -> {
                        if (imageCount > 0) {
                            Toast.makeText(MainActivity.this,
                                    "✓ " + imageCount + " street view images available (green dots)",
                                    Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(MainActivity.this,
                                    "No street view coverage in this area - try zooming in on roads",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this,
                                "Could not load street view coverage",
                                Toast.LENGTH_SHORT).show();
                    });
                }
            });
        }

        Toast.makeText(this, "🎬 Street View Mode Active - Green dots show available imagery", Toast.LENGTH_LONG).show();
    }

    private void selectSequenceMode() {
        isStreetViewSequenceMode = true;

        if (streetViewSequenceButton != null) {
            streetViewSequenceButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#4CAF50"))
            );
        }
        if (streetViewSingleButton != null) {
            streetViewSingleButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#d0b58a"))
            );
        }

        Toast.makeText(this, "🎬 Sequence Mode: Tap any road to play full sequence", Toast.LENGTH_LONG).show();
        updateRoadsForStreetViewMode();
    }

    private void selectSingleImageMode() {
        isStreetViewSequenceMode = false;

        if (streetViewSequenceButton != null) {
            streetViewSequenceButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#d0b58a"))
            );
        }
        if (streetViewSingleButton != null) {
            streetViewSingleButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#4CAF50"))
            );
        }

        Toast.makeText(this, "📷 Single Image Mode: Tap anywhere to view nearest image", Toast.LENGTH_LONG).show();
        updateRoadsForStreetViewMode();
    }

    private void updateRoadsForStreetViewMode() {
        List<PolylineResult> filtered = filterManager.applyFilter(lastResultsCache);

        for (Polyline p : currentPolylines) {
            map.getOverlays().remove(p);
        }
        currentPolylines.clear();

        for (PolylineResult pr : filtered) {
            Polyline pl = new Polyline();
            pl.setPoints(pr.getPoints());

            FilterManager.RoadCategory category = FilterManager.categorizeRoad(pr.getScore(), pr, bikeTypeManager);
            int baseColor;

            switch (category) {
                case GREEN:
                    baseColor = 0xDD228B22;  // FULL opacity - no dimming!
                    break;
                case YELLOW:
                    baseColor = 0xDDFFA500;  // FULL opacity
                    break;
                case RED:
                    baseColor = 0xCCDC143C;  // FULL opacity
                    break;
                case BLUE:
                    baseColor = 0xDD4169E1;  // FULL opacity
                    break;
                default:
                    baseColor = 0xDD999999;  // FULL opacity
                    break;
            }

            pl.setColor(baseColor);
            pl.setWidth(10.0f);

            pl.setOnClickListener((polyline, mapView, eventPos) -> {
                if (isStreetViewSequenceMode) {
                    // Use the ORIGINAL working method - just call streetViewManager directly!
                    if (streetViewManager != null && pr.getPoints() != null) {
                        streetViewManager.showStreetViewForRoad(pr.getPoints());
                    }
                } else {
                    GeoPoint clickPoint = findClosestPointOnRoad(pr.getPoints(), eventPos);
                    if (clickPoint != null) {
                        showSingleStreetViewImage(clickPoint);
                    }
                }
                return true;
            });

            map.getOverlays().add(pl);
            currentPolylines.add(pl);
        }

        map.invalidate();
    }

    private void showSingleStreetViewImage(GeoPoint location) {
        Dialog loadingDialog = createStreetViewLoadingDialog("Finding Nearest Image");
        loadingDialog.show();

        be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository repository =
                new be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository();

        repository.findNearestImage(location,
                new be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository.ImageCallback() {
                    @Override
                    public void onImageFound(be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage image) {
                        new Handler(Looper.getMainLooper()).post(() -> {
                            loadingDialog.dismiss();
                            showSingleImageViewer(image);
                        });
                    }

                    @Override
                    public void onNoImageFound() {
                        new Handler(Looper.getMainLooper()).post(() -> {
                            loadingDialog.dismiss();
                            showNoStreetViewDialog(location);
                        });
                    }

                    @Override
                    public void onError(String error) {
                        new Handler(Looper.getMainLooper()).post(() -> {
                            loadingDialog.dismiss();
                            Toast.makeText(MainActivity.this, "Error: " + error, Toast.LENGTH_SHORT).show();
                        });
                    }
                });
    }

    private void showSingleImageViewer(be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage image) {
        List<be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage> singleImageList = new ArrayList<>();
        singleImageList.add(image);
        be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence sequence =
                new be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence(singleImageList);

        be.kuleuven.gt.grvlfinder.streetview.ui.StreetViewViewer viewer =
                new be.kuleuven.gt.grvlfinder.streetview.ui.StreetViewViewer(this, sequence);
        viewer.show();
    }

    private Dialog createStreetViewLoadingDialog(String message) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(32), dpToPx(32), dpToPx(32), dpToPx(32));
        container.setGravity(android.view.Gravity.CENTER);

        TextView icon = new TextView(this);
        icon.setText("📸");
        icon.setTextSize(56f);
        icon.setGravity(android.view.Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(this);
        title.setText(message);
        title.setTextSize(20f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(16), 0, 0);
        container.addView(title);

        ProgressBar progress = new ProgressBar(this);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progressParams.setMargins(0, dpToPx(24), 0, 0);
        container.addView(progress, progressParams);

        dialog.setContentView(container);
        dialog.setCancelable(true);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        return dialog;
    }

    private void exitStreetViewMode() {
        isStreetViewModeActive = false;
        isStreetViewSequenceMode = false;

        if (streetViewButton != null) {
            streetViewButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#d0b58a"))
            );
        }

        if (streetViewSequenceButton != null) {
            streetViewSequenceButton.setVisibility(View.GONE);
            streetViewSequenceButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#d0b58a"))
            );
        }
        if (streetViewSingleButton != null) {
            streetViewSingleButton.setVisibility(View.GONE);
            streetViewSingleButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#d0b58a"))
            );
        }

        // Hide coverage overlay and clear data
        if (coverageOverlay != null) {
            coverageOverlay.setVisible(false);
            coverageOverlay.clearCoverage();
            map.invalidate();
        }

        Toast.makeText(this, "Street View mode disabled", Toast.LENGTH_SHORT).show();
        updateMapFilter();
    }

    private void setupCoverageRefresh() {
        map.addMapListener(new org.osmdroid.events.MapListener() {
            private long lastUpdateTime = 0;
            private static final long UPDATE_DELAY_MS = 1000;

            @Override
            public boolean onScroll(org.osmdroid.events.ScrollEvent event) {
                if (isStreetViewModeActive && coverageOverlay != null && coverageOverlay.isVisible()) {
                    long now = System.currentTimeMillis();
                    if (now - lastUpdateTime > UPDATE_DELAY_MS) {
                        lastUpdateTime = now;
                        coverageOverlay.updateCoverage(map, null);
                    }
                }
                return false;
            }

            @Override
            public boolean onZoom(org.osmdroid.events.ZoomEvent event) {
                if (isStreetViewModeActive && coverageOverlay != null && coverageOverlay.isVisible()) {
                    coverageOverlay.updateCoverage(map, null);
                }
                return false;
            }
        });
    }

    private void setupCoverageAutoRefresh() {
        map.addMapListener(new org.osmdroid.events.MapListener() {
            private long lastUpdateTime = 0;
            private static final long UPDATE_DELAY_MS = 1500; // Wait 1.5s after user stops moving

            @Override
            public boolean onScroll(org.osmdroid.events.ScrollEvent event) {
                if (isStreetViewModeActive && coverageOverlay != null && coverageOverlay.isVisible()) {
                    scheduleUpdateCoverage();
                }
                return false;
            }

            @Override
            public boolean onZoom(org.osmdroid.events.ZoomEvent event) {
                if (isStreetViewModeActive && coverageOverlay != null && coverageOverlay.isVisible()) {
                    scheduleUpdateCoverage();
                }
                return false;
            }

            private void scheduleUpdateCoverage() {
                long now = System.currentTimeMillis();
                if (now - lastUpdateTime > UPDATE_DELAY_MS) {
                    lastUpdateTime = now;
                    new Handler().postDelayed(() -> {
                        if (isStreetViewModeActive && coverageOverlay != null) {
                            coverageOverlay.updateCoverage(map, new SimpleCoverageOverlay.CoverageUpdateCallback() {
                                @Override
                                public void onSuccess(int imageCount) {
                                    // Silent update - no toast
                                }

                                @Override
                                public void onError(String error) {
                                    // Silent failure
                                }
                            });
                        }
                    }, 500);
                }
            }
        });
    }

    private GeoPoint findClosestPointOnRoad(List<GeoPoint> roadPoints, GeoPoint clickLocation) {
        if (roadPoints == null || roadPoints.isEmpty()) return null;

        GeoPoint closest = roadPoints.get(0);
        double minDistance = clickLocation.distanceToAsDouble(closest);

        for (GeoPoint point : roadPoints) {
            double distance = clickLocation.distanceToAsDouble(point);
            if (distance < minDistance) {
                minDistance = distance;
                closest = point;
            }
        }

        return closest;
    }

    private void showNoStreetViewDialog(GeoPoint location) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(32), dpToPx(32), dpToPx(32), dpToPx(32));

        TextView icon = new TextView(this);
        icon.setText("🔍");
        icon.setTextSize(56f);
        icon.setGravity(android.view.Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(this);
        title.setText("No Street View Found");
        title.setTextSize(20f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(16), 0, 0);
        container.addView(title);

        TextView message = new TextView(this);
        message.setText("No Mapillary images found within 50m.\n\nYou can browse the area on Mapillary's website.");
        message.setTextSize(14f);
        message.setTextColor(android.graphics.Color.parseColor("#666666"));
        message.setGravity(android.view.Gravity.CENTER);
        message.setPadding(0, dpToPx(12), 0, dpToPx(24));
        container.addView(message);

        Button closeButton = createModernButton(this, "Close", false);
        closeButton.setOnClickListener(v -> dialog.dismiss());

        container.addView(closeButton);

        dialog.setContentView(container);

        Window dialogWindow = dialog.getWindow();
        if (dialogWindow != null) {
            dialogWindow.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialogWindow.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    /**
     * Show street view for a specific road segment
     * Call this from your road click handler
     */
    private void showStreetViewForRoad(PolylineResult road) {
        if (road != null && road.getPoints() != null && !road.getPoints().isEmpty()) {
            // Use midpoint of road
            GeoPoint midpoint = road.getPoints().get(road.getPoints().size() / 2);
            if (streetViewManager != null && road.getPoints() != null) {
                streetViewManager.showStreetViewForRoad(road.getPoints());
            }
        } else {
            Toast.makeText(this, "No road data available", Toast.LENGTH_SHORT).show();
        }
    }

    private void fetchWeatherForCurrentLocation() {
        if (weatherLegendView != null) {
            WeatherLegendView.setLoading(weatherLegendView, true);
        }

        if (locationOverlay != null) {
            locationOverlay.runOnFirstFix(() -> {
                runOnUiThread(() -> {
                    GeoPoint location = locationOverlay.getMyLocation();
                    if (location != null) {
                        fetchWeatherForLocation(location);
                    }
                });
            });
        }
    }

    private void fetchWeatherForLocation(GeoPoint location) {
        Log.d(TAG, "Fetching weather for: " + location.getLatitude() + ", " + location.getLongitude());

        // Create WeatherService instance
        WeatherService weatherService = new WeatherService();

        weatherService.fetchWeatherCondition(location, new WeatherCallback() {
            @Override
            public void onWeatherDataReceived(WeatherCondition condition) {
                scoreCalculator.setWeatherCondition(condition);

                if (weatherLegendView != null) {
                    WeatherLegendView.updateWeatherStatus(weatherLegendView, condition);
                }

                if (condition.isMuddy()) {
                    Toast.makeText(MainActivity.this,
                            condition.getWarningMessage(),
                            Toast.LENGTH_LONG).show();
                }

                if (lastResultsCache != null && !lastResultsCache.isEmpty()) {
                    for (PolylineResult road : lastResultsCache) {
                        int newScore = scoreCalculator.calculateScore(
                                road.getTags(),
                                road.getPoints()
                        );
                        road.setScore(newScore);
                    }
                    updateMapFilter();
                }

                Log.d(TAG, "Weather updated: " + condition.getRainyDaysCount() +
                        " rainy days, muddy=" + condition.isMuddy());
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Weather fetch failed: " + error);
                if (weatherLegendView != null) {
                    WeatherLegendView.updateWeatherStatus(weatherLegendView, null);
                }
            }
        });
    }

    private void openGpxAnalyzer() {
        Intent intent = new Intent(this, GpxAnalyzerActivity.class);
        startActivity(intent);
    }

    private void toggleDrawExploreMode() {
        if (isSavingFavorite) {
            Toast.makeText(this, "Finish or cancel favorite segment first", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!hasLoadedRoads && !isDrawingRoute) {
            Toast.makeText(this, "Please use 'Find Gravel' first to load roads in this area",
                    Toast.LENGTH_LONG).show();
            return;
        }

        LinearLayout bottomContainer = findViewById(R.id.bottomButtonContainer);

        if (!isDrawingRoute) {
            isDrawingRoute = true;
            drawExploreButton.setText("🔒");
            bottomContainer.setVisibility(View.VISIBLE);

            // Show elevation graph
            showElevationGraph();

            Toast.makeText(this, "Route drawing activated - tap anywhere to draw",
                    Toast.LENGTH_SHORT).show();

            if (lastResultsCache != null) {
                drawResults(filterManager.applyFilter(lastResultsCache));
            }
        } else {
            isDrawingRoute = false;
            drawExploreButton.setText("✏️");
            bottomContainer.setVisibility(View.GONE);

            // Hide elevation graph
            hideElevationGraph();

            routeManager.clearRoute();
            Toast.makeText(this, "Explore mode activated", Toast.LENGTH_SHORT).show();

            if (lastResultsCache != null) {
                drawResults(filterManager.applyFilter(lastResultsCache));
            }
        }
    }

    private void showElevationGraph() {
        if (elevationGraphContainer != null) {
            elevationGraphContainer.setVisibility(View.VISIBLE);

            // Animate in
            elevationGraphContainer.setAlpha(0f);
            elevationGraphContainer.animate()
                    .alpha(1f)
                    .setDuration(300)
                    .start();
        }
    }

    private void hideElevationGraph() {
        if (elevationGraphContainer != null) {
            elevationGraphContainer.animate()
                    .alpha(0f)
                    .setDuration(200)
                    .withEndAction(() -> elevationGraphContainer.setVisibility(View.GONE))
                    .start();
        }
    }

    private String getLoadingMessage() {
        BikeType currentType = bikeTypeManager.getCurrentBikeType();
        switch (currentType) {
            case RACE_ROAD:
                return "Loading roads with elevation analysis...";
            case GRAVEL_BIKE:
                return "Loading gravel roads with elevation analysis...";
            case RACE_BIKEPACKING:
                return "Loading touring routes with elevation analysis...";
            case GRAVEL_BIKEPACKING:
                return "Loading adventure routes with elevation analysis...";
            case CUSTOM:
                return "Loading with custom criteria and elevation analysis...";
            default:
                return "Searching with elevation analysis...";
        }
    }

    private String getResultMessage(int resultCount) {
        BikeType currentType = bikeTypeManager.getCurrentBikeType();
        switch (currentType) {
            case RACE_ROAD:
                return "Found: " + resultCount + " roads";
            case GRAVEL_BIKE:
                return "Found: " + resultCount + " gravel roads";
            case RACE_BIKEPACKING:
                return "Found: " + resultCount + " touring routes";
            case GRAVEL_BIKEPACKING:
                return "Found: " + resultCount + " adventure routes";
            case CUSTOM:
                return "Found: " + resultCount + " routes (custom)";
            default:
                return "Found: " + resultCount + " roads";
        }
    }

    private void handleExportGpx() {
        if (!routeManager.hasRoute()) {
            Toast.makeText(this, "No route drawn", Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_route_name, null);
        EditText input = dialogView.findViewById(R.id.routeNameInput);
        Button cancelBtn = dialogView.findViewById(R.id.cancelButton);
        Button saveBtn = dialogView.findViewById(R.id.saveButton);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        // Show elevation stats if available
        if (elevationGraphView != null) {
            PremiumElevationGraphView.ElevationStats stats = elevationGraphView.getStats();
            if (stats != null) {
                Toast.makeText(this,
                        String.format("Route stats: ↗ %.0fm ↘ %.0fm (%.1fkm)",
                                stats.elevationGain, stats.elevationLoss,
                                routeManager.getDrawnRoute().size() > 1 ?
                                        calculateRouteDistance(routeManager.getDrawnRoute()) / 1000.0 : 0),
                        Toast.LENGTH_LONG).show();
            }
        }

        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        saveBtn.setOnClickListener(v -> {
            String routeName = input.getText().toString().trim();
            if (routeName.isEmpty()) {
                routeName = "route";
            }
            String filename = routeName.replaceAll("[^a-zA-Z0-9_\\-]", "_") + ".gpx";

            progressBar.setVisibility(View.VISIBLE);

            // Check if route already has elevation data
            List<GeoPoint> route = routeManager.getDrawnRoute();
            boolean hasElevation = false;
            for (GeoPoint point : route) {
                if (point.getAltitude() != 0.0) {
                    hasElevation = true;
                    break;
                }
            }

            if (hasElevation) {
                // Route already has elevation, export directly
                Toast.makeText(this, "Exporting route with elevation data...", Toast.LENGTH_SHORT).show();

                GpxExporter.exportRouteWithElevation(MainActivity.this, route, filename,
                        new GpxExporter.ExportCallback() {
                            @Override
                            public void onSuccess(String message) {
                                progressBar.setVisibility(View.GONE);
                                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String error) {
                                progressBar.setVisibility(View.GONE);
                                Toast.makeText(MainActivity.this, error, Toast.LENGTH_SHORT).show();
                            }
                        });
            } else {
                // Need to fetch elevation data
                Toast.makeText(this, "Adding elevation data to route...", Toast.LENGTH_SHORT).show();

                GpxElevationHelper.addElevationToRoute(this, route,
                        new GpxElevationHelper.ElevationCallback() {
                            @Override
                            public void onElevationAdded(List<GeoPoint> routeWithElevation) {
                                progressBar.setVisibility(View.GONE);

                                GpxExporter.exportRouteWithElevation(MainActivity.this, routeWithElevation, filename,
                                        new GpxExporter.ExportCallback() {
                                            @Override
                                            public void onSuccess(String message) {
                                                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                                            }

                                            @Override
                                            public void onError(String error) {
                                                Toast.makeText(MainActivity.this, error, Toast.LENGTH_SHORT).show();
                                            }
                                        });
                            }

                            @Override
                            public void onError(String error) {
                                progressBar.setVisibility(View.GONE);
                                Toast.makeText(MainActivity.this,
                                        "Could not fetch elevation data. Exporting without elevation.",
                                        Toast.LENGTH_LONG).show();

                                GpxExporter.exportRouteWithElevation(MainActivity.this, route, filename,
                                        new GpxExporter.ExportCallback() {
                                            @Override
                                            public void onSuccess(String message) {
                                                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                                            }

                                            @Override
                                            public void onError(String error) {
                                                Toast.makeText(MainActivity.this, error, Toast.LENGTH_SHORT).show();
                                            }
                                        });
                            }
                        });
            }

            dialog.dismiss();
        });

        dialog.show();
    }

    private double calculateRouteDistance(List<GeoPoint> route) {
        double distance = 0;
        for (int i = 1; i < route.size(); i++) {
            distance += route.get(i-1).distanceToAsDouble(route.get(i));
        }
        return distance;
    }

    private void toggleElevationGraphVisibility() {
        if (elevationGraphContainer != null) {
            if (elevationGraphContainer.getVisibility() == View.VISIBLE) {
                hideElevationGraph();
            } else {
                showElevationGraph();
            }
        }
    }

    private void updateMapFilter() {
        if (lastResultsCache == null) return;
        List<PolylineResult> filtered = filterManager.applyFilter(lastResultsCache);
        drawResults(filtered);
    }

    private void drawResults(List<PolylineResult> results) {
        // Remove old polylines
        for (Polyline p : currentPolylines) {
            map.getOverlays().remove(p);
        }
        currentPolylines.clear();

        for (PolylineResult pr : results) {
            Polyline pl = new Polyline();
            pl.setPoints(pr.getPoints());

            // Determine color based on category - NOW PASSES bikeTypeManager
            FilterManager.RoadCategory category = FilterManager.categorizeRoad(pr.getScore(), pr, bikeTypeManager);

            switch (category) {
                case GREEN:
                    pl.setColor(0xDD228B22);  // Forest green
                    break;
                case YELLOW:
                    pl.setColor(0xDDFFA500);  // Orange
                    break;
                case RED:
                    pl.setColor(0xCCDC143C);  // Crimson red
                    break;
                case BLUE:
                    pl.setColor(0xDD4169E1);  // Royal blue for asphalt
                    break;
            }

            pl.setWidth(12.0f);

            // FIXED: Don't show dialog when selecting for favorites or when in drawing mode
            if (!isDrawingRoute && !isSavingFavorite && !favoriteSegmentManager.isInSelectingMode()) {
                pl.setOnClickListener((polyline, mapView, eventPos) -> {
                    // Show enhanced dialog directly (no more popup)
                    EnhancedPolylineDetailsDialog.show(MainActivity.this, pr, scoreCalculator);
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

    private void showRoadDetailsWithMudOption(PolylineResult road) {
        // Create dialog with street view button
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));

        // Road details (existing code)
        TextView title = new TextView(this);
        title.setText("Road Details");
        title.setTextSize(20f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        container.addView(title);

        // Add road info
        String surface = road.getTags().getOrDefault("surface", "unknown");
        String info = String.format("Surface: %s\nScore: %d", surface, road.getScore());

        TextView infoText = new TextView(this);
        infoText.setText(info);
        infoText.setTextSize(14f);
        infoText.setPadding(0, dpToPx(16), 0, dpToPx(16));
        container.addView(infoText);

        // Street View button
        Button streetViewBtn = createModernButton(this, "📸 View Street View", false);
        streetViewBtn.setOnClickListener(v -> {
            dialog.dismiss();
            showStreetViewForRoad(road);
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(0, 0, 0, dpToPx(12));
        container.addView(streetViewBtn, btnParams);

        // Mud Analysis button (existing)
        Button mudBtn = createModernButton(this, "🌧️ Analyze Mud Risk", false);
        mudBtn.setOnClickListener(v -> {
            dialog.dismiss();
            analyzeRoadMudRisk(road);
        });
        container.addView(mudBtn, btnParams);

        // Enhanced Details button (existing)
        Button detailsBtn = createModernButton(this, "ℹ️ Full Details", false);
        detailsBtn.setOnClickListener(v -> {
            dialog.dismiss();
            EnhancedPolylineDetailsDialog.show(MainActivity.this, road, scoreCalculator);
        });
        container.addView(detailsBtn, btnParams);

        // Close button
        Button closeBtn = createModernButton(this, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeBtn);

        dialog.setContentView(container);

        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (streetViewManager != null) {
            streetViewManager.cleanup();
        }
        if (isStreetViewModeActive) {
            exitStreetViewMode();
        }
        // ADD THIS:
        if (coverageOverlay != null) {
            coverageOverlay.clearCoverage();
        }
    }

    private void initializeWeights() {
        weights.put("surface", 10);
        weights.put("smoothness", 5);
        weights.put("tracktype", 10);
        weights.put("bicycle", 0);
        weights.put("width", 10);
        weights.put("length", 10);
        weights.put("slope", 10);

        loadWeights();
    }

    private void loadWeights() {
        for (String key : weights.keySet()) {
            int saved = prefs.getInt("weight_" + key, weights.get(key));
            weights.put(key, saved);
        }
        if (scoreCalculator != null) {
            scoreCalculator.updateWeights(weights);
        }
    }

    private boolean bboxSimilar(BoundingBox a, BoundingBox b) {
        double tol = 0.002;
        return Math.abs(a.getLatNorth() - b.getLatNorth()) < tol &&
                Math.abs(a.getLatSouth() - b.getLatSouth()) < tol &&
                Math.abs(a.getLonEast() - b.getLonEast()) < tol &&
                Math.abs(a.getLonWest() - b.getLonWest()) < tol;
    }

    private static final int REQ_PERM_LOCATION = 1234;

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERM_LOCATION) {
        }
    }

    private void showBikeTypeDialog() {
        BikeTypeSelectionDialog.show(this, bikeTypeManager.getCurrentBikeType(),
                // REMOVED: bikeTypeManager.isElevationDataEnabled() parameter
                new BikeTypeSelectionDialog.BikeTypeSelectionCallback() {
                    @Override
                    public void onBikeTypeSelected(BikeType bikeType) {
                        bikeTypeManager.setBikeType(bikeType);
                        updateUIForBikeType();
                        Toast.makeText(MainActivity.this,
                                "Selected: " + bikeType.getDisplayName(), Toast.LENGTH_SHORT).show();
                        invalidateCache();
                    }

                    @Override
                    public void onCustomCriteriaRequested() {
                        showCustomCriteriaDialog();
                    }

                    // REMOVED: onElevationSettingChanged() method
                });
    }

    private void showCustomCriteriaDialog() {
        CustomCriteriaDialog.show(this, bikeTypeManager.getCustomWeights(),
                new CustomCriteriaDialog.CustomCriteriaCallback() {
                    @Override
                    public void onCriteriaSaved(Map<String, Integer> weights) {
                        for (Map.Entry<String, Integer> entry : weights.entrySet()) {
                            bikeTypeManager.updateCustomWeight(entry.getKey(), entry.getValue());
                        }
                        bikeTypeManager.saveCustomWeights();

                        Toast.makeText(MainActivity.this,
                                "Custom criteria saved", Toast.LENGTH_SHORT).show();
                        invalidateCache();
                    }
                });
    }

    private void updateUIForBikeType() {
        BikeType currentType = bikeTypeManager.getCurrentBikeType();

        bikeTypeButton.setText(currentType.getEmoji());

        switch (currentType) {
            case RACE_ROAD:
                findButton.setText("Find Roads");
                break;
            case GRAVEL_BIKE:
                findButton.setText("Find Gravel");
                break;
            case RACE_BIKEPACKING:
                findButton.setText("Find Routes");
                break;
            case GRAVEL_BIKEPACKING:
                findButton.setText("Find Touring");
                break;
            case CUSTOM:
                findButton.setText("Find Custom");
                break;
        }

        if (currentType == BikeType.CUSTOM) {
            criteriaButton.setText("🎛️");
        } else {
            criteriaButton.setText("⚙️");
        }

        if (legendView != null) {
            LegendView.updateForBikeType(legendView, currentType);
        }

        // NEW: Update blue button visibility when bike type changes
        updateBlueButtonVisibility();
    }

    private void invalidateCache() {
        lastBBoxQueried = null;
        lastResultsCache = null;
        lastQueryTimeMs = 0;
        hasLoadedRoads = false;
    }

    private void openTutorial() {
        Intent intent = new Intent(this, TutorialActivity.class);
        startActivity(intent);
    }

    private void fetchWeatherForCurrentViewport() {
        BoundingBox bbox = map.getBoundingBox();

        if (weatherLegendView != null) {
            WeatherLegendView.setLoading(weatherLegendView, true);
        }

        Log.d(TAG, "Fetching weather for viewport");

        double centerLat = (bbox.getLatNorth() + bbox.getLatSouth()) / 2.0;
        double centerLon = (bbox.getLonEast() + bbox.getLonWest()) / 2.0;
        GeoPoint centerPoint = new GeoPoint(centerLat, centerLon);

        // Create WeatherService instance
        WeatherService weatherService = new WeatherService();

        weatherService.fetchWeatherForViewport(bbox, new WeatherCallback() {
            @Override
            public void onWeatherDataReceived(WeatherCondition condition) {
                lastWeatherFetchLocation = centerPoint;

                scoreCalculator.setWeatherCondition(condition);

                if (weatherLegendView != null) {
                    WeatherLegendView.updateWeatherStatus(weatherLegendView, condition);
                    WeatherLegendView.animateUpdate(weatherLegendView);
                }

                if (condition.isMuddy()) {
                    Toast.makeText(MainActivity.this,
                            "⚠️ " + condition.getRainyDaysCount() + " rainy days detected - dirt roads may be muddy",
                            Toast.LENGTH_LONG).show();
                }

                if (lastResultsCache != null && !lastResultsCache.isEmpty()) {
                    rescoreRoadsWithWeather();
                }

                Log.d(TAG, "Weather updated for region: " + condition.getRainyDaysCount() +
                        " rainy days, muddy=" + condition.isMuddy());
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Weather fetch failed: " + error);
                if (weatherLegendView != null) {
                    WeatherLegendView.updateWeatherStatus(weatherLegendView, null);
                }
            }
        });
    }

    private void rescoreRoadsWithWeather() {
        if (lastResultsCache == null || lastResultsCache.isEmpty()) {
            return;
        }

        Log.d(TAG, "Re-scoring " + lastResultsCache.size() + " roads with weather data");

        for (PolylineResult road : lastResultsCache) {
            int newScore;
            double maxSlope = road.getMaxSlopePercent();

            if (maxSlope >= 0) {
                newScore = scoreCalculator.calculateScoreWithSlope(
                        road.getTags(),
                        road.getPoints(),
                        maxSlope
                );
            } else {
                newScore = scoreCalculator.calculateScore(
                        road.getTags(),
                        road.getPoints()
                );
            }

            road.setScore(newScore);
        }

        updateMapFilter();
    }

    private void handleFindGravel() {
        BoundingBox bbox = map.getBoundingBox();
        double latSpan = bbox.getLatNorth() - bbox.getLatSouth();
        double lonSpan = bbox.getLonEast() - bbox.getLonWest();

        if (latSpan > MAX_VIEWPORT_SPAN_DEG || lonSpan > MAX_VIEWPORT_SPAN_DEG) {
            Toast.makeText(this, "Viewport too large - please zoom in.", Toast.LENGTH_LONG).show();
            return;
        }

        if (lastBBoxQueried != null && bboxSimilar(bbox, lastBBoxQueried)
                && lastResultsCache != null
                && (System.currentTimeMillis() - lastQueryTimeMs) < CACHE_TTL_MS) {

            GeoPoint currentCenter = new GeoPoint(
                    (bbox.getLatNorth() + bbox.getLatSouth()) / 2.0,
                    (bbox.getLonEast() + bbox.getLonWest()) / 2.0
            );

            if (shouldRefetchWeather(currentCenter)) {
                Log.d(TAG, "Location changed significantly - fetching fresh weather data");
                fetchWeatherAndRescoreRoads(currentCenter);
            }

            updateMapFilter();
            return;
        }

        fetchWeatherForCurrentViewport();

        // ADD "this" AS LAST PARAMETER HERE:
        OverpassService.fetchData(bbox, scoreCalculator, bikeTypeManager, new OverpassService.OverpassCallback() {
            @Override
            public void onPreExecute() {
                findButton.setEnabled(false);
                progressBar.setVisibility(View.VISIBLE);

                String loadingMessage = getLoadingMessage();
                Toast.makeText(MainActivity.this, loadingMessage, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onSuccess(List<PolylineResult> results) {
                findButton.setEnabled(true);
                progressBar.setVisibility(View.GONE);
                lastBBoxQueried = bbox;
                lastResultsCache = results;
                lastQueryTimeMs = System.currentTimeMillis();
                hasLoadedRoads = true;
                routeManager.setRoadNetwork(results);
                updateMapFilter();

                String resultMessage = getResultMessage(results.size());
                Toast.makeText(MainActivity.this, resultMessage, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String error) {
                findButton.setEnabled(true);
                progressBar.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this, "Error: " + error, Toast.LENGTH_LONG).show();
            }
        }, this);  // <-- ADD THIS PARAMETER (the context)
    }

    private boolean shouldRefetchWeather(GeoPoint currentLocation) {
        if (lastWeatherFetchLocation == null) {
            return true;
        }

        double distanceKm = lastWeatherFetchLocation.distanceToAsDouble(currentLocation) / 1000.0;
        Log.d(TAG, String.format("Distance from last weather fetch: %.2f km", distanceKm));

        return distanceKm >= WEATHER_REFETCH_DISTANCE_KM;
    }

    private void fetchWeatherAndRescoreRoads(GeoPoint location) {
        if (weatherLegendView != null) {
            WeatherLegendView.setLoading(weatherLegendView, true);
        }

        // Create WeatherService instance
        WeatherService weatherService = new WeatherService();

        weatherService.fetchWeatherCondition(location, new WeatherCallback() {
            @Override
            public void onWeatherDataReceived(WeatherCondition condition) {
                lastWeatherFetchLocation = location;

                scoreCalculator.setWeatherCondition(condition);

                if (weatherLegendView != null) {
                    WeatherLegendView.updateWeatherStatus(weatherLegendView, condition);
                    WeatherLegendView.animateUpdate(weatherLegendView);
                }

                if (condition.isMuddy()) {
                    Toast.makeText(MainActivity.this,
                            "Weather updated: " + condition.getRainyDaysCount() + " rainy days - dirt roads may be muddy",
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(MainActivity.this,
                            "Weather updated: Good conditions",
                            Toast.LENGTH_SHORT).show();
                }

                if (lastResultsCache != null && !lastResultsCache.isEmpty()) {
                    Log.d(TAG, "Re-scoring roads with fresh weather data");
                    rescoreRoadsWithWeather();
                }

                Log.d(TAG, "Weather updated for new location: " + condition.getRainyDaysCount() +
                        " rainy days, muddy=" + condition.isMuddy());
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Weather fetch failed: " + error);
                if (weatherLegendView != null) {
                    WeatherLegendView.updateWeatherStatus(weatherLegendView, null);
                }
            }
        });
    }

    private void showWeatherDialog() {
        WeatherCondition condition = scoreCalculator.getCurrentWeatherCondition();

        if (condition != null) {
            showWeatherWarningDialog(condition);
        } else {
            Toast.makeText(this, "Fetching weather data...", Toast.LENGTH_SHORT).show();
            fetchWeatherForCurrentViewport();

            new Handler().postDelayed(() -> {
                WeatherCondition cond = scoreCalculator.getCurrentWeatherCondition();
                if (cond != null) {
                    showWeatherWarningDialog(cond);
                } else {
                    showWeatherErrorDialog("Weather data could not be retrieved");
                }
            }, 2000);
        }
    }

    private void showWeatherErrorDialog(String errorMessage) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));

        // Icon
        TextView icon = new TextView(this);
        icon.setText("⚠️");
        icon.setTextSize(56f);
        icon.setGravity(android.view.Gravity.CENTER);
        container.addView(icon);

        // Title
        TextView title = new TextView(this);
        title.setText("Weather Data Unavailable");
        title.setTextSize(20f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(8), 0, dpToPx(16));
        container.addView(title);

        // Message
        TextView message = new TextView(this);
        message.setText(errorMessage);
        message.setTextSize(14f);
        message.setTextColor(android.graphics.Color.parseColor("#666666"));
        message.setPadding(0, 0, 0, dpToPx(24));
        container.addView(message);

        // Close button
        Button closeBtn = createModernButton(this, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeBtn);

        dialog.setContentView(container);

        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private void showWeatherWarningDialog(WeatherCondition condition) {
        WeatherWarningDialog.show(this, condition);
    }

    // UPDATED: Enhanced favorites menu
    // Replace the favorites-related methods in MainActivity.java with these updated versions:

    private void showFavoritesMenu() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(android.view.Gravity.CENTER);
        header.setPadding(0, dpToPx(24), 0, dpToPx(16));

        TextView icon = new TextView(this);
        icon.setText("⭐");
        icon.setTextSize(48f);
        icon.setGravity(android.view.Gravity.CENTER);
        header.addView(icon);

        TextView title = new TextView(this);
        title.setText("Favorite Segments");
        title.setTextSize(24f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(8), 0, 0);
        header.addView(title);

        mainLayout.addView(header);

        // Options
        String[] options = {
                "📁 Manage Categories",
                "👁️ Show/Hide Segments",
                "📋 Browse All Favorites",
                "💾 Save Current Route",
                "🎯 Select Road to Save",
                "✏️ Draw New Favorite"
        };

        int[] optionActions = {0, 1, 2, 3, 4, 5};

        LinearLayout optionsContainer = new LinearLayout(this);
        optionsContainer.setOrientation(LinearLayout.VERTICAL);
        optionsContainer.setPadding(dpToPx(16), 0, dpToPx(16), dpToPx(16));

        for (int i = 0; i < options.length; i++) {
            final int which = optionActions[i];
            LinearLayout optionCard = createOptionCard(this, options[i]);

            optionCard.setOnClickListener(v -> {
                dialog.dismiss();
                switch (which) {
                    case 0:
                        showCategoryManager();
                        break;
                    case 1:
                        showAllSegmentsVisibility();
                        break;
                    case 2:
                        browseAllFavorites();
                        break;
                    case 3:
                        saveCurrentRouteAsFavorite();
                        break;
                    case 4:
                        startSelectingRoadForFavorite();
                        break;
                    case 5:
                        startDrawingFavoriteSegment();
                        break;
                }
            });

            optionsContainer.addView(optionCard);

            if (i < options.length - 1) {
                addSpacing(optionsContainer, dpToPx(8));
            }
        }

        mainLayout.addView(optionsContainer);

        // Close button
        android.widget.Button closeBtn = createModernButton(this, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(dpToPx(16), 0, dpToPx(16), dpToPx(16));
        mainLayout.addView(closeBtn, btnParams);

        dialog.setContentView(mainLayout);

        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private void showCategoryManager() {
        CategoryManagerDialog.show(this,
                favoriteSegmentManager.getCategoryManager(),
                favoriteSegmentManager,
                () -> {
                    favoriteSegmentManager.refreshSegments();
                    map.invalidate();
                });
    }

    private void showAllSegmentsVisibility() {
        AllSegmentsVisibilityDialog.show(this,
                favoriteSegmentManager,
                favoriteSegmentManager.getCategoryManager(),
                () -> {
                    map.invalidate();
                });
    }

    private void browseAllFavorites() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(android.view.Gravity.CENTER);
        header.setPadding(0, dpToPx(24), 0, dpToPx(16));

        TextView title = new TextView(this);
        title.setText("Browse Favorites");
        title.setTextSize(24f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        header.addView(title);

        mainLayout.addView(header);

        // Options
        LinearLayout optionsContainer = new LinearLayout(this);
        optionsContainer.setOrientation(LinearLayout.VERTICAL);
        optionsContainer.setPadding(dpToPx(16), 0, dpToPx(16), dpToPx(16));

        LinearLayout allSegmentsCard = createOptionCard(this, "📋 All Segments");
        allSegmentsCard.setOnClickListener(v -> {
            dialog.dismiss();
            viewAllFavorites();
        });
        optionsContainer.addView(allSegmentsCard);

        addSpacing(optionsContainer, dpToPx(8));

        LinearLayout byCategoryCard = createOptionCard(this, "📁 By Category");
        byCategoryCard.setOnClickListener(v -> {
            dialog.dismiss();
            browseFavoritesByCategory();
        });
        optionsContainer.addView(byCategoryCard);

        mainLayout.addView(optionsContainer);

        // Close button
        android.widget.Button closeBtn = createModernButton(this, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(dpToPx(16), 0, dpToPx(16), dpToPx(16));
        mainLayout.addView(closeBtn, btnParams);

        dialog.setContentView(mainLayout);

        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private void browseFavoritesByCategory() {
        CategoryManager categoryManager = favoriteSegmentManager.getCategoryManager();

        CategorySelectionDialog.show(this, categoryManager,
                new CategorySelectionDialog.CategorySelectionCallback() {
                    @Override
                    public void onCategorySelected(FavoriteCategory category) {
                        viewCategorySegments(category);
                    }

                    @Override
                    public void onCreateNewCategory() {
                        Toast.makeText(MainActivity.this,
                                "Use 'Manage Categories' to create new categories",
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void viewCategorySegments(FavoriteCategory category) {
        List<FavoriteSegment> segments = favoriteSegmentManager.getSegmentsByCategory(category.getId());

        CategorySegmentsDialog.show(this, category, segments,
                favoriteSegmentManager.getCategoryManager(),
                favoriteSegmentManager,
                () -> {
                    favoriteSegmentManager.refreshSegments();
                    map.invalidate();
                });
    }

    private void viewAllFavorites() {
        List<FavoriteSegment> segments = favoriteSegmentManager.getAllSegments();

        FavoriteSegmentsListDialog.show(this, segments, segment -> {
            showSegmentDetails(segment);
        });
    }

    private void showSegmentDetails(FavoriteSegment segment) {
        FavoriteSegmentDialog.show(this, segment, new FavoriteSegmentDialog.SegmentActionCallback() {
            @Override
            public void onRename(String newName) {
                favoriteSegmentManager.renameSegment(segment.getId(), newName);
                Toast.makeText(MainActivity.this, "✅ Segment renamed", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDelete() {
                favoriteSegmentManager.deleteSegment(segment.getId(),
                        new FavoriteSegmentManager.DeleteCallback() {
                            @Override
                            public void onSuccess(String message) {
                                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String error) {
                                Toast.makeText(MainActivity.this, error, Toast.LENGTH_SHORT).show();
                            }
                        });
            }

            @Override
            public void onExport() {
                // Handled by manager
            }

            @Override
            public void onManageVisibility() {
                FavoritesVisibilityDialog.show(MainActivity.this, favoriteSegmentManager, () -> {
                    map.invalidate();
                });
            }
        });
    }

    private void saveCurrentRouteAsFavorite() {
        if (!routeManager.hasRoute()) {
            Toast.makeText(this, "No route drawn yet", Toast.LENGTH_SHORT).show();
            return;
        }

        List<GeoPoint> route = routeManager.getDrawnRoute();
        String suggestedName = getSuggestedSegmentName(route);

        // Show category selection dialog
        CategorySelectionDialog.show(this, favoriteSegmentManager.getCategoryManager(),
                new CategorySelectionDialog.CategorySelectionCallback() {
                    @Override
                    public void onCategorySelected(FavoriteCategory category) {
                        showSaveSegmentDialog(route, suggestedName, category.getId());
                    }

                    @Override
                    public void onCreateNewCategory() {
                        CategorySelectionDialog.showCreateCategoryDialog(MainActivity.this,
                                favoriteSegmentManager.getCategoryManager(),
                                newCategory -> {
                                    showSaveSegmentDialog(route, suggestedName, newCategory.getId());
                                });
                    }
                }, suggestedName);
    }

    private void startSelectingRoadForFavorite() {
        if (lastResultsCache == null || lastResultsCache.isEmpty()) {
            Toast.makeText(this, "Please use 'Find Gravel' first to load roads", Toast.LENGTH_LONG).show();
            return;
        }

        favoriteSegmentManager.setSelectingMode(true);
        Toast.makeText(this, "Tap on any road to save it as a favorite", Toast.LENGTH_LONG).show();

        drawResults(filterManager.applyFilter(lastResultsCache));

        for (int i = 0; i < currentPolylines.size(); i++) {
            Polyline pl = currentPolylines.get(i);
            PolylineResult pr = filterManager.applyFilter(lastResultsCache).get(i);

            pl.setOnClickListener((polyline, mapView, eventPos) -> {
                String suggestedName = getSuggestedSegmentName(pr.getPoints());

                // Show category selection
                CategorySelectionDialog.show(MainActivity.this,
                        favoriteSegmentManager.getCategoryManager(),
                        new CategorySelectionDialog.CategorySelectionCallback() {
                            @Override
                            public void onCategorySelected(FavoriteCategory category) {
                                showSaveSegmentDialog(pr.getPoints(), suggestedName, category.getId());
                                favoriteSegmentManager.setSelectingMode(false);
                                updateMapFilter();
                            }

                            @Override
                            public void onCreateNewCategory() {
                                CategorySelectionDialog.showCreateCategoryDialog(MainActivity.this,
                                        favoriteSegmentManager.getCategoryManager(),
                                        newCategory -> {
                                            showSaveSegmentDialog(pr.getPoints(), suggestedName, newCategory.getId());
                                            favoriteSegmentManager.setSelectingMode(false);
                                            updateMapFilter();
                                        });
                            }
                        }, suggestedName);

                return true;
            });
        }
    }

    private void startDrawingFavoriteSegment() {
        if (!hasLoadedRoads) {
            Toast.makeText(this, "Please use 'Find Gravel' first to load roads in this area",
                    Toast.LENGTH_LONG).show();
            return;
        }

        routeManager.clearRoute();

        isSavingFavorite = true;
        isDrawingRoute = true;
        drawExploreButton.setText("🔒");

        if (saveSegmentButton != null) {
            saveSegmentButton.setVisibility(View.VISIBLE);
        }

        LinearLayout bottomContainer = findViewById(R.id.bottomButtonContainer);
        if (bottomContainer != null) {
            bottomContainer.setVisibility(View.VISIBLE);
        }

        Toast.makeText(this, "Draw your favorite segment - tap anywhere on the map",
                Toast.LENGTH_LONG).show();
    }

    private void handleSaveFavoriteSegment() {
        if (!routeManager.hasRoute()) {
            Toast.makeText(this, "Draw a route first", Toast.LENGTH_SHORT).show();
            return;
        }

        List<GeoPoint> route = routeManager.getDrawnRoute();
        String suggestedName = getSuggestedSegmentName(route);

        // Show category selection
        CategorySelectionDialog.show(this, favoriteSegmentManager.getCategoryManager(),
                new CategorySelectionDialog.CategorySelectionCallback() {
                    @Override
                    public void onCategorySelected(FavoriteCategory category) {
                        showSaveSegmentDialog(route, suggestedName, category.getId());
                        exitFavoriteDrawingMode();
                    }

                    @Override
                    public void onCreateNewCategory() {
                        CategorySelectionDialog.showCreateCategoryDialog(MainActivity.this,
                                favoriteSegmentManager.getCategoryManager(),
                                newCategory -> {
                                    showSaveSegmentDialog(route, suggestedName, newCategory.getId());
                                    exitFavoriteDrawingMode();
                                });
                    }
                }, suggestedName);
    }

    private void exitFavoriteDrawingMode() {
        isSavingFavorite = false;
        isDrawingRoute = false;
        drawExploreButton.setText("✏️");

        if (saveSegmentButton != null) {
            saveSegmentButton.setVisibility(View.GONE);
        }

        LinearLayout bottomContainer = findViewById(R.id.bottomButtonContainer);
        if (bottomContainer != null) {
            bottomContainer.setVisibility(View.GONE);
        }

        routeManager.clearRoute();
        updateMapFilter();
    }

    private String getSuggestedSegmentName(List<GeoPoint> points) {
        if (points == null || points.isEmpty() || lastResultsCache == null) {
            return "My Favorite Section";
        }

        GeoPoint midPoint = points.get(points.size() / 2);
        String roadName = favoriteSegmentManager.getRoadNameAtPoint(midPoint, lastResultsCache);

        if (roadName != null && !roadName.isEmpty()) {
            return roadName;
        }

        roadName = favoriteSegmentManager.getRoadNameAtPoint(points.get(0), lastResultsCache);
        if (roadName != null && !roadName.isEmpty()) {
            return roadName;
        }

        return "My Favorite Section";
    }

    private void showSaveSegmentDialog(List<GeoPoint> points, String suggestedName, String categoryId) {
        if (points == null || points.size() < 2) {
            Toast.makeText(this, "Not enough points to save", Toast.LENGTH_SHORT).show();
            return;
        }

        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));

        // Header
        TextView icon = new TextView(this);
        icon.setText("💾");
        icon.setTextSize(48f);
        icon.setGravity(android.view.Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(this);
        title.setText("Save Favorite Segment");
        title.setTextSize(20f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(8), 0, 0);
        container.addView(title);

        // Category info
        FavoriteCategory category = favoriteSegmentManager.getCategoryManager().getCategoryById(categoryId);
        if (category != null) {
            TextView categoryInfo = new TextView(this);
            categoryInfo.setText("Category: 📁 " + category.getName());
            categoryInfo.setTextSize(14f);
            categoryInfo.setTextColor(android.graphics.Color.parseColor("#666666"));
            categoryInfo.setGravity(android.view.Gravity.CENTER);
            categoryInfo.setPadding(0, dpToPx(4), 0, dpToPx(16));
            container.addView(categoryInfo);
        }

        addSpacing(container, dpToPx(16));

        // Input field
        final EditText input = createModernEditText(this);
        input.setHint("Enter segment name");
        input.setText(suggestedName != null ? suggestedName : "My Favorite Section");
        input.setSelectAllOnFocus(true);
        container.addView(input);

        addSpacing(container, dpToPx(24));

        // Buttons
        LinearLayout buttonLayout = new LinearLayout(this);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setWeightSum(2f);

        android.widget.Button cancelBtn = createModernButton(this, "Cancel", false);
        cancelBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (isSavingFavorite) {
                exitFavoriteDrawingMode();
            }
        });

        android.widget.Button saveBtn = createModernButton(this, "💾 Save", true);
        saveBtn.setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                name = "Favorite Segment";
            }

            progressBar.setVisibility(View.VISIBLE);

            favoriteSegmentManager.saveSegment(points, name, categoryId,
                    new FavoriteSegmentManager.SaveCallback() {
                        @Override
                        public void onSuccess(String message) {
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(MainActivity.this,
                                    "✅ " + message + " in " + category.getName(),
                                    Toast.LENGTH_SHORT).show();

                            if (isSavingFavorite) {
                                exitFavoriteDrawingMode();
                            }
                        }

                        @Override
                        public void onError(String error) {
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(MainActivity.this, error, Toast.LENGTH_SHORT).show();
                        }
                    });

            dialog.dismiss();
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(4), 0, dpToPx(4), 0);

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
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private LinearLayout createOptionCard(Context context, String text) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setColor(android.graphics.Color.WHITE);
        background.setCornerRadius(dpToPx(12));
        background.setStroke(dpToPx(1), android.graphics.Color.parseColor("#E0E0E0"));
        card.setBackground(background);

        TextView textView = new TextView(context);
        textView.setText(text);
        textView.setTextSize(16f);
        textView.setTextColor(android.graphics.Color.parseColor("#475e41"));
        textView.setPadding(dpToPx(16), dpToPx(14), dpToPx(16), dpToPx(14));

        card.addView(textView);
        return card;
    }

    private android.widget.Button createModernButton(Context context, String text, boolean isPrimary) {
        android.widget.Button button = new android.widget.Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dpToPx(12));

        if (isPrimary) {
            bg.setColor(android.graphics.Color.parseColor("#d0b58a"));
            button.setTextColor(android.graphics.Color.WHITE);
        } else {
            bg.setColor(android.graphics.Color.WHITE);
            bg.setStroke(dpToPx(2), android.graphics.Color.parseColor("#d0b58a"));
            button.setTextColor(android.graphics.Color.parseColor("#d0b58a"));
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(20), dpToPx(14), dpToPx(20), dpToPx(14));

        return button;
    }

    private EditText createModernEditText(Context context) {
        EditText editText = new EditText(context);
        editText.setTextSize(16f);
        editText.setTextColor(android.graphics.Color.parseColor("#475e41"));

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.WHITE);
        bg.setCornerRadius(dpToPx(8));
        bg.setStroke(dpToPx(2), android.graphics.Color.parseColor("#d0b58a"));
        editText.setBackground(bg);

        editText.setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12));

        return editText;
    }

    private void addSpacing(LinearLayout parent, int heightPx) {
        View spacer = new View(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    /**
     * Show mud analysis for a specific road segment
     */
    private void showMudAnalysisDialog() {
        if (locationOverlay == null || locationOverlay.getMyLocation() == null) {
            Toast.makeText(this, "Waiting for location...", Toast.LENGTH_SHORT).show();
            return;
        }

        GeoPoint location = locationOverlay.getMyLocation();

        // Show loading dialog
        Dialog loadingDialog = MudAnalysisDialog.showLoading(this);

        // Perform analysis
        scoreCalculator.analyzeMudRisk(location, 0.0,
                new MudAwareScoreCalculator.MudAnalysisCallback() {
                    @Override
                    public void onAnalysisComplete(MudIndexCalculator.MudAnalysis analysis) {
                        loadingDialog.dismiss();
                        MudAnalysisDialog.show(MainActivity.this, analysis);
                    }

                    @Override
                    public void onError(String error) {
                        loadingDialog.dismiss();
                        Toast.makeText(MainActivity.this,
                                "Mud analysis failed: " + error,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    /**
     * Analyze mud risk for a specific road segment when clicked
     */
    private void analyzeRoadMudRisk(PolylineResult road) {
        if (road.getPoints() == null || road.getPoints().isEmpty()) {
            Toast.makeText(this, "No road data available", Toast.LENGTH_SHORT).show();
            return;
        }

        GeoPoint midpoint = road.getPoints().get(road.getPoints().size() / 2);
        double slope = road.getMaxSlopePercent();
        if (slope < 0) slope = 0.0;

        Dialog loadingDialog = MudAnalysisDialog.showLoading(this);

        scoreCalculator.analyzeMudRisk(midpoint, slope,
                new MudAwareScoreCalculator.MudAnalysisCallback() {
                    @Override
                    public void onAnalysisComplete(MudIndexCalculator.MudAnalysis analysis) {
                        loadingDialog.dismiss();
                        MudAnalysisDialog.show(MainActivity.this, analysis);
                    }

                    @Override
                    public void onError(String error) {
                        loadingDialog.dismiss();
                        Toast.makeText(MainActivity.this,
                                "Analysis failed: " + error,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private GeoPoint findClosestPoint(List<GeoPoint> roadPoints, GeoPoint tapLocation) {
        if (roadPoints == null || roadPoints.isEmpty()) return null;

        GeoPoint closest = roadPoints.get(0);
        double minDistance = tapLocation.distanceToAsDouble(closest);

        for (GeoPoint point : roadPoints) {
            double distance = tapLocation.distanceToAsDouble(point);
            if (distance < minDistance) {
                minDistance = distance;
                closest = point;
            }
        }

        return closest;
    }
}