package be.kuleuven.gt.grvlfinder.main;

import android.app.Activity;
import android.app.Dialog;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.streetview.MapillaryIntegrationManager;
import be.kuleuven.gt.grvlfinder.streetview.overlay.SimpleCoverageOverlay;

/**
 * Handles street view functionality with coverage overlay
 * FIXED: Proper image selection based on tap location
 */
public class StreetViewDelegate {

    private final Activity activity;
    private final MapView map;
    private final MapillaryIntegrationManager streetViewManager;
    private final SimpleCoverageOverlay coverageOverlay;
    private final UIManager uiManager;

    private boolean isStreetViewModeActive = false;
    private boolean isStreetViewSequenceMode = true; // Default to sequence mode

    private ModeChangeListener modeChangeListener;

    public interface ModeChangeListener {
        void onStreetViewModeChanged(boolean active);
        void onSequenceModeChanged(boolean isSequence);
    }

    public StreetViewDelegate(Activity activity, MapView map, UIManager uiManager) {
        this.activity = activity;
        this.map = map;
        this.uiManager = uiManager;
        this.streetViewManager = new MapillaryIntegrationManager(activity, map);
        this.coverageOverlay = new SimpleCoverageOverlay();

        map.getOverlays().add(0, coverageOverlay);
        setupCoverageAutoRefresh();
    }

    public void setModeChangeListener(ModeChangeListener listener) {
        this.modeChangeListener = listener;
    }

    public void toggleStreetViewMode() {
        if (isStreetViewModeActive) {
            exitStreetViewMode();
        } else {
            enterStreetViewMode();
        }
    }

    private void enterStreetViewMode() {
        isStreetViewModeActive = true;
        coverageOverlay.setVisible(true);

        // Update UI
        uiManager.setStreetViewButtonHighlighted(true);
        uiManager.showStreetViewModeButtons(true);
        uiManager.setStreetViewSequenceMode(isStreetViewSequenceMode);

        if (modeChangeListener != null) {
            modeChangeListener.onStreetViewModeChanged(true);
        }

        Toast.makeText(activity, "🎬 Street View Mode Active", Toast.LENGTH_LONG).show();

        coverageOverlay.updateCoverage(map, new SimpleCoverageOverlay.CoverageUpdateCallback() {
            @Override
            public void onSuccess(int imageCount) {
                activity.runOnUiThread(() -> {
                    if (imageCount > 0) {
                        Toast.makeText(activity,
                                "✓ " + imageCount + " street view images available (green dots)",
                                Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(activity,
                                "No street view coverage in this area",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onError(String error) {
                activity.runOnUiThread(() -> {
                    Toast.makeText(activity,
                            "Could not load street view coverage",
                            Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void exitStreetViewMode() {
        isStreetViewModeActive = false;
        coverageOverlay.setVisible(false);
        coverageOverlay.clearCoverage();
        map.invalidate();

        // Update UI
        uiManager.setStreetViewButtonHighlighted(false);
        uiManager.showStreetViewModeButtons(false);

        if (modeChangeListener != null) {
            modeChangeListener.onStreetViewModeChanged(false);
        }

        Toast.makeText(activity, "Street View mode disabled", Toast.LENGTH_SHORT).show();
    }

    public void selectSequenceMode() {
        isStreetViewSequenceMode = true;
        uiManager.setStreetViewSequenceMode(true);

        if (modeChangeListener != null) {
            modeChangeListener.onSequenceModeChanged(true);
        }

        Toast.makeText(activity, "🎬 Sequence Mode: Tap any road to play full sequence",
                Toast.LENGTH_LONG).show();
    }

    public void selectSingleImageMode() {
        isStreetViewSequenceMode = false;
        uiManager.setStreetViewSequenceMode(false);

        if (modeChangeListener != null) {
            modeChangeListener.onSequenceModeChanged(false);
        }

        Toast.makeText(activity, "📷 Single Image Mode: Tap road to view nearest image",
                Toast.LENGTH_LONG).show();
    }

    // FIXED: Use the MapillaryIntegrationManager for sequences (it already works correctly)
    public void showStreetViewForRoad(List<GeoPoint> roadPoints) {
        if (streetViewManager != null && roadPoints != null && !roadPoints.isEmpty()) {
            // This uses the original working implementation
            streetViewManager.showStreetViewForRoad(roadPoints);
        } else {
            Toast.makeText(activity, "No road data available", Toast.LENGTH_SHORT).show();
        }
    }

    // FIXED: Find nearest image to the ACTUAL tapped location
    public void showSingleStreetViewImage(GeoPoint location) {
        Dialog loadingDialog = createStreetViewLoadingDialog("Finding Nearest Image");
        loadingDialog.show();

        be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository repository =
                new be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository();

        // Search with the EXACT location provided (not midpoint)
        repository.findNearestImage(location,
                new be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository.ImageCallback() {
                    @Override
                    public void onImageFound(be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage image) {
                        new Handler(Looper.getMainLooper()).post(() -> {
                            loadingDialog.dismiss();
                            showSingleImageViewer(image);
                        });
                    }

                    @Override
                    public void onNoImageFound() {
                        new Handler(Looper.getMainLooper()).post(() -> {
                            loadingDialog.dismiss();
                            showNoStreetViewDialog(location);
                        });
                    }

                    @Override
                    public void onError(String error) {
                        new Handler(Looper.getMainLooper()).post(() -> {
                            loadingDialog.dismiss();
                            Toast.makeText(activity, "Error: " + error, Toast.LENGTH_SHORT).show();
                        });
                    }
                });
    }

    private void showSingleImageViewer(be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage image) {
        List<be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage> singleImageList = new ArrayList<>();
        singleImageList.add(image);
        be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence sequence =
                new be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence(singleImageList);

        be.kuleuven.gt.grvlfinder.streetview.ui.StreetViewViewer viewer =
                new be.kuleuven.gt.grvlfinder.streetview.ui.StreetViewViewer(activity, sequence);
        viewer.show();
    }

    private Dialog createStreetViewLoadingDialog(String message) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(32), dpToPx(32), dpToPx(32), dpToPx(32));
        container.setGravity(android.view.Gravity.CENTER);

        TextView icon = new TextView(activity);
        icon.setText("📸");
        icon.setTextSize(56f);
        icon.setGravity(android.view.Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(activity);
        title.setText(message);
        title.setTextSize(20f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(16), 0, 0);
        container.addView(title);

        ProgressBar progress = new ProgressBar(activity);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progressParams.setMargins(0, dpToPx(24), 0, 0);
        container.addView(progress, progressParams);

        dialog.setContentView(container);
        dialog.setCancelable(true);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        return dialog;
    }

    private void showNoStreetViewDialog(GeoPoint location) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(android.graphics.Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(32), dpToPx(32), dpToPx(32), dpToPx(32));

        TextView icon = new TextView(activity);
        icon.setText("🔍");
        icon.setTextSize(56f);
        icon.setGravity(android.view.Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(activity);
        title.setText("No Street View Found");
        title.setTextSize(20f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(android.graphics.Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(16), 0, 0);
        container.addView(title);

        TextView message = new TextView(activity);
        message.setText("No Mapillary images found within 50m.\n\nYou can browse the area on Mapillary's website.");
        message.setTextSize(14f);
        message.setTextColor(android.graphics.Color.parseColor("#666666"));
        message.setGravity(android.view.Gravity.CENTER);
        message.setPadding(0, dpToPx(12), 0, dpToPx(24));
        container.addView(message);

        Button closeButton = DialogBuilder.createModernButton(activity, "Close", false);
        closeButton.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeButton);

        dialog.setContentView(container);

        Window dialogWindow = dialog.getWindow();
        if (dialogWindow != null) {
            dialogWindow.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialogWindow.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private void setupCoverageAutoRefresh() {
        map.addMapListener(new org.osmdroid.events.MapListener() {
            private long lastUpdateTime = 0;
            private static final long UPDATE_DELAY_MS = 1500;

            @Override
            public boolean onScroll(org.osmdroid.events.ScrollEvent event) {
                if (isStreetViewModeActive && coverageOverlay.isVisible()) {
                    scheduleUpdate();
                }
                return false;
            }

            @Override
            public boolean onZoom(org.osmdroid.events.ZoomEvent event) {
                if (isStreetViewModeActive && coverageOverlay.isVisible()) {
                    scheduleUpdate();
                }
                return false;
            }

            private void scheduleUpdate() {
                long now = System.currentTimeMillis();
                if (now - lastUpdateTime > UPDATE_DELAY_MS) {
                    lastUpdateTime = now;
                    new android.os.Handler().postDelayed(() -> {
                        if (isStreetViewModeActive && coverageOverlay != null) {
                            coverageOverlay.updateCoverage(map, null);
                        }
                    }, 500);
                }
            }
        });
    }

    public void cleanup() {
        if (streetViewManager != null) {
            streetViewManager.cleanup();
        }
        if (isStreetViewModeActive) {
            exitStreetViewMode();
        }
        if (coverageOverlay != null) {
            coverageOverlay.clearCoverage();
        }
    }

    public boolean isStreetViewModeActive() {
        return isStreetViewModeActive;
    }

    public boolean isSequenceMode() {
        return isStreetViewSequenceMode;
    }

    // FIXED: Helper to find closest point on road for better tap accuracy
    public GeoPoint findClosestPointOnRoad(List<GeoPoint> roadPoints, GeoPoint clickLocation) {
        if (roadPoints == null || roadPoints.isEmpty()) return null;

        GeoPoint closest = roadPoints.get(0);
        double minDistance = clickLocation.distanceToAsDouble(closest);

        for (GeoPoint point : roadPoints) {
            double distance = clickLocation.distanceToAsDouble(point);
            if (distance < minDistance) {
                minDistance = distance;
                closest = point;
            }
        }

        return closest;
    }

    private int dpToPx(int dp) {
        float density = activity.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}