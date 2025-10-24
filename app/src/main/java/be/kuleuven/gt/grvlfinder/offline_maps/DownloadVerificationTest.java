package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Helper class to verify download URLs before attempting downloads
 */
public class DownloadVerificationTest {
    private static final String TAG = "DownloadVerificationTest";

    /**
     * Test if a URL is reachable
     */
    public static void verifyUrl(String urlString, VerifyCallback callback) {
        new Thread(() -> {
            try {
                URL url = new URL(urlString);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("HEAD");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("User-Agent", "GRVLFinder/2.0");

                int responseCode = conn.getResponseCode();
                long contentLength = conn.getContentLengthLong();

                conn.disconnect();

                if (responseCode == HttpURLConnection.HTTP_OK) {
                    String size = OSMStorageManager.formatSize(contentLength);
                    callback.onSuccess(urlString, size);
                } else {
                    callback.onError(urlString, "HTTP " + responseCode);
                }

            } catch (Exception e) {
                callback.onError(urlString, e.getMessage());
            }
        }).start();
    }

    /**
     * Test all mirrors for a region
     */
    public static void verifyRegion(OSMRegionProvider.Region region, VerifyCallback callback) {
        Log.d(TAG, "Testing URLs for: " + region.name);

        // Test road data URL
        verifyUrl(region.roadDataUrl, new VerifyCallback() {
            @Override
            public void onSuccess(String url, String size) {
                Log.d(TAG, "✅ Road data OK: " + size);
                callback.onSuccess(url, size);

                // Now test map file mirrors
                testMapFileMirrors(region, callback);
            }

            @Override
            public void onError(String url, String error) {
                Log.e(TAG, "❌ Road data failed: " + error);
                callback.onError(url, error);
            }
        });
    }

    private static void testMapFileMirrors(OSMRegionProvider.Region region, VerifyCallback callback) {
        for (String mapUrl : region.mapFileUrls) {
            verifyUrl(mapUrl, new VerifyCallback() {
                @Override
                public void onSuccess(String url, String size) {
                    Log.d(TAG, "✅ Map mirror OK: " + url + " (" + size + ")");
                }

                @Override
                public void onError(String url, String error) {
                    Log.w(TAG, "⚠️ Mirror failed: " + url + " - " + error);
                }
            });
        }
    }

    /**
     * Verify downloaded files are valid
     */
    public static boolean verifyDownloadedFiles(Context context, String regionId) {
        File mapsDir = OSMStorageManager.getMapsDirectory(context);

        // Check road data
        File roadDb = new File(mapsDir, regionId + "_osm_data.db");
        boolean hasRoadData = roadDb.exists() && roadDb.length() > 1024 * 1024;

        // Check map file
        File mapFile = new File(mapsDir, regionId + ".map");
        boolean hasMapFile = mapFile.exists() && mapFile.length() > 1024 * 1024;

        Log.d(TAG, "Verification for " + regionId + ":");
        Log.d(TAG, "  Road data: " + (hasRoadData ? "✅ " + OSMStorageManager.formatSize(roadDb.length()) : "❌ Missing"));
        Log.d(TAG, "  Map file:  " + (hasMapFile ? "✅ " + OSMStorageManager.formatSize(mapFile.length()) : "❌ Missing"));

        return hasRoadData && hasMapFile;
    }

    /**
     * Get download status for a region
     */
    public static String getDownloadStatus(Context context, String regionId) {
        File mapsDir = OSMStorageManager.getMapsDirectory(context);
        File roadDb = new File(mapsDir, regionId + "_osm_data.db");
        File mapFile = new File(mapsDir, regionId + ".map");

        StringBuilder status = new StringBuilder();
        status.append("📍 Region: ").append(regionId).append("\n");

        if (roadDb.exists()) {
            status.append("✅ Road data: ").append(OSMStorageManager.formatSize(roadDb.length())).append("\n");
        } else {
            status.append("❌ Road data: Not downloaded\n");
        }

        if (mapFile.exists()) {
            status.append("✅ Map file: ").append(OSMStorageManager.formatSize(mapFile.length())).append("\n");
        } else {
            status.append("❌ Map file: Not downloaded\n");
        }

        return status.toString();
    }

    public interface VerifyCallback {
        void onSuccess(String url, String size);
        void onError(String url, String error);
    }
}