package be.kuleuven.gt.grvlfinder.data_utils;

import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Handles HTTP file downloads
 * Single Responsibility: HTTP operations
 */
public class HttpDownloader implements IHttpDownloader {
    private static final String TAG = "HttpDownloader";
    private static final int CONNECT_TIMEOUT = 30000;
    private static final int READ_TIMEOUT = 30000;
    private static final int BUFFER_SIZE = 8192;
    private static final long MIN_FILE_SIZE = 1000;

    /**
     * Download a file from URL to destination
     */
    @Override
    public boolean downloadFile(String urlString, File destination) {
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;

        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 GRVLFinder-Android/1.0");

            int responseCode = conn.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "HTTP " + responseCode + " for " + urlString);
                return false;
            }

            in = conn.getInputStream();
            out = new FileOutputStream(destination);

            long totalBytes = copyStream(in, out);
            Log.d(TAG, "Downloaded " + totalBytes + " bytes");

            return totalBytes > MIN_FILE_SIZE;

        } catch (Exception e) {
            Log.e(TAG, "Download error: " + e.getMessage());
            return false;
        } finally {
            closeResources(in, out, conn);
        }
    }

    private long copyStream(InputStream in, FileOutputStream out) throws Exception {
        byte[] buffer = new byte[BUFFER_SIZE];
        int bytesRead;
        long totalBytes = 0;

        while ((bytesRead = in.read(buffer)) != -1) {
            out.write(buffer, 0, bytesRead);
            totalBytes += bytesRead;
        }

        return totalBytes;
    }

    private void closeResources(InputStream in, FileOutputStream out, HttpURLConnection conn) {
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (conn != null) conn.disconnect();
        } catch (Exception e) {
            // Ignore cleanup errors
        }
    }
}