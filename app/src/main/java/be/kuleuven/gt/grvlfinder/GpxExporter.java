package be.kuleuven.gt.grvlfinder;

import android.content.ContentValues;
import android.content.Context;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class GpxExporter {
    private static final String TAG = "GpxExporter";

    public interface ExportCallback {
        void onSuccess(String message);
        void onError(String error);
    }

    /**
     * Waypoint for GPX warnings
     */
    public static class GpxWaypoint {
        public GeoPoint position;
        public String name;
        public String description;
        public String symbol; // For GPS device icons

        public GpxWaypoint(GeoPoint position, String name, String description) {
            this.position = position;
            this.name = name;
            this.description = description;
            this.symbol = "Flag, Red"; // Standard Garmin symbol for warnings
        }
    }

    /**
     * Export route with elevation and optional warning waypoints
     */
    public static void exportRouteWithWarnings(Context context, List<GeoPoint> route,
                                               List<GpxWaypoint> warnings,
                                               String filename, ExportCallback callback) {
        if (route == null || route.isEmpty()) {
            callback.onError("No route to export");
            return;
        }

        if (filename == null || filename.trim().isEmpty()) filename = "route.gpx";
        if (!filename.toLowerCase(Locale.ROOT).endsWith(".gpx")) {
            filename = filename + ".gpx";
        }

        try {
            String gpxContent = generateGpxWithWarnings(route, warnings);
            saveGpxToDownloads(context, gpxContent, filename, callback);
        } catch (Exception e) {
            e.printStackTrace();
            callback.onError("Error generating GPX: " + e.getMessage());
        }
    }

    public static void exportRouteWithElevation(Context context, List<GeoPoint> route,
                                                String filename, ExportCallback callback) {
        exportRouteWithWarnings(context, route, null, filename, callback);
    }

    @Deprecated
    public static void exportRoute(Context context, List<GeoPoint> route, String filename, ExportCallback callback) {
        exportRouteWithElevation(context, route, filename, callback);
    }

    /**
     * Generate GPX XML with track and optional warning waypoints
     */
    private static String generateGpxWithWarnings(List<GeoPoint> route, List<GpxWaypoint> warnings) {
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        String now = iso.format(new Date());

        StringBuilder sb = new StringBuilder(4096);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<gpx version=\"1.1\" creator=\"GRVLFinder\" ")
                .append("xmlns=\"http://www.topografix.com/GPX/1/1\" ")
                .append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" ")
                .append("xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 ")
                .append("http://www.topografix.com/GPX/1/1/gpx.xsd\">\n");

        sb.append("  <metadata>\n");
        sb.append("    <time>").append(now).append("</time>\n");
        sb.append("    <name>GRVL Route");
        if (warnings != null && !warnings.isEmpty()) {
            sb.append(" (").append(warnings.size()).append(" warnings)");
        }
        sb.append("</name>\n");
        sb.append("  </metadata>\n");

        // Add warning waypoints BEFORE the track
        if (warnings != null && !warnings.isEmpty()) {
            for (int i = 0; i < warnings.size(); i++) {
                GpxWaypoint wpt = warnings.get(i);
                sb.append("  <wpt lat=\"").append(String.format(Locale.US, "%.6f", wpt.position.getLatitude()))
                        .append("\" lon=\"").append(String.format(Locale.US, "%.6f", wpt.position.getLongitude()))
                        .append("\">\n");

                // Add elevation if available
                double elevation = wpt.position.getAltitude();
                if (!Double.isNaN(elevation)) {
                    sb.append("    <ele>").append(String.format(Locale.US, "%.1f", elevation)).append("</ele>\n");
                }

                sb.append("    <time>").append(now).append("</time>\n");
                sb.append("    <name>").append(xmlEscape(wpt.name)).append("</name>\n");

                if (wpt.description != null && !wpt.description.isEmpty()) {
                    sb.append("    <desc>").append(xmlEscape(wpt.description)).append("</desc>\n");
                }

                sb.append("    <sym>").append(wpt.symbol).append("</sym>\n");
                sb.append("    <type>Warning</type>\n");
                sb.append("  </wpt>\n");
            }
        }

        // Add the track
        sb.append("  <trk>\n");
        sb.append("    <name>Route</name>\n");
        sb.append("    <trkseg>\n");

        long baseMillis = System.currentTimeMillis();
        for (int i = 0; i < route.size(); i++) {
            GeoPoint pt = route.get(i);
            long t = baseMillis + i * 1000L;
            String ts = iso.format(new Date(t));

            double elevation = pt.getAltitude();
            if (Double.isNaN(elevation)) {
                elevation = 0.0;
            }

            sb.append(String.format(Locale.US,
                    "      <trkpt lat=\"%.6f\" lon=\"%.6f\">\n",
                    pt.getLatitude(), pt.getLongitude()));
            sb.append(String.format(Locale.US, "        <ele>%.1f</ele>\n", elevation));
            sb.append("        <time>").append(ts).append("</time>\n");
            sb.append("      </trkpt>\n");
        }

        sb.append("    </trkseg>\n");
        sb.append("  </trk>\n");
        sb.append("</gpx>\n");

        return sb.toString();
    }

    /**
     * Escape special XML characters
     */
    private static String xmlEscape(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static void saveGpxToDownloads(Context context, String gpxContent, String filename, ExportCallback callback) {
        try {
            byte[] bytes = gpxContent.getBytes(StandardCharsets.UTF_8);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "application/gpx+xml");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GravelRides");
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);

                Uri collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
                Uri itemUri = context.getContentResolver().insert(collection, values);
                if (itemUri == null) throw new Exception("Cannot create file in Downloads");

                try (OutputStream out = context.getContentResolver().openOutputStream(itemUri)) {
                    if (out == null) throw new Exception("Cannot open output stream");
                    out.write(bytes);
                    out.flush();
                }

                values.clear();
                values.put(MediaStore.MediaColumns.IS_PENDING, 0);
                context.getContentResolver().update(itemUri, values, null, null);

                callback.onSuccess("GPX saved to Downloads/GravelRides as " + filename);
            } else {
                File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File folder = new File(downloads, "GravelRides");
                if (!folder.exists()) folder.mkdirs();

                File outFile = new File(folder, filename);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(bytes);
                    fos.flush();
                }

                MediaScannerConnection.scanFile(context,
                        new String[]{outFile.getAbsolutePath()},
                        new String[]{"application/gpx+xml"},
                        null);

                callback.onSuccess("GPX saved to Downloads/GravelRides as " + filename);
            }
        } catch (Exception e) {
            e.printStackTrace();
            callback.onError("Error saving GPX: " + e.getMessage());
        }
    }
}