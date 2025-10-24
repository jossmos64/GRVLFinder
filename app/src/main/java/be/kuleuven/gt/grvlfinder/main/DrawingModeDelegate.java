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
import be.kuleuven.gt.grvlfinder.category.CategoryManager;
import be.kuleuven.gt.grvlfinder.category.CategorySelectionDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

/**
 * Handles route drawing and GPX export (including favorites)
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

    // ==================== FAVORITES INTEGRATION ====================

    /**
     * Start drawing mode specifically for creating a favorite segment
     */
    public void startDrawingForFavorite() {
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

        if (modeChangedListener != null) {
            modeChangedListener.onModeChanged(true);
        }

        Toast.makeText(activity,
                "🎨 Draw your favorite segment - tap anywhere on the map",
                Toast.LENGTH_LONG).show();
    }

    /**
     * Save the currently drawn route as a favorite segment
     */
    public void handleSaveCurrentRoute() {
        if (!routeManager.hasRoute()) {
            Toast.makeText(activity, "No route to save. Start drawing first!",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        List<GeoPoint> points = routeManager.getDrawnRoute();

        if (points == null || points.size() < 2) {
            Toast.makeText(activity, "Route must have at least 2 points",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // Get FavoritesDelegate from MainActivity
        if (activity instanceof MainActivity) {
            MainActivity mainActivity = (MainActivity) activity;
            FavoritesDelegate favoritesDelegate = mainActivity.getFavoritesDelegate();

            if (favoritesDelegate == null) {
                Toast.makeText(activity, "Favorites system not available",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            saveRouteAsFavorite(points, favoritesDelegate);
        }
    }

    private void saveRouteAsFavorite(List<GeoPoint> points, FavoritesDelegate favoritesDelegate) {
        CategoryManager categoryManager = favoritesDelegate.getManager().getCategoryManager();

        // Show category selection
        CategorySelectionDialog.show(activity, categoryManager,
                new CategorySelectionDialog.CategorySelectionCallback() {
                    @Override
                    public void onCategorySelected(FavoriteCategory category) {
                        promptForNameAndSave(points, category.getId(), favoritesDelegate);
                    }

                    @Override
                    public void onCreateNewCategory() {
                        FavoriteCategory defaultCategory = categoryManager.getDefaultCategory();
                        if (defaultCategory != null) {
                            promptForNameAndSave(points, defaultCategory.getId(), favoritesDelegate);
                        } else {
                            Toast.makeText(activity, "No default category available",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private void promptForNameAndSave(List<GeoPoint> points, String categoryId,
                                      FavoritesDelegate favoritesDelegate) {
        String suggestedName = favoritesDelegate.getSuggestedSegmentName(points);

        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Save Favorite Route");
        builder.setMessage("Distance: " + formatDistance(calculateRouteDistance(points)) +
                "\nPoints: " + points.size());

        final EditText input = new EditText(activity);
        input.setText(suggestedName);
        input.setHint("Enter route name");
        input.selectAll();

        // Add padding
        LinearLayout container = new LinearLayout(activity);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(50, 20, 50, 20);
        input.setLayoutParams(params);
        container.addView(input);
        builder.setView(container);

        builder.setPositiveButton("💾 Save", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                name = suggestedName;
            }

            favoritesDelegate.saveSegment(points, name, categoryId,
                    new FavoriteSegmentManager.SaveCallback() {
                        @Override
                        public void onSuccess(String message) {
                            Toast.makeText(activity, "✅ " + message, Toast.LENGTH_SHORT).show();

                            // Clear the route and exit drawing mode
                            routeManager.clearRoute();
                            exitFavoriteDrawingMode();
                        }

                        @Override
                        public void onError(String error) {
                            Toast.makeText(activity, "❌ Error: " + error, Toast.LENGTH_LONG).show();
                        }
                    });
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> {
            dialog.cancel();
        });

        builder.show();
    }

    /**
     * Exit favorite drawing mode without saving
     */
    public void exitFavoriteDrawingMode() {
        isSavingFavorite = false;
        isDrawingRoute = false;
        routeManager.clearRoute();

        if (bottomButtonContainer != null) {
            bottomButtonContainer.setVisibility(View.GONE);
        }

        if (modeChangedListener != null) {
            modeChangedListener.onModeChanged(false);
        }

        Toast.makeText(activity, "Favorite drawing cancelled", Toast.LENGTH_SHORT).show();
    }

    /**
     * Cancel drawing (used by back button)
     */
    public void cancelDrawing() {
        if (isDrawingRoute) {
            if (isSavingFavorite) {
                exitFavoriteDrawingMode();
            } else {
                exitDrawingMode();
            }
        }
    }

    // ==================== UTILITY METHODS ====================

    private double calculateRouteDistance(List<GeoPoint> route) {
        double distance = 0;
        for (int i = 1; i < route.size(); i++) {
            distance += route.get(i-1).distanceToAsDouble(route.get(i));
        }
        return distance;
    }

    private String formatDistance(double meters) {
        if (meters < 1000) {
            return String.format("%.0f m", meters);
        } else {
            return String.format("%.2f km", meters / 1000.0);
        }
    }

    // ==================== GETTERS ====================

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