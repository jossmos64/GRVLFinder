package be.kuleuven.gt.grvlfinder.main;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.data_utils.GpxExporter;
import be.kuleuven.gt.grvlfinder.elevation.GpxElevationHelper;
import be.kuleuven.gt.grvlfinder.routing.RouteManager;

/**
 * Handles route drawing and GPX export
 */
public class DrawingModeDelegate {

    private final Activity activity;
    private final RouteManager routeManager;
    private final DataManager dataManager;

    private boolean isDrawingRoute = false;
    private boolean isSavingFavorite = false;

    private ModeChangedListener modeChangedListener;
    private LinearLayout bottomButtonContainer;

    public DrawingModeDelegate(Activity activity, RouteManager routeManager,
                               DataManager dataManager) {
        this.activity = activity;
        this.routeManager = routeManager;
        this.dataManager = dataManager;

        bottomButtonContainer = activity.findViewById(R.id.bottomButtonContainer);
    }

    public void toggleDrawExploreMode() {
        if (isSavingFavorite) {
            Toast.makeText(activity,
                    "Finish or cancel favorite segment first",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (!dataManager.hasLoadedRoads() && !isDrawingRoute) {
            Toast.makeText(activity,
                    "Please use 'Find Gravel' first to load roads in this area",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (!isDrawingRoute) {
            enterDrawingMode();
        } else {
            exitDrawingMode();
        }
    }

    private void enterDrawingMode() {
        isDrawingRoute = true;

        if (bottomButtonContainer != null) {
            bottomButtonContainer.setVisibility(View.VISIBLE);
        }

        if (modeChangedListener != null) {
            modeChangedListener.onModeChanged(true);
        }

        Toast.makeText(activity,
                "Route drawing activated - tap anywhere to draw",
                Toast.LENGTH_SHORT).show();
    }

    private void exitDrawingMode() {
        isDrawingRoute = false;
        routeManager.clearRoute();

        if (bottomButtonContainer != null) {
            bottomButtonContainer.setVisibility(View.GONE);
        }

        if (modeChangedListener != null) {
            modeChangedListener.onModeChanged(false);
        }

        Toast.makeText(activity,
                "Explore mode activated",
                Toast.LENGTH_SHORT).show();
    }

    public void handleExportGpx() {
        if (!routeManager.hasRoute()) {
            Toast.makeText(activity, "No route drawn", Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = activity.getLayoutInflater()
                .inflate(R.layout.dialog_route_name, null);
        EditText input = dialogView.findViewById(R.id.routeNameInput);
        Button cancelBtn = dialogView.findViewById(R.id.cancelButton);
        Button saveBtn = dialogView.findViewById(R.id.saveButton);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(dialogView)
                .create();

        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        saveBtn.setOnClickListener(v -> {
            String routeName = input.getText().toString().trim();
            if (routeName.isEmpty()) {
                routeName = "route";
            }
            String filename = routeName.replaceAll("[^a-zA-Z0-9_\\-]", "_") + ".gpx";

            exportRoute(filename);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void exportRoute(String filename) {
        ProgressBar progressBar = activity.findViewById(R.id.progressBar);
        progressBar.setVisibility(View.VISIBLE);

        List<GeoPoint> route = routeManager.getDrawnRoute();

        // Check if route already has elevation data
        boolean hasElevation = route.stream()
                .anyMatch(point -> point.getAltitude() != 0.0);

        if (hasElevation) {
            exportWithElevation(route, filename, progressBar);
        } else {
            addElevationAndExport(route, filename, progressBar);
        }
    }

    private void exportWithElevation(List<GeoPoint> route, String filename,
                                     ProgressBar progressBar) {
        Toast.makeText(activity,
                "Exporting route with elevation data...",
                Toast.LENGTH_SHORT).show();

        GpxExporter.exportRouteWithElevation(activity, route, filename,
                new GpxExporter.ExportCallback() {
                    @Override
                    public void onSuccess(String message) {
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(activity, error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void addElevationAndExport(List<GeoPoint> route, String filename,
                                       ProgressBar progressBar) {
        Toast.makeText(activity,
                "Adding elevation data to route...",
                Toast.LENGTH_SHORT).show();

        GpxElevationHelper.addElevationToRoute(activity, route,
                new GpxElevationHelper.ElevationCallback() {
                    @Override
                    public void onElevationAdded(List<GeoPoint> routeWithElevation) {
                        exportWithElevation(routeWithElevation, filename, progressBar);
                    }

                    @Override
                    public void onError(String error) {
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(activity,
                                "Could not fetch elevation data. Exporting without elevation.",
                                Toast.LENGTH_LONG).show();

                        exportWithElevation(route, filename, progressBar);
                    }
                });
    }

    public void startDrawingFavoriteSegment() {
        if (!dataManager.hasLoadedRoads()) {
            Toast.makeText(activity,
                    "Please use 'Find Gravel' first to load roads in this area",
                    Toast.LENGTH_LONG).show();
            return;
        }

        routeManager.clearRoute();
        isSavingFavorite = true;
        isDrawingRoute = true;

        if (bottomButtonContainer != null) {
            bottomButtonContainer.setVisibility(View.VISIBLE);
        }

        Toast.makeText(activity,
                "Draw your favorite segment - tap anywhere on the map",
                Toast.LENGTH_LONG).show();
    }

    public void exitFavoriteDrawingMode() {
        isSavingFavorite = false;
        isDrawingRoute = false;
        routeManager.clearRoute();

        if (bottomButtonContainer != null) {
            bottomButtonContainer.setVisibility(View.GONE);
        }
    }

    private double calculateRouteDistance(List<GeoPoint> route) {
        double distance = 0;
        for (int i = 1; i < route.size(); i++) {
            distance += route.get(i-1).distanceToAsDouble(route.get(i));
        }
        return distance;
    }

    public boolean isDrawingRoute() {
        return isDrawingRoute;
    }

    public boolean isSavingFavorite() {
        return isSavingFavorite;
    }

    public void setOnModeChangedListener(ModeChangedListener listener) {
        this.modeChangedListener = listener;
    }

    public interface ModeChangedListener {
        void onModeChanged(boolean isDrawing);
    }
}