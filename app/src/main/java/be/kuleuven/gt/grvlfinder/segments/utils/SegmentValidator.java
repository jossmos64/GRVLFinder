package be.kuleuven.gt.grvlfinder.segments.utils;

import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;

/**
 * Validates segment data before saving or processing.
 * Ensures data integrity and provides meaningful error messages.
 */
public class SegmentValidator {

    public static class ValidationResult {
        private final boolean valid;
        private final String errorMessage;

        private ValidationResult(boolean valid, String errorMessage) {
            this.valid = valid;
            this.errorMessage = errorMessage;
        }

        public static ValidationResult success() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult failure(String message) {
            return new ValidationResult(false, message);
        }

        public boolean isValid() { return valid; }
        public String getErrorMessage() { return errorMessage; }
    }

    /**
     * Validate points for a new segment
     */
    public static ValidationResult validatePoints(List<GeoPoint> points) {
        if (points == null) {
            return ValidationResult.failure("Points cannot be null");
        }

        if (points.isEmpty()) {
            return ValidationResult.failure("Segment must have at least one point");
        }

        if (points.size() < 2) {
            return ValidationResult.failure("Segment must have at least 2 points");
        }

        // Check for valid coordinates
        for (int i = 0; i < points.size(); i++) {
            GeoPoint point = points.get(i);
            if (point == null) {
                return ValidationResult.failure("Point " + i + " is null");
            }

            if (!isValidCoordinate(point)) {
                return ValidationResult.failure("Invalid coordinate at point " + i);
            }
        }

        return ValidationResult.success();
    }

    /**
     * Validate segment name
     */
    public static ValidationResult validateName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return ValidationResult.failure("Name cannot be empty");
        }

        if (name.length() > 100) {
            return ValidationResult.failure("Name too long (max 100 characters)");
        }

        // Check for invalid characters in filename
        if (name.matches(".*[<>:\"/\\\\|?*].*")) {
            return ValidationResult.failure("Name contains invalid characters");
        }

        return ValidationResult.success();
    }

    /**
     * Validate complete segment
     */
    public static ValidationResult validateSegment(FavoriteSegment segment) {
        if (segment == null) {
            return ValidationResult.failure("Segment cannot be null");
        }

        ValidationResult nameResult = validateName(segment.getName());
        if (!nameResult.isValid()) {
            return nameResult;
        }

        ValidationResult pointsResult = validatePoints(segment.getPoints());
        if (!pointsResult.isValid()) {
            return pointsResult;
        }

        if (segment.getId() == null || segment.getId().trim().isEmpty()) {
            return ValidationResult.failure("Segment ID cannot be empty");
        }

        return ValidationResult.success();
    }

    /**
     * Check if coordinates are valid
     */
    private static boolean isValidCoordinate(GeoPoint point) {
        double lat = point.getLatitude();
        double lon = point.getLongitude();

        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }

    /**
     * Validate segment for export
     */
    public static ValidationResult validateForExport(FavoriteSegment segment) {
        ValidationResult baseValidation = validateSegment(segment);
        if (!baseValidation.isValid()) {
            return baseValidation;
        }

        // Additional checks for export
        if (segment.getPoints().size() < 2) {
            return ValidationResult.failure("Cannot export segment with less than 2 points");
        }

        return ValidationResult.success();
    }

    /**
     * Check if segment has enough points for meaningful display
     */
    public static boolean hasMinimumPoints(FavoriteSegment segment) {
        return segment != null &&
                segment.getPoints() != null &&
                segment.getPoints().size() >= 2;
    }

    /**
     * Check if segment distance is reasonable
     */
    public static boolean hasReasonableDistance(FavoriteSegment segment,
                                                double minMeters,
                                                double maxMeters) {
        if (segment == null || segment.getPoints() == null) {
            return false;
        }

        SegmentMetrics metrics = SegmentMetrics.calculate(segment);
        double distance = metrics.getTotalDistanceMeters();

        return distance >= minMeters && distance <= maxMeters;
    }
}