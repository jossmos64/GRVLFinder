package be.kuleuven.gt.grvlfinder.app_needs;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

import be.kuleuven.gt.grvlfinder.legal.LegalAcceptanceActivity;
import be.kuleuven.gt.grvlfinder.gpx_analysis.MainActivity;
import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.legal.LicensesActivity;

public class TutorialActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "grvlPrefs";
    private static final String KEY_LEGAL_ACCEPTED = "legalAccepted";
    private static final String KEY_ELEVATION_SETUP_COMPLETE = "elevationSetupComplete";

    private ViewPager2 viewPager;
    private TabLayout tabLayout;
    private Button skipButton;
    private Button nextButton;
    private SurfaceTutorialAdapter adapter;
    private boolean isLegalAccepted;
    private boolean isElevationSetupComplete;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tutorial);

        // Check setup status
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        isLegalAccepted = prefs.getBoolean(KEY_LEGAL_ACCEPTED, false);
        isElevationSetupComplete = prefs.getBoolean(KEY_ELEVATION_SETUP_COMPLETE, false);

        viewPager = findViewById(R.id.tutorialViewPager);
        tabLayout = findViewById(R.id.tabLayout);
        skipButton = findViewById(R.id.skipButton);
        nextButton = findViewById(R.id.nextButton);

        // Setup adapter with tutorial pages
        adapter = new SurfaceTutorialAdapter(this);
        viewPager.setAdapter(adapter);

        // Link tab layout with view pager
        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            // Tab dots are automatically created
        }).attach();

        // Handle page changes
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updateButtons(position);
            }
        });

        // Skip button - go to appropriate destination
        skipButton.setOnClickListener(v -> finishTutorial());

        // Next button - go to next page or finish
        nextButton.setOnClickListener(v -> {
            if (viewPager.getCurrentItem() < adapter.getItemCount() - 1) {
                viewPager.setCurrentItem(viewPager.getCurrentItem() + 1);
            } else {
                finishTutorial();
            }
        });

        updateButtons(0);
    }

    private void updateButtons(int position) {
        if (position == adapter.getItemCount() - 1) {
            // Determine next destination
            if (!isLegalAccepted) {
                nextButton.setText("Continue to Terms");
            } else if (!isElevationSetupComplete) {
                nextButton.setText("Continue to Setup");
            } else {
                nextButton.setText("Get Started!");
            }
        } else {
            nextButton.setText("Next");
        }
    }

    private void finishTutorial() {
        // Route based on setup status
        if (!isLegalAccepted) {
            // Must accept legal terms first
            Intent intent = new Intent(TutorialActivity.this, LegalAcceptanceActivity.class);
            startActivity(intent);
            finish();
        } else if (!isElevationSetupComplete) {
            // Legal accepted but elevation setup not done - go to licenses then elevation
            Intent intent = new Intent(TutorialActivity.this, LicensesActivity.class);
            startActivity(intent);
            finish();
        } else {
            // Everything complete - go to MainActivity
            Intent intent = new Intent(TutorialActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        if (viewPager.getCurrentItem() == 0) {
            // If everything already completed, allow going back to MainActivity
            if (isLegalAccepted && isElevationSetupComplete) {
                finish(); // Return to MainActivity
            } else {
                // First-time user - show exit dialog
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Exit App?")
                        .setMessage("Are you sure you want to exit?")
                        .setPositiveButton("Exit", (dialog, which) -> finishAffinity())
                        .setNegativeButton("Stay", null)
                        .show();
            }
        } else {
            viewPager.setCurrentItem(viewPager.getCurrentItem() - 1);
        }
    }
}