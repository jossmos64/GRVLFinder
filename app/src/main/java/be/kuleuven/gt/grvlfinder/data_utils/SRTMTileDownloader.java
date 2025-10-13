package be.kuleuven.gt.grvlfinder.data_utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import org.osmdroid.util.BoundingBox;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import be.kuleuven.gt.grvlfinder.elevation.ElevationStorageManager;

/**
 * Downloads SRTM elevation tiles from viewfinderpanoramas.org
 * FIXED: Correct zone code calculation for European regions
 */
public class SRTMTileDownloader {
    private static final String TAG = "SRTMTileDownloader";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final int MAX_RETRIES = 2;
    private static final int RETRY_DELAY_MS = 1000;

    private Context context;
    private File tilesDir;

    private static final String BASE_URL = "https://viewfinderpanoramas.org/dem3/";

    public SRTMTileDownloader(Context context) {
        this.context = context;
        this.tilesDir = ElevationStorageManager.getTilesDirectory(context);

        Log.d(TAG, "Initialized with tiles directory: " + tilesDir.getAbsolutePath());
    }

    public void downloadTilesForRegion(BoundingBox bbox, DownloadCallback callback) {
        downloadTilesForRegion(
                bbox.getLatSouth(),
                bbox.getLatNorth(),
                bbox.getLonWest(),
                bbox.getLonEast(),
                callback
        );
    }

    public void downloadTilesForRegion(double minLat, double maxLat, double minLon, double maxLon,
                                       DownloadCallback callback) {
        executor.execute(() -> {
            try {
                Set<String> zoneFiles = getZoneFilesForRegion(minLat, maxLat, minLon, maxLon);

                Set<String> zonesToDownload = new HashSet<>();
                for (String zone : zoneFiles) {
                    if (!isZoneDownloaded(zone)) {
                        zonesToDownload.add(zone);
                    }
                }

                if (zonesToDownload.isEmpty()) {
                    notifyMain(() -> callback.onComplete("All tiles already downloaded"));
                    return;
                }

                Log.d(TAG, "Need to download " + zonesToDownload.size() + " zone files: " + zonesToDownload);
                notifyMain(() -> callback.onStart(zonesToDownload.size()));

                int downloaded = 0;
                int failed = 0;

                for (String zoneFile : zonesToDownload) {
                    Log.d(TAG, "Attempting to download zone: " + zoneFile);

                    boolean success = downloadAndExtractZoneWithRetry(zoneFile);

                    if (success) {
                        downloaded++;
                        final int progress = downloaded;
                        notifyMain(() -> callback.onProgress(progress, zonesToDownload.size(), zoneFile));
                    } else {
                        failed++;
                        Log.w(TAG, "Failed to download: " + zoneFile);
                        notifyMain(() -> callback.onTileFailed(zoneFile));
                    }
                }

                final int finalDownloaded = downloaded;
                final int finalFailed = failed;

                if (failed == 0) {
                    notifyMain(() -> callback.onComplete("Downloaded " + finalDownloaded + " regions successfully!"));
                } else if (downloaded > 0) {
                    notifyMain(() -> callback.onComplete(
                            "Downloaded " + finalDownloaded + " regions, " + finalFailed + " not available"));
                } else {
                    notifyMain(() -> callback.onError("Could not download any tiles. Check your internet connection."));
                }

            } catch (Exception e) {
                Log.e(TAG, "Error downloading tiles", e);
                notifyMain(() -> callback.onError("Download failed: " + e.getMessage()));
            }
        });
    }

    /**
     * FIXED: Get zone files for a region - covers all lat/lon within bounds
     */
    private Set<String> getZoneFilesForRegion(double minLat, double maxLat, double minLon, double maxLon) {
        Set<String> zones = new HashSet<>();

        // Round down min, round up max to ensure full coverage
        int minLatFloor = (int) Math.floor(minLat);
        int maxLatCeil = (int) Math.ceil(maxLat);
        int minLonFloor = (int) Math.floor(minLon);
        int maxLonCeil = (int) Math.ceil(maxLon);

        Log.d(TAG, "Region bounds: lat " + minLatFloor + " to " + maxLatCeil +
                ", lon " + minLonFloor + " to " + maxLonCeil);

        // Check every integer coordinate within the bounds
        for (int lat = minLatFloor; lat <= maxLatCeil; lat++) {
            for (int lon = minLonFloor; lon <= maxLonCeil; lon++) {
                String zone = getZoneCode(lat, lon);
                if (zone != null) {
                    zones.add(zone);
                    Log.d(TAG, "  Lat " + lat + ", Lon " + lon + " -> Zone " + zone);
                }
            }
        }

        Log.d(TAG, "Region requires zones: " + zones);
        return zones;
    }

    private boolean isZoneDownloaded(String zoneCode) {
        return false; // Conservative: re-download to ensure coverage
    }

    private boolean downloadAndExtractZoneWithRetry(String zoneCode) {
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            if (downloadAndExtractZone(zoneCode)) {
                return true;
            }

            if (attempt < MAX_RETRIES) {
                try {
                    Thread.sleep(RETRY_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }

        return false;
    }

    private boolean downloadAndExtractZone(String zoneCode) {
        File zipFile = new File(tilesDir, zoneCode + ".zip");

        try {
            String url = BASE_URL + zoneCode + ".zip";
            Log.d(TAG, "Downloading zone from: " + url);

            if (!downloadFile(url, zipFile)) {
                Log.w(TAG, "Failed to download: " + url);
                return false;
            }

            Log.d(TAG, "✓ Downloaded " + zoneCode + ".zip");

            int extracted = extractAllHgtFromZip(zipFile);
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
            if (zipFile.exists()) zipFile.delete();
            return false;
        }
    }

    /**
     * FIXED: Get zone code for specific lat/lon coordinate
     * Zone codes are Letter + Number (e.g., M31, L30)
     * - Letter indicates latitude band
     * - Number indicates longitude zone (each zone is 6 degrees wide)
     */
    private String getZoneCode(int lat, int lon) {
        // Get letter for latitude band
        String letter = getLetterForLatitude(lat, lon);
        if (letter == null) {
            return null;
        }

        // Calculate longitude zone number (0-59)
        // Each zone is 6° wide, starting at -180°
        int lonZone = (lon + 180) / 6;

        // Ensure zone is in valid range 0-59
        if (lonZone < 0) lonZone = 0;
        if (lonZone > 59) lonZone = 59;

        String zone = String.format("%02d", lonZone);
        String result = letter + zone;

        Log.d(TAG, "Coordinate (" + lat + "°, " + lon + "°) -> Zone " + result);
        return result;
    }

    /**
     * FIXED: Get letter for latitude band based on viewfinderpanoramas.org tile map
     */
    private String getLetterForLatitude(int lat, int lon) {
        // Europe coverage (priority for Benelux region)
        if (lon >= -12 && lon <= 70) {
            if (lat >= 60 && lat < 66) return "P";       // 60-66°N (Northern Scandinavia)
            else if (lat >= 50 && lat < 60) return "M";  // 50-60°N (Netherlands, Northern Belgium, UK)
            else if (lat >= 40 && lat < 50) return "L";  // 40-50°N (France, Southern Belgium, Alps)
            else if (lat >= 35 && lat < 40) return "K";  // 35-40°N (Spain, Mediterranean)
        }

        // North America
        if (lon >= -180 && lon <= -50) {
            if (lat >= 60 && lat < 75) return "R";
            else if (lat >= 50 && lat < 60) return "Q";
            else if (lat >= 40 && lat < 50) return "O";
            else if (lat >= 30 && lat < 40) return "N";
            else if (lat >= 15 && lat < 30) return "I";
        }

        // South America
        if (lon >= -85 && lon <= -30) {
            if (lat >= 0 && lat < 15) return "I";
            else if (lat >= -60 && lat < 0) return "H";
        }

        // Africa
        if (lon >= -20 && lon <= 55) {
            if (lat >= 10 && lat < 40) return "G";
            else if (lat >= -35 && lat < 10) return "F";
        }

        // Asia
        if (lon >= 55 && lon <= 180) {
            if (lat >= 40 && lat < 75) return "E";
            else if (lat >= -10 && lat < 40) return "D";
        }

        // Australia/Oceania
        if (lon >= 110 && lon <= 180 && lat >= -50 && lat < 0) return "C";

        // Antarctica
        if (lat < -60) return "S";

        // Generic fallbacks
        if (lat >= 0) return "A";
        else return "B";
    }

    private boolean downloadFile(String urlString, File destination) {
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;

        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 GRVLFinder-Android/1.0");

            int responseCode = conn.getResponseCode();
            if (responseCode != 200) {
                Log.w(TAG, "HTTP " + responseCode + " for " + urlString);
                return false;
            }

            in = conn.getInputStream();
            out = new FileOutputStream(destination);

            byte[] buffer = new byte[8192];
            int bytesRead;
            long totalBytes = 0;

            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;
            }

            Log.d(TAG, "Downloaded " + totalBytes + " bytes");
            return totalBytes > 1000;

        } catch (Exception e) {
            Log.e(TAG, "Download error: " + e.getMessage());
            return false;
        } finally {
            try {
                if (in != null) in.close();
                if (out != null) out.close();
                if (conn != null) conn.disconnect();
            } catch (Exception e) {
                // Ignore
            }
        }
    }

    private int extractAllHgtFromZip(File zipFile) {
        ZipInputStream zis = null;
        int count = 0;

        try {
            zis = new ZipInputStream(new FileInputStream(zipFile));
            ZipEntry entry;

            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName();
                String fileName = new File(entryName).getName();

                if (fileName.toLowerCase().endsWith(".hgt")) {
                    File outputFile = new File(tilesDir, fileName);

                    FileOutputStream fos = new FileOutputStream(outputFile);
                    byte[] buffer = new byte[8192];
                    int len;
                    long totalBytes = 0;

                    while ((len = zis.read(buffer)) > 0) {
                        fos.write(buffer, 0, len);
                        totalBytes += len;
                    }

                    fos.close();
                    zis.closeEntry();

                    long expectedSRTM3 = 1201 * 1201 * 2;
                    long expectedSRTM1 = 3601 * 3601 * 2;

                    if (totalBytes == expectedSRTM3 || totalBytes == expectedSRTM1 || totalBytes > 1000000) {
                        Log.d(TAG, "  Extracted: " + fileName + " (" + totalBytes + " bytes)");
                        count++;
                    } else {
                        Log.w(TAG, "  Invalid size for " + fileName + ": " + totalBytes + " bytes");
                        outputFile.delete();
                    }
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "Error extracting zip", e);
        } finally {
            try {
                if (zis != null) zis.close();
            } catch (Exception e) {
                // Ignore
            }
        }

        return count;
    }

    public boolean isTileDownloaded(String fileName) {
        return ElevationStorageManager.isTileAvailable(context, fileName);
    }

    public List<String> getDownloadedTiles() {
        return ElevationStorageManager.getDownloadedTiles(context);
    }

    public boolean deleteTile(String fileName) {
        return ElevationStorageManager.deleteTile(context, fileName);
    }

    public void deleteAllTiles() {
        ElevationStorageManager.deleteAllTiles(context);
    }

    public long getTotalTileSize() {
        return ElevationStorageManager.getTotalSize(context);
    }

    private void notifyMain(Runnable runnable) {
        new Handler(Looper.getMainLooper()).post(runnable);
    }

    public interface DownloadCallback {
        void onStart(int totalTiles);
        void onProgress(int downloaded, int total, String currentTile);
        void onTileFailed(String tileName);
        void onComplete(String message);
        void onError(String error);
    }
}