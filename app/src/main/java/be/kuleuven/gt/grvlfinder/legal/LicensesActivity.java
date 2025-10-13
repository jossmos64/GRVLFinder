package be.kuleuven.gt.grvlfinder.legal;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.io.BufferedReader;
import java.io.InputStreamReader;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.elevation.ElevationSetupActivity;

public class LicensesActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "grvlPrefs";
    private static final String KEY_ELEVATION_SETUP_COMPLETE = "elevationSetupComplete";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_licenses);

        TextView licensesText = findViewById(R.id.licensesText);
        Button backButton = findViewById(R.id.backButton);
        Button acceptButton = findViewById(R.id.acceptButton);

        // Load licenses from assets
        licensesText.setText(loadTextFromAssets("THIRD_PARTY_LICENSES.txt"));

        // Check if we're in initial flow or returning from settings
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean elevationSetupComplete = prefs.getBoolean(KEY_ELEVATION_SETUP_COMPLETE, false);

        if (elevationSetupComplete) {
            // User is coming from settings - just show back button
            backButton.setVisibility(android.view.View.VISIBLE);
            if (acceptButton != null) {
                acceptButton.setVisibility(android.view.View.GONE);
            }
            backButton.setOnClickListener(v -> finish());
        } else {
            // Initial flow - show accept/continue button
            backButton.setVisibility(android.view.View.GONE);
            if (acceptButton != null) {
                acceptButton.setVisibility(android.view.View.VISIBLE);
                acceptButton.setOnClickListener(v -> {
                    // Continue to elevation setup
                    Intent intent = new Intent(LicensesActivity.this, ElevationSetupActivity.class);
                    startActivity(intent);
                    finish();
                });
            } else {
                // Fallback if acceptButton doesn't exist
                backButton.setVisibility(android.view.View.VISIBLE);
                backButton.setText("Continue");
                backButton.setOnClickListener(v -> {
                    Intent intent = new Intent(LicensesActivity.this, ElevationSetupActivity.class);
                    startActivity(intent);
                    finish();
                });
            }
        }
    }

    private String loadTextFromAssets(String filename) {
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(getAssets().open(filename))
            );
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            reader.close();
            return sb.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return "License information could not be loaded. Please contact grvlfinder@gmail.com";
        }
    }

    @Override
    public void onBackPressed() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean elevationSetupComplete = prefs.getBoolean(KEY_ELEVATION_SETUP_COMPLETE, false);

        if (elevationSetupComplete) {
            // Can go back normally
            super.onBackPressed();
        } else {
            // In initial flow - show warning
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Exit App?")
                    .setMessage("Are you sure you want to exit?")
                    .setPositiveButton("Exit", (dialog, which) -> finishAffinity())
                    .setNegativeButton("Stay", null)
                    .show();
        }
    }
}