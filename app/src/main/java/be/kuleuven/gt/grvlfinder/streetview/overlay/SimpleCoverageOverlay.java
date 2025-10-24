package be.kuleuven.gt.grvlfinder.streetview.overlay;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.Log;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import be.kuleuven.gt.grvlfinder.streetview.api.MapillaryApiClient;
import be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage;

/**
 * Optimized coverage overlay with caching and fast rendering
 */
public class SimpleCoverageOverlay extends Overlay {
    private static final String TAG = "SimpleCoverageOverlay";

    private final MapillaryApiClient apiClient;
    private final Paint coveragePointPaint;
    private final Paint coverageLinePaint;
    private final ExecutorService executorService;

    private List<MapillaryImage> coverageImages = new ArrayList<>();
    private Map<String, List<MapillaryImage>> cachedRegions = new HashMap<>();
    private BoundingBox lastFetchedBBox = null;
    private boolean isLoading = false;
    private boolean isVisible = false;
    private long lastDrawTime = 0;

    public SimpleCoverageOverlay() {
        super();
        Log.d(TAG, "SimpleCoverageOverlay created");

        this.apiClient = new MapillaryApiClient();
        this.executorService = Executors.newSingleThreadExecutor();

        // Paint for coverage points (Mapillary green)
        coveragePointPaint = new Paint();
        coveragePointPaint.setColor(Color.argb(220, 5, 203, 99));
        coveragePointPaint.setStyle(Paint.Style.FILL);
        coveragePointPaint.setAntiAlias(true);

        // Paint for connecting lines
        coverageLinePaint = new Paint();
        coverageLinePaint.setColor(Color.argb(180, 5, 203, 99));
        coverageLinePaint.setStrokeWidth(5.0f);
        coverageLinePaint.setStyle(Paint.Style.STROKE);
        coverageLinePaint.setStrokeCap(Paint.Cap.ROUND);
        coverageLinePaint.setAntiAlias(true);
    }

    @Override
    public void draw(Canvas canvas, MapView mapView, boolean shadow) {
        if (shadow || !isVisible || coverageImages.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastDrawTime < 16) { // Throttle to ~60fps
            return;
        }
        lastDrawTime = now;

        double zoom = mapView.getZoomLevelDouble();

        // Draw sequence lines at higher zoom
        if (zoom >= 14) {
            drawSequenceLinesOptimized(canvas, mapView);
        }

        // Draw coverage points
        float pointRadius = zoom >= 16 ? 8f : 5f;

        // Only draw points visible on screen for performance
        BoundingBox visibleBBox = mapView.getBoundingBox();

        for (MapillaryImage image : coverageImages) {
            GeoPoint loc = image.getLocation();

            // Quick visibility check
            if (loc.getLatitude() < visibleBBox.getLatSouth() ||
                    loc.getLatitude() > visibleBBox.getLatNorth() ||
                    loc.getLongitude() < visibleBBox.getLonWest() ||
                    loc.getLongitude() > visibleBBox.getLonEast()) {
                continue;
            }

            android.graphics.Point screenPoint = mapView.getProjection()
                    .toPixels(loc, null);
            canvas.drawCircle(screenPoint.x, screenPoint.y, pointRadius, coveragePointPaint);
        }
    }

    private void drawSequenceLinesOptimized(Canvas canvas, MapView mapView) {
        // Group images by sequence ID (cached)
        Map<String, List<MapillaryImage>> sequences = new HashMap<>();

        for (MapillaryImage image : coverageImages) {
            String seqId = image.getSequenceId();
            if (seqId != null && !seqId.isEmpty()) {
                if (!sequences.containsKey(seqId)) {
                    sequences.put(seqId, new ArrayList<>());
                }
                sequences.get(seqId).add(image);
            }
        }

        // Draw lines for each sequence
        for (List<MapillaryImage> sequence : sequences.values()) {
            if (sequence.size() < 2) continue;

            // Sort by capture time
            java.util.Collections.sort(sequence, (a, b) ->
                    Long.compare(a.getCapturedAt(), b.getCapturedAt()));

            // Draw line connecting images
            for (int i = 1; i < sequence.size(); i++) {
                GeoPoint p1 = sequence.get(i - 1).getLocation();
                GeoPoint p2 = sequence.get(i).getLocation();

                android.graphics.Point screen1 = mapView.getProjection().toPixels(p1, null);
                android.graphics.Point screen2 = mapView.getProjection().toPixels(p2, null);

                canvas.drawLine(screen1.x, screen1.y, screen2.x, screen2.y, coverageLinePaint);
            }
        }
    }

    public void setVisible(boolean visible) {
        Log.d(TAG, "setVisible(" + visible + ")");
        this.isVisible = visible;
    }

    public boolean isVisible() {
        return isVisible;
    }

    /**
     * Update coverage for current viewport - OPTIMIZED with caching
     */
    public void updateCoverage(MapView mapView, CoverageUpdateCallback callback) {
        BoundingBox bbox = mapView.getBoundingBox();

        // Check cache first
        String cacheKey = getCacheKey(bbox);
        if (cachedRegions.containsKey(cacheKey)) {
            Log.d(TAG, "Using cached coverage data");
            coverageImages = new ArrayList<>(cachedRegions.get(cacheKey));
            if (callback != null) {
                callback.onSuccess(coverageImages.size());
            }
            mapView.invalidate();
            return;
        }

        if (isLoading) {
            Log.d(TAG, "Already loading, skipping");
            return;
        }

        if (lastFetchedBBox != null && bboxSimilar(bbox, lastFetchedBBox)) {
            Log.d(TAG, "BBox similar to last fetch, reusing data");
            if (callback != null) {
                callback.onSuccess(coverageImages.size());
            }
            mapView.invalidate();
            return;
        }

        isLoading = true;
        lastFetchedBBox = bbox;

        Log.d(TAG, "Fetching coverage for new area");

        // Use executor service for background loading
        executorService.execute(() -> {
            try {
                List<MapillaryImage> images = apiClient.fetchImagesInBoundingBox(bbox);

                Log.d(TAG, "Loaded " + images.size() + " images");

                // Cache the results
                cachedRegions.put(cacheKey, new ArrayList<>(images));

                // Limit cache size
                if (cachedRegions.size() > 10) {
                    String oldestKey = cachedRegions.keySet().iterator().next();
                    cachedRegions.remove(oldestKey);
                }

                coverageImages = new ArrayList<>(images);
                isLoading = false;

                mapView.post(() -> {
                    if (callback != null) {
                        callback.onSuccess(images.size());
                    }
                    mapView.invalidate();
                });

            } catch (Exception e) {
                isLoading = false;
                Log.e(TAG, "Failed to load coverage", e);

                mapView.post(() -> {
                    if (callback != null) {
                        callback.onError(e.getMessage());
                    }
                });
            }
        });
    }

    public void clearCoverage() {
        Log.d(TAG, "clearCoverage() called");
        coverageImages.clear();
        cachedRegions.clear();
        lastFetchedBBox = null;
    }

    private String getCacheKey(BoundingBox bbox) {
        // Round to 3 decimal places for cache key
        int latN = (int)(bbox.getLatNorth() * 1000);
        int latS = (int)(bbox.getLatSouth() * 1000);
        int lonE = (int)(bbox.getLonEast() * 1000);
        int lonW = (int)(bbox.getLonWest() * 1000);
        return latN + "_" + latS + "_" + lonE + "_" + lonW;
    }

    private boolean bboxSimilar(BoundingBox a, BoundingBox b) {
        double tolerance = 0.003;
        return Math.abs(a.getLatNorth() - b.getLatNorth()) < tolerance &&
                Math.abs(a.getLatSouth() - b.getLatSouth()) < tolerance &&
                Math.abs(a.getLonEast() - b.getLonEast()) < tolerance &&
                Math.abs(a.getLonWest() - b.getLonWest()) < tolerance;
    }

    public void shutdown() {
        if (executorService != null) {
            executorService.shutdown();
        }
    }

    public interface CoverageUpdateCallback {
        void onSuccess(int imageCount);
        void onError(String error);
    }
}