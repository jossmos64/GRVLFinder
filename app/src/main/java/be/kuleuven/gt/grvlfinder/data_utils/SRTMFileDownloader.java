package be.kuleuven.gt.grvlfinder.data_utils;

import android.content.Context;
import android.util.Log;
import java.io.File;
import be.kuleuven.gt.grvlfinder.elevation.ElevationStorageManager;

/**
 * Downloads and extracts SRTM zone files
 * Single Responsibility: File download and extraction operations
 */
public class SRTMFileDownloader implements IFileDownloader {
    private static final String TAG = "SRTMFileDownloader";
    private static final String BASE_URL = "https://viewfinderpanoramas.org/dem3/";
    private static final int MAX_RETRIES = 2;
    private static final int RETRY_DELAY_MS = 1000;

    private final File tilesDir;
    private final HttpDownloader httpDownloader;
    private final ZipExtractor zipExtractor;

    public SRTMFileDownloader(Context context) {
        this.tilesDir = ElevationStorageManager.getTilesDirectory(context);
        this.httpDownloader = new HttpDownloader();
        this.zipExtractor = new ZipExtractor(tilesDir);

        Log.d(TAG, "Initialized with tiles directory: " + tilesDir.getAbsolutePath());
    }

    /**
     * Download and extract a zone file with retry logic
     */
    @Override
    public boolean downloadAndExtractZone(String zoneCode) {
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            if (downloadAndExtractZoneInternal(zoneCode)) {
                return true;
            }

            if (attempt < MAX_RETRIES) {
                sleepBetweenRetries();
            }
        }
        return false;
    }

    private boolean downloadAndExtractZoneInternal(String zoneCode) {
        File zipFile = new File(tilesDir, zoneCode + ".zip");

        try {
            String url = BASE_URL + zoneCode + ".zip";
            Log.d(TAG, "Downloading zone from: " + url);

            if (!httpDownloader.downloadFile(url, zipFile)) {
                Log.w(TAG, "Failed to download: " + url);
                return false;
            }

            Log.d(TAG, "✓ Downloaded " + zoneCode + ".zip");

            int extracted = zipExtractor.extractAllHgtFromZip(zipFile);
            zipFile.delete();

            if (extracted > 0) {
                Log.d(TAG, "✓ Extracted " + extracted + " tiles from " + zoneCode);
                return true;
            } else {
                Log.w(TAG, "✗ No tiles extracted from " + zoneCode);
                return false;
            }

        } catch (Exception e) {
            Log.e(TAG, "Error downloading zone: " + zoneCode, e);
            if (zipFile.exists()) {
                zipFile.delete();
            }
            return false;
        }
    }

    private void sleepBetweenRetries() {
        try {
            Thread.sleep(RETRY_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}