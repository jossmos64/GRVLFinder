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

        return sb.toString();
    }

    /**
     * Parse GPX file to FavoriteSegment
     */
    public static FavoriteSegment parseGpx(File gpxFile) throws Exception {
        String segmentId = gpxFile.getName().replace(".gpx", "");
        String segmentName = "Favorite Segment";
        List<GeoPoint> points = new ArrayList<>();
        long timestamp = gpxFile.lastModified();

        XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
        factory.setNamespaceAware(true);
        XmlPullParser parser = factory.newPullParser();

        FileInputStream fis = new FileInputStream(gpxFile);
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
                        segmentName = parser.nextText();
                    } else if ("trkpt".equals(tagName)) {
                        inTrkpt = true;
                        currentLat = Double.parseDouble(parser.getAttributeValue(null, "lat"));
                        currentLon = Double.parseDouble(parser.getAttributeValue(null, "lon"));
                        currentEle = 0;
                    } else if ("ele".equals(tagName) && inTrkpt) {
                        String eleText = parser.nextText();
                        if (eleText != null && !eleText.isEmpty()) {
                            currentEle = Double.parseDouble(eleText);
                        }
                    }
                    break;

                case XmlPullParser.END_TAG:
                    if ("metadata".equals(tagName)) {
                        inMetadata = false;
                    } else if ("trkpt".equals(tagName)) {
                        GeoPoint point = new GeoPoint(currentLat, currentLon);
                        point.setAltitude(currentEle);
                        points.add(point);
                        inTrkpt = false;
                    }
                    break;
            }

            eventType = parser.next();
        }

        fis.close();

        if (points.isEmpty()) {
            Log.w(TAG, "No points found in GPX file: " + gpxFile.getName());
            return null;
        }

        return new FavoriteSegment(segmentId, segmentName, points, timestamp);
    }

    private static String escapeXml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}