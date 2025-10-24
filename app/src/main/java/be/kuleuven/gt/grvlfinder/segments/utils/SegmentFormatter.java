package be.kuleuven.gt.grvlfinder.segments.utils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;

/**
 * Utility class for formatting segment data for display.
 * Provides consistent formatting across the application.
 */
public class SegmentFormatter {

    /**
     * Format distance in meters to human-readable string
     */
    public static String formatDistance(double meters) {
        if (meters < 1000) {
            return String.format(Locale.US, "%.0f m", meters);
        } else {
            return String.format(Locale.US, "%.2f km", meters / 1000.0);
        }
    }

    /**
     * Format distance in km with specified decimal places
     */
    public static String formatDistanceKm(double km, int decimals) {
        return String.format(Locale.US, "%." + decimals + "f km", km);
    }

    /**
     * Format elevation in meters
     */
    public static String formatElevation(double meters) {
        return String.format(Locale.US, "%.0f m", meters);
    }

    /**
     * Format timestamp to short date
     */
    public static String formatDate(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.US);
        return sdf.format(new Date(timestamp));
    }

    /**
     * Format timestamp to short date (month and day only)
     */
    public static String formatShortDate(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd", Locale.US);
        return sdf.format(new Date(timestamp));
    }

    /**
     * Format point count
     */
    public static String formatPointCount(int count) {
        return String.format(Locale.US, "%d point%s", count, count == 1 ? "" : "s");
    }

    /**
     * Format segment info for list display
     */
    public static String formatSegmentInfo(FavoriteSegment segment) {
        SegmentMetrics metrics = SegmentMetrics.calculate(segment);
        String distance = formatDistanceKm(metrics.getTotalDistanceKm(), 2);
        String date = formatShortDate(segment.getTimestamp());
        int points = metrics.getPointCount();

        return String.format(Locale.US,
                "📍 %s  •  📅 %s  •  📊 %d points",
                distance, date, points);
    }

    /**
     * Format segment summary with elevation
     */
    public static String formatSegmentSummary(FavoriteSegment segment) {
        SegmentMetrics metrics = SegmentMetrics.calculate(segment);

        StringBuilder sb = new StringBuilder();
        sb.append(formatDistanceKm(metrics.getTotalDistanceKm(), 2));

        if (metrics.getElevationGain() > 0) {
            sb.append(" • ⬆️ ").append(formatElevation(metrics.getElevationGain()));
        }

        if (metrics.getElevationLoss() > 0) {
            sb.append(" • ⬇️ ").append(formatElevation(metrics.getElevationLoss()));
        }

        return sb.toString();
    }

    /**
     * Create a safe filename from segment name
     */
    public static String createSafeFilename(String name) {
        if (name == null || name.isEmpty()) {
            return "segment";
        }

        return name.replaceAll("[^a-zA-Z0-9_\\-]", "_")
                .replaceAll("_{2,}", "_")
                .toLowerCase(Locale.US);
    }

    /**
     * Format GPS coordinate for display
     */
    public static String formatCoordinate(double latitude, double longitude) {
        return String.format(Locale.US, "%.6f, %.6f", latitude, longitude);
    }

    /**
     * Format bearing/heading in degrees
     */
    public static String formatBearing(double degrees) {
        String[] directions = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int index = (int) Math.round(((degrees % 360) / 45.0)) % 8;
        return String.format(Locale.US, "%.0f° %s", degrees, directions[index]);
    }

    /**
     * Format duration (for future use with tracking)
     */
    public static String formatDuration(long milliseconds) {
        long seconds = milliseconds / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;

        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d",
                    hours, minutes % 60, seconds % 60);
        } else {
            return String.format(Locale.US, "%d:%02d", minutes, seconds % 60);
        }
    }
}