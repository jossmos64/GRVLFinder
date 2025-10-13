package be.kuleuven.gt.grvlfinder.strava;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.data_utils.GpxParser;
import be.kuleuven.gt.grvlfinder.data_utils.TemporaryDataHolder;
import be.kuleuven.gt.grvlfinder.gpx_analysis.GpxAnalyzerActivity;
import be.kuleuven.gt.grvlfinder.strava.config.StravaConfig;
import be.kuleuven.gt.grvlfinder.strava.model.StravaRoute;
import be.kuleuven.gt.grvlfinder.strava.presentation.StravaPresenter;
import be.kuleuven.gt.grvlfinder.strava.ui.PrivacyDialogBuilder;
import be.kuleuven.gt.grvlfinder.strava.ui.RouteListAdapter;
import be.kuleuven.gt.grvlfinder.strava.ui.UIUtils;

/**
 * Main activity for Strava integration.
 * Thin UI layer that delegates business logic to StravaPresenter.
 *
 * STRAVA API COMPLIANCE:
 * - Proper branding and attribution
 * - Data cached max 7 days
 * - User privacy respected
 */
public class StravaIntegrationActivity extends AppCompatActivity
        implements StravaPresenter.StravaView {

    private StravaPresenter presenter;
    private PrivacyDialogBuilder privacyDialogBuilder;

    // UI Views
    private Button loginButton, logoutButton, refreshButton, backButton;
    private TextView statusText, attributionText, complianceText;
    private ListView routesListView;
    private ProgressBar progressBar;

    private RouteListAdapter routesAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_strava_integration);

        presenter = new StravaPresenter(this, this);
        privacyDialogBuilder = new PrivacyDialogBuilder(this);

        initializeViews();
        setupClickListeners();
        updateAuthenticationState(presenter.isAuthenticated());
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        presenter.onDestroy();
    }

    // ==================== View Initialization ====================

    private void initializeViews() {
        loginButton = findViewById(R.id.loginButton);
        logoutButton = findViewById(R.id.logoutButton);
        refreshButton = findViewById(R.id.refreshButton);
        backButton = findViewById(R.id.backButton);
        statusText = findViewById(R.id.statusText);
        routesListView = findViewById(R.id.routesListView);
        progressBar = findViewById(R.id.progressBar);
        attributionText = findViewById(R.id.stravaAttributionText);
        complianceText = findViewById(R.id.complianceNoticeText);

        if (attributionText != null) {
            attributionText.setText("Powered by Strava");
            attributionText.setOnClickListener(v -> openUrl(StravaConfig.STRAVA_WEBSITE));
        }

        routesAdapter = new RouteListAdapter(this, new ArrayList<>());
        routesListView.setAdapter(routesAdapter);
        progressBar.setVisibility(View.GONE);
    }

    private void setupClickListeners() {
        loginButton.setOnClickListener(v -> showLoginDialog());
        logoutButton.setOnClickListener(v -> showLogoutDialog());
        refreshButton.setOnClickListener(v -> presenter.loadRoutes());
        backButton.setOnClickListener(v -> finish());

        if (complianceText != null) {
            complianceText.setOnClickListener(v -> privacyDialogBuilder.showPrivacyDialog());
        }

        routesListView.setOnItemClickListener((parent, view, position, id) -> {
            StravaRoute route = routesAdapter.getItem(position);
            if (route != null) {
                presenter.downloadAndAnalyzeRoute(route);
            }
        });
    }

    // ==================== Intent Handling ====================

    private void handleIntent(Intent intent) {
        Uri data = intent.getData();
        if (data != null && isOAuthCallback(data)) {
            presenter.handleAuthCallback(data);
        }
    }

    private boolean isOAuthCallback(Uri data) {
        return "http".equals(data.getScheme()) &&
                "localhost".equals(data.getHost()) &&
                "/exchange_token".equals(data.getPath());
    }

    // ==================== Dialogs ====================

    private void showLoginDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Connect to Strava")
                .setMessage(
                        "You'll be redirected to Strava to authorize this app.\n\n" +
                                "We will only access your public routes to provide gravel road analysis.\n\n" +
                                "Your data remains private and is never shared with third parties."
                )
                .setPositiveButton("Continue to Strava", (dialog, which) -> initiateLogin())
                .setNeutralButton("View Privacy Info", (dialog, which) ->
                        privacyDialogBuilder.showPrivacyDialog())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void initiateLogin() {
        try {
            startActivity(presenter.createAuthIntent());
            Toast.makeText(this, "Opening Strava authorization...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Failed to open Strava: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Disconnect from Strava?")
                .setMessage(
                        "This will:\n" +
                                "• Remove your Strava connection\n" +
                                "• Delete all cached route data\n" +
                                "• Clear your access tokens\n\n" +
                                "You can reconnect anytime."
                )
                .setPositiveButton("Disconnect", (dialog, which) -> {
                    presenter.logout();
                    routesAdapter.clear();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ==================== StravaView Implementation ====================

    @Override
    public void showProgress(String message) {
        runOnUiThread(() -> {
            progressBar.setVisibility(View.VISIBLE);
            statusText.setText(message);
            statusText.setTextColor(getResources().getColor(android.R.color.holo_blue_dark));
            setButtonsEnabled(false);
        });
    }

    @Override
    public void hideProgress() {
        runOnUiThread(() -> {
            progressBar.setVisibility(View.GONE);
            setButtonsEnabled(true);
        });
    }

    @Override
    public void showError(String message) {
        runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_LONG).show());
    }

    @Override
    public void showSuccess(String message) {
        runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show());
    }

    @Override
    public void updateAuthenticationState(boolean isAuthenticated) {
        runOnUiThread(() -> {
            loginButton.setVisibility(isAuthenticated ? View.GONE : View.VISIBLE);
            logoutButton.setVisibility(isAuthenticated ? View.VISIBLE : View.GONE);
            refreshButton.setVisibility(isAuthenticated ? View.VISIBLE : View.GONE);
            routesListView.setVisibility(isAuthenticated ? View.VISIBLE : View.GONE);

            if (isAuthenticated) {
                statusText.setText("✅ Connected to Strava\n\nTap 'Refresh Routes' to load your routes");
                statusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            } else {
                statusText.setText("Connect your Strava account to analyze your routes for gravel cycling suitability.\n\nTap 'Connect to Strava' to begin.");
                statusText.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
            }
        });
    }

    @Override
    public void displayRoutes(List<StravaRoute> routes) {
        runOnUiThread(() -> {
            routesAdapter.clear();
            routesAdapter.addAll(routes);
            routesAdapter.notifyDataSetChanged();
            UIUtils.setListViewHeightBasedOnChildren(routesListView);
        });
    }

    @Override
    public void showNoRoutesMessage() {
        runOnUiThread(() -> {
            statusText.setText(
                    "No routes found.\n\n" +
                            "Create routes in Strava's Route Builder to analyze them here.\n\n" +
                            "Note: Route creation is available to Strava Premium subscribers."
            );
            statusText.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
        });
    }

    @Override
    public void navigateToRouteAnalysis(GpxParser.GpxRoute route, String routeName) {
        runOnUiThread(() -> {
            TemporaryDataHolder.getInstance().setRoute(route, routeName);
            Intent intent = new Intent(this, GpxAnalyzerActivity.class);
            intent.putExtra("from_strava", true);
            intent.putExtra("route_name", routeName);
            startActivity(intent);
            Toast.makeText(this, "Opening route analysis...", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void showRouteNotFoundDialog(StravaRoute route) {
        runOnUiThread(() -> new AlertDialog.Builder(this)
                .setTitle("Route Not Available")
                .setMessage(
                        "The route '" + route.getName() + "' could not be accessed.\n\n" +
                                "This may happen if:\n" +
                                "• The route was deleted\n" +
                                "• The route became private\n" +
                                "• Temporary Strava API issue"
                )
                .setPositiveButton("OK", null)
                .show());
    }

    @Override
    public void showPrivateRouteDialog(StravaRoute route) {
        runOnUiThread(() -> new AlertDialog.Builder(this)
                .setTitle("Private Route")
                .setMessage(
                        "Cannot access: " + route.getName() + "\n\n" +
                                "This route may be private or you may not have permission.\n\n" +
                                "If you own this route, try making it public in Strava settings."
                )
                .setPositiveButton("Open in Strava", (dialog, which) ->
                        openUrl("https://www.strava.com/routes/" + route.getId()))
                .setNegativeButton("OK", null)
                .show());
    }

    // ==================== Helper Methods ====================

    private void setButtonsEnabled(boolean enabled) {
        loginButton.setEnabled(enabled);
        refreshButton.setEnabled(enabled);
        routesListView.setEnabled(enabled);
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open browser", Toast.LENGTH_SHORT).show();
        }
    }

    // ==================== XML onClick Methods ====================

    public void openStravaTerms(View view) {
        openUrl(StravaConfig.STRAVA_TERMS_URL);
    }

    public void openStravaPrivacy(View view) {
        openUrl(StravaConfig.STRAVA_PRIVACY_URL);
    }

    public void openStravaAPI(View view) {
        openUrl(StravaConfig.STRAVA_API_DOCS);
    }
}