package be.kuleuven.gt.grvlfinder.strava;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.List;
import java.io.ByteArrayInputStream;

import be.kuleuven.gt.grvlfinder.gpx_analysis.GpxAnalyzerActivity;
import be.kuleuven.gt.grvlfinder.data_utils.GpxParser;
import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.data_utils.TemporaryDataHolder;

/**
 * STRAVA API COMPLIANCE:
 * This activity implements Strava integration following their API Agreement.
 * Key compliance features:
 * - Proper Strava branding and attribution
 * - No competitive use with Strava platform
 * - Data cached max 7 days
 * - User privacy respected
 * - Clear terms and privacy policy links
 */
public class StravaIntegrationActivity extends AppCompatActivity {
    private static final String TAG = "StravaIntegration";

    private StravaApiManager stravaManager;
    private Button loginButton, logoutButton, refreshButton, backButton;
    private TextView statusText, attributionText, complianceText;
    private ListView routesListView;
    private ProgressBar progressBar;

    private ArrayAdapter<StravaApiManager.StravaRoute> routesAdapter;
    private List<StravaApiManager.StravaRoute> stravaRoutes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_strava_integration);

        stravaManager = new StravaApiManager(this);

        initializeUI();
        setupEventHandlers();
        updateUI();

        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void initializeUI() {
        loginButton = findViewById(R.id.loginButton);
        logoutButton = findViewById(R.id.logoutButton);
        refreshButton = findViewById(R.id.refreshButton);
        backButton = findViewById(R.id.backButton);
        statusText = findViewById(R.id.statusText);
        routesListView = findViewById(R.id.routesListView);
        progressBar = findViewById(R.id.progressBar);
        attributionText = findViewById(R.id.stravaAttributionText);
        complianceText = findViewById(R.id.complianceNoticeText);

        // COMPLIANCE: Proper Strava attribution (required by API Agreement)
        if (attributionText != null) {
            attributionText.setText("Powered by Strava");
            attributionText.setOnClickListener(v -> {
                openStravaWebsite();
            });
        }

        routesAdapter = new ArrayAdapter<StravaApiManager.StravaRoute>(this, R.layout.list_item_route) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                if (convertView == null) {
                    convertView = getLayoutInflater().inflate(R.layout.list_item_route, parent, false);
                }

                StravaApiManager.StravaRoute route = getItem(position);

                TextView nameText = convertView.findViewById(R.id.routeName);
                TextView detailsText = convertView.findViewById(R.id.routeDetails);

                nameText.setText(route.name);
                detailsText.setText(String.format("%.1f km • %s", route.distance / 1000,
                        route.isPrivate ? "Private" : "Public"));

                return convertView;
            }
        };
        routesListView.setAdapter(routesAdapter);

        progressBar.setVisibility(View.GONE);
    }

    private void setupEventHandlers() {
        loginButton.setOnClickListener(v -> initiateStravaLogin());
        logoutButton.setOnClickListener(v -> logout());
        refreshButton.setOnClickListener(v -> loadRoutes());
        backButton.setOnClickListener(v -> finish());

        // UPDATED: Show fancy privacy dialog
        if (complianceText != null) {
            complianceText.setOnClickListener(v -> showFancyPrivacyDialog());
        }

        routesListView.setOnItemClickListener((parent, view, position, id) -> {
            if (stravaRoutes != null && position < stravaRoutes.size()) {
                StravaApiManager.StravaRoute selectedRoute = stravaRoutes.get(position);
                downloadAndAnalyzeRoute(selectedRoute);
            }
        });
    }

    /**
     * UPDATED: Fancy privacy & terms dialog with prominent buttons
     */
    private void showFancyPrivacyDialog() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(Color.parseColor("#f2ead7"));
        mainLayout.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));

        // Header Icon
        TextView icon = new TextView(this);
        icon.setText("🔒");
        icon.setTextSize(56f);
        icon.setGravity(android.view.Gravity.CENTER);
        mainLayout.addView(icon);

        // Title
        TextView title = new TextView(this);
        title.setText("Privacy & Terms");
        title.setTextSize(26f);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(12), 0, dpToPx(24));
        mainLayout.addView(title);

        // Button Container
        LinearLayout buttonContainer = new LinearLayout(this);
        buttonContainer.setOrientation(LinearLayout.VERTICAL);

        // Strava Terms Button
        Button stravaTermsBtn = createFancyButton(this, "Strava Terms of Service", "#FC4C02");
        stravaTermsBtn.setOnClickListener(v -> {
            openUrl("https://www.strava.com/legal/terms");
        });
        buttonContainer.addView(stravaTermsBtn);
        addSpacing(buttonContainer, dpToPx(12));

        // Strava Privacy Button
        Button stravaPrivacyBtn = createFancyButton(this, "Strava Privacy Policy", "#FC4C02");
        stravaPrivacyBtn.setOnClickListener(v -> {
            openUrl("https://www.strava.com/legal/privacy");
        });
        buttonContainer.addView(stravaPrivacyBtn);
        addSpacing(buttonContainer, dpToPx(12));

        // GRVLFinder Privacy Button
        Button grvlPrivacyBtn = createFancyButton(this, "GRVLFinder Privacy Policy", "#d0b58a");
        grvlPrivacyBtn.setOnClickListener(v -> {
            openUrl("https://grvlfinderbackend.netlify.app/");
        });
        buttonContainer.addView(grvlPrivacyBtn);
        addSpacing(buttonContainer, dpToPx(20));

        mainLayout.addView(buttonContainer);

        // Informational Text (below buttons)
        LinearLayout infoContainer = new LinearLayout(this);
        infoContainer.setOrientation(LinearLayout.VERTICAL);
        infoContainer.setPadding(dpToPx(12), dpToPx(16), dpToPx(12), dpToPx(16));

        GradientDrawable infoBg = new GradientDrawable();
        infoBg.setColor(Color.parseColor("#E8F5E9"));
        infoBg.setCornerRadius(dpToPx(12));
        infoContainer.setBackground(infoBg);

        TextView infoTitle = new TextView(this);
        infoTitle.setText("ℹ️ How We Use Your Data");
        infoTitle.setTextSize(14f);
        infoTitle.setTypeface(null, Typeface.BOLD);
        infoTitle.setTextColor(Color.parseColor("#2E7D32"));
        infoTitle.setPadding(0, 0, 0, dpToPx(8));
        infoContainer.addView(infoTitle);

        TextView infoText = new TextView(this);
        infoText.setText(
                "• We only access routes you select\n" +
                        "• Data cached locally for up to 7 days\n" +
                        "• Analyze routes for gravel suitability\n" +
                        "• NEVER shared with third parties\n" +
                        "• NEVER sold or used for advertising\n" +
                        "• You can revoke access anytime\n\n" +
                        "This app adds value by analyzing route suitability for gravel cycling and complements, not competes with, Strava's services."
        );
        infoText.setTextSize(12f);
        infoText.setTextColor(Color.parseColor("#1B5E20"));
        infoText.setLineSpacing(dpToPx(4), 1.0f);
        infoContainer.addView(infoText);

        mainLayout.addView(infoContainer);
        addSpacing(mainLayout, dpToPx(20));

        // Close Button
        Button closeBtn = createFancyButton(this, "Close", "#666666");
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        mainLayout.addView(closeBtn);

        dialog.setContentView(mainLayout);

        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private Button createFancyButton(Context context, String text, String colorHex) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dpToPx(12));
        button.setBackground(bg);

        button.setPadding(dpToPx(20), dpToPx(16), dpToPx(20), dpToPx(16));
        button.setElevation(dpToPx(4));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        button.setLayoutParams(params);

        return button;
    }

    private void addSpacing(LinearLayout parent, int heightPx) {
        View spacer = new View(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    private void openUrl(String url) {
        try {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(browserIntent);
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open browser", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleIntent(Intent intent) {
        Uri data = intent.getData();

        if (data != null) {
            Log.d(TAG, "Received OAuth callback");

            if ("http".equals(data.getScheme()) &&
                    "localhost".equals(data.getHost()) &&
                    "/exchange_token".equals(data.getPath())) {

                showProgress("Connecting to Strava...");

                stravaManager.handleAuthCallback(data, new StravaApiManager.StravaCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean result) {
                        runOnUiThread(() -> {
                            hideProgress();
                            Toast.makeText(StravaIntegrationActivity.this,
                                    "✅ Connected to Strava!", Toast.LENGTH_SHORT).show();
                            updateUI();
                            loadRoutes();
                        });
                    }

                    @Override
                    public void onError(String error) {
                        runOnUiThread(() -> {
                            hideProgress();
                            Toast.makeText(StravaIntegrationActivity.this,
                                    "Connection failed: " + error, Toast.LENGTH_LONG).show();
                            updateUI();
                        });
                    }
                });
            }
        }
    }

    private void initiateStravaLogin() {
        androidx.appcompat.app.AlertDialog.Builder builder =
                new androidx.appcompat.app.AlertDialog.Builder(this);

        builder.setTitle("Connect to Strava");
        builder.setMessage(
                "You'll be redirected to Strava to authorize this app.\n\n" +
                        "We will only access your public routes to provide gravel road analysis.\n\n" +
                        "Your data remains private and is never shared with third parties.\n\n" +
                        "Tap 'View Privacy Info' to learn more."
        );

        builder.setPositiveButton("Continue to Strava", (dialog, which) -> {
            try {
                Intent authIntent = stravaManager.createAuthIntent();
                startActivity(authIntent);
                Toast.makeText(this, "Opening Strava authorization...", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Log.e(TAG, "Error initiating login", e);
                Toast.makeText(this, "Failed to open Strava: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });

        builder.setNeutralButton("View Privacy Info", (dialog, which) -> {
            showFancyPrivacyDialog();
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void logout() {
        androidx.appcompat.app.AlertDialog.Builder builder =
                new androidx.appcompat.app.AlertDialog.Builder(this);

        builder.setTitle("Disconnect from Strava?");
        builder.setMessage(
                "This will:\n" +
                        "• Remove your Strava connection\n" +
                        "• Delete all cached route data\n" +
                        "• Clear your access tokens\n\n" +
                        "You can reconnect anytime."
        );

        builder.setPositiveButton("Disconnect", (dialog, which) -> {
            stravaManager.logout();
            routesAdapter.clear();
            stravaRoutes = null;
            updateUI();
            Toast.makeText(this, "Disconnected from Strava", Toast.LENGTH_SHORT).show();
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void loadRoutes() {
        if (!stravaManager.isAuthenticated()) {
            Toast.makeText(this, "Please connect to Strava first", Toast.LENGTH_SHORT).show();
            return;
        }

        showProgress("Loading your Strava routes...");

        stravaManager.fetchUserRoutes(new StravaApiManager.StravaCallback<List<StravaApiManager.StravaRoute>>() {
            @Override
            public void onSuccess(List<StravaApiManager.StravaRoute> routes) {
                runOnUiThread(() -> {
                    hideProgress();
                    stravaRoutes = routes;
                    routesAdapter.clear();
                    routesAdapter.addAll(routes);
                    routesAdapter.notifyDataSetChanged();

                    // ADD THIS LINE:
                    setListViewHeightBasedOnChildren(routesListView);

                    if (routes.isEmpty()) {
                        statusText.setText(
                                "No routes found.\n\n" +
                                        "Create routes in Strava's Route Builder to analyze them here.\n\n" +
                                        "Note: Route creation is available to Strava Premium subscribers."
                        );
                        statusText.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
                    } else {
                        Toast.makeText(StravaIntegrationActivity.this,
                                "✅ Loaded " + routes.size() + " routes", Toast.LENGTH_SHORT).show();
                        updateUI();
                    }
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    hideProgress();
                    Log.e(TAG, "Failed to load routes: " + error);

                    if (error.contains("401") || error.contains("unauthorized")) {
                        stravaManager.logout();
                        updateUI();
                        Toast.makeText(StravaIntegrationActivity.this,
                                "Session expired - please reconnect", Toast.LENGTH_LONG).show();
                    } else if (error.contains("429")) {
                        Toast.makeText(StravaIntegrationActivity.this,
                                "Rate limit reached - please wait and try again", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(StravaIntegrationActivity.this,
                                "Failed to load routes: " + error, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void downloadAndAnalyzeRoute(StravaApiManager.StravaRoute route) {
        showProgress("Downloading route: " + route.name);

        stravaManager.downloadRouteGpx(route.id, new StravaApiManager.StravaCallback<String>() {
            @Override
            public void onSuccess(String gpxData) {
                runOnUiThread(() -> {
                    hideProgress();

                    try {
                        if (!isValidGpxContent(gpxData)) {
                            Toast.makeText(StravaIntegrationActivity.this,
                                    "Invalid GPX data received", Toast.LENGTH_LONG).show();
                            return;
                        }

                        ByteArrayInputStream inputStream = new ByteArrayInputStream(gpxData.getBytes("UTF-8"));
                        GpxParser.GpxRoute gpxRoute = GpxParser.parseGpxFile(inputStream);
                        inputStream.close();

                        if (gpxRoute == null || gpxRoute.getPoints().isEmpty()) {
                            Toast.makeText(StravaIntegrationActivity.this,
                                    "No route data found in GPX", Toast.LENGTH_LONG).show();
                            return;
                        }

                        if (gpxRoute.getName() == null || gpxRoute.getName().trim().isEmpty()) {
                            gpxRoute.setName(route.name);
                        }

                        startGpxAnalyzerWithRoute(gpxRoute, route.name);

                    } catch (Exception e) {
                        Log.e(TAG, "Error parsing GPX", e);
                        Toast.makeText(StravaIntegrationActivity.this,
                                "Error parsing route: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    hideProgress();
                    Log.e(TAG, "Failed to download GPX: " + error);

                    if (error.contains("404")) {
                        showRouteNotFoundDialog(route);
                    } else if (error.contains("403")) {
                        showPrivateRouteDialog(route);
                    } else {
                        Toast.makeText(StravaIntegrationActivity.this,
                                "Download failed: " + error, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private boolean isValidGpxContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            return false;
        }

        String lowerContent = content.toLowerCase().trim();
        return (lowerContent.startsWith("<?xml") || lowerContent.contains("<gpx")) &&
                lowerContent.contains("gpx") &&
                (lowerContent.contains("<trk") || lowerContent.contains("<rte") || lowerContent.contains("<wpt"));
    }

    private void startGpxAnalyzerWithRoute(GpxParser.GpxRoute route, String routeName) {
        TemporaryDataHolder.getInstance().setRoute(route, routeName);

        Intent intent = new Intent(this, GpxAnalyzerActivity.class);
        intent.putExtra("from_strava", true);
        intent.putExtra("route_name", routeName);
        startActivity(intent);

        Toast.makeText(this, "Opening route analysis...", Toast.LENGTH_SHORT).show();
    }

    private void showRouteNotFoundDialog(StravaApiManager.StravaRoute route) {
        androidx.appcompat.app.AlertDialog.Builder builder =
                new androidx.appcompat.app.AlertDialog.Builder(this);

        builder.setTitle("Route Not Available");
        builder.setMessage(
                "The route '" + route.name + "' could not be accessed.\n\n" +
                        "This may happen if:\n" +
                        "• The route was deleted\n" +
                        "• The route became private\n" +
                        "• Temporary Strava API issue"
        );

        builder.setPositiveButton("OK", null);
        builder.show();
    }

    private void showPrivateRouteDialog(StravaApiManager.StravaRoute route) {
        androidx.appcompat.app.AlertDialog.Builder builder =
                new androidx.appcompat.app.AlertDialog.Builder(this);

        builder.setTitle("Private Route");
        builder.setMessage(
                "Cannot access: " + route.name + "\n\n" +
                        "This route may be private or you may not have permission.\n\n" +
                        "If you own this route, try making it public in Strava settings."
        );

        builder.setPositiveButton("Open in Strava", (dialog, which) -> {
            openRouteInStrava(route);
        });

        builder.setNegativeButton("OK", null);
        builder.show();
    }

    private void setListViewHeightBasedOnChildren(ListView listView) {
        ArrayAdapter adapter = (ArrayAdapter) listView.getAdapter();
        if (adapter == null) {
            return;
        }

        int totalHeight = 0;
        for (int i = 0; i < adapter.getCount(); i++) {
            View listItem = adapter.getView(i, null, listView);
            listItem.measure(
                    View.MeasureSpec.makeMeasureSpec(listView.getWidth(), View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            );
            totalHeight += listItem.getMeasuredHeight();
        }

        ViewGroup.LayoutParams params = listView.getLayoutParams();
        params.height = totalHeight + (listView.getDividerHeight() * (adapter.getCount() - 1));
        listView.setLayoutParams(params);
        listView.requestLayout();
    }

    private void openRouteInStrava(StravaApiManager.StravaRoute route) {
        try {
            String stravaUrl = "https://www.strava.com/routes/" + route.id;
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(stravaUrl));
            startActivity(browserIntent);
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open browser", Toast.LENGTH_SHORT).show();
        }
    }

    private void openStravaWebsite() {
        try {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.strava.com"));
            startActivity(browserIntent);
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open browser", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateUI() {
        boolean isAuthenticated = stravaManager.isAuthenticated();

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
    }

    private void showProgress(String message) {
        progressBar.setVisibility(View.VISIBLE);
        statusText.setText(message);
        statusText.setTextColor(getResources().getColor(android.R.color.holo_blue_dark));
        loginButton.setEnabled(false);
        refreshButton.setEnabled(false);
        routesListView.setEnabled(false);
    }

    private void hideProgress() {
        progressBar.setVisibility(View.GONE);
        loginButton.setEnabled(true);
        refreshButton.setEnabled(true);
        routesListView.setEnabled(true);
        updateUI();
    }

    public void openStravaTerms(View view) {
        openUrl("https://www.strava.com/legal/terms");
    }

    public void openStravaPrivacy(View view) {
        openUrl("https://www.strava.com/legal/privacy");
    }

    public void openStravaAPI(View view) {
        openUrl("https://developers.strava.com");
    }
}