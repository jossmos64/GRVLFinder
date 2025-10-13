package be.kuleuven.gt.grvlfinder.app_needs;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;

import be.kuleuven.gt.grvlfinder.gpx_analysis.MainActivity;
import be.kuleuven.gt.grvlfinder.R;

public class SplashActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "grvlPrefs";
    private static final String KEY_FIRST_LAUNCH = "firstLaunch";
    private static final String KEY_LEGAL_ACCEPTED = "legalAccepted";
    private static final String KEY_ELEVATION_SETUP_COMPLETE = "elevationSetupComplete";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean isFirstLaunch = prefs.getBoolean(KEY_FIRST_LAUNCH, true);
        boolean isLegalAccepted = prefs.getBoolean(KEY_LEGAL_ACCEPTED, false);
        boolean elevationSetupComplete = prefs.getBoolean(KEY_ELEVATION_SETUP_COMPLETE, false);

        // Check where to route the user
        if (!isFirstLaunch && isLegalAccepted && elevationSetupComplete) {
            // Returning user who has completed all setup - go directly to MainActivity
            startMainActivity();
            return;
        }

        // First time user or incomplete setup - show splash screen
        setContentView(R.layout.activity_splash);

        Button btnGo = findViewById(R.id.goButton);
        btnGo.setOnClickListener(v -> {
            // Mark that splash has been seen
            prefs.edit().putBoolean(KEY_FIRST_LAUNCH, false).apply();
            // Go to tutorial
            startTutorialActivity();
        });
    }

    private void startTutorialActivity() {
        Intent intent = new Intent(SplashActivity.this, TutorialActivity.class);
        startActivity(intent);
        finish();
    }

    private void startMainActivity() {
        Intent intent = new Intent(SplashActivity.this, MainActivity.class);
        startActivity(intent);
        finish();
    }
}