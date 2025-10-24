package be.kuleuven.gt.grvlfinder.offline_maps;

import android.content.Context;
import android.util.Log;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Downloads REAL offline map files (.map format)
 * Tries multiple mirrors if one fails
 */
public class OfflineMapDownloader {
    private static final String TAG = "OfflineMapDownloader";
    private static final int BUFFER_SIZE = 8192;
    private static final int CONNECT_TIMEOUT = 30000;
    private static final int READ_TIMEOUT = 60000;

    private final Context context;
    private volatile boolean cancelled = false;

    public OfflineMapDownloader(Context context) {
        this.context = context;
    }

    /**
     * Download map file - tries multiple mirrors
     */
    public boolean downloadMapFile(OSMRegionProvider.Region region, ProgressCallback callback) {
        cancelled = false;

        if (region.mapFileUrls == null || region.mapFileUrls.length == 0) {
            callback.onError("No map file URLs for " + region.name);
            return false;
        }

        File outputFile = getMapFile(region.id);

        // Try each mirror until one works
        for (int i = 0; i < region.mapFileUrls.length && !cancelled; i++) {
            String url = region.mapFileUrls[i];
            Log.d(TAG, "Trying mirror " + (i + 1) + "/" + region.mapFileUrls.length + ": " + url);

            callback.onProgress(0, "Trying mirror " + (i + 1) + "...");

            if (downloadFromUrl(url, outputFile, callback)) {
                return true; // Success!
            }

            // If not last mirror, try next one
            if (i < region.mapFileUrls.length - 1) {
                Log.w(TAG, "Mirror " + (i + 1) + " failed, trying next...");
                if (outputFile.exists()) {
                    outputFile.delete(); // Clean up failed download
                }
            }
        }

        callback.onError("All mirrors failed");
        return false;
    }

    /**
     * Download from a specific URL
     */
    private boolean downloadFromUrl(String urlString, File outputFile, ProgressCallback callback) {
        try {
            Log.d(TAG, "Downloading from: " + urlString);

            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            conn.setRequestProperty("User-Agent", "GRVLFinder/2.0");
            conn.setInstanceFollowRedirects(true);

            int responseCode = conn.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "HTTP " + responseCode + " from " + urlString);
                conn.disconnect();
                return false;
            }

            long fileSize = conn.getContentLengthLong();
            Log.d(TAG, "Downloading map file: " + OSMStorageManager.formatSize(fileSize));

            if (fileSize < 100 * 1024) { // Less than 100KB is suspicious
                Log.w(TAG, "File too small: " + fileSize + " bytes");
                conn.disconnect();
                return false;
            }

            InputStream in = new BufferedInputStream(conn.getInputStream());
            FileOutputStream out = new FileOutputStream(outputFile);

            byte[] buffer = new byte[BUFFER_SIZE];
            long totalBytes = 0;
            int bytesRead;
            long lastUpdate = System.currentTimeMillis();

            while ((bytesRead = in.read(buffer)) != -1 && !cancelled) {
                out.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;

                long now = System.currentTimeMillis();
                if (now - lastUpdate > 500) {
                    int percentage = fileSize > 0 ? (int) ((totalBytes * 100) / fileSize) : 0;
                    String status = String.format("Downloaded %s / %s",
                            OSMStorageManager.formatSize(totalBytes),
                            OSMStorageManager.formatSize(fileSize));
                    callback.onProgress(percentage, status);
                    lastUpdate = now;
                }
            }

            out.flush();
            out.close();
            in.close();
            conn.disconnect();

            if (cancelled) {
                outputFile.delete();
                callback.onProgress(0, "Download cancelled");
                return false;
            }

            // Verify file
            if (outputFile.length() < 100 * 1024) {
                Log.w(TAG, "Downloaded file too small: " + outputFile.length() + " bytes");
                outputFile.delete();
                return false;
            }

            callback.onProgress(100, "✅ Map file downloaded!");
            Log.d(TAG, "✅ Downloaded " + OSMStorageManager.formatSize(totalBytes));
            return true;

        } catch (Exception e) {
            Log.e(TAG, "Error downloading from " + urlString, e);
            if (outputFile.exists()) {
                outputFile.delete();
            }
            return false;
        }
    }

    /**
     * Get path for offline map file
     */
    public File getMapFile(String regionId) {
        return new File(OSMStorageManager.getMapsDirectory(context),
                regionId + ".map");
    }

    /**
     * Check if map file exists and is valid
     */
    public boolean hasMapFile(String regionId) {
        File file = getMapFile(regionId);
        return file.exists() && file.length() > 100 * 1024; // At least 100KB
    }

    /**
     * Delete map file
     */
    public boolean deleteMapFile(String regionId) {
        File file = getMapFile(regionId);
        if (file.exists()) {
            boolean deleted = file.delete();
            Log.d(TAG, "Deleted map file for " + regionId + ": " + deleted);
            return deleted;
        }
        return false;
    }

    /**
     * Get size of map file
     */
    public long getMapFileSize(String regionId) {
        File file = getMapFile(regionId);
        return file.exists() ? file.length() : 0;
    }

    public void cancel() {
        cancelled = true;
    }

    public interface ProgressCallback {
        void onProgress(int percentage, String status);
        void onError(String error);
    }
}