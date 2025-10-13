package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.AdapterView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import org.osmdroid.util.GeoPoint;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.bike_type.BikeType;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.data_utils.GpxParser;
import be.kuleuven.gt.grvlfinder.data_utils.TemporaryDataHolder;
import be.kuleuven.gt.grvlfinder.elevation.ElevationCleanerAdvanced;
import be.kuleuven.gt.grvlfinder.elevation.OfflineElevationService;
import be.kuleuven.gt.grvlfinder.strava.StravaIntegrationActivity;

public class GpxAnalyzerActivity extends AppCompatActivity {
    private static final String TAG = "GpxAnalyzerActivity";
    private static final int PICK_GPX_FILE = 1001;

    private Button selectFileButton;
    private Button analyzeButton;
    private Button backButton;
    private TextView fileInfoText;
    private ProgressBar progressBar;
    private TextView progressText;
    private Spinner bikeTypeSpinner;

    private BikeTypeManager bikeTypeManager;
    private GpxParser.GpxRoute loadedRoute;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gpx_analyzer);

        SharedPreferences prefs = getSharedPreferences("bike_prefs", MODE_PRIVATE);
        bikeTypeManager = new BikeTypeManager(prefs);

        initializeUI();
        setupEventHandlers();
        setupBikeTypeSpinner();

        if (getIntent().getBooleanExtra("from_strava", false)) {
            handleStravaRoute();
        } else {
            handleIncomingIntent(getIntent());
        }
    }

    private void handleStravaRoute() {
        if (TemporaryDataHolder.getInstance().hasRoute()) {
            loadedRoute = TemporaryDataHolder.getInstance().getRoute();
            String routeName = TemporaryDataHolder.getInstance().getRouteName();
            TemporaryDataHolder.getInstance().clear();

            if (loadedRoute != null && !loadedRoute.getPoints().isEmpty()) {
                updateFileInfoForStravaRoute(routeName, loadedRoute);
                analyzeButton.setEnabled(true);
                Toast.makeText(this, "Strava route loaded successfully", Toast.LENGTH_SHORT).show();
                fileInfoText.postDelayed(this::analyzeRoute, 1000);
            } else {
                Toast.makeText(this, "Failed to load Strava route", Toast.LENGTH_LONG).show();
            }
        } else {
            Toast.makeText(this, "No Strava route data available", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void updateFileInfoForStravaRoute(String routeName, GpxParser.GpxRoute route) {
        double distance = GpxParser.calculateRouteDistance(route.getPoints()) / 1000.0;
        boolean hasElevation = GpxParser.hasElevationData(route.getPoints());

        StringBuilder info = new StringBuilder();
        info.append("Strava Route\n");
        if (routeName != null && !routeName.trim().isEmpty()) {
            info.append("Route: ").append(routeName).append("\n");
        }
        info.append(String.format("Points: %d\n", route.getPoints().size()));
        info.append(String.format("Distance: %.2f km\n", distance));
        info.append("Elevation data: ").append(hasElevation ? "Available" : "Not available").append("\n");
        info.append("Source: Strava");

        fileInfoText.setText(info.toString());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void initializeUI() {
        selectFileButton = findViewById(R.id.selectFileButton);
        analyzeButton = findViewById(R.id.analyzeButton);
        backButton = findViewById(R.id.backButton);
        fileInfoText = findViewById(R.id.fileInfoText);
        progressBar = findViewById(R.id.progressBar);
        progressText = findViewById(R.id.progressText);
        bikeTypeSpinner = findViewById(R.id.bikeTypeSpinner);

        Button stravaButton = findViewById(R.id.stravaButton);

        analyzeButton.setEnabled(false);
        progressBar.setVisibility(ProgressBar.GONE);
        progressText.setVisibility(TextView.GONE);

        if (stravaButton != null) {
            stravaButton.setOnClickListener(v -> openStravaIntegration());
        }
    }

    private void openStravaIntegration() {
        Intent intent = new Intent(this, StravaIntegrationActivity.class);
        startActivity(intent);
    }

    private void setupEventHandlers() {
        selectFileButton.setOnClickListener(v -> openFilePicker());
        analyzeButton.setOnClickListener(v -> analyzeRoute());
        backButton.setOnClickListener(v -> finish());
    }

    private void setupBikeTypeSpinner() {
        ArrayAdapter<BikeType> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, BikeType.values());
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        bikeTypeSpinner.setAdapter(adapter);

        BikeType current = bikeTypeManager.getCurrentBikeType();
        int pos = adapter.getPosition(current);
        if (pos >= 0) bikeTypeSpinner.setSelection(pos);

        bikeTypeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            boolean first = true;
            @Override
            public void onItemSelected(AdapterView<?> parent, android.view.View view, int position, long id) {
                if (first) { first = false; return; }
                BikeType selected = (BikeType) parent.getItemAtPosition(position);
                bikeTypeManager.setBikeType(selected);
                Toast.makeText(GpxAnalyzerActivity.this,
                        "Selected bike type: " + selected.getDisplayName(), Toast.LENGTH_SHORT).show();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) {
            Log.d(TAG, "No intent received");
            return;
        }

        String action = intent.getAction();
        String type = intent.getType();

        Log.d(TAG, "Handling intent - Action: " + action + ", Type: " + type);

        if (intent.getExtras() != null) {
            Log.d(TAG, "Intent extras: " + intent.getExtras().toString());
        }

        Uri fileUri = null;

        if (Intent.ACTION_SEND.equals(action)) {
            Log.d(TAG, "Processing ACTION_SEND intent");
            fileUri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (fileUri == null) {
                fileUri = intent.getData();
                Log.d(TAG, "Got URI from intent.getData(): " + fileUri);
            }
        } else if (Intent.ACTION_VIEW.equals(action)) {
            Log.d(TAG, "Processing ACTION_VIEW intent");
            fileUri = intent.getData();
        }

        if (fileUri != null) {
            Log.d(TAG, "Processing file URI: " + fileUri);
            Toast.makeText(this, "Processing shared GPX file...", Toast.LENGTH_SHORT).show();

            if (loadGpxFile(fileUri)) {
                if (loadedRoute != null && !loadedRoute.getPoints().isEmpty()) {
                    Toast.makeText(this, "GPX file loaded successfully - starting analysis...", Toast.LENGTH_SHORT).show();
                    fileInfoText.postDelayed(this::analyzeRoute, 500);
                } else {
                    Toast.makeText(this, "GPX file loaded but no route data found", Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(this, "Failed to load GPX file from shared source", Toast.LENGTH_LONG).show();
            }
        } else {
            Log.w(TAG, "No file URI found in intent");
            if (Intent.ACTION_SEND.equals(action) || Intent.ACTION_VIEW.equals(action)) {
                Toast.makeText(this, "No file data received. Please try sharing the GPX file again.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        String[] mimeTypes = {
                "application/gpx+xml",
                "text/xml",
                "application/xml",
                "application/octet-stream",
                "text/plain",
                "*/*"
        };
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        intent.putExtra(Intent.EXTRA_TITLE, "Select GPX File");
        startActivityForResult(intent, PICK_GPX_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_GPX_FILE && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                loadGpxFile(uri);
            }
        }
    }

    private boolean loadGpxFile(Uri uri) {
        try {
            Log.d(TAG, "Attempting to load GPX file from URI: " + uri);

            InputStream inputStream = getContentResolver().openInputStream(uri);
            if (inputStream == null) {
                Log.e(TAG, "Cannot open input stream for URI: " + uri);
                Toast.makeText(this, "Cannot open file - permission denied", Toast.LENGTH_SHORT).show();
                return false;
            }

            loadedRoute = GpxParser.parseGpxFile(inputStream);
            inputStream.close();

            if (loadedRoute == null || loadedRoute.getPoints().isEmpty()) {
                Log.w(TAG, "No route points found in GPX file");
                Toast.makeText(this, "No route points found in GPX file", Toast.LENGTH_LONG).show();
                return false;
            }

            double distance = GpxParser.calculateRouteDistance(loadedRoute.getPoints()) / 1000.0;
            boolean hasElevation = GpxParser.hasElevationData(loadedRoute.getPoints());

            String fileName = getFileName(uri);
            String routeName = loadedRoute.getName();

            Log.d(TAG, String.format("GPX loaded - File: %s, Points: %d, Distance: %.2f km",
                    fileName, loadedRoute.getPoints().size(), distance));

            StringBuilder info = new StringBuilder();
            info.append("File: ").append(fileName).append("\n");
            if (routeName != null && !routeName.trim().isEmpty()) {
                info.append("Route: ").append(routeName).append("\n");
            }
            info.append(String.format("Points: %d\n", loadedRoute.getPoints().size()));
            info.append(String.format("Distance: %.2f km\n", distance));
            info.append("Elevation data: ").append(hasElevation ? "Available" : "Not available").append("\n");

            String scheme = uri.getScheme();
            String authority = uri.getAuthority();
            if ("content".equals(scheme) && authority != null) {
                if (authority.contains("strava")) {
                    info.append("Source: Strava");
                } else if (authority.contains("garmin")) {
                    info.append("Source: Garmin Connect");
                } else if (authority.contains("wahoo")) {
                    info.append("Source: Wahoo");
                } else if (authority.contains("media")) {
                    info.append("Source: Device storage");
                } else {
                    info.append("Source: ").append(authority);
                }
            } else {
                info.append("Source: File system");
            }

            fileInfoText.setText(info.toString());
            analyzeButton.setEnabled(true);

            Log.d(TAG, "GPX file loaded successfully");
            return true;

        } catch (Exception e) {
            Log.e(TAG, "Error loading GPX file from URI: " + uri, e);
            Toast.makeText(this, "Error loading GPX file: " + e.getMessage(), Toast.LENGTH_LONG).show();

            fileInfoText.setText("Error loading GPX file: " + e.getMessage());
            analyzeButton.setEnabled(false);
            loadedRoute = null;
            return false;
        }
    }

    private String getFileName(Uri uri) {
        String fileName = "Unknown file";

        try {
            Cursor cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameIndex != -1 && cursor.getString(nameIndex) != null) {
                    fileName = cursor.getString(nameIndex);
                }
                cursor.close();
            }

            if ("Unknown file".equals(fileName)) {
                String path = uri.getPath();
                if (path != null) {
                    int lastSlash = path.lastIndexOf('/');
                    if (lastSlash != -1 && lastSlash < path.length() - 1) {
                        fileName = path.substring(lastSlash + 1);
                    }
                }
            }

            if ("Unknown file".equals(fileName)) {
                String lastSegment = uri.getLastPathSegment();
                if (lastSegment != null) {
                    fileName = lastSegment;
                }
            }

            if ("Unknown file".equals(fileName)) {
                fileName = "shared_route.gpx";
            }

        } catch (Exception e) {
            Log.e(TAG, "Error getting filename", e);
            fileName = "shared_route.gpx";
        }

        if (!fileName.toLowerCase().endsWith(".gpx")) {
            fileName += ".gpx";
        }

        return fileName;
    }

    private void analyzeRoute() {
        if (loadedRoute == null || loadedRoute.getPoints().isEmpty()) {
            Toast.makeText(this, "No route loaded", Toast.LENGTH_SHORT).show();
            return;
        }

        analyzeButton.setEnabled(false);
        selectFileButton.setEnabled(false);
        progressBar.setVisibility(ProgressBar.VISIBLE);
        progressText.setVisibility(TextView.VISIBLE);
        progressText.setText("Starting analysis...");

        BikeType currentBikeType = bikeTypeManager.getCurrentBikeType();

        boolean hasElevation = GpxParser.hasElevationData(loadedRoute.getPoints());

        if (!hasElevation) {
            progressText.setText("Fetching offline elevation data...");

            fetchOfflineElevationForRoute(loadedRoute.getPoints(), new ElevationFetchCallback() {
                @Override
                public void onSuccess(List<GeoPoint> routeWithElevation) {
                    GpxParser.GpxRoute updatedRoute = new GpxParser.GpxRoute();
                    updatedRoute.setName(loadedRoute.getName());
                    updatedRoute.setPoints(routeWithElevation);
                    loadedRoute = updatedRoute;

                    proceedWithAnalysis(currentBikeType);
                }

                @Override
                public void onError(String error) {
                    Log.w(TAG, "Elevation fetch failed: " + error);
                    Toast.makeText(GpxAnalyzerActivity.this,
                            "Could not fetch elevation data. Continuing without it.",
                            Toast.LENGTH_LONG).show();

                    proceedWithAnalysis(currentBikeType);
                }
            });
        } else {
            proceedWithAnalysis(currentBikeType);
        }
    }

    private interface ElevationFetchCallback {
        void onSuccess(List<GeoPoint> routeWithElevation);
        void onError(String error);
    }

    private void fetchOfflineElevationForRoute(List<GeoPoint> route, ElevationFetchCallback callback) {
        new Thread(() -> {
            try {
                OfflineElevationService elevService = new OfflineElevationService(this);
                List<GeoPoint> routeWithElevation = new ArrayList<>();

                Log.d(TAG, "Fetching offline elevation for " + route.size() + " points");

                for (int i = 0; i < route.size(); i++) {
                    GeoPoint point = route.get(i);
                    double elevation = elevService.getElevation(point);

                    GeoPoint updatedPoint = new GeoPoint(point.getLatitude(), point.getLongitude());
                    updatedPoint.setAltitude(elevation);
                    routeWithElevation.add(updatedPoint);

                    if (i % 50 == 0) {
                        final int progress = i;
                        runOnUiThread(() -> {
                            progressText.setText(String.format("Fetching elevation: %d/%d points",
                                    progress, route.size()));
                        });
                    }
                }

                List<Double> distances = new ArrayList<>();
                double cumulative = 0.0;
                distances.add(0.0);
                for (int i = 1; i < routeWithElevation.size(); i++) {
                    cumulative += routeWithElevation.get(i-1).distanceToAsDouble(routeWithElevation.get(i));
                    distances.add(cumulative);
                }

                List<Double> rawElevations = new ArrayList<>();
                for (GeoPoint p : routeWithElevation) {
                    rawElevations.add(p.getAltitude());
                }

                List<Double> cleanedElevations = ElevationCleanerAdvanced.clean(rawElevations, distances);

                for (int i = 0; i < routeWithElevation.size() && i < cleanedElevations.size(); i++) {
                    routeWithElevation.get(i).setAltitude(cleanedElevations.get(i));
                }

                Log.d(TAG, "✅ Elevation data fetched and cleaned successfully");

                runOnUiThread(() -> callback.onSuccess(routeWithElevation));

            } catch (Exception e) {
                Log.e(TAG, "Error fetching offline elevation", e);
                runOnUiThread(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    private void proceedWithAnalysis(BikeType currentBikeType) {
        progressText.setText("Analyzing route for " + currentBikeType.getDisplayName() + "...");

        MemoryOptimizedGpxEvaluator.analyzeGpxRouteOptimized(
                loadedRoute.getPoints(),
                bikeTypeManager,
                new MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysisCallback() {
                    @Override
                    public void onAnalysisComplete(MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
                        runOnUiThread(() -> {
                            hideProgressUI();

                            Log.d(TAG, String.format("Analysis complete: %.1f%% green, %.1f%% yellow, %.1f%% red, %.1f%% unknown",
                                    analysis.greenPercentage, analysis.yellowPercentage,
                                    analysis.redPercentage, analysis.unknownPercentage));

                            showEnhancedAnalysisResults(analysis);
                        });
                    }

                    @Override
                    public void onAnalysisError(String error) {
                        runOnUiThread(() -> {
                            hideProgressUI();
                            Log.e(TAG, "Analysis failed: " + error);
                            Toast.makeText(GpxAnalyzerActivity.this,
                                    "Analysis failed: " + error, Toast.LENGTH_LONG).show();
                        });
                    }

                    @Override
                    public void onProgress(int progress, String message) {
                        runOnUiThread(() -> {
                            progressBar.setProgress(progress);
                            progressText.setText(message);
                        });
                    }
                });
    }

    /**
     * FIXED: Launch GpxAnalysisActivity with analysis data
     */
    private void showEnhancedAnalysisResults(MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        Intent intent = new Intent(this, GpxAnalysisActivity.class);
        intent.putExtra(GpxAnalysisActivity.EXTRA_ANALYSIS, analysis);
        startActivity(intent);
    }

    private void hideProgressUI() {
        analyzeButton.setEnabled(true);
        selectFileButton.setEnabled(true);
        progressBar.setVisibility(ProgressBar.GONE);
        progressText.setVisibility(TextView.GONE);
    }
}