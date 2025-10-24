package be.kuleuven.gt.grvlfinder.main;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ProgressBar;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PremiumElevationGraphView;
import be.kuleuven.gt.grvlfinder.routing.RouteManager;

/**
 * Handles elevation graph display and interactions
 */
public class ElevationDelegate {

    private final Activity activity;
    private final RouteManager routeManager;

    private PremiumElevationGraphView elevationGraphView;
    private FrameLayout elevationGraphContainer;
    private View elevationFoldButton;
    private View elevationCollapsedBar;
    private View elevationUnfoldButton;
    private ProgressBar elevationGraphProgress;

    public ElevationDelegate(Activity activity, RouteManager routeManager) {
        this.activity = activity;
        this.routeManager = routeManager;
        bindUI();
    }

    private void bindUI() {
        elevationGraphView = activity.findViewById(R.id.elevationGraphView);
        elevationGraphContainer = activity.findViewById(R.id.elevationGraphContainer);
        elevationFoldButton = activity.findViewById(R.id.elevationFoldButton);
        elevationCollapsedBar = activity.findViewById(R.id.elevationCollapsedBar);
        elevationUnfoldButton = activity.findViewById(R.id.elevationUnfoldButton);
        elevationGraphProgress = activity.findViewById(R.id.elevationGraphProgress);

        if (elevationFoldButton != null) {
            elevationFoldButton.setOnClickListener(v -> foldElevationGraph());
        }
        if (elevationCollapsedBar != null && elevationUnfoldButton != null) {
            elevationCollapsedBar.setOnClickListener(v -> unfoldElevationGraph());
            elevationUnfoldButton.setOnClickListener(v -> unfoldElevationGraph());
        }

        // Connect elevation graph to route manager
        if (routeManager != null && elevationGraphView != null) {
            routeManager.setElevationGraphView(elevationGraphView);
        }
    }

    public void showElevationGraph() {
        if (elevationGraphContainer != null) {
            elevationGraphContainer.setVisibility(View.VISIBLE);

            // Animate in
            elevationGraphContainer.setAlpha(0f);
            elevationGraphContainer.animate()
                    .alpha(1f)
                    .setDuration(300)
                    .start();
        }
        if (elevationCollapsedBar != null) {
            elevationCollapsedBar.setVisibility(View.GONE);
        }
    }

    public void hideElevationGraph() {
        if (elevationGraphContainer != null) {
            elevationGraphContainer.animate()
                    .alpha(0f)
                    .setDuration(200)
                    .withEndAction(() -> elevationGraphContainer.setVisibility(View.GONE))
                    .start();
        }
        if (elevationCollapsedBar != null) {
            elevationCollapsedBar.setVisibility(View.VISIBLE);
        }
    }

    private void foldElevationGraph() {
        hideElevationGraph();
    }

    private void unfoldElevationGraph() {
        showElevationGraph();
    }

    public void toggleElevationGraph() {
        if (elevationGraphContainer != null) {
            if (elevationGraphContainer.getVisibility() == View.VISIBLE) {
                hideElevationGraph();
            } else {
                showElevationGraph();
            }
        }
    }

    public PremiumElevationGraphView.ElevationStats getElevationStats() {
        if (elevationGraphView != null) {
            return elevationGraphView.getStats();
        }
        return null;
    }

    public void setLoading(boolean loading) {
        if (elevationGraphProgress != null) {
            elevationGraphProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        }
    }

    public void cleanup() {
        // Cleanup if needed
    }
}