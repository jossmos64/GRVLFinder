// FavoriteSegmentManager.java - FIXED VERSION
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

        // Initialize category manager first
        this.categoryManager = new CategoryManager(context);

        // Create storage directory with proper error handling
        File storageDir = new File(context.getFilesDir(), FAVORITES_DIR);
        if (!storageDir.exists()) {
            boolean created = storageDir.mkdirs();
            if (!created) {
                Log.e(TAG, "Failed to create storage directory: " + storageDir.getAbsolutePath());
            } else {
                Log.d(TAG, "Created storage directory: " + storageDir.getAbsolutePath());
            }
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
        Log.d(TAG, "Selecting mode: " + selecting);
    }

    public boolean isInSelectingMode() {
        return isSelectingForFavorite;
    }

    public void saveSegment(List<GeoPoint> points, String name, String categoryId, SaveCallback callback) {
        Log.d(TAG, "saveSegment called with " + (points != null ? points.size() : 0) + " points");

        // Validate input
        if (points == null || points.isEmpty()) {
            Log.e(TAG, "Points list is null or empty");
            if (callback != null) callback.onError("No points provided");
            return;
        }

        if (points.size() < 2) {
            Log.e(TAG, "Not enough points: " + points.size());
            if (callback != null) callback.onError("Need at least 2 points to save a segment");
            return;
        }

        if (name == null || name.trim().isEmpty()) {
            Log.e(TAG, "Invalid segment name");
            if (callback != null) callback.onError("Segment name cannot be empty");
            return;
        }

        String id = UUID.randomUUID().toString();
        FavoriteSegment segment = new FavoriteSegment(id, name.trim(), points);

        try {
            Log.d(TAG, "Attempting to save segment: " + name);

            // Save to storage
            storage.saveSegment(segment);
            Log.d(TAG, "Segment saved to storage");

            // Set visibility
            visibilityManager.setSegmentVisibility(id, true);
            Log.d(TAG, "Visibility set for segment");

            // Add to category
            try {
                if (categoryId != null && !categoryId.trim().isEmpty()) {
                    categoryManager.addSegmentToCategory(categoryId, id);
                    Log.d(TAG, "Added segment to category: " + categoryId);
                } else {
                    FavoriteCategory defaultCategory = categoryManager.getDefaultCategory();
                    if (defaultCategory != null) {
                        categoryManager.addSegmentToCategory(defaultCategory.getId(), id);
                        Log.d(TAG, "Added segment to default category");
                    } else {
                        Log.w(TAG, "No default category available");
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error adding segment to category", e);
                // Continue even if category assignment fails
            }

            // Add overlay to map
            overlayManager.addSegment(segment, seg -> showSegmentOptions(seg));
            mapView.invalidate();
            Log.d(TAG, "Overlay added to map");

            Log.i(TAG, "Successfully saved segment: " + name + " (" + points.size() + " points)");
            if (callback != null) {
                callback.onSuccess("Saved: " + name);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error saving segment: " + name, e);
            if (callback != null) {
                callback.onError("Failed to save: " + e.getMessage());
            }
        }
    }

    public void saveSegment(List<GeoPoint> points, String name, SaveCallback callback) {
        saveSegment(points, name, null, callback);
    }

    public void savePolylineAsSegment(PolylineResult polyline, String name, SaveCallback callback) {
        if (polyline == null) {
            Log.e(TAG, "Polyline is null");
            if (callback != null) callback.onError("Invalid polyline");
            return;
        }
        saveSegment(polyline.getPoints(), name, callback);
    }

    public void savePolylineAsSegment(PolylineResult polyline, String name, String categoryId, SaveCallback callback) {
        if (polyline == null) {
            Log.e(TAG, "Polyline is null");
            if (callback != null) callback.onError("Invalid polyline");
            return;
        }
        saveSegment(polyline.getPoints(), name, categoryId, callback);
    }

    public void deleteSegment(String segmentId, DeleteCallback callback) {
        Log.d(TAG, "Deleting segment: " + segmentId);

        if (segmentId == null || segmentId.trim().isEmpty()) {
            Log.e(TAG, "Invalid segment ID");
            if (callback != null) callback.onError("Invalid segment ID");
            return;
        }

        FavoriteSegment segment = storage.getSegmentById(segmentId);

        if (segment == null) {
            Log.e(TAG, "Segment not found: " + segmentId);
            if (callback != null) callback.onError("Segment not found");
            return;
        }

        String segmentName = segment.getName();

        try {
            // Remove overlay
            overlayManager.removeSegment(segmentId);
            Log.d(TAG, "Removed overlay for segment");

            // Remove from category
            FavoriteCategory category = categoryManager.getCategoryForSegment(segmentId);
            if (category != null) {
                categoryManager.removeSegmentFromCategory(category.getId(), segmentId);
                Log.d(TAG, "Removed segment from category");
            }

            // Delete from storage
            boolean deleted = storage.deleteSegment(segmentId);
            if (!deleted) {
                Log.w(TAG, "Storage deletion returned false for: " + segmentId);
            }

            // Remove visibility tracking
            visibilityManager.removeSegment(segmentId);

            Log.i(TAG, "Successfully deleted segment: " + segmentName);
            if (callback != null) {
                callback.onSuccess("Deleted: " + segmentName);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error deleting segment: " + segmentName, e);
            if (callback != null) {
                callback.onError("Failed to delete: " + e.getMessage());
            }
        }
    }

    public void renameSegment(String segmentId, String newName) {
        Log.d(TAG, "Renaming segment " + segmentId + " to: " + newName);

        if (newName == null || newName.trim().isEmpty()) {
            Log.e(TAG, "Invalid new name");
            return;
        }

        FavoriteSegment segment = storage.getSegmentById(segmentId);
        if (segment != null) {
            segment.setName(newName.trim());
            try {
                storage.saveSegment(segment);
                Log.d(TAG, "Segment renamed successfully");
            } catch (Exception e) {
                Log.e(TAG, "Error renaming segment", e);
            }
        } else {
            Log.e(TAG, "Segment not found for rename: " + segmentId);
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
        Log.d(TAG, "Refreshing segments");
        overlayManager.clearAll();
        List<FavoriteSegment> segments = storage.getAllSegments();
        Log.d(TAG, "Refreshing " + segments.size() + " segments");

        for (FavoriteSegment segment : segments) {
            overlayManager.addSegment(segment, seg -> showSegmentOptions(seg));
        }
        mapView.invalidate();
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
        Log.d(TAG, "Loading all segments from storage");

        try {
            List<FavoriteSegment> segments = storage.loadAllSegments();
            Log.d(TAG, "Loaded " + segments.size() + " segments from storage");

            for (FavoriteSegment segment : segments) {
                visibilityManager.setSegmentVisibility(segment.getId(), true);

                // Ensure segment is in a category
                FavoriteCategory category = categoryManager.getCategoryForSegment(segment.getId());
                if (category == null) {
                    FavoriteCategory defaultCategory = categoryManager.getDefaultCategory();
                    if (defaultCategory != null) {
                        categoryManager.addSegmentToCategory(defaultCategory.getId(), segment.getId());
                    }
                }

                overlayManager.addSegment(segment, seg -> showSegmentOptions(seg));
            }

            mapView.invalidate();
            Log.i(TAG, "Successfully loaded " + segments.size() + " favorite segments");

        } catch (Exception e) {
            Log.e(TAG, "Error loading segments", e);
        }
    }

    private void showSegmentOptions(FavoriteSegment segment) {
        try {
            SegmentDialogHelper dialogHelper = new SegmentDialogHelper(
                    context, this, categoryManager);
            dialogHelper.showSegmentOptions(segment);
        } catch (Exception e) {
            Log.e(TAG, "Error showing segment options", e);
        }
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