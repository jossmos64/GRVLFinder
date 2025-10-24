package be.kuleuven.gt.grvlfinder.main;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.bike_type.BikeType;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.FilterManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.maps.OverpassService;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator;
import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;
import be.kuleuven.gt.grvlfinder.weather.service.WeatherService;
import be.kuleuven.gt.grvlfinder.weather.api.WeatherCallback;

/**
 * ViewModel for MainlActivity - handes all business logic and data
 */
public class MainViewModel extends AndroidViewModel {

    private static final String TAG = "MainViewModel";
    private static final double MAX_VIEWPORT_SPAN_DEG = 0.3;
    private static final long CACHE_TTL_MS = 60 * 1000;
    private static final double WEATHER_REFETCH_DISTANCE_KM = 5.0;

    // LiveData for UI observation
    private final MutableLiveData<List<PolylineResult>> roadsLiveData = new MutableLiveData<>();
    private final MutableLiveData<WeatherCondition> weatherLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loadingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorLiveData = new MutableLiveData<>();
    private final MutableLiveData<UIState> uiStateLiveData = new MutableLiveData<>(new UIState());

    // Business logic managers
    private MudAwareScoreCalculator scoreCalculator;
    private FilterManager filterManager;
    private BikeTypeManager bikeTypeManager;
    private WeatherService weatherService;

    // Cache
    private List<PolylineResult> lastResultsCache;
    private BoundingBox lastBBoxQueried;
    private long lastQueryTimeMs;
    private GeoPoint lastWeatherFetchLocation;

    public MainViewModel(@NonNull Application application) {
        super(application);
        this.weatherService = new WeatherService();
    }

    // ==================== INITIALIZATION ====================

    public void initialize(MudAwareScoreCalculator scoreCalculator,
                           FilterManager filterManager,
                           BikeTypeManager bikeTypeManager) {
        this.scoreCalculator = scoreCalculator;
        this.filterManager = filterManager;
        this.bikeTypeManager = bikeTypeManager;
        Log.d(TAG, "MainViewModel initialized");
    }

    // ==================== OBSERVABLE DATA ====================

    public LiveData<List<PolylineResult>> getRoads() {
        return roadsLiveData;
    }

    public LiveData<WeatherCondition> getWeather() {
        return weatherLiveData;
    }

    public LiveData<Boolean> getLoading() {
        return loadingLiveData;
    }

    public LiveData<String> getError() {
        return errorLiveData;
    }

    public LiveData<UIState> getUIState() {
        return uiStateLiveData;
    }

    // ==================== GRAVEL FINDING ====================

    public void findGravel(BoundingBox bbox) {
        Log.d(TAG, "findGravel called");

        // Validate viewport size
        double latSpan = bbox.getLatNorth() - bbox.getLatSouth();
        double lonSpan = bbox.getLonEast() - bbox.getLonWest();

        if (latSpan > MAX_VIEWPORT_SPAN_DEG || lonSpan > MAX_VIEWPORT_SPAN_DEG) {
            errorLiveData.postValue("Viewport too large - please zoom in.");
            return;
        }

        // Check cache
        if (isCacheValid(bbox)) {
            Log.d(TAG, "Using cached results");

            GeoPoint currentCenter = new GeoPoint(
                    (bbox.getLatNorth() + bbox.getLatSouth()) / 2.0,
                    (bbox.getLonEast() + bbox.getLonWest()) / 2.0
            );

            if (shouldRefetchWeather(currentCenter)) {
                fetchWeatherAndRescoreRoads(currentCenter);
            } else {
                applyFilterAndUpdate();
            }
            return;
        }

        // Fetch fresh data
        Log.d(TAG, "Fetching fresh data from Overpass");
        loadingLiveData.postValue(true);

        // First fetch weather
        fetchWeatherForViewport(bbox);

        // Then fetch roads
        OverpassService.fetchData(bbox, scoreCalculator, bikeTypeManager,
                new OverpassService.OverpassCallback() {
                    @Override
                    public void onPreExecute() {
                        Log.d(TAG, "OverpassService onPreExecute");
                    }

                    @Override
                    public void onSuccess(List<PolylineResult> results) {
                        Log.d(TAG, "✅ OverpassService SUCCESS: " + results.size() + " roads received");

                        lastBBoxQueried = bbox;
                        lastResultsCache = results;
                        lastQueryTimeMs = System.currentTimeMillis();

                        // CRITICAL FIX: Ensure we're on main thread
                        new Handler(Looper.getMainLooper()).post(() -> {
                            Log.d(TAG, "Posting results to LiveData on main thread");
                            loadingLiveData.setValue(false);
                            applyFilterAndUpdate();
                            Log.d(TAG, "LiveData updated - observers should be notified");
                        });
                    }

                    @Override
                    public void onError(String error) {
                        Log.e(TAG, "❌ Overpass error: " + error);
                        new Handler(Looper.getMainLooper()).post(() -> {
                            loadingLiveData.setValue(false);
                            errorLiveData.setValue("Error: " + error);
                        });
                    }
                },
                getApplication());
    }

    // ==================== WEATHER ====================

    public void fetchWeatherForViewport(BoundingBox bbox) {
        double centerLat = (bbox.getLatNorth() + bbox.getLatSouth()) / 2.0;
        double centerLon = (bbox.getLonEast() + bbox.getLonWest()) / 2.0;
        GeoPoint centerPoint = new GeoPoint(centerLat, centerLon);

        weatherService.fetchWeatherForViewport(bbox, new WeatherCallback() {
            @Override
            public void onWeatherDataReceived(WeatherCondition condition) {
                lastWeatherFetchLocation = centerPoint;
                scoreCalculator.setWeatherCondition(condition);
                weatherLiveData.postValue(condition);

                if (lastResultsCache != null && !lastResultsCache.isEmpty()) {
                    rescoreRoadsWithWeather();
                }

                Log.d(TAG, "Weather updated: " + condition.getRainyDaysCount() + " rainy days");
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Weather fetch failed: " + error);
                weatherLiveData.postValue(null);
            }
        });
    }

    public void fetchWeatherForLocation(GeoPoint location) {
        weatherService.fetchWeatherCondition(location, new WeatherCallback() {
            @Override
            public void onWeatherDataReceived(WeatherCondition condition) {
                scoreCalculator.setWeatherCondition(condition);
                weatherLiveData.postValue(condition);

                if (lastResultsCache != null && !lastResultsCache.isEmpty()) {
                    rescoreRoadsWithWeather();
                }
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Weather fetch failed: " + error);
                weatherLiveData.postValue(null);
            }
        });
    }

    private void fetchWeatherAndRescoreRoads(GeoPoint location) {
        weatherService.fetchWeatherCondition(location, new WeatherCallback() {
            @Override
            public void onWeatherDataReceived(WeatherCondition condition) {
                lastWeatherFetchLocation = location;
                scoreCalculator.setWeatherCondition(condition);
                weatherLiveData.postValue(condition);

                if (lastResultsCache != null && !lastResultsCache.isEmpty()) {
                    rescoreRoadsWithWeather();
                }
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Weather fetch failed: " + error);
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

        applyFilterAndUpdate();
    }

    private boolean shouldRefetchWeather(GeoPoint currentLocation) {
        if (lastWeatherFetchLocation == null) {
            return true;
        }

        double distanceKm = lastWeatherFetchLocation.distanceToAsDouble(currentLocation) / 1000.0;
        return distanceKm >= WEATHER_REFETCH_DISTANCE_KM;
    }

    // ==================== FILTERING ====================

    public void applyFilterAndUpdate() {
        if (lastResultsCache == null) {
            Log.w(TAG, "applyFilterAndUpdate called but lastResultsCache is null");
            return;
        }

        Log.d(TAG, "Applying filter to " + lastResultsCache.size() + " roads");
        List<PolylineResult> filtered = filterManager.applyFilter(lastResultsCache);
        Log.d(TAG, "Filter result: " + filtered.size() + " roads after filtering");

        // CRITICAL FIX: Always use Handler to post to main thread
        new Handler(Looper.getMainLooper()).post(() -> {
            Log.d(TAG, "Setting roads LiveData with " + filtered.size() + " filtered roads");
            roadsLiveData.setValue(filtered);

            // Update UI state
            UIState state = uiStateLiveData.getValue();
            if (state != null) {
                state.hasLoadedRoads = true;
                uiStateLiveData.setValue(state);
            }
        });
    }

    // ==================== BIKE TYPE ====================

    public void setBikeType(BikeType bikeType) {
        bikeTypeManager.setBikeType(bikeType);
        invalidateCache();
    }

    public BikeType getCurrentBikeType() {
        return bikeTypeManager.getCurrentBikeType();
    }

    public void updateCustomWeight(String key, int value) {
        bikeTypeManager.updateCustomWeight(key, value);
    }

    // ==================== UI STATE ====================

    public void setDrawingMode(boolean isDrawing) {
        UIState current = uiStateLiveData.getValue();
        if (current != null) {
            current.isDrawingRoute = isDrawing;
            uiStateLiveData.postValue(current);
        }
    }

    public void setStreetViewMode(boolean isActive) {
        UIState current = uiStateLiveData.getValue();
        if (current != null) {
            current.isStreetViewActive = isActive;
            uiStateLiveData.postValue(current);
        }
    }

    public void setSavingFavorite(boolean isSaving) {
        UIState current = uiStateLiveData.getValue();
        if (current != null) {
            current.isSavingFavorite = isSaving;
            uiStateLiveData.postValue(current);
        }
    }

    // ==================== CACHE MANAGEMENT ====================

    private boolean isCacheValid(BoundingBox bbox) {
        return lastBBoxQueried != null
                && bboxSimilar(bbox, lastBBoxQueried)
                && lastResultsCache != null
                && (System.currentTimeMillis() - lastQueryTimeMs) < CACHE_TTL_MS;
    }

    private boolean bboxSimilar(BoundingBox a, BoundingBox b) {
        double tol = 0.002;
        return Math.abs(a.getLatNorth() - b.getLatNorth()) < tol &&
                Math.abs(a.getLatSouth() - b.getLatSouth()) < tol &&
                Math.abs(a.getLonEast() - b.getLonEast()) < tol &&
                Math.abs(a.getLonWest() - b.getLonWest()) < tol;
    }

    public void invalidateCache() {
        lastBBoxQueried = null;
        lastResultsCache = null;
        lastQueryTimeMs = 0;
        roadsLiveData.postValue(null);

        UIState state = uiStateLiveData.getValue();
        if (state != null) {
            state.hasLoadedRoads = false;
            uiStateLiveData.postValue(state);
        }
    }

    // ==================== GETTERS ====================

    public List<PolylineResult> getCachedRoads() {
        return lastResultsCache;
    }

    public boolean hasLoadedRoads() {
        return lastResultsCache != null && !lastResultsCache.isEmpty();
    }

    public WeatherCondition getCurrentWeather() {
        return weatherLiveData.getValue();
    }

    // ==================== UI STATE CLASS ====================

    public static class UIState {
        public boolean isDrawingRoute = false;
        public boolean isStreetViewActive = false;
        public boolean isSavingFavorite = false;
        public boolean hasLoadedRoads = false;
    }
}