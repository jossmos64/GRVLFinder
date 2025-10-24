package be.kuleuven.gt.grvlfinder.maps;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.elevation.ElevationService;
import be.kuleuven.gt.grvlfinder.elevation.HybridElevationService;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.gpx_analysis.ScoreCalculator;
import be.kuleuven.gt.grvlfinder.offline_maps.OfflineDataManager;
import be.kuleuven.gt.grvlfinder.offline_maps.OfflineOverpassProvider;
import be.kuleuven.gt.grvlfinder.offline_maps.OSMRegionProvider;

/**
 * UPDATED: Respects user's offline road data preference
 */
public class HybridOverpassService {
    private static final String TAG = "HybridOverpassService";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final Context context;
    private final OfflineDataManager offlineDataManager;
    private final OfflineOverpassProvider offlineProvider;

    public HybridOverpassService(Context context) {
        this.context = context;
        this.offlineDataManager = new OfflineDataManager(context);
        this.offlineProvider = new OfflineOverpassProvider(context);
    }

    /**
     * Fetch road data - respects offline road data setting
     */
    public void fetchData(BoundingBox bbox,
                          ScoreCalculator scoreCalculator,
                          BikeTypeManager bikeTypeManager,
                          DataCallback callback) {

        Handler mainHandler = new Handler(Looper.getMainLooper());

        if (callback != null) {
            mainHandler.post(callback::onPreExecute);
        }

        // Check if user wants offline ROAD DATA (not map tiles)
        boolean useOfflineRoadData = offlineDataManager.shouldUseOfflineRoadData();

        if (useOfflineRoadData) {
            // Try offline first
            executor.execute(() -> fetchOffline(bbox, scoreCalculator, bikeTypeManager,
                    callback, mainHandler));
        } else {
            // Use online Overpass API
            fetchOnline(bbox, scoreCalculator, bikeTypeManager, callback);
        }
    }

    /**
     * Fetch from offline database
     */
    private void fetchOffline(BoundingBox bbox,
                              ScoreCalculator scoreCalculator,
                              BikeTypeManager bikeTypeManager,
                              DataCallback callback,
                              Handler mainHandler) {
        try {
            Log.d(TAG, "Attempting offline road data query...");

            // Find which region covers this bbox
            GeoPoint center = new GeoPoint(
                    (bbox.getLatNorth() + bbox.getLatSouth()) / 2,
                    (bbox.getLonEast() + bbox.getLonWest()) / 2
            );

            OSMRegionProvider.Region region = OSMRegionProvider.findRegionForCoordinate(
                    center.getLatitude(), center.getLongitude()
            );

            if (region == null) {
                Log.w(TAG, "No region found for coordinates, falling back to online");
                mainHandler.post(() -> fetchOnline(bbox, scoreCalculator, bikeTypeManager, callback));
                return;
            }

            List<PolylineResult> results = offlineProvider.queryRoads(bbox, region.id);

            if (results.isEmpty()) {
                Log.w(TAG, "No offline data available, falling back to online");
                mainHandler.post(() -> fetchOnline(bbox, scoreCalculator, bikeTypeManager, callback));
                return;
            }

            Log.d(TAG, "✅ Found " + results.size() + " roads in offline database");

            // Calculate initial scores
            for (PolylineResult road : results) {
                int score = scoreCalculator.calculateScore(road.getTags(), road.getPoints());
                road.setScore(score);
            }

            // Add elevation data if needed
            processWithElevation(results, scoreCalculator, bikeTypeManager,
                    callback, mainHandler, true);

        } catch (Exception e) {
            Log.e(TAG, "Error fetching offline data, falling back to online", e);
            mainHandler.post(() -> fetchOnline(bbox, scoreCalculator, bikeTypeManager, callback));
        }
    }

    /**
     * Fetch from online Overpass API
     */
    private void fetchOnline(BoundingBox bbox,
                             ScoreCalculator scoreCalculator,
                             BikeTypeManager bikeTypeManager,
                             DataCallback callback) {

        Log.d(TAG, "Using online Overpass API");

        // Delegate to original OverpassService
        OverpassService.fetchData(bbox, scoreCalculator, bikeTypeManager,
                new OverpassService.OverpassCallback() {
                    @Override
                    public void onPreExecute() {
                        // Already called
                    }

                    @Override
                    public void onSuccess(List<PolylineResult> results) {
                        if (callback != null) {
                            callback.onSuccess(results);
                        }
                    }

                    @Override
                    public void onError(String error) {
                        if (callback != null) {
                            callback.onError(error);
                        }
                    }
                }, context);
    }

    /**
     * Process results with elevation data if needed
     */
    private void processWithElevation(List<PolylineResult> results,
                                      ScoreCalculator scoreCalculator,
                                      BikeTypeManager bikeTypeManager,
                                      DataCallback callback,
                                      Handler mainHandler,
                                      boolean isOffline) {

        boolean shouldFetchElevation = bikeTypeManager != null &&
                bikeTypeManager.shouldFetchElevationData();

        if (!shouldFetchElevation) {
            // Just sort and return
            Collections.sort(results, (a, b) -> Integer.compare(b.getScore(), a.getScore()));

            mainHandler.post(() -> {
                if (callback != null) {
                    String source = isOffline ? "offline" : "online";
                    Log.d(TAG, "Completed processing " + results.size() +
                            " roads (" + source + ") without elevation data");
                    callback.onSuccess(results);
                }
            });
            return;
        }

        Log.d(TAG, "Fetching elevation data...");

        HybridElevationService elevationService = new HybridElevationService(context);
        elevationService.addSlopeDataToRoads(results, new ElevationService.RoadElevationCallback() {
            @Override
            public void onSuccess(List<PolylineResult> updatedResults) {
                Log.d(TAG, "Recalculating scores with slope data...");

                // Recalculate scores with elevation
                for (PolylineResult road : updatedResults) {
                    double maxSlope = road.getMaxSlopePercent();

                    if (maxSlope >= 0) {
                        int newScore = scoreCalculator.calculateScoreWithSlope(
                                road.getTags(),
                                road.getPoints(),
                                maxSlope
                        );
                        road.setScore(newScore);

                        if (maxSlope > 12.0) {
                            Log.d(TAG, String.format("Steep road: %.1f%% slope, score: %d",
                                    maxSlope, newScore));
                        }
                    }
                }

                Collections.sort(updatedResults,
                        (a, b) -> Integer.compare(b.getScore(), a.getScore()));

                mainHandler.post(() -> {
                    if (callback != null) {
                        String source = isOffline ? "offline" : "online";
                        Log.d(TAG, "✅ Completed " + updatedResults.size() +
                                " roads (" + source + ") with elevation");
                        callback.onSuccess(updatedResults);
                    }
                });
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Elevation processing failed: " + error);

                // Continue without elevation
                Collections.sort(results,
                        (a, b) -> Integer.compare(b.getScore(), a.getScore()));

                mainHandler.post(() -> {
                    if (callback != null) {
                        callback.onSuccess(results);
                    }
                });
            }
        });
    }

    /**
     * Check if offline mode is being used
     */
    public boolean isUsingOfflineMode() {
        return offlineDataManager.shouldUseOfflineRoadData();
    }

    /**
     * Check if offline data is available for a bbox
     */
    public boolean hasOfflineDataForBbox(BoundingBox bbox) {
        GeoPoint center = new GeoPoint(
                (bbox.getLatNorth() + bbox.getLatSouth()) / 2,
                (bbox.getLonEast() + bbox.getLonWest()) / 2
        );

        OSMRegionProvider.Region region = OSMRegionProvider.findRegionForCoordinate(
                center.getLatitude(), center.getLongitude()
        );

        if (region == null) {
            return false;
        }

        return offlineProvider.hasOfflineDataForRegion(region.id);
    }

    /**
     * Callback interface
     */
    public interface DataCallback {
        void onPreExecute();
        void onSuccess(List<PolylineResult> results);
        void onError(String error);
    }
}