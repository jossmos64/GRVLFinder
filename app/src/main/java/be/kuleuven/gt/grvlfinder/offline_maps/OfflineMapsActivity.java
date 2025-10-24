package be.kuleuven.gt.grvlfinder.offline_maps;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import be.kuleuven.gt.grvlfinder.R;

/**
 * Downloads REAL offline maps from Geofabrik
 * No bullshit - actual .osm.pbf files that work offline
 */
public class OfflineMapsActivity extends AppCompatActivity {
    private static final String TAG = "OfflineMapsActivity";

    private OSMDataDownloader roadDataDownloader;
    private OfflineMapDownloader mapDownloader;
    private OfflineDataManager offlineDataManager;
    private OfflineOverpassProvider offlineProvider;

    private RecyclerView availableRegionsRecycler;
    private RecyclerView downloadedRegionsRecycler;
    private RegionAdapter availableAdapter;
    private DownloadedRegionAdapter downloadedAdapter;
    private ProgressBar downloadProgress;
    private TextView downloadStatusText;
    private TextView storageInfoText;
    private Button cancelDownloadButton;
    private View downloadProgressContainer;

    private List<OSMRegionProvider.Region> availableRegions;
    private List<DownloadedRegion> downloadedRegions;

    private volatile boolean isDownloading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_offline_maps);

        roadDataDownloader = new OSMDataDownloader(this);
        mapDownloader = new OfflineMapDownloader(this);
        offlineDataManager = new OfflineDataManager(this);
        offlineProvider = new OfflineOverpassProvider(this);

        initializeViews();
        loadRegions();
        updateStorageInfo();
    }

    private void initializeViews() {
        availableRegionsRecycler = findViewById(R.id.availableRegionsRecycler);
        availableRegionsRecycler.setLayoutManager(new LinearLayoutManager(this));
        availableRegions = OSMRegionProvider.getAllRegions();
        availableAdapter = new RegionAdapter(availableRegions, this::downloadRegion);
        availableRegionsRecycler.setAdapter(availableAdapter);

        downloadedRegionsRecycler = findViewById(R.id.downloadedRegionsRecycler);
        downloadedRegionsRecycler.setLayoutManager(new LinearLayoutManager(this));
        downloadedRegions = new ArrayList<>();
        downloadedAdapter = new DownloadedRegionAdapter(downloadedRegions, this::deleteRegion);
        downloadedRegionsRecycler.setAdapter(downloadedAdapter);

        downloadProgressContainer = findViewById(R.id.downloadProgressContainer);
        downloadProgress = findViewById(R.id.downloadProgress);
        downloadStatusText = findViewById(R.id.downloadStatusText);
        cancelDownloadButton = findViewById(R.id.cancelDownloadButton);
        storageInfoText = findViewById(R.id.storageInfoText);

        if (cancelDownloadButton != null) {
            cancelDownloadButton.setOnClickListener(v -> cancelDownload());
        }

        Button backButton = findViewById(R.id.backButton);
        if (backButton != null) {
            backButton.setOnClickListener(v -> finish());
        }

        Button deleteAllButton = findViewById(R.id.deleteAllButton);
        if (deleteAllButton != null) {
            deleteAllButton.setOnClickListener(v -> confirmDeleteAll());
        }
    }

    private void loadRegions() {
        List<String> downloadedIds = offlineProvider.getAvailableRegions();
        downloadedRegions.clear();

        for (String regionId : downloadedIds) {
            OSMRegionProvider.Region region = OSMRegionProvider.getRegionById(regionId);
            if (region != null) {
                // Check road data
                File roadDbFile = new File(
                        OSMStorageManager.getMapsDirectory(this),
                        regionId + "_osm_data.db");
                long roadDataSize = roadDbFile.exists() ? roadDbFile.length() : 0;
                int roadCount = offlineProvider.getRoadCount(regionId);

                // Check map file
                File mapFile = mapDownloader.getMapFile(regionId);
                long mapFileSize = mapFile.exists() ? mapFile.length() : 0;
                boolean hasMapFile = mapFile.exists() && mapFileSize > 1024 * 1024;

                long totalSize = roadDataSize + mapFileSize;

                downloadedRegions.add(new DownloadedRegion(
                        region, totalSize, roadCount, hasMapFile, mapFileSize));
            }
        }

        downloadedAdapter.updateRegions(downloadedRegions);

        List<OSMRegionProvider.Region> filteredAvailable = new ArrayList<>();
        for (OSMRegionProvider.Region region : OSMRegionProvider.getAllRegions()) {
            if (!downloadedIds.contains(region.id)) {
                filteredAvailable.add(region);
            }
        }
        availableAdapter.updateRegions(filteredAvailable);
    }

    private void downloadRegion(OSMRegionProvider.Region region) {
        if (isDownloading) {
            Toast.makeText(this, "Download already in progress", Toast.LENGTH_SHORT).show();
            return;
        }

        long estimatedSize = region.estimatedRoadMB * 1024 * 1024;
        estimatedSize += region.estimatedMapMB * 1024 * 1024;

        String message = "Download " + region.getFullName() + ":\n\n";
        message += "• Road data: ~" + region.estimatedRoadMB + " MB\n";
        message += "• Map file: ~" + region.estimatedMapMB + " MB\n\n";
        message += "Total: ~" + OSMStorageManager.formatSize(estimatedSize) + "\n\n";
        message += "⚠️ This downloads from Geofabrik - REAL offline map!";

        new AlertDialog.Builder(this)
                .setTitle("Download " + region.name + "?")
                .setMessage(message)
                .setPositiveButton("Download", (dialog, which) -> startDownload(region))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startDownload(OSMRegionProvider.Region region) {
        isDownloading = true;

        if (downloadProgressContainer != null) {
            downloadProgressContainer.setVisibility(View.VISIBLE);
        }
        if (downloadProgress != null) {
            downloadProgress.setProgress(0);
        }
        if (downloadStatusText != null) {
            downloadStatusText.setText("Starting download...");
        }
        if (cancelDownloadButton != null) {
            cancelDownloadButton.setVisibility(View.VISIBLE);
        }

        new Thread(() -> {
            boolean roadDataSuccess = false;
            boolean mapFileSuccess = false;

            try {
                // Step 1: Download road data (0-50%)
                runOnUiThread(() -> {
                    if (downloadStatusText != null) {
                        downloadStatusText.setText("📥 Downloading road data from Geofabrik...");
                    }
                });

                roadDataSuccess = roadDataDownloader.downloadRegionData(region,
                        new OSMDataDownloader.ProgressCallback() {
                            @Override
                            public void onProgress(int percentage, String status) {
                                runOnUiThread(() -> {
                                    if (downloadProgress != null) {
                                        downloadProgress.setProgress(percentage / 2);
                                    }
                                    if (downloadStatusText != null) {
                                        downloadStatusText.setText("📥 Road data: " + status);
                                    }
                                });
                            }
                        });

                if (!roadDataSuccess) {
                    runOnUiThread(() -> finishDownload("❌ Road data download failed"));
                    return;
                }

                // Step 2: Download map file (50-100%)
                runOnUiThread(() -> {
                    if (downloadProgress != null) {
                        downloadProgress.setProgress(50);
                    }
                    if (downloadStatusText != null) {
                        downloadStatusText.setText("🗺️ Downloading map file from Geofabrik...");
                    }
                });

                mapFileSuccess = mapDownloader.downloadMapFile(region,
                        new OfflineMapDownloader.ProgressCallback() {
                            @Override
                            public void onProgress(int percentage, String status) {
                                runOnUiThread(() -> {
                                    if (downloadProgress != null) {
                                        downloadProgress.setProgress(50 + (percentage / 2));
                                    }
                                    if (downloadStatusText != null) {
                                        downloadStatusText.setText("🗺️ Map: " + status);
                                    }
                                });
                            }

                            @Override
                            public void onError(String error) {
                                Log.e(TAG, "Map file download error: " + error);
                            }
                        });

                if (!mapFileSuccess) {
                    runOnUiThread(() -> finishDownload(
                            "⚠️ Map file download failed\n" +
                                    "Road data saved, but map won't work offline"));
                    return;
                }

                // Success!
                runOnUiThread(() -> {
                    int roadCount = offlineProvider.getRoadCount(region.id);
                    String message = "✅ " + region.name + " ready!\n" +
                            roadCount + " roads available\n" +
                            "🗺️ Offline map downloaded from Geofabrik!";

                    finishDownload(message);
                });

            } catch (Exception e) {
                Log.e(TAG, "Download error", e);
                runOnUiThread(() -> finishDownload("Error: " + e.getMessage()));
            }
        }).start();
    }

    private void finishDownload(String message) {
        isDownloading = false;

        if (downloadProgressContainer != null) {
            downloadProgressContainer.setVisibility(View.GONE);
        }
        if (cancelDownloadButton != null) {
            cancelDownloadButton.setVisibility(View.GONE);
        }

        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        loadRegions();
        updateStorageInfo();
    }

    private void cancelDownload() {
        if (!isDownloading) return;

        new AlertDialog.Builder(this)
                .setTitle("Cancel Download?")
                .setMessage("Are you sure you want to cancel?")
                .setPositiveButton("Cancel Download", (dialog, which) -> {
                    roadDataDownloader.cancel();
                    mapDownloader.cancel();
                    Toast.makeText(this, "Cancelling...", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Continue", null)
                .show();
    }

    private void deleteRegion(OSMRegionProvider.Region region) {
        int roadCount = offlineProvider.getRoadCount(region.id);
        boolean hasMapFile = mapDownloader.hasMapFile(region.id);

        String message = "This will remove:\n• " + roadCount + " roads";
        if (hasMapFile) {
            message += "\n• Offline map file";
        }

        new AlertDialog.Builder(this)
                .setTitle("Delete " + region.name + "?")
                .setMessage(message)
                .setPositiveButton("Delete", (dialog, which) -> {
                    // Delete road data
                    File dbFile = new File(
                            OSMStorageManager.getMapsDirectory(this),
                            region.id + "_osm_data.db");
                    if (dbFile.exists()) {
                        dbFile.delete();
                    }

                    // Delete map file
                    if (hasMapFile) {
                        mapDownloader.deleteMapFile(region.id);
                    }

                    // Remove from active sets/preferences if present
                    String preferred = offlineDataManager.getPreferredRegionId();
                    if (preferred != null && preferred.equals(region.id)) {
                        offlineDataManager.setPreferredRegionId(null);
                    }
                    offlineDataManager.removeActiveRegion(region.id);

                    Toast.makeText(this, "Deleted " + region.name, Toast.LENGTH_SHORT).show();
                    loadRegions();
                    updateStorageInfo();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteAll() {
        if (downloadedRegions.isEmpty()) {
            Toast.makeText(this, "No regions to delete", Toast.LENGTH_SHORT).show();
            return;
        }

        long totalSize = 0;
        for (DownloadedRegion dr : downloadedRegions) {
            totalSize += dr.sizeBytes;
        }

        new AlertDialog.Builder(this)
                .setTitle("Delete All Offline Data?")
                .setMessage("This will remove:\n• " + downloadedRegions.size() + " regions\n" +
                        "• All road data and map files\n• Total: " +
                        OSMStorageManager.formatSize(totalSize))
                .setPositiveButton("Delete All", (dialog, which) -> {
                    File mapsDir = OSMStorageManager.getMapsDirectory(this);
                    File[] files = mapsDir.listFiles();

                    int deleted = 0;
                    if (files != null) {
                        for (File file : files) {
                            if (file.getName().endsWith("_osm_data.db") ||
                                    file.getName().endsWith(".map")) {
                                if (file.delete()) deleted++;
                            }
                        }
                    }

                    Toast.makeText(this, "Deleted " + deleted + " items", Toast.LENGTH_SHORT).show();
                    loadRegions();
                    updateStorageInfo();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateStorageInfo() {
        long roadDataSize = 0;
        long mapFileSize = 0;
        File mapsDir = OSMStorageManager.getMapsDirectory(this);
        File[] files = mapsDir.listFiles();

        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith("_osm_data.db")) {
                    roadDataSize += file.length();
                } else if (file.getName().endsWith(".map")) {
                    mapFileSize += file.length();
                }
            }
        }

        long availableSpace = OSMStorageManager.getAvailableSpace(this);

        String info = String.format("Road data: %s | Maps: %s | Available: %s",
                OSMStorageManager.formatSize(roadDataSize),
                OSMStorageManager.formatSize(mapFileSize),
                OSMStorageManager.formatSize(availableSpace));

        if (storageInfoText != null) {
            storageInfoText.setText(info);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRegions();
        updateStorageInfo();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isDownloading) {
            roadDataDownloader.cancel();
            mapDownloader.cancel();
        }
    }

    public static class DownloadedRegion {
        public final OSMRegionProvider.Region region;
        public final long sizeBytes;
        public final int roadCount;
        public final boolean hasMapFile;
        public final long mapFileSize;

        public DownloadedRegion(OSMRegionProvider.Region region, long sizeBytes,
                                int roadCount, boolean hasMapFile, long mapFileSize) {
            this.region = region;
            this.sizeBytes = sizeBytes;
            this.roadCount = roadCount;
            this.hasMapFile = hasMapFile;
            this.mapFileSize = mapFileSize;
        }
    }
}