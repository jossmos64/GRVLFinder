// FavoriteSegmentGpxUtil.java - FIXED VERSION
package be.kuleuven.gt.grvlfinder.segments.favorite.utils;

import android.util.Log;
import org.osmdroid.util.GeoPoint;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.File;
import java.io.FileInputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;

public class FavoriteSegmentGpxUtil {
    private static final String TAG = "FavoriteSegmentGpx";

    /**
     * Generate GPX content for a favorite segment
     */
    public static String generateGpx(FavoriteSegment segment) {
        if (segment == null) {
            Log.e(TAG, "Cannot generate GPX: segment is null");
            return null;
        }

        if (segment.getPoints() == null || segment.getPoints().isEmpty()) {
            Log.e(TAG, "Cannot generate GPX: no points in segment");
            return null;
        }

        try {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            String timestamp = iso.format(new Date(segment.getTimestamp()));

            StringBuilder sb = new StringBuilder(2048);
            sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            sb.append("<gpx version=\"1.1\" creator=\"GRVLFinder-Favorites\" ");
            sb.append("xmlns=\"http://www.topografix.com/GPX/1/1\" ");
            sb.append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" ");
            sb.append("xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 ");
            sb.append("http://www.topografix.com/GPX/1/1/gpx.xsd\">\n");

            sb.append("  <metadata>\n");
            sb.append("    <name>").append(escapeXml(segment.getName())).append("</name>\n");
            sb.append("    <time>").append(timestamp).append("</time>\n");
            sb.append("    <desc>Favorite gravel segment</desc>\n");
            sb.append("    <keywords>favorite,grvlfinder,segment</keywords>\n");
            sb.append("  </metadata>\n");

            sb.append("  <trk>\n");
            sb.append("    <name>").append(escapeXml(segment.getName())).append("</name>\n");
            sb.append("    <type>favorite</type>\n");
            sb.append("    <trkseg>\n");

            for (GeoPoint pt : segment.getPoints()) {
                if (pt == null) {
                    Log.w(TAG, "Skipping null point in segment");
                    continue;
                }

                double elevation = pt.getAltitude();
                if (Double.isNaN(elevation)) {
                    elevation = 0.0;
                }

                sb.append(String.format(Locale.US,
                        "      <trkpt lat=\"%.6f\" lon=\"%.6f\">\n",
                        pt.getLatitude(), pt.getLongitude()));
                sb.append(String.format(Locale.US, "        <ele>%.1f</ele>\n", elevation));
                sb.append("      </trkpt>\n");
            }

            sb.append("    </trkseg>\n");
            sb.append("  </trk>\n");
            sb.append("</gpx>\n");

            String result = sb.toString();
            Log.d(TAG, "Generated GPX with " + result.length() + " characters");
            return result;

        } catch (Exception e) {
            Log.e(TAG, "Error generating GPX", e);
            return null;
        }
    }

    /**
     * Parse GPX file to FavoriteSegment
     */
    public static FavoriteSegment parseGpx(File gpxFile) throws Exception {
        if (gpxFile == null) {
            throw new IllegalArgumentException("GPX file cannot be null");
        }

        if (!gpxFile.exists()) {
            throw new IllegalArgumentException("GPX file does not exist: " + gpxFile.getAbsolutePath());
        }

        if (!gpxFile.canRead()) {
            throw new IllegalArgumentException("GPX file cannot be read: " + gpxFile.getAbsolutePath());
        }

        Log.d(TAG, "Parsing GPX file: " + gpxFile.getName() + " (" + gpxFile.length() + " bytes)");

        String segmentId = gpxFile.getName().replace(".gpx", "");
        String segmentName = "Favorite Segment";
        List<GeoPoint> points = new ArrayList<>();
        long timestamp = gpxFile.lastModified();

        FileInputStream fis = null;
        try {
            XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
            factory.setNamespaceAware(true);
            XmlPullParser parser = factory.newPullParser();

            fis = new FileInputStream(gpxFile);
            parser.setInput(fis, "UTF-8");

            int eventType = parser.getEventType();
            boolean inMetadata = false;
            boolean inTrkpt = false;
            double currentLat = 0, currentLon = 0;
            double currentEle = 0;

            while (eventType != XmlPullParser.END_DOCUMENT) {
                String tagName = parser.getName();

                switch (eventType) {
                    case XmlPullParser.START_TAG:
                        if ("metadata".equals(tagName)) {
                            inMetadata = true;
                        } else if ("name".equals(tagName) && inMetadata) {
                            try {
                                String name = parser.nextText();
                                if (name != null && !name.trim().isEmpty()) {
                                    segmentName = name.trim();
                                }
                            } catch (Exception e) {
                                Log.w(TAG, "Error reading name tag", e);
                            }
                        } else if ("trkpt".equals(tagName)) {
                            inTrkpt = true;
                            try {
                                String latStr = parser.getAttributeValue(null, "lat");
                                String lonStr = parser.getAttributeValue(null, "lon");

                                if (latStr != null && lonStr != null) {
                                    currentLat = Double.parseDouble(latStr);
                                    currentLon = Double.parseDouble(lonStr);
                                }
                            } catch (NumberFormatException e) {
                                Log.w(TAG, "Error parsing track point coordinates", e);
                                inTrkpt = false;
                            }
                            currentEle = 0;
                        } else if ("ele".equals(tagName) && inTrkpt) {
                            try {
                                String eleText = parser.nextText();
                                if (eleText != null && !eleText.trim().isEmpty()) {
                                    currentEle = Double.parseDouble(eleText.trim());
                                }
                            } catch (Exception e) {
                                Log.w(TAG, "Error parsing elevation", e);
                                currentEle = 0;
                            }
                        }
                        break;

                    case XmlPullParser.END_TAG:
                        if ("metadata".equals(tagName)) {
                            inMetadata = false;
                        } else if ("trkpt".equals(tagName) && inTrkpt) {
                            GeoPoint point = new GeoPoint(currentLat, currentLon);
                            point.setAltitude(currentEle);
                            points.add(point);
                            inTrkpt = false;
                        }
                        break;
                }

                eventType = parser.next();
            }

        } catch (Exception e) {
            Log.e(TAG, "Error parsing GPX file: " + gpxFile.getName(), e);
            throw new Exception("Failed to parse GPX file: " + e.getMessage(), e);
        } finally {
            if (fis != null) {
                try {
                    fis.close();
                } catch (Exception e) {
                    Log.e(TAG, "Error closing file stream", e);
                }
            }
        }

        if (points.isEmpty()) {
            Log.e(TAG, "No points found in GPX file: " + gpxFile.getName());
            throw new Exception("No track points found in GPX file");
        }

        Log.i(TAG, "Successfully parsed GPX: " + segmentName + " with " + points.size() + " points");
        return new FavoriteSegment(segmentId, segmentName, points, timestamp);
    }

    private static String escapeXml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}