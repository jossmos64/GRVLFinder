package be.kuleuven.gt.grvlfinder.streetview.model;

import org.osmdroid.util.GeoPoint;

/**
 * Data model representing a Mapillary street view image
 */
public class MapillaryImage {
    private final String id;
    private final GeoPoint location;
    private final String thumbnailUrl;
    private final String imageUrl1024;
    private final String imageUrl2048;
    private final double compassAngle;
    private final long capturedAt;
    private final String sequenceId;

    public MapillaryImage(String id, GeoPoint location, String thumbnailUrl,
                          String imageUrl1024, String imageUrl2048,
                          double compassAngle, long capturedAt, String sequenceId) {
        this.id = id;
        this.location = location;
        this.thumbnailUrl = thumbnailUrl;
        this.imageUrl1024 = imageUrl1024;
        this.imageUrl2048 = imageUrl2048;
        this.compassAngle = compassAngle;
        this.capturedAt = capturedAt;
        this.sequenceId = sequenceId;
    }

    public String getId() {
        return id;
    }

    public GeoPoint getLocation() {
        return location;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public String getImageUrl1024() {
        return imageUrl1024;
    }

    public String getImageUrl2048() {
        return imageUrl2048;
    }

    public double getCompassAngle() {
        return compassAngle;
    }

    public long getCapturedAt() {
        return capturedAt;
    }

    public String getSequenceId() {
        return sequenceId;
    }

    /**
     * Get the best quality image URL available
     */
    public String getBestQualityUrl() {
        if (imageUrl2048 != null) return imageUrl2048;
        if (imageUrl1024 != null) return imageUrl1024;
        return thumbnailUrl;
    }
}