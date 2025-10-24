package be.kuleuven.gt.grvlfinder.streetview.repository;

import android.util.Log;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.streetview.api.MapillaryApiClient;
import be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage;
import be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence;
import be.kuleuven.gt.grvlfinder.streetview.processor.SequenceProcessor;

/**
 * Repository for fetching and processing Mapillary data
 */
public class MapillaryRepository {
    private static final String TAG = "MapillaryRepository";
    private static final int SEARCH_RADIUS = 50;
    private static final double BBOX_BUFFER = 0.002; // ~200m buffer

    private final MapillaryApiClient apiClient;
    private final SequenceProcessor sequenceProcessor;

    public MapillaryRepository() {
        this.apiClient = new MapillaryApiClient();
        this.sequenceProcessor = new SequenceProcessor();
    }

    public interface ImageCallback {
        void onImageFound(MapillaryImage image);
        void onNoImageFound();
        void onError(String error);
    }

    public interface SequenceCallback {
        void onSequenceFound(MapillarySequence sequence);
        void onNoImagesFound();
        void onError(String error);
    }

    /**
     * Find nearest image to a location
     */
    public void findNearestImage(GeoPoint location, ImageCallback callback) {
        new Thread(() -> {
            try {
                double latOffset = 0.00045;
                double lonOffset = 0.00045;

                BoundingBox bbox = new BoundingBox(
                        location.getLatitude() + latOffset,
                        location.getLongitude() + lonOffset,
                        location.getLatitude() - latOffset,
                        location.getLongitude() - lonOffset
                );

                List<MapillaryImage> images = apiClient.fetchImagesInBoundingBox(bbox);

                if (images.isEmpty()) {
                    callback.onNoImageFound();
                    return;
                }

                MapillaryImage closest = findClosestImage(location, images);

                if (location.distanceToAsDouble(closest.getLocation()) <= SEARCH_RADIUS) {
                    callback.onImageFound(closest);
                } else {
                    callback.onNoImageFound();
                }

            } catch (Exception e) {
                Log.e(TAG, "Error finding nearest image", e);
                callback.onError(e.getMessage());
            }
        }).start();
    }

    /**
     * Find image sequence along a road
     */
    public void findSequenceAlongRoad(List<GeoPoint> roadPoints, SequenceCallback callback) {
        new Thread(() -> {
            try {
                Log.d(TAG, "Fetching sequence for road with " + roadPoints.size() + " points");

                BoundingBox bbox = createBoundingBoxForRoad(roadPoints);
                List<MapillaryImage> allImages = apiClient.fetchImagesInBoundingBox(bbox);

                Log.d(TAG, "Found " + allImages.size() + " total images in area");

                if (allImages.isEmpty()) {
                    callback.onNoImagesFound();
                    return;
                }

                MapillarySequence sequence = sequenceProcessor.findBestSequenceAlongRoad(
                        roadPoints, allImages);

                if (sequence.isEmpty()) {
                    callback.onNoImagesFound();
                } else {
                    Log.d(TAG, "Returning sequence with " + sequence.size() + " images");
                    callback.onSequenceFound(sequence);
                }

            } catch (Exception e) {
                Log.e(TAG, "Error finding sequence", e);
                callback.onError(e.getMessage());
            }
        }).start();
    }

    private MapillaryImage findClosestImage(GeoPoint location, List<MapillaryImage> images) {
        MapillaryImage closest = images.get(0);
        double minDistance = location.distanceToAsDouble(closest.getLocation());

        for (MapillaryImage img : images) {
            double distance = location.distanceToAsDouble(img.getLocation());
            if (distance < minDistance) {
                minDistance = distance;
                closest = img;
            }
        }

        return closest;
    }

    private BoundingBox createBoundingBoxForRoad(List<GeoPoint> roadPoints) {
        double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
        double minLon = Double.MAX_VALUE, maxLon = -Double.MAX_VALUE;

        for (GeoPoint p : roadPoints) {
            minLat = Math.min(minLat, p.getLatitude());
            maxLat = Math.max(maxLat, p.getLatitude());
            minLon = Math.min(minLon, p.getLongitude());
            maxLon = Math.max(maxLon, p.getLongitude());
        }

        return new BoundingBox(
                maxLat + BBOX_BUFFER, maxLon + BBOX_BUFFER,
                minLat - BBOX_BUFFER, minLon - BBOX_BUFFER
        );
    }
}