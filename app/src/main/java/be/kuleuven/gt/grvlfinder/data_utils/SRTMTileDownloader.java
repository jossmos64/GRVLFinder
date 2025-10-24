package be.kuleuven.gt.grvlfinder.data_utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import org.osmdroid.util.BoundingBox;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import be.kuleuven.gt.grvlfinder.elevation.ElevationStorageManager;

/**
 * Orchestrates SRTM tile downloads for geographic regions
 * Follows Single Responsibility Principle - only handles download coordination
 */
public class SRTMTileDownloader {
    private static final String TAG = "SRTMTileDownloader";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final Context context;
    private final SRTMZoneCalculator zoneCalculator;
    private final SRTMFileDownloader fileDownloader;
    private final SRTMZoneChecker zoneChecker;
    private final Handler mainHandler;

    public SRTMTileDownloader(Context context) {
        this(context,
                new SRTMZoneCalculator(),
                new SRTMFileDownloader(context),
                new SRTMZoneChecker(context));
    }

    // Constructor for dependency injection (testing)
    SRTMTileDownloader(Context context,
                       SRTMZoneCalculator zoneCalculator,
                       SRTMFileDownloader fileDownloader,
                       SRTMZoneChecker zoneChecker) {
        this.context = context;
        this.zoneCalculator = zoneCalculator;
        this.fileDownloader = fileDownloader;
        this.zoneChecker = zoneChecker;
        this.mainHandler = new Handler(Looper.getMainLooper());

        Log.d(TAG, "Initialized SRTM downloader");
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
        executor.execute(() -> performDownload(minLat, maxLat, minLon, maxLon, callback));
    }

    private void performDownload(double minLat, double maxLat, double minLon, double maxLon,
                                 DownloadCallback callback) {
        try {
            Set<String> requiredZones = zoneCalculator.getZonesForRegion(minLat, maxLat, minLon, maxLon);
            Set<String> zonesToDownload = filterAlreadyDownloaded(requiredZones);

            if (zonesToDownload.isEmpty()) {
                notifyMain(() -> callback.onComplete("All tiles already downloaded"));
                return;
            }

            Log.d(TAG, "Downloading " + zonesToDownload.size() + " zones: " + zonesToDownload);
            notifyMain(() -> callback.onStart(zonesToDownload.size()));

            DownloadResult result = downloadZones(zonesToDownload, callback);
            notifyDownloadComplete(result, callback);

        } catch (Exception e) {
            Log.e(TAG, "Error downloading tiles", e);
            notifyMain(() -> callback.onError("Download failed: " + e.getMessage()));
        }
    }

    private Set<String> filterAlreadyDownloaded(Set<String> zones) {
        Set<String> toDownload = new HashSet<>();
        for (String zone : zones) {
            if (!zoneChecker.isZoneDownloaded(zone)) {
                toDownload.add(zone);
            }
        }
        return toDownload;
    }

    private DownloadResult downloadZones(Set<String> zones, DownloadCallback callback) {
        int downloaded = 0;
        int failed = 0;

        for (String zone : zones) {
            Log.d(TAG, "Downloading zone: " + zone);

            if (fileDownloader.downloadAndExtractZone(zone)) {
                downloaded++;
                final int progress = downloaded;
                notifyMain(() -> callback.onProgress(progress, zones.size(), zone));
            } else {
                failed++;
                Log.w(TAG, "Failed to download: " + zone);
                notifyMain(() -> callback.onTileFailed(zone));
            }
        }

        return new DownloadResult(downloaded, failed);
    }

    private void notifyDownloadComplete(DownloadResult result, DownloadCallback callback) {
        if (result.failed == 0) {
            notifyMain(() -> callback.onComplete(
                    "Downloaded " + result.downloaded + " regions successfully!"));
        } else if (result.downloaded > 0) {
            notifyMain(() -> callback.onComplete(
                    "Downloaded " + result.downloaded + " regions, " + result.failed + " not available"));
        } else {
            notifyMain(() -> callback.onError(
                    "Could not download any tiles. Check your internet connection."));
        }
    }

    // Tile management methods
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
        mainHandler.post(runnable);
    }

    private static class DownloadResult {
        final int downloaded;
        final int failed;

        DownloadResult(int downloaded, int failed) {
            this.downloaded = downloaded;
            this.failed = failed;
        }
    }

    public interface DownloadCallback {
        void onStart(int totalTiles);
        void onProgress(int downloaded, int total, String currentTile);
        void onTileFailed(String tileName);
        void onComplete(String message);
        void onError(String error);
    }
}