package be.kuleuven.gt.grvlfinder.maps;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;
import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.offline_maps.OfflineDataManager;

/**
 * Shows visual indicator when app is in offline mode
 */
public class OfflineModeIndicator {
    private final Activity activity;
    private final TextView indicator;
    private final OfflineDataManager offlineDataManager;

    public OfflineModeIndicator(Activity activity, OfflineDataManager offlineDataManager) {
        this.activity = activity;
        this.offlineDataManager = offlineDataManager;
        this.indicator = activity.findViewById(R.id.offlineModeIndicator);
    }

    /**
     * Update indicator based on current status
     */
    public void update() {
        if (indicator == null) {
            return;
        }

        OfflineDataManager.OfflineDataStatus status = offlineDataManager.getStatus();

        if (status.isFullyOffline()) {
            // Both road data and map tiles are offline
            indicator.setText("📡 FULLY OFFLINE");
            indicator.setVisibility(View.VISIBLE);
            indicator.setBackgroundColor(0xCC4CAF50); // Green
        } else if (status.offlineRoadDataEnabled && status.roadDataRegionsCount > 0) {
            // Only road data is offline
            indicator.setText("📊 OFFLINE ROADS");
            indicator.setVisibility(View.VISIBLE);
            indicator.setBackgroundColor(0xCCFF9800); // Orange
        } else if (status.offlineModeEnabled) {
            // Offline mode enabled but no data
            indicator.setText("⚠️ NO OFFLINE DATA");
            indicator.setVisibility(View.VISIBLE);
            indicator.setBackgroundColor(0xCCF44336); // Red
        } else {
            // Online mode
            indicator.setVisibility(View.GONE);
        }
    }

    /**
     * Show temporarily with custom message
     */
    public void showMessage(String message, int durationMs) {
        if (indicator == null) {
            return;
        }

        indicator.setText(message);
        indicator.setVisibility(View.VISIBLE);

        // Auto-hide after duration
        indicator.postDelayed(() -> update(), durationMs);
    }

    /**
     * Force hide
     */
    public void hide() {
        if (indicator != null) {
            indicator.setVisibility(View.GONE);
        }
    }
}