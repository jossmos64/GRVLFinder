package be.kuleuven.gt.grvlfinder.main;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.bike_type.BikeType;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.bike_type.CriteriaSettingsDialog;
import be.kuleuven.gt.grvlfinder.bike_type.SettingsActivity;
import be.kuleuven.gt.grvlfinder.elevation.ElevationStorageManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.EnhancedPolylineDetailsDialog;
import be.kuleuven.gt.grvlfinder.gpx_analysis.FilterManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.GpxAnalyzerActivity;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.maps.BaseMapActivity;
import be.kuleuven.gt.grvlfinder.maps.HybridOverlayManager;
import be.kuleuven.gt.grvlfinder.maps.OfflineModeIndicator;
//import be.kuleuven.gt.grvlfinder.mud_analysis.EnhancedMudAnalysisDialogV2;
//import be.kuleuven.gt.grvlfinder.mud_analysis.EnhancedMudIndexCalculatorV2;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator;
//import be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculatorV2;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudIndexCalculator;
//import be.kuleuven.gt.grvlfinder.mud_analysis.OsmTagMudMapper;
import be.kuleuven.gt.grvlfinder.routing.RouteManager;
import be.kuleuven.gt.grvlfinder.app_needs.TutorialActivity;
import be.kuleuven.gt.grvlfinder.offline_maps.OfflineMapsActivity;
import be.kuleuven.gt.grvlfinder.offline_maps.OfflineDataManager;

/**
 * MainActivity - HYBRID: Works with both osmdroid and Mapsforge
 */
public class MainActivity extends BaseMapActivity {

    private static final String TAG = "MainActivity";

    private BikeTypeManager bikeTypeManager;
    private MudAwareScoreCalculator scoreCalculator;
    private FilterManager filterManager;
    private RouteManager routeManager;

    private UIManager uiManager;
    private DataManager dataManager;
    private StreetViewDelegate streetViewDelegate;
    private WeatherDelegate weatherDelegate;
    private FavoritesDelegate favoritesDelegate;
    private DrawingModeDelegate drawingModeDelegate;
    private ElevationDelegate elevationDelegate;

    private ProgressBar progressBar;
    private Button bikeSettingsButton;
    private Button toolsButton;
    private Button favoritesButton;
    private Button helpButton;

    private OfflineModeIndicator offlineIndicator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ElevationStorageManager.initialize(this);
        setContentView(R.layout.activity_main);

        // Initialize managers BEFORE map
        initializeManagers();

        // Initialize map - will use offline .map if available
        android.view.ViewGroup mapContainer = findViewById(R.id.map);
        if (mapContainer == null) {
            Log.e(TAG, "Map container not found!");
            Toast.makeText(this, "Map initialization failed", Toast.LENGTH_LONG).show();
            return;
        }
        initializeMap(mapContainer);

        // CRITICAL: Initialize delegates AFTER map is ready
        initializeDelegatesAfterMap();

        // Initialize offline indicator
        offlineIndicator = new OfflineModeIndicator(this, offlineDataManager);
        offlineIndicator.update();

        progressBar = findViewById(R.id.progressBar);

        uiManager.setupUI();
        dataManager.loadWeights();

        LinearLayout weatherLegendView = uiManager.getWeatherLegendView();
        if (weatherLegendView != null) {
            weatherDelegate.setWeatherLegendView(weatherLegendView);
            Log.d(TAG, "Weather legend view successfully injected");
        }

        setupGroupedMenuButtons();
        setupClickListeners();
        setupMapEventHandlers();

        checkOfflineStatus();
    }

    private void initializeManagers() {
        bikeTypeManager = new BikeTypeManager(prefs);

        Map<String, Integer> weights = new HashMap<>();
        weights.put("surface", 10);
        weights.put("smoothness", 5);
        weights.put("tracktype", 10);
        weights.put("bicycle", 0);
        weights.put("width", 10);
        weights.put("length", 10);
        weights.put("slope", 10);

        // RESTORED: Use V1 calculator (not V2)
        scoreCalculator = new MudAwareScoreCalculator(weights, this);
        scoreCalculator.setBikeTypeManager(bikeTypeManager);

        filterManager = new FilterManager();
        filterManager.setBikeTypeManager(bikeTypeManager);
    }

    private void initializeDelegatesAfterMap() {
        // Create RouteManager
        routeManager = new RouteManager(osmdroidMap, this);
        routeManager.setDependencies(bikeTypeManager, scoreCalculator);

        // Create HybridOverlayManager to draw on top of both map types
        HybridOverlayManager overlayManager = new HybridOverlayManager(osmdroidMap, mapsforgeMap);

        // CRITICAL: For Mapsforge mode, create a dummy osmdroid map for delegate compatibility
        MapView mapForDelegates = osmdroidMap;
        if (mapForDelegates == null) {
            // Create minimal dummy map (won't be displayed, just for delegates)
            mapForDelegates = new org.osmdroid.views.MapView(this);
            Log.w(TAG, "Created dummy osmdroid map for Mapsforge delegate compatibility");
        }

        // Initialize UIManager with overlay manager
        uiManager = new UIManager(this, mapForDelegates, bikeTypeManager, filterManager, overlayManager);
        dataManager = new DataManager(this, prefs, scoreCalculator, bikeTypeManager);

        streetViewDelegate = new StreetViewDelegate(this, mapForDelegates, uiManager);
        weatherDelegate = new WeatherDelegate(this, scoreCalculator, dataManager, mapForDelegates);
        favoritesDelegate = new FavoritesDelegate(this, mapForDelegates, bikeTypeManager, dataManager);
        drawingModeDelegate = new DrawingModeDelegate(this, routeManager, dataManager);
        elevationDelegate = new ElevationDelegate(this, routeManager);

        // Wire weather influence switch to score calculator and rescoring
        uiManager.setWeatherInfluenceListener(enabled -> {
            if (scoreCalculator instanceof be.kuleuven.gt.grvlfinder.weather.WeatherAwareScoreCalculator) {
                ((be.kuleuven.gt.grvlfinder.weather.WeatherAwareScoreCalculator) scoreCalculator)
                        .setWeatherDataEnabled(enabled);
                dataManager.invalidateCache();
                // If roads are already loaded, rescore immediately
                if (dataManager.hasLoadedRoads()) {
                    dataManager.rescoreRoadsWithWeather();
                    // Trigger map redraw if needed
                    updateMapWithClickableRoads(true);
                }
            }
        });

        favoritesDelegate.setMenuCallback(new FavoritesDelegate.FavoritesMenuCallback() {
            @Override
            public void onSaveCurrentRoute() {
                drawingModeDelegate.handleSaveCurrentRoute();
            }

            @Override
            public void onDrawNewFavorite() {
                drawingModeDelegate.startDrawingForFavorite();
            }
        });

        streetViewDelegate.setModeChangeListener(new StreetViewDelegate.ModeChangeListener() {
            @Override
            public void onStreetViewModeChanged(boolean active) {
                updateMapWithClickableRoads(true);
            }

            @Override
            public void onSequenceModeChanged(boolean isSequence) {
                updateMapWithClickableRoads(true);
            }
        });

        if (mapsforgeMap != null) {
            Log.d(TAG, "Mapsforge map active - will use offline road data for polylines");
        }
    }

    private void setupClickListeners() {
        uiManager.setOnFindClickListener(() -> handleFindGravel());
        uiManager.setOnExportClickListener(() -> drawingModeDelegate.handleExportGpx());
        uiManager.setOnUndoClickListener(() -> routeManager.undoLastSegment());
        uiManager.setOnStreetViewSequenceClickListener(() -> streetViewDelegate.selectSequenceMode());
        uiManager.setOnStreetViewSingleClickListener(() -> streetViewDelegate.selectSingleImageMode());

        uiManager.setFilterCallback(() -> updateMapFilter());

        drawingModeDelegate.setOnModeChangedListener(isDrawing -> {
            if (isDrawing) {
                elevationDelegate.showElevationGraph();
            } else {
                elevationDelegate.hideElevationGraph();
            }
        });
    }

    private void setupMapEventHandlers() {
        // Only add event handlers if using osmdroid
        if (osmdroidMap != null) {
            MapEventsReceiver mapReceiver = new MapEventsReceiver() {
                @Override
                public boolean singleTapConfirmedHelper(GeoPoint p) {
                    if (drawingModeDelegate.isDrawingRoute()) {
                        routeManager.addPointToRoute(p);
                        return true;
                    }
                    return false;
                }

                @Override
                public boolean longPressHelper(GeoPoint p) {
                    return false;
                }
            };
            osmdroidMap.getOverlays().add(new MapEventsOverlay(mapReceiver));
            Log.d(TAG, "Map event handlers added (osmdroid mode)");
        } else {
            Log.w(TAG, "Mapsforge mode: Interactive features limited");
        }
    }

    private void handleDrawExploreToggle() {
        if (routeManager.isMapsforgeMode()) {
            Toast.makeText(this,
                    "Route drawing requires online mode\nSwitch to online maps in settings",
                    Toast.LENGTH_LONG).show();
            return;
        }

        drawingModeDelegate.toggleDrawExploreMode();

        if (drawingModeDelegate.isDrawingRoute()) {
            updateMapWithClickableRoads(false);
        } else {
            updateMapWithClickableRoads(true);
        }
    }

    private void handleFindGravel() {
        BoundingBox bbox = getBoundingBox();

        if (!DataManager.isValidViewport(bbox)) {
            uiManager.showToast("Viewport too large - please zoom in.");
            return;
        }

        // Check offline road data availability
        if (dataManager.isUsingOfflineMode()) {
            boolean hasOfflineData = dataManager.hasOfflineDataForBbox(bbox);

            if (!hasOfflineData) {
                showNoOfflineDataDialog();
                return;
            }
        }

        if (dataManager.canUseCachedResults(bbox)) {
            weatherDelegate.checkAndRefetchWeatherIfNeeded(
                    DataManager.calculateCenter(bbox)
            );
            updateMapFilter();
            return;
        }

        weatherDelegate.fetchWeatherForViewport(bbox);
        dataManager.fetchRoads(bbox, this, new DataManager.FetchCallback() {
            @Override
            public void onPreExecute() {
                progressBar.setVisibility(View.VISIBLE);
                uiManager.setFindButtonEnabled(false);
                uiManager.showToast(getLoadingMessage());
            }

            @Override
            public void onSuccess(List<PolylineResult> results) {
                progressBar.setVisibility(View.GONE);
                uiManager.setFindButtonEnabled(true);
                routeManager.setRoadNetwork(results);
                updateMapFilter();
                uiManager.showToast(getResultMessage(results.size()));
            }

            @Override
            public void onError(String error) {
                progressBar.setVisibility(View.GONE);
                uiManager.setFindButtonEnabled(true);

                if (error.contains("No address associated with hostname") ||
                        error.contains("Unable to resolve host")) {
                    showNoInternetDialog();
                } else {
                    uiManager.showToast("Error: " + error);
                }
            }
        });
    }

    private void updateMapFilter() {
        List<PolylineResult> filtered = filterManager.applyFilter(
                dataManager.getCachedResults()
        );

        boolean makeClickable = !drawingModeDelegate.isDrawingRoute()
                && !drawingModeDelegate.isSavingFavorite();

        uiManager.drawResults(filtered, makeClickable, (road, tapLocation) -> {
            // Check if we're in selecting mode for favorites
            if (favoritesDelegate.getManager().isInSelectingMode()) {
                favoritesDelegate.handleRoadTap(road);
                return;
            }

            if (streetViewDelegate.isStreetViewModeActive()) {
                if (streetViewDelegate.isSequenceMode()) {
                    streetViewDelegate.showStreetViewForRoad(road.getPoints());
                } else {
                    GeoPoint closestPoint = streetViewDelegate.findClosestPointOnRoad(
                            road.getPoints(), tapLocation);
                    if (closestPoint != null) {
                        streetViewDelegate.showSingleStreetViewImage(closestPoint);
                    } else {
                        GeoPoint midpoint = road.getPoints().get(road.getPoints().size() / 2);
                        streetViewDelegate.showSingleStreetViewImage(midpoint);
                    }
                }
            } else {
                showRoadDetailsWithMudAnalysis(road);
            }
        });
    }

    private void showRoadDetailsWithMudAnalysis(PolylineResult road) {
        // Just show the standard dialog with V1 mud analysis
        EnhancedPolylineDetailsDialog.show(this, road, scoreCalculator);
    }

    private void updateMapWithClickableRoads(boolean clickable) {
        List<PolylineResult> filtered = filterManager.applyFilter(
                dataManager.getCachedResults()
        );

        if (filtered != null) {
            uiManager.drawResults(filtered, clickable, (road, tapLocation) -> {
                // Check if we're in selecting mode for favorites
                if (favoritesDelegate.getManager().isInSelectingMode()) {
                    favoritesDelegate.handleRoadTap(road);
                    return;
                }

                if (streetViewDelegate.isStreetViewModeActive()) {
                    if (streetViewDelegate.isSequenceMode()) {
                        streetViewDelegate.showStreetViewForRoad(road.getPoints());
                    } else {
                        GeoPoint closestPoint = streetViewDelegate.findClosestPointOnRoad(
                                road.getPoints(), tapLocation);
                        if (closestPoint != null) {
                            streetViewDelegate.showSingleStreetViewImage(closestPoint);
                        } else {
                            GeoPoint midpoint = road.getPoints().get(road.getPoints().size() / 2);
                            streetViewDelegate.showSingleStreetViewImage(midpoint);
                        }
                    }
                } else {
                    EnhancedPolylineDetailsDialog.show(this, road, scoreCalculator);
                }
            });
        }
    }

    private void showBikeTypeDialog() {
        BikeTypeDialogManager.show(this, bikeTypeManager,
                new BikeTypeDialogManager.Callback() {
                    @Override
                    public void onBikeTypeSelected(BikeType bikeType) {
                        uiManager.updateUIForBikeType();
                        dataManager.invalidateCache();
                        Toast.makeText(MainActivity.this,
                                "Selected: " + bikeType.getDisplayName(), Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onCustomCriteriaRequested() {
                        CustomCriteriaDialogManager.show(MainActivity.this,
                                bikeTypeManager, dataManager);
                    }
                }
        );
    }

    private void showCriteriaDialog() {
        Map<String, Integer> weights = bikeTypeManager.getCurrentWeights();
        CriteriaSettingsDialog.show(this, weights);

        new Handler().postDelayed(() -> {
            dataManager.loadWeights();
            dataManager.invalidateCache();
            Toast.makeText(this,
                    "Criteria updated - use 'Find Gravel' to see changes",
                    Toast.LENGTH_SHORT).show();
        }, 500);
    }

    private void showMudAnalysisDialog() {
        if (locationOverlay == null || locationOverlay.getMyLocation() == null) {
            Toast.makeText(this, "Waiting for location...", Toast.LENGTH_SHORT).show();
            return;
        }

        GeoPoint location = locationOverlay.getMyLocation();

        // Find the closest road to get OSM tags (IMPORTANT!)
        Map<String, String> osmTags = findClosestRoadTags(location);
        double slope = findClosestRoadSlope(location);

        if (osmTags == null) {
            osmTags = new HashMap<>();
            Log.w(TAG, "No road found nearby - analysis will use soil data only");
            Toast.makeText(this,
                    "No road found nearby - showing analysis without road surface data",
                    Toast.LENGTH_SHORT).show();
        } else {
            Log.d(TAG, "Found nearby road with tags: " + osmTags);
        }

        android.app.Dialog loadingDialog =
                be.kuleuven.gt.grvlfinder.mud_analysis.MudAnalysisDialog.showLoading(this);

        // Pass OSM tags to the analysis
        scoreCalculator.analyzeMudRisk(location, osmTags, slope,
                new MudAwareScoreCalculator.MudAnalysisCallback() {
                    @Override
                    public void onAnalysisComplete(MudIndexCalculator.MudAnalysis analysis) {
                        loadingDialog.dismiss();
                        be.kuleuven.gt.grvlfinder.mud_analysis.MudAnalysisDialog.show(
                                MainActivity.this, analysis);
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

    private Map<String, String> findClosestRoadTags(GeoPoint location) {
        List<PolylineResult> roads = dataManager.getCachedResults();

        if (roads == null || roads.isEmpty()) {
            return null;
        }

        PolylineResult closestRoad = null;
        double minDistance = Double.MAX_VALUE;

        // Find the closest road within 100 meters
        for (PolylineResult road : roads) {
            for (GeoPoint point : road.getPoints()) {
                double distance = location.distanceToAsDouble(point);
                if (distance < minDistance && distance < 100) { // 100m radius
                    minDistance = distance;
                    closestRoad = road;
                }
            }
        }

        if (closestRoad != null) {
            Log.d(TAG, String.format("Found closest road at %.1fm distance", minDistance));
            return closestRoad.getTags();
        }

        return null;
    }

    private double findClosestRoadSlope(GeoPoint location) {
        List<PolylineResult> roads = dataManager.getCachedResults();

        if (roads == null || roads.isEmpty()) {
            return 0.0;
        }

        PolylineResult closestRoad = null;
        double minDistance = Double.MAX_VALUE;

        for (PolylineResult road : roads) {
            if (road.getPoints() == null || road.getPoints().isEmpty()) {
                continue;
            }

            for (GeoPoint point : road.getPoints()) {
                double distance = location.distanceToAsDouble(point);
                if (distance < minDistance && distance < 100) {
                    minDistance = distance;
                    closestRoad = road;
                }
            }
        }

        if (closestRoad != null && closestRoad.getMaxSlopePercent() >= 0) {
            return closestRoad.getMaxSlopePercent();
        }

        return 0.0;
    }

    private String getLoadingMessage() {
        return BikeTypeMessageProvider.getLoadingMessage(
                bikeTypeManager.getCurrentBikeType()
        );
    }

    private String getResultMessage(int count) {
        return BikeTypeMessageProvider.getResultMessage(
                bikeTypeManager.getCurrentBikeType(), count
        );
    }

    private void openTutorial() {
        startActivity(new Intent(this, TutorialActivity.class));
    }

    private void openGpxAnalyzer() {
        startActivity(new Intent(this, GpxAnalyzerActivity.class));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (streetViewDelegate != null) {
            streetViewDelegate.cleanup();
        }
        if (elevationDelegate != null) {
            elevationDelegate.cleanup();
        }
        if (routeManager != null) {
            routeManager.cleanup();
        }
    }

    private void setupGroupedMenuButtons() {
        bikeSettingsButton = findViewById(R.id.bikeSettingsButton);
        toolsButton = findViewById(R.id.toolsButton);
        favoritesButton = findViewById(R.id.favoritesButton);
        helpButton = findViewById(R.id.helpButton);

        if (bikeSettingsButton != null) {
            bikeSettingsButton.setOnClickListener(v -> showBikeSettingsMenu());
        }

        if (toolsButton != null) {
            toolsButton.setOnClickListener(v -> showToolsMenu());
        }

        if (favoritesButton != null) {
            favoritesButton.setOnClickListener(v -> favoritesDelegate.showFavoritesMenu());
        }

        if (helpButton != null) {
            helpButton.setOnClickListener(v -> showHelpMenu());
        }
    }

    private void showBikeSettingsMenu() {
        MenuDialogs.showBikeSettingsMenu(this, new MenuDialogs.BikeSettingsCallback() {
            @Override
            public void onSelectBikeType() {
                showBikeTypeDialog();
            }

            @Override
            public void onAdjustCriteria() {
                showCriteriaDialog();
            }


        });
    }

    private void showToolsMenu() {
        MenuDialogs.showToolsMenu(this, new MenuDialogs.ToolsCallback() {
            @Override
            public void onGpxAnalyzer() {
                openGpxAnalyzer();
            }

            @Override
            public void onDrawExplore() {
                handleDrawExploreToggle();
            }

            @Override
            public void onStreetView() {
                streetViewDelegate.toggleStreetViewMode();
            }

            @Override
            public void onWeather() {
                weatherDelegate.showWeatherDialog();
            }

            @Override
            public void onMudAnalysis() {
                showMudAnalysisDialog();
            }

            @Override
            public void onManageOfflineMaps() {
                openOfflineMapsActivity();
            }
        });
    }

    private void openOfflineMapsActivity() {
        startActivity(new Intent(this, OfflineMapsActivity.class));
    }

    private void showHelpMenu() {
        MenuDialogs.showHelpMenu(this, new MenuDialogs.HelpCallback() {
            @Override
            public void onTutorial() {
                openTutorial();
            }

            @Override
            public void onDocumentation() {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }

            @Override
            public void onTireGuide() {
                // NEW: Open tire education dialog
                be.kuleuven.gt.grvlfinder.tire_recommendations.TireEducationDialog.show(MainActivity.this);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (offlineIndicator != null) {
            offlineIndicator.update();
        }
        updateOfflineMapIndicator();
    }

    private void updateOfflineMapIndicator() {
        if (offlineDataManager != null) {
            OfflineDataManager.OfflineDataStatus status = offlineDataManager.getStatus();

            if (status.offlineRoadDataEnabled && status.roadDataRegionsCount > 0) {
                Log.d(TAG, "Offline road data: " + status.roadDataRegionsCount + " regions");
            }

            if (status.offlineModeEnabled && status.tileCacheSize > 1024 * 1024) {
                Log.d(TAG, "Cached tiles: " +
                        be.kuleuven.gt.grvlfinder.offline_maps.OSMStorageManager.formatSize(status.tileCacheSize) +
                        " (" + status.cachedTileCount + " tiles)");
            }

            if (status.isFullyOffline()) {
                Log.d(TAG, "FULL OFFLINE MODE ACTIVE");
            }
        }
    }

    private void checkOfflineStatus() {
        if (offlineDataManager != null) {
            OfflineDataManager.OfflineDataStatus status = offlineDataManager.getStatus();

            if (status.offlineRoadDataEnabled && status.roadDataRegionsCount == 0) {
                new Handler().postDelayed(() -> {
                    Toast.makeText(this,
                            "Offline mode is ON but no road data downloaded. " +
                                    "Go to Tools â†’ Manage Offline Maps",
                            Toast.LENGTH_LONG).show();
                }, 1000);
            }
        }
    }

    private void showNoOfflineDataDialog() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("No Offline Data Available")
                .setMessage("You're in offline mode, but haven't downloaded road data for this area yet.\n\n" +
                        "Options:\n" +
                        "â€¢ Download road data for this region\n" +
                        "â€¢ Switch to online mode")
                .setPositiveButton("Download Data", (dialog, which) -> {
                    openOfflineMapsActivity();
                })
                .setNegativeButton("Go Online", (dialog, which) -> {
                    dataManager.setOfflineMode(false);
                    offlineDataManager.setUseOfflineRoadData(false);
                    Toast.makeText(this, "Switched to online mode", Toast.LENGTH_SHORT).show();
                    configureMapTileSource();
                    invalidateMap();
                })
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void showNoInternetDialog() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("No Internet Connection")
                .setMessage("Cannot reach online services.\n\n" +
                        "You can:\n" +
                        "â€¢ Enable offline mode and download data\n" +
                        "â€¢ Try again when connected")
                .setPositiveButton("Enable Offline Mode", (dialog, which) -> {
                    dataManager.setOfflineMode(true);
                    offlineDataManager.setUseOfflineRoadData(true);
                    Toast.makeText(this,
                            "Offline mode enabled. Download data from Tools menu",
                            Toast.LENGTH_LONG).show();

                    configureMapTileSource();
                    invalidateMap();

                    new Handler().postDelayed(() -> {
                        openOfflineMapsActivity();
                    }, 500);
                })
                .setNegativeButton("Try Again", (dialog, which) -> {
                    handleFindGravel();
                })
                .setNeutralButton("Cancel", null)
                .show();
    }

    @Override
    public void onBackPressed() {
        if (favoritesDelegate != null && favoritesDelegate.getManager().isInSelectingMode()) {
            favoritesDelegate.exitSelectingMode();
            Toast.makeText(this, "Cancelled selecting road", Toast.LENGTH_SHORT).show();
            return;
        }

        if (drawingModeDelegate != null && drawingModeDelegate.isDrawingRoute()) {
            drawingModeDelegate.cancelDrawing();
            return;
        }

        super.onBackPressed();
    }

    public FavoritesDelegate getFavoritesDelegate() {
        return favoritesDelegate;
    }
}