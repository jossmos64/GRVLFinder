package be.kuleuven.gt.grvlfinder.main;

import android.app.Activity;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.List;

import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.category.CategoryManager;
import be.kuleuven.gt.grvlfinder.category.CategoryManagerDialog;
import be.kuleuven.gt.grvlfinder.category.CategorySegmentsDialog;
import be.kuleuven.gt.grvlfinder.category.CategorySelectionDialog;
import be.kuleuven.gt.grvlfinder.segments.dialogs.AllSegmentsVisibilityDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.dialogs.FavoriteSegmentDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;
import be.kuleuven.gt.grvlfinder.segments.favorite.dialogs.FavoriteSegmentsListDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.dialogs.FavoritesVisibilityDialog;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * Handles favorite segment operations
 */
public class FavoritesDelegate {

    private final Activity activity;
    private final MapView map;
    private final BikeTypeManager bikeTypeManager;
    private final DataManager dataManager;
    private final FavoriteSegmentManager favoriteSegmentManager;

    // Callback interface for menu actions
    public interface FavoritesMenuCallback {
        void onSaveCurrentRoute();
        void onDrawNewFavorite();
    }

    private FavoritesMenuCallback menuCallback;

    public FavoritesDelegate(Activity activity, MapView map,
                             BikeTypeManager bikeTypeManager, DataManager dataManager) {
        this.activity = activity;
        this.map = map;
        this.bikeTypeManager = bikeTypeManager;
        this.dataManager = dataManager;
        this.favoriteSegmentManager = new FavoriteSegmentManager(activity, map);
    }

    public void setMenuCallback(FavoritesMenuCallback callback) {
        this.menuCallback = callback;
    }

    public void showFavoritesMenu() {
        FavoritesMenuDialog.show(activity, new FavoritesMenuDialog.MenuCallback() {
            @Override
            public void onManageCategories() {
                showCategoryManager();
            }

            @Override
            public void onShowHideSegments() {
                showAllSegmentsVisibility();
            }

            @Override
            public void onBrowseAllFavorites() {
                browseAllFavorites();
            }

            @Override
            public void onSaveCurrentRoute() {
                if (menuCallback != null) {
                    menuCallback.onSaveCurrentRoute();
                }
            }

            @Override
            public void onSelectRoadToSave() {
                startSelectingRoadForFavorite();
            }

            @Override
            public void onDrawNewFavorite() {
                if (menuCallback != null) {
                    menuCallback.onDrawNewFavorite();
                }
            }
        });
    }

    private void showCategoryManager() {
        CategoryManagerDialog.show(activity,
                favoriteSegmentManager.getCategoryManager(),
                favoriteSegmentManager,
                () -> {
                    favoriteSegmentManager.refreshSegments();
                    map.invalidate();
                });
    }

    private void showAllSegmentsVisibility() {
        AllSegmentsVisibilityDialog.show(activity,
                favoriteSegmentManager,
                favoriteSegmentManager.getCategoryManager(),
                () -> map.invalidate());
    }

    private void browseAllFavorites() {
        BrowseFavoritesDialog.show(activity,
                new BrowseFavoritesDialog.BrowseCallback() {
                    @Override
                    public void onViewAllSegments() {
                        viewAllFavorites();
                    }

                    @Override
                    public void onViewByCategory() {
                        browseFavoritesByCategory();
                    }
                });
    }

    private void viewAllFavorites() {
        List<FavoriteSegment> segments = favoriteSegmentManager.getAllSegments();
        FavoriteSegmentsListDialog.show(activity, segments,
                segment -> showSegmentDetails(segment));
    }

    private void browseFavoritesByCategory() {
        CategoryManager categoryManager = favoriteSegmentManager.getCategoryManager();

        CategorySelectionDialog.show(activity, categoryManager,
                new CategorySelectionDialog.CategorySelectionCallback() {
                    @Override
                    public void onCategorySelected(FavoriteCategory category) {
                        viewCategorySegments(category);
                    }

                    @Override
                    public void onCreateNewCategory() {
                        Toast.makeText(activity,
                                "Use 'Manage Categories' to create new categories",
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void viewCategorySegments(FavoriteCategory category) {
        List<FavoriteSegment> segments =
                favoriteSegmentManager.getSegmentsByCategory(category.getId());

        CategorySegmentsDialog.show(activity, category, segments,
                favoriteSegmentManager.getCategoryManager(),
                favoriteSegmentManager,
                () -> {
                    favoriteSegmentManager.refreshSegments();
                    map.invalidate();
                });
    }

    private void showSegmentDetails(FavoriteSegment segment) {
        FavoriteSegmentDialog.show(activity, segment,
                new FavoriteSegmentDialog.SegmentActionCallback() {
                    @Override
                    public void onRename(String newName) {
                        favoriteSegmentManager.renameSegment(segment.getId(), newName);
                        Toast.makeText(activity, "✅ Segment renamed",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onDelete() {
                        favoriteSegmentManager.deleteSegment(segment.getId(),
                                new FavoriteSegmentManager.DeleteCallback() {
                                    @Override
                                    public void onSuccess(String message) {
                                        Toast.makeText(activity, message,
                                                Toast.LENGTH_SHORT).show();
                                    }

                                    @Override
                                    public void onError(String error) {
                                        Toast.makeText(activity, error,
                                                Toast.LENGTH_SHORT).show();
                                    }
                                });
                    }

                    @Override
                    public void onExport() {
                        // Handled by manager
                    }

                    @Override
                    public void onManageVisibility() {
                        FavoritesVisibilityDialog.show(activity,
                                favoriteSegmentManager, () -> map.invalidate());
                    }
                });
    }

    public void startSelectingRoadForFavorite() {
        if (!dataManager.hasLoadedRoads()) {
            Toast.makeText(activity,
                    "Please use 'Find Gravel' first to load roads",
                    Toast.LENGTH_LONG).show();
            return;
        }

        favoriteSegmentManager.setSelectingMode(true);
        Toast.makeText(activity,
                "Tap on any road to save it as a favorite",
                Toast.LENGTH_LONG).show();
    }

    public void handleRoadTap(PolylineResult road) {
        if (!favoriteSegmentManager.isInSelectingMode()) {
            return;
        }

        // Get category selection and save
        CategoryManager categoryManager = favoriteSegmentManager.getCategoryManager();

        CategorySelectionDialog.show(activity, categoryManager,
                new CategorySelectionDialog.CategorySelectionCallback() {
                    @Override
                    public void onCategorySelected(FavoriteCategory category) {
                        saveRoadAsSegment(road, category.getId());
                    }

                    @Override
                    public void onCreateNewCategory() {
                        // Use default category
                        FavoriteCategory defaultCategory = categoryManager.getDefaultCategory();
                        if (defaultCategory != null) {
                            saveRoadAsSegment(road, defaultCategory.getId());
                        }
                    }
                });
    }

    private void saveRoadAsSegment(PolylineResult road, String categoryId) {
        String suggestedName = getSuggestedSegmentName(road.getPoints());

        // Show name input dialog
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        builder.setTitle("Save Favorite Segment");

        final android.widget.EditText input = new android.widget.EditText(activity);
        input.setText(suggestedName);
        input.setHint("Enter segment name");
        builder.setView(input);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                name = suggestedName;
            }

            saveSegment(road.getPoints(), name, categoryId,
                    new FavoriteSegmentManager.SaveCallback() {
                        @Override
                        public void onSuccess(String message) {
                            Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
                            favoriteSegmentManager.setSelectingMode(false);
                        }

                        @Override
                        public void onError(String error) {
                            Toast.makeText(activity, "Error: " + error, Toast.LENGTH_LONG).show();
                        }
                    });
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> {
            favoriteSegmentManager.setSelectingMode(false);
            dialog.cancel();
        });

        builder.show();
    }

    public void saveSegment(List<GeoPoint> points, String name, String categoryId,
                            FavoriteSegmentManager.SaveCallback callback) {
        favoriteSegmentManager.saveSegment(points, name, categoryId, callback);
    }

    public String getSuggestedSegmentName(List<GeoPoint> points) {
        if (points == null || points.isEmpty()) {
            return "My Favorite Section";
        }

        GeoPoint midPoint = points.get(points.size() / 2);
        String roadName = favoriteSegmentManager.getRoadNameAtPoint(
                midPoint, dataManager.getCachedResults());

        return (roadName != null && !roadName.isEmpty())
                ? roadName
                : "My Favorite Section";
    }

    public FavoriteSegmentManager getManager() {
        return favoriteSegmentManager;
    }

    public void exitSelectingMode() {
        favoriteSegmentManager.setSelectingMode(false);
    }
}