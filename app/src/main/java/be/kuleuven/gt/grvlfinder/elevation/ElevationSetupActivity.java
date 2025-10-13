package be.kuleuven.gt.grvlfinder.elevation;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import be.kuleuven.gt.grvlfinder.gpx_analysis.MainActivity;
import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.data_utils.SRTMTileDownloader;

/**
 * Initial elevation data setup screen
 * Downloads regional zone files from viewfinderpanoramas.org
 */
public class ElevationSetupActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "grvlPrefs";
    private static final String KEY_ELEVATION_SETUP_COMPLETE = "elevationSetupComplete";

    private SRTMTileDownloader downloader;
    private ProgressBar progressBar;
    private TextView progressText;
    private TextView statusText;
    private Button skipButton;
    private Button continueButton;
    private LinearLayout downloadButtonsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_elevation_setup);

        downloader = new SRTMTileDownloader(this);

        bindViews();
        setupListeners();
        updateStatus();
    }

    private void bindViews() {
        progressBar = findViewById(R.id.progressBar);
        progressText = findViewById(R.id.progressText);
        statusText = findViewById(R.id.statusText);
        skipButton = findViewById(R.id.skipButton);
        continueButton = findViewById(R.id.continueButton);
        downloadButtonsContainer = findViewById(R.id.downloadButtonsContainer);
    }

    private void setupListeners() {
        // Skip button
        skipButton.setOnClickListener(v -> {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Skip Elevation Data?")
                    .setMessage("You can download elevation data later from Settings.\n\n" +
                            "Without elevation data, slope analysis will not be available.")
                    .setPositiveButton("Skip", (dialog, which) -> finishSetup())
                    .setNegativeButton("Stay", null)
                    .show();
        });

        // Belgium (~8 MB)
        Button belgiumBtn = findViewById(R.id.downloadBelgiumBtn);
        belgiumBtn.setOnClickListener(v ->
                downloadRegion("Belgium", 49.5, 51.6, 2.5, 6.5, belgiumBtn));

        // Netherlands (~6 MB)
        Button netherlandsBtn = findViewById(R.id.downloadNetherlandsBtn);
        netherlandsBtn.setOnClickListener(v ->
                downloadRegion("Netherlands", 50.7, 53.6, 3.3, 7.3, netherlandsBtn));

        // France (~35 MB)
        Button franceBtn = findViewById(R.id.downloadFranceBtn);
        franceBtn.setOnClickListener(v ->
                downloadRegion("France", 42.0, 51.2, -5.0, 8.5, franceBtn));

        // Germany (~25 MB)
        Button germanyBtn = findViewById(R.id.downloadGermanyBtn);
        germanyBtn.setOnClickListener(v ->
                downloadRegion("Germany", 47.0, 55.1, 5.8, 15.5, germanyBtn));

        // Continue button
        continueButton.setOnClickListener(v -> finishSetup());
    }

    private void downloadRegion(String regionName, double minLat, double maxLat,
                                double minLon, double maxLon, Button button) {

        button.setEnabled(false);
        disableAllDownloadButtons();
        skipButton.setEnabled(false);
        continueButton.setEnabled(false);

        progressBar.setVisibility(View.VISIBLE);
        progressText.setVisibility(View.VISIBLE);

        downloader.downloadTilesForRegion(minLat, maxLat, minLon, maxLon,
                new SRTMTileDownloader.DownloadCallback() {
                    @Override
                    public void onStart(int totalZones) {
                        progressBar.setMax(totalZones);
                        progressBar.setProgress(0);
                        progressText.setText("Downloading " + regionName + ": 0/" + totalZones + " regions");
                    }

                    @Override
                    public void onProgress(int downloaded, int total, String currentZone) {
                        progressBar.setProgress(downloaded);
                        progressText.setText("Downloading " + regionName + ": " +
                                downloaded + "/" + total + "\n" + currentZone);
                    }

                    @Override
                    public void onTileFailed(String zoneName) {
                        // continue even if one tile fails
                    }

                    @Override
                    public void onComplete(String message) {
                        restoreUIState();
                        updateStatus();

                        Toast.makeText(ElevationSetupActivity.this,
                                "✅ " + message,
                                Toast.LENGTH_LONG).show();

                        new androidx.appcompat.app.AlertDialog.Builder(ElevationSetupActivity.this)
                                .setTitle("Download Complete!")
                                .setMessage("Elevation data for " + regionName +
                                        " has been downloaded.\n\n" + message +
                                        "\n\nYou can download more regions or continue to the app.")
                                .setPositiveButton("Continue to App", (dialog, which) -> finishSetup())
                                .setNegativeButton("Download More", null)
                                .show();
                    }

                    @Override
                    public void onError(String error) {
                        restoreUIState();

                        Toast.makeText(ElevationSetupActivity.this,
                                "❌ " + error,
                                Toast.LENGTH_LONG).show();

                        new androidx.appcompat.app.AlertDialog.Builder(ElevationSetupActivity.this)
                                .setTitle("Download Failed")
                                .setMessage(error + "\n\nPlease check:\n" +
                                        "• Internet connection\n" +
                                        "• Try a different region\n" +
                                        "• Try again later")
                                .setPositiveButton("OK", null)
                                .show();
                    }
                });
    }

    private void disableAllDownloadButtons() {
        for (int i = 0; i < downloadButtonsContainer.getChildCount(); i++) {
            View child = downloadButtonsContainer.getChildAt(i);
            if (child instanceof Button) child.setEnabled(false);
        }
    }

    private void enableAllDownloadButtons() {
        for (int i = 0; i < downloadButtonsContainer.getChildCount(); i++) {
            View child = downloadButtonsContainer.getChildAt(i);
            if (child instanceof Button) child.setEnabled(true);
        }
    }

    private void restoreUIState() {
        progressBar.setVisibility(View.GONE);
        progressText.setVisibility(View.GONE);
        enableAllDownloadButtons();
        skipButton.setEnabled(true);
        continueButton.setEnabled(true);
    }

    private void updateStatus() {
        int tileCount = downloader.getDownloadedTiles().size();
        long size = downloader.getTotalTileSize();
        String sizeStr = String.format("%.1f MB", size / 1024.0 / 1024.0);

        if (tileCount > 0) {
            statusText.setText("✓ Downloaded: " + tileCount + " tiles (" + sizeStr + ")");
        } else {
            statusText.setText("Downloaded: 0 tiles (0.0 MB)");
        }
    }

    private void finishSetup() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_ELEVATION_SETUP_COMPLETE, true).apply();

        Intent intent = new Intent(ElevationSetupActivity.this, MainActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Exit Setup?")
                .setMessage("You can download elevation data later from Settings.")
                .setPositiveButton("Continue to App", (dialog, which) -> finishSetup())
                .setNegativeButton("Stay", null)
                .show();
    }
}
