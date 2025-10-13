package be.kuleuven.gt.grvlfinder.segments.favorite.managers;

import android.content.Context;
import android.util.Log;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import be.kuleuven.gt.grvlfinder.category.CategoryManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.utils.RoadNameResolver;
import be.kuleuven.gt.grvlfinder.segments.dialogs.SegmentDialogHelper;
import be.kuleuven.gt.grvlfinder.segments.utils.SegmentGeometryHelper;
import be.kuleuven.gt.grvlfinder.segments.managers.SegmentOverlayManager;
import be.kuleuven.gt.grvlfinder.segments.storage.SegmentStorage;
import be.kuleuven.gt.grvlfinder.segments.managers.SegmentVisibilityManager;

/**
 * Main manager for favorite segments.
 * Coordinates between storage, overlay management, and user interactions.
 */
public class FavoriteSegmentManager {
    private static final String TAG = "FavoriteSegmentMgr";
    private static final String FAVORITES_DIR = "FavoriteSegments";

    private final Context context;
    private final MapView mapView;
    private final CategoryManager categoryManager;
    private final SegmentStorage storage;
    private final SegmentOverlayManager overlayManager;
    private final SegmentVisibilityManager visibilityManager;

    private boolean isSelectingForFavorite = false;

    public FavoriteSegmentManager(Context context, MapView mapView) {
        this.context = context;
        this.mapView = mapView;
        this.categoryManager = new CategoryManager(context);

        File storageDir = new File(context.getFilesDir(), FAVORITES_DIR);
        if (!storageDir.exists()) {
            storageDir.mkdirs();
        }

        this.storage = new SegmentStorage(storageDir);
        this.visibilityManager = new SegmentVisibilityManager();
        this.overlayManager = new SegmentOverlayManager(mapView, visibilityManager);

        loadAllSegments();
    }

    public CategoryManager getCategoryManager() {
        return categoryManager;
    }

    public void setSelectingMode(boolean selecting) {
        this.isSelectingForFavorite = selecting;
    }

    public boolean isInSelectingMode() {
        return isSelectingForFavorite;
    }

    public void saveSegment(List<GeoPoint> points, String name, String categoryId, SaveCallback callback) {
        if (points == null || points.size() < 2) {
            if (callback != null) callback.onError("Not enough points to save");
            return;
        }

        String id = UUID.randomUUID().toString();
        FavoriteSegment segment = new FavoriteSegment(id, name, points);

        try {
            storage.saveSegment(segment);
            visibilityManager.setSegmentVisibility(id, true);

            // Add to category
            if (categoryId != null) {
                categoryManager.addSegmentToCategory(categoryId, id);
            } else {
                categoryManager.addSegmentToCategory(
                        categoryManager.getDefaultCategory().getId(), id);
            }

            overlayManager.addSegment(segment, seg -> showSegmentOptions(seg));

            Log.d(TAG, "Saved favorite segment: " + name + " (" + points.size() + " points)");
            if (callback != null) callback.onSuccess("Favorite segment saved: " + name);

        } catch (Exception e) {
            Log.e(TAG, "Error saving segment", e);
            if (callback != null) callback.onError("Failed to save: " + e.getMessage());
        }
    }

    public void saveSegment(List<GeoPoint> points, String name, SaveCallback callback) {
        saveSegment(points, name, null, callback);
    }

    public void savePolylineAsSegment(PolylineResult polyline, String name, SaveCallback callback) {
        saveSegment(polyline.getPoints(), name, callback);
    }

    public void savePolylineAsSegment(PolylineResult polyline, String name, String categoryId, SaveCallback callback) {
        saveSegment(polyline.getPoints(), name, categoryId, callback);
    }

    public void deleteSegment(String segmentId, DeleteCallback callback) {
        FavoriteSegment segment = storage.getSegmentById(segmentId);

        if (segment == null) {
            if (callback != null) callback.onError("Segment not found");
            return;
        }

        overlayManager.removeSegment(segmentId);

        FavoriteCategory category = categoryManager.getCategoryForSegment(segmentId);
        if (category != null) {
            categoryManager.removeSegmentFromCategory(category.getId(), segmentId);
        }

        storage.deleteSegment(segmentId);
        visibilityManager.removeSegment(segmentId);

        Log.d(TAG, "Deleted segment: " + segment.getName());
        if (callback != null) callback.onSuccess("Segment deleted");
    }

    public void renameSegment(String segmentId, String newName) {
        FavoriteSegment segment = storage.getSegmentById(segmentId);
        if (segment != null) {
            segment.setName(newName);
            try {
                storage.saveSegment(segment);
            } catch (Exception e) {
                Log.e(TAG, "Error renaming segment", e);
            }
        }
    }

    public void setSegmentVisibility(String segmentId, boolean visible) {
        visibilityManager.setSegmentVisibility(segmentId, visible);
        overlayManager.updateSegmentVisibility(segmentId);
    }

    public void setAllSegmentsVisibility(boolean visible) {
        for (FavoriteSegment segment : storage.getAllSegments()) {
            visibilityManager.setSegmentVisibility(segment.getId(), visible);
        }
        refreshSegments();
    }

    public void setCategoryVisibility(String categoryId, boolean visible) {
        FavoriteCategory category = categoryManager.getCategoryById(categoryId);
        if (category != null) {
            for (String segmentId : category.getSegmentIds()) {
                setSegmentVisibility(segmentId, visible);
            }
        }
    }

    public boolean isSegmentVisible(String segmentId) {
        return visibilityManager.isSegmentVisible(segmentId);
    }

    public void refreshSegments() {
        overlayManager.clearAll();
        for (FavoriteSegment segment : storage.getAllSegments()) {
            overlayManager.addSegment(segment, seg -> showSegmentOptions(seg));
        }
    }

    public List<FavoriteSegment> getAllSegments() {
        return storage.getAllSegments();
    }

    public List<FavoriteSegment> getSegmentsByCategory(String categoryId) {
        List<FavoriteSegment> categorySegments = new ArrayList<>();
        FavoriteCategory category = categoryManager.getCategoryById(categoryId);

        if (category != null) {
            for (String segmentId : category.getSegmentIds()) {
                FavoriteSegment segment = storage.getSegmentById(segmentId);
                if (segment != null) {
                    categorySegments.add(segment);
                }
            }
        }

        return categorySegments;
    }

    public FavoriteSegment findNearbySegment(GeoPoint point, double maxDistanceMeters) {
        SegmentGeometryHelper helper = new SegmentGeometryHelper();
        return helper.findNearbySegment(storage.getAllSegments(), point, maxDistanceMeters);
    }

    public String getRoadNameAtPoint(GeoPoint point, List<PolylineResult> roads) {
        RoadNameResolver resolver = new RoadNameResolver();
        return resolver.getRoadNameAtPoint(point, roads);
    }

    private void loadAllSegments() {
        List<FavoriteSegment> segments = storage.loadAllSegments();

        for (FavoriteSegment segment : segments) {
            visibilityManager.setSegmentVisibility(segment.getId(), true);

            FavoriteCategory category = categoryManager.getCategoryForSegment(segment.getId());
            if (category == null) {
                categoryManager.addSegmentToCategory(
                        categoryManager.getDefaultCategory().getId(),
                        segment.getId());
            }

            overlayManager.addSegment(segment, seg -> showSegmentOptions(seg));
        }

        Log.d(TAG, "Loaded " + segments.size() + " favorite segments");
    }

    private void showSegmentOptions(FavoriteSegment segment) {
        SegmentDialogHelper dialogHelper = new SegmentDialogHelper(
                context, this, categoryManager);
        dialogHelper.showSegmentOptions(segment);
    }

    public interface SaveCallback {
        void onSuccess(String message);
        void onError(String error);
    }

    public interface DeleteCallback {
        void onSuccess(String message);
        void onError(String error);
    }
}