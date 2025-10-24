package be.kuleuven.gt.grvlfinder.streetview.util;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import org.osmdroid.util.GeoPoint;

/**
 * Utility methods for Mapillary integration
 */
public class MapillaryUtils {

    /**
     * Open a specific Mapillary image in the app or web browser
     */
    public static void openMapillaryImage(Context context, String imageId) {
        try {
            // Try to open in Mapillary app
            Intent appIntent = new Intent(Intent.ACTION_VIEW);
            appIntent.setData(Uri.parse("mapillary://image/" + imageId));
            appIntent.setPackage("app.mapillary");
            context.startActivity(appIntent);
        } catch (Exception e) {
            // Fallback to web browser
            String url = "https://www.mapillary.com/app/?pKey=" + imageId + "&focus=photo";
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            context.startActivity(browserIntent);
        }
    }

    /**
     * Open Mapillary web viewer at a specific location
     */
    public static void openMapillaryWebViewer(Context context, GeoPoint location) {
        String url = String.format(
                "https://www.mapillary.com/app/?lat=%f&lng=%f&z=17",
                location.getLatitude(),
                location.getLongitude()
        );
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        context.startActivity(browserIntent);
    }

    /**
     * Create a shareable Mapillary link for an image
     */
    public static String createImageShareUrl(String imageId) {
        return "https://www.mapillary.com/app/?pKey=" + imageId + "&focus=photo";
    }

    /**
     * Create a shareable Mapillary link for a location
     */
    public static String createLocationShareUrl(GeoPoint location) {
        return String.format(
                "https://www.mapillary.com/app/?lat=%f&lng=%f&z=17",
                location.getLatitude(),
                location.getLongitude()
        );
    }
}