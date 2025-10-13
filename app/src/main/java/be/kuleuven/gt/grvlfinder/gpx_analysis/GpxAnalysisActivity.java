package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.osmdroid.views.MapView;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.R;

public class GpxAnalysisActivity extends AppCompatActivity {

    private LinearLayout mainContainer;
    private LinearLayout metricsCardContainer;
    private LinearLayout qualityCardContainer;
    private LinearLayout mapCardContainer;
    private LinearLayout elevationCardContainer;
    private LinearLayout segmentDetailsContainer;
    private LinearLayout assessmentCardContainer;
    private LinearLayout actionButtonsContainer;
    private TextView subtitleText;

    private MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis;
    private List<MapView> mapViews = new ArrayList<>();

    public static final String EXTRA_ANALYSIS = "analysis";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Initialize osmdroid configuration
        org.osmdroid.config.Configuration.getInstance().load(
                this,
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
        );

        setContentView(R.layout.activity_gpx_analysis);

        bindViews();
        loadAnalysisData();
        buildUI();
    }

    private void bindViews() {
        mainContainer = findViewById(R.id.mainContainer);
        metricsCardContainer = findViewById(R.id.metricsCardContainer);
        qualityCardContainer = findViewById(R.id.qualityCardContainer);
        mapCardContainer = findViewById(R.id.mapCardContainer);
        elevationCardContainer = findViewById(R.id.elevationCardContainer);
        segmentDetailsContainer = findViewById(R.id.segmentDetailsContainer);
        assessmentCardContainer = findViewById(R.id.assessmentCardContainer);
        actionButtonsContainer = findViewById(R.id.actionButtonsContainer);
        subtitleText = findViewById(R.id.subtitleText);
    }

    private void loadAnalysisData() {
        // Get analysis data from intent
        Intent intent = getIntent();
        if (intent.hasExtra(EXTRA_ANALYSIS)) {
            analysis = (MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis)
                    intent.getSerializableExtra(EXTRA_ANALYSIS);
        }

        if (analysis == null) {
            // No data, finish activity
            finish();
            return;
        }
    }

    private void buildUI() {
        // Set subtitle
        subtitleText.setText("Optimized for " + analysis.analyzedForBikeType.getDisplayName());

        // Build metrics card
        GpxAnalysisCardBuilder.buildMetricsCard(this, metricsCardContainer, analysis);

        // Build quality breakdown card
        GpxAnalysisCardBuilder.buildQualityBreakdownCard(this, qualityCardContainer, analysis);

        // Build route map card
        MapView routeMapView = GpxAnalysisCardBuilder.buildRouteMapCard(
                this, mapCardContainer, analysis);
        if (routeMapView != null) {
            mapViews.add(routeMapView);
        }

        // Build elevation card if available
        if (analysis.hasElevationData) {
            elevationCardContainer.setVisibility(View.VISIBLE);
            MapView elevationMapView = GpxAnalysisCardBuilder.buildElevationCard(
                    this, elevationCardContainer, analysis);
            if (elevationMapView != null) {
                mapViews.add(elevationMapView);
            }
        }

        // Build segment details section
        List<MapView> segmentMaps = GpxAnalysisSegmentBuilder.buildSegmentDetailsSection(
                this, segmentDetailsContainer, analysis);
        mapViews.addAll(segmentMaps);

        // Build assessment card
        GpxAnalysisCardBuilder.buildAssessmentCard(this, assessmentCardContainer, analysis);

        // Build action buttons
        GpxAnalysisActionBuilder.buildActionButtons(
                this, actionButtonsContainer, analysis, mapViews);
    }

    @Override
    protected void onResume() {
        super.onResume();
        for (MapView mapView : mapViews) {
            mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        for (MapView mapView : mapViews) {
            mapView.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        for (MapView mapView : mapViews) {
            mapView.onDetach();
        }
        mapViews.clear();
    }
}