package be.kuleuven.gt.grvlfinder;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.views.MapView;

import java.util.List;

/**
 * Dialog for managing offline elevation data (SRTM tiles)
 */
public class ElevationDataDialog {

    public static void show(Context context, MapView mapView) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        SRTMTileDownloader downloader = new SRTMTileDownloader(context);

        ScrollView scrollView = new ScrollView(context);
        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(Color.parseColor("#f2ead7"));
        mainLayout.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("🗺️");
        icon.setTextSize(48f);
        icon.setGravity(android.view.Gravity.CENTER);
        mainLayout.addView(icon);

        TextView title = new TextView(context);
        title.setText("Elevation Data");
        title.setTextSize(24f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, dpToPx(context, 16));
        mainLayout.addView(title);

        // Status info
        TextView statusText = new TextView(context);
        statusText.setTextSize(14f);
        statusText.setTextColor(Color.parseColor("#666666"));
        statusText.setGravity(android.view.Gravity.CENTER);

        List<String> downloaded = downloader.getDownloadedTiles();
        long size = downloader.getTotalTileSize();
        String sizeStr = String.format("%.1f MB", size / 1024.0 / 1024.0);

        statusText.setText("Downloaded: " + downloaded.size() + " tiles (" + sizeStr + ")");
        mainLayout.addView(statusText);

        addSpacing(context, mainLayout, dpToPx(context, 16));

        // Progress bar (hidden initially)
        ProgressBar progressBar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 8));
        mainLayout.addView(progressBar, progressParams);

        TextView progressText = new TextView(context);
        progressText.setTextSize(12f);
        progressText.setTextColor(Color.parseColor("#666666"));
        progressText.setGravity(android.view.Gravity.CENTER);
        progressText.setVisibility(View.GONE);
        mainLayout.addView(progressText);

        addSpacing(context, mainLayout, dpToPx(context, 16));

        // Download current view button
        Button downloadViewBtn = createModernButton(context, "📍 Download Current View", true);
        downloadViewBtn.setOnClickListener(v -> {
            BoundingBox bbox = mapView.getBoundingBox();

            downloadViewBtn.setEnabled(false);
            progressBar.setVisibility(View.VISIBLE);
            progressText.setVisibility(View.VISIBLE);

            downloader.downloadTilesForRegion(bbox, new SRTMTileDownloader.DownloadCallback() {
                @Override
                public void onStart(int totalTiles) {
                    progressBar.setMax(totalTiles);
                    progressBar.setProgress(0);
                    progressText.setText("Starting download of " + totalTiles + " tiles...");
                }

                @Override
                public void onProgress(int downloaded, int total, String currentTile) {
                    progressBar.setProgress(downloaded);
                    progressText.setText("Downloading " + downloaded + "/" + total + ": " + currentTile);
                }

                @Override
                public void onTileFailed(String tileName) {
                    // Just log it, don't interrupt
                }

                @Override
                public void onComplete(String message) {
                    downloadViewBtn.setEnabled(true);
                    progressBar.setVisibility(View.GONE);
                    progressText.setVisibility(View.GONE);

                    Toast.makeText(context, "✅ " + message, Toast.LENGTH_LONG).show();

                    // Update status
                    List<String> newDownloaded = downloader.getDownloadedTiles();
                    long newSize = downloader.getTotalTileSize();
                    String newSizeStr = String.format("%.1f MB", newSize / 1024.0 / 1024.0);
                    statusText.setText("Downloaded: " + newDownloaded.size() + " tiles (" + newSizeStr + ")");
                }

                @Override
                public void onError(String error) {
                    downloadViewBtn.setEnabled(true);
                    progressBar.setVisibility(View.GONE);
                    progressText.setVisibility(View.GONE);
                    Toast.makeText(context, "❌ " + error, Toast.LENGTH_LONG).show();
                }
            });
        });
        mainLayout.addView(downloadViewBtn);

        addSpacing(context, mainLayout, dpToPx(context, 8));

        // Download region buttons
        Button downloadBelgiumBtn = createModernButton(context, "🇧🇪 Download Belgium", false);
        downloadBelgiumBtn.setOnClickListener(v -> {
            downloadRegion(context, downloader, "Belgium",
                    49.5, 51.5, 2.5, 6.5,
                    downloadBelgiumBtn, progressBar, progressText, statusText);
        });
        mainLayout.addView(downloadBelgiumBtn);

        addSpacing(context, mainLayout, dpToPx(context, 8));

        Button downloadNetherlandsBtn = createModernButton(context, "🇳🇱 Download Netherlands", false);
        downloadNetherlandsBtn.setOnClickListener(v -> {
            downloadRegion(context, downloader, "Netherlands",
                    50.7, 53.5, 3.3, 7.2,
                    downloadNetherlandsBtn, progressBar, progressText, statusText);
        });
        mainLayout.addView(downloadNetherlandsBtn);

        addSpacing(context, mainLayout, dpToPx(context, 8));

        Button downloadFranceBtn = createModernButton(context, "🇫🇷 Download France", false);
        downloadFranceBtn.setOnClickListener(v -> {
            downloadRegion(context, downloader, "France",
                    42.0, 51.5, -5.0, 8.5,
                    downloadFranceBtn, progressBar, progressText, statusText);
        });
        mainLayout.addView(downloadFranceBtn);

        addSpacing(context, mainLayout, dpToPx(context, 8));

        Button downloadGermanyBtn = createModernButton(context, "🇩🇪 Download Germany", false);
        downloadGermanyBtn.setOnClickListener(v -> {
            downloadRegion(context, downloader, "Germany",
                    47.0, 55.0, 5.5, 15.5,
                    downloadGermanyBtn, progressBar, progressText, statusText);
        });
        mainLayout.addView(downloadGermanyBtn);

        addSpacing(context, mainLayout, dpToPx(context, 16));

        // Manage tiles section
        TextView manageTitle = new TextView(context);
        manageTitle.setText("Manage Data");
        manageTitle.setTextSize(18f);
        manageTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        manageTitle.setTextColor(Color.parseColor("#475e41"));
        manageTitle.setPadding(0, dpToPx(context, 8), 0, dpToPx(context, 8));
        mainLayout.addView(manageTitle);

        // View downloaded tiles button
        Button viewTilesBtn = createModernButton(context, "📋 View Downloaded Tiles", false);
        viewTilesBtn.setOnClickListener(v -> {
            showDownloadedTiles(context, downloader, statusText);
        });
        mainLayout.addView(viewTilesBtn);

        addSpacing(context, mainLayout, dpToPx(context, 8));

        // Delete all button
        Button deleteAllBtn = createModernButton(context, "🗑️ Delete All Tiles", false);
        deleteAllBtn.setOnClickListener(v -> {
            new android.app.AlertDialog.Builder(context)
                    .setTitle("Delete All Elevation Data?")
                    .setMessage("This will delete all downloaded elevation tiles (" + sizeStr + "). You can re-download them later.")
                    .setPositiveButton("Delete", (d, w) -> {
                        downloader.deleteAllTiles();
                        Toast.makeText(context, "All tiles deleted", Toast.LENGTH_SHORT).show();
                        statusText.setText("Downloaded: 0 tiles (0.0 MB)");
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        mainLayout.addView(deleteAllBtn);

        addSpacing(context, mainLayout, dpToPx(context, 16));

        // Info text
        TextView infoText = new TextView(context);
        infoText.setText("ℹ️ Elevation data enables accurate slope analysis and elevation profiles. Each tile is ~2.8MB and covers 1°x1° area.");
        infoText.setTextSize(12f);
        infoText.setTextColor(Color.parseColor("#888888"));
        infoText.setPadding(dpToPx(context, 8), dpToPx(context, 8), dpToPx(context, 8), dpToPx(context, 8));
        mainLayout.addView(infoText);

        addSpacing(context, mainLayout, dpToPx(context, 8));

        // Close button
        Button closeBtn = createModernButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        mainLayout.addView(closeBtn);

        scrollView.addView(mainLayout);
        dialog.setContentView(scrollView);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static void downloadRegion(Context context, SRTMTileDownloader downloader,
                                       String regionName, double minLat, double maxLat,
                                       double minLon, double maxLon,
                                       Button button, ProgressBar progressBar,
                                       TextView progressText, TextView statusText) {
        button.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        progressText.setVisibility(View.VISIBLE);

        downloader.downloadTilesForRegion(minLat, maxLat, minLon, maxLon,
                new SRTMTileDownloader.DownloadCallback() {
                    @Override
                    public void onStart(int totalTiles) {
                        progressBar.setMax(totalTiles);
                        progressBar.setProgress(0);
                        progressText.setText("Downloading " + regionName + ": 0/" + totalTiles);
                    }

                    @Override
                    public void onProgress(int downloaded, int total, String currentTile) {
                        progressBar.setProgress(downloaded);
                        progressText.setText("Downloading " + regionName + ": " +
                                downloaded + "/" + total + "\n" + currentTile);
                    }

                    @Override
                    public void onTileFailed(String tileName) {
                        // Continue despite failures
                    }

                    @Override
                    public void onComplete(String message) {
                        button.setEnabled(true);
                        progressBar.setVisibility(View.GONE);
                        progressText.setVisibility(View.GONE);

                        Toast.makeText(context, "✅ " + regionName + " downloaded!",
                                Toast.LENGTH_LONG).show();

                        // Update status
                        List<String> tiles = downloader.getDownloadedTiles();
                        long size = downloader.getTotalTileSize();
                        String sizeStr = String.format("%.1f MB", size / 1024.0 / 1024.0);
                        statusText.setText("Downloaded: " + tiles.size() + " tiles (" + sizeStr + ")");
                    }

                    @Override
                    public void onError(String error) {
                        button.setEnabled(true);
                        progressBar.setVisibility(View.GONE);
                        progressText.setVisibility(View.GONE);
                        Toast.makeText(context, "❌ " + error, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private static void showDownloadedTiles(Context context, SRTMTileDownloader downloader,
                                            TextView statusText) {
        List<String> tiles = downloader.getDownloadedTiles();

        if (tiles.isEmpty()) {
            Toast.makeText(context, "No tiles downloaded yet", Toast.LENGTH_SHORT).show();
            return;
        }

        Dialog listDialog = new Dialog(context);
        listDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(Color.parseColor("#f2ead7"));
        layout.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView titleView = new TextView(context);
        titleView.setText("Downloaded Tiles");
        titleView.setTextSize(20f);
        titleView.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titleView.setTextColor(Color.parseColor("#475e41"));
        titleView.setGravity(android.view.Gravity.CENTER);
        titleView.setPadding(0, 0, 0, dpToPx(context, 16));
        layout.addView(titleView);

        ScrollView scrollView = new ScrollView(context);
        LinearLayout tilesList = new LinearLayout(context);
        tilesList.setOrientation(LinearLayout.VERTICAL);

        for (String tile : tiles) {
            LinearLayout tileCard = new LinearLayout(context);
            tileCard.setOrientation(LinearLayout.HORIZONTAL);
            tileCard.setPadding(dpToPx(context, 12), dpToPx(context, 8),
                    dpToPx(context, 12), dpToPx(context, 8));

            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(Color.WHITE);
            bg.setCornerRadius(dpToPx(context, 8));
            bg.setStroke(dpToPx(context, 1), Color.parseColor("#E0E0E0"));
            tileCard.setBackground(bg);

            TextView tileName = new TextView(context);
            tileName.setText(tile);
            tileName.setTextSize(14f);
            tileName.setTextColor(Color.parseColor("#475e41"));
            tileName.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tileCard.addView(tileName);

            Button deleteBtn = new Button(context);
            deleteBtn.setText("🗑️");
            deleteBtn.setTextSize(16f);
            deleteBtn.setPadding(dpToPx(context, 8), dpToPx(context, 4),
                    dpToPx(context, 8), dpToPx(context, 4));
            deleteBtn.setOnClickListener(v -> {
                new android.app.AlertDialog.Builder(context)
                        .setTitle("Delete " + tile + "?")
                        .setMessage("This tile will be removed from storage.")
                        .setPositiveButton("Delete", (d, w) -> {
                            if (downloader.deleteTile(tile)) {
                                tilesList.removeView(tileCard);
                                Toast.makeText(context, "Deleted " + tile, Toast.LENGTH_SHORT).show();

                                // Update main dialog status
                                List<String> remaining = downloader.getDownloadedTiles();
                                long size = downloader.getTotalTileSize();
                                String sizeStr = String.format("%.1f MB", size / 1024.0 / 1024.0);
                                statusText.setText("Downloaded: " + remaining.size() + " tiles (" + sizeStr + ")");

                                if (remaining.isEmpty()) {
                                    listDialog.dismiss();
                                }
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
            tileCard.addView(deleteBtn);

            tilesList.addView(tileCard);
            addSpacing(context, tilesList, dpToPx(context, 4));
        }

        scrollView.addView(tilesList);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 300));
        layout.addView(scrollView, scrollParams);

        addSpacing(context, layout, dpToPx(context, 16));

        Button closeBtn = createModernButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> listDialog.dismiss());
        layout.addView(closeBtn);

        listDialog.setContentView(layout);

        Window window = listDialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        listDialog.show();
    }

    private static Button createModernButton(Context context, String text, boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 12));

        if (isPrimary) {
            bg.setColor(Color.parseColor("#d0b58a"));
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(context, 2), Color.parseColor("#d0b58a"));
            button.setTextColor(Color.parseColor("#d0b58a"));
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    private static void addSpacing(Context context, LinearLayout parent, int heightPx) {
        View spacer = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}