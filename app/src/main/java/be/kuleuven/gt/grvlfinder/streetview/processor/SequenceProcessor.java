package be.kuleuven.gt.grvlfinder.streetview.processor;

import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage;
import be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence;
import be.kuleuven.gt.grvlfinder.streetview.util.RoadGeometryAnalyzer;

/**
 * Processes and filters Mapillary image sequences to match road geometry
 */
public class SequenceProcessor {
    private static final String TAG = "SequenceProcessor";
    private static final double MAX_PERPENDICULAR_DISTANCE = 15.0;
    private static final double MAX_BACKWARD_TOLERANCE = 0.05;
    private static final double MAX_FORWARD_JUMP = 0.15;

    /**
     * Find the best sequence that follows the road path
     */
    public MapillarySequence findBestSequenceAlongRoad(List<GeoPoint> roadPoints,
                                                       List<MapillaryImage> allImages) {
        Map<String, List<MapillaryImage>> sequences = groupImagesBySequence(allImages);

        if (sequences.isEmpty()) {
            return createFallbackSequence(roadPoints, allImages);
        }

        String bestSequenceId = findBestSequenceId(roadPoints, sequences);
        if (bestSequenceId == null) {
            return createFallbackSequence(roadPoints, allImages);
        }

        List<MapillaryImage> bestImages = sequences.get(bestSequenceId);
        sortByCapturTime(bestImages);

        List<MapillaryImage> filteredImages = filterImagesToRoad(roadPoints, bestImages);

        if (shouldReverseSequence(roadPoints, filteredImages)) {
            Collections.reverse(filteredImages);
        }

        return new MapillarySequence(filteredImages);
    }

    private Map<String, List<MapillaryImage>> groupImagesBySequence(List<MapillaryImage> images) {
        Map<String, List<MapillaryImage>> sequences = new HashMap<>();

        for (MapillaryImage img : images) {
            String seqId = img.getSequenceId();
            if (seqId != null && !seqId.isEmpty()) {
                if (!sequences.containsKey(seqId)) {
                    sequences.put(seqId, new ArrayList<>());
                }
                sequences.get(seqId).add(img);
            }
        }

        Log.d(TAG, "Found " + sequences.size() + " distinct sequences");
        return sequences;
    }

    private String findBestSequenceId(List<GeoPoint> roadPoints,
                                      Map<String, List<MapillaryImage>> sequences) {
        String bestSequenceId = null;
        int bestMatchCount = 0;
        double bestAvgDistance = Double.MAX_VALUE;

        for (Map.Entry<String, List<MapillaryImage>> entry : sequences.entrySet()) {
            String seqId = entry.getKey();
            List<MapillaryImage> images = entry.getValue();

            int nearRoadCount = 0;
            double totalDistance = 0;

            for (MapillaryImage img : images) {
                double minDist = RoadGeometryAnalyzer.minDistanceToRoad(roadPoints, img.getLocation());
                if (minDist <= 25.0) {
                    nearRoadCount++;
                    totalDistance += minDist;
                }
            }

            double avgDistance = nearRoadCount > 0 ? totalDistance / nearRoadCount : Double.MAX_VALUE;

            if (nearRoadCount > bestMatchCount ||
                    (nearRoadCount == bestMatchCount && avgDistance < bestAvgDistance)) {
                bestSequenceId = seqId;
                bestMatchCount = nearRoadCount;
                bestAvgDistance = avgDistance;
            }
        }

        if (bestMatchCount < 2) {
            return null;
        }

        return bestSequenceId;
    }

    private void sortByCapturTime(List<MapillaryImage> images) {
        Collections.sort(images, new Comparator<MapillaryImage>() {
            @Override
            public int compare(MapillaryImage a, MapillaryImage b) {
                return Long.compare(a.getCapturedAt(), b.getCapturedAt());
            }
        });
    }

    private List<MapillaryImage> filterImagesToRoad(List<GeoPoint> roadPoints,
                                                    List<MapillaryImage> images) {
        List<MapillaryImage> filteredImages = new ArrayList<>();
        double lastPosition = -1.0;

        for (MapillaryImage img : images) {
            double perpDistance = RoadGeometryAnalyzer.perpendicularDistanceToRoad(
                    roadPoints, img.getLocation());

            if (perpDistance > MAX_PERPENDICULAR_DISTANCE) {
                continue;
            }

            double position = RoadGeometryAnalyzer.findPositionAlongRoad(
                    roadPoints, img.getLocation());

            if (position < 0) {
                continue;
            }

            if (lastPosition >= 0 && position < lastPosition - MAX_BACKWARD_TOLERANCE) {
                continue;
            }

            if (lastPosition >= 0 && position > lastPosition + MAX_FORWARD_JUMP) {
                continue;
            }

            filteredImages.add(img);
            lastPosition = position;
        }

        Log.d(TAG, "Filtered sequence: " + filteredImages.size() + "/" + images.size() + " images");
        return filteredImages;
    }

    private boolean shouldReverseSequence(List<GeoPoint> roadPoints,
                                          List<MapillaryImage> sequence) {
        if (sequence.size() < 2 || roadPoints.size() < 2) {
            return false;
        }

        GeoPoint roadStart = roadPoints.get(0);
        GeoPoint roadEnd = roadPoints.get(roadPoints.size() - 1);
        GeoPoint seqStart = sequence.get(0).getLocation();
        GeoPoint seqEnd = sequence.get(sequence.size() - 1).getLocation();

        double distStartToStart = roadStart.distanceToAsDouble(seqStart);
        double distStartToEnd = roadStart.distanceToAsDouble(seqEnd);
        double distEndToStart = roadEnd.distanceToAsDouble(seqStart);
        double distEndToEnd = roadEnd.distanceToAsDouble(seqEnd);

        boolean normalOrder = (distStartToStart + distEndToEnd) < (distStartToEnd + distEndToStart);
        return !normalOrder;
    }

    private MapillarySequence createFallbackSequence(List<GeoPoint> roadPoints,
                                                     List<MapillaryImage> images) {
        List<ImageWithPosition> imagesWithPosition = new ArrayList<>();

        for (MapillaryImage img : images) {
            double position = RoadGeometryAnalyzer.findPositionAlongRoad(roadPoints, img.getLocation());
            double distToRoad = RoadGeometryAnalyzer.minDistanceToRoad(roadPoints, img.getLocation());

            if (position >= 0 && distToRoad <= 25.0) {
                imagesWithPosition.add(new ImageWithPosition(img, position));
            }
        }

        Collections.sort(imagesWithPosition, new Comparator<ImageWithPosition>() {
            @Override
            public int compare(ImageWithPosition a, ImageWithPosition b) {
                return Double.compare(a.position, b.position);
            }
        });

        List<MapillaryImage> orderedImages = new ArrayList<>();
        for (ImageWithPosition iwp : imagesWithPosition) {
            orderedImages.add(iwp.image);
        }

        return new MapillarySequence(orderedImages);
    }

    private static class ImageWithPosition {
        MapillaryImage image;
        double position;

        ImageWithPosition(MapillaryImage image, double position) {
            this.image = image;
            this.position = position;
        }
    }
}