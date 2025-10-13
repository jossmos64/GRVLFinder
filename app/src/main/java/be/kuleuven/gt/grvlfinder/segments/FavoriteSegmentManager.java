package be.kuleuven.gt.grvlfinder.segments;

import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import be.kuleuven.gt.grvlfinder.category.CategoryManager;
import be.kuleuven.gt.grvlfinder.data_utils.GpxExporter;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

public class FavoriteSegmentManager {
    private static final String TAG = "FavoriteSegmentMgr";
    private static final int PURPLE_COLOR = 0xDD9370DB;
    private static final String FAVORITES_DIR = "FavoriteSegments";

    private Context context;
    private MapView mapView;
    private CategoryManager categoryManager;
    private List<FavoriteSegment> segments = new ArrayList<>();
    private Map<String, Polyline> segmentOverlays = new HashMap<>();
    private Map<String, Boolean> segmentVisibility = new HashMap<>();
    private File storageDir;
    private boolean isSelectingForFavorite = false;

    public FavoriteSegmentManager(Context context, MapView mapView) {
        this.context = context;
        this.mapView = mapView;
        this.categoryManager = new CategoryManager(context);

        storageDir = new File(context.getFilesDir(), FAVORITES_DIR);
        if (!storageDir.exists()) {
            storageDir.mkdirs();
        }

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

    // Updated to save with category
    public void saveSegment(List<GeoPoint> points, String name, String categoryId, SaveCallback callback) {
        if (points == null || points.size() < 2) {
            if (callback != null) callback.onError("Not enough points to save");
            return;
        }

        String id = UUID.randomUUID().toString();
        FavoriteSegment segment = new FavoriteSegment(id, name, points);

        String filename = id + ".gpx";
        File gpxFile = new File(storageDir, filename);

        try {
            String gpxContent = FavoriteSegmentGpxUtil.generateGpx(segment);
            java.io.FileOutputStream fos = new java.io.FileOutputStream(gpxFile);
            fos.write(gpxContent.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            fos.close();

            segments.add(segment);
            segmentVisibility.put(id, true);

            // Add to category
            if (categoryId != null) {
                categoryManager.addSegmentToCategory(categoryId, id);
            } else {
                // Add to default category if none specified
                categoryManager.addSegmentToCategory(
                        categoryManager.getDefaultCategory().getId(), id);
            }

            addSegmentToMap(segment);

            Log.d(TAG, "Saved favorite segment: " + name + " (" + points.size() + " points)");
            if (callback != null) callback.onSuccess("Favorite segment saved: " + name);

        } catch (Exception e) {
            Log.e(TAG, "Error saving segment", e);
            if (callback != null) callback.onError("Failed to save: " + e.getMessage());
        }
    }

    // Legacy method for backward compatibility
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
        FavoriteSegment toRemove = null;
        for (FavoriteSegment seg : segments) {
            if (seg.getId().equals(segmentId)) {
                toRemove = seg;
                break;
            }
        }

        if (toRemove == null) {
            if (callback != null) callback.onError("Segment not found");
            return;
        }

        // Remove from map
        Polyline overlay = segmentOverlays.get(segmentId);
        if (overlay != null) {
            mapView.getOverlays().remove(overlay);
            segmentOverlays.remove(segmentId);
        }

        // Remove from category
        FavoriteCategory category = categoryManager.getCategoryForSegment(segmentId);
        if (category != null) {
            categoryManager.removeSegmentFromCategory(category.getId(), segmentId);
        }

        segments.remove(toRemove);
        segmentVisibility.remove(segmentId);

        // Delete file
        File gpxFile = new File(storageDir, segmentId + ".gpx");
        if (gpxFile.exists()) {
            gpxFile.delete();
        }

        mapView.invalidate();

        Log.d(TAG, "Deleted segment: " + toRemove.getName());
        if (callback != null) callback.onSuccess("Segment deleted");
    }

    public void renameSegment(String segmentId, String newName) {
        for (FavoriteSegment seg : segments) {
            if (seg.getId().equals(segmentId)) {
                seg.setName(newName);

                File gpxFile = new File(storageDir, segmentId + ".gpx");
                try {
                    String gpxContent = FavoriteSegmentGpxUtil.generateGpx(seg);
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(gpxFile);
                    fos.write(gpxContent.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    fos.close();
                } catch (Exception e) {
                    Log.e(TAG, "Error renaming segment", e);
                }
                break;
            }
        }
    }

    public void setSegmentVisibility(String segmentId, boolean visible) {
        segmentVisibility.put(segmentId, visible);
        updateSegmentVisibility(segmentId);
    }

    public void setAllSegmentsVisibility(boolean visible) {
        for (String id : segmentVisibility.keySet()) {
            segmentVisibility.put(id, visible);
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
        return segmentVisibility.getOrDefault(segmentId, true);
    }

    private void updateSegmentVisibility(String segmentId) {
        Polyline overlay = segmentOverlays.get(segmentId);
        boolean visible = segmentVisibility.getOrDefault(segmentId, true);

        if (overlay != null) {
            if (visible) {
                if (!mapView.getOverlays().contains(overlay)) {
                    mapView.getOverlays().add(overlay);
                }
            } else {
                mapView.getOverlays().remove(overlay);
            }
            mapView.invalidate();
        }
    }

    private void loadAllSegments() {
        File[] files = storageDir.listFiles((dir, name) -> name.endsWith(".gpx"));

        if (files == null || files.length == 0) {
            Log.d(TAG, "No saved segments found");
            return;
        }

        for (File file : files) {
            try {
                FavoriteSegment segment = FavoriteSegmentGpxUtil.parseGpx(file);
                if (segment != null) {
                    segments.add(segment);
                    segmentVisibility.put(segment.getId(), true);

                    // Ensure segment is in a category
                    FavoriteCategory category = categoryManager.getCategoryForSegment(segment.getId());
                    if (category == null) {
                        // Add to default category if not categorized
                        categoryManager.addSegmentToCategory(
                                categoryManager.getDefaultCategory().getId(),
                                segment.getId());
                    }

                    addSegmentToMap(segment);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading segment: " + file.getName(), e);
            }
        }

        Log.d(TAG, "Loaded " + segments.size() + " favorite segments");
    }

    private void addSegmentToMap(FavoriteSegment segment) {
        Polyline polyline = new Polyline();
        polyline.setPoints(segment.getPoints());
        polyline.setColor(PURPLE_COLOR);
        polyline.setWidth(10.0f);
        polyline.setInfoWindow(null);

        polyline.setOnClickListener((line, mapView, eventPos) -> {
            showSegmentOptions(segment);
            return true;
        });

        boolean visible = segmentVisibility.getOrDefault(segment.getId(), true);
        if (visible) {
            mapView.getOverlays().add(polyline);
        }
        segmentOverlays.put(segment.getId(), polyline);
    }

    private void showSegmentOptions(FavoriteSegment segment) {
        FavoriteSegmentDialog.show(context, segment, new FavoriteSegmentDialog.SegmentActionCallback() {
            @Override
            public void onRename(String newName) {
                renameSegment(segment.getId(), newName);
                Toast.makeText(context, "Segment renamed", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDelete() {
                deleteSegment(segment.getId(), new DeleteCallback() {
                    @Override
                    public void onSuccess(String message) {
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        Toast.makeText(context, error, Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onExport() {
                exportSegment(segment);
            }

            @Override
            public void onManageVisibility() {
                FavoriteSegmentDialog.showManageFavoritesDialog(context, FavoriteSegmentManager.this);
            }
        });
    }

    private void exportSegment(FavoriteSegment segment) {
        String filename = segment.getName().replaceAll("[^a-zA-Z0-9_\\-]", "_") + ".gpx";

        GpxExporter.exportRouteWithElevation(context, segment.getPoints(), filename,
                new GpxExporter.ExportCallback() {
                    @Override
                    public void onSuccess(String message) {
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        Toast.makeText(context, error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    public void refreshSegments() {
        for (Polyline overlay : segmentOverlays.values()) {
            mapView.getOverlays().remove(overlay);
        }
        segmentOverlays.clear();

        for (FavoriteSegment segment : segments) {
            addSegmentToMap(segment);
        }

        mapView.invalidate();
    }

    public List<FavoriteSegment> getAllSegments() {
        return new ArrayList<>(segments);
    }

    public List<FavoriteSegment> getSegmentsByCategory(String categoryId) {
        List<FavoriteSegment> categorySegments = new ArrayList<>();
        FavoriteCategory category = categoryManager.getCategoryById(categoryId);

        if (category != null) {
            for (String segmentId : category.getSegmentIds()) {
                for (FavoriteSegment segment : segments) {
                    if (segment.getId().equals(segmentId)) {
                        categorySegments.add(segment);
                        break;
                    }
                }
            }
        }

        return categorySegments;
    }

    public FavoriteSegment findNearbySegment(GeoPoint point, double maxDistanceMeters) {
        for (FavoriteSegment segment : segments) {
            List<GeoPoint> points = segment.getPoints();

            for (int i = 0; i < points.size() - 1; i++) {
                GeoPoint a = points.get(i);
                GeoPoint b = points.get(i + 1);

                double dist = distanceToSegment(point, a, b);
                if (dist <= maxDistanceMeters) {
                    return segment;
                }
            }
        }

        return null;
    }

    public String getRoadNameAtPoint(GeoPoint point, List<PolylineResult> roads) {
        if (roads == null || roads.isEmpty()) {
            return null;
        }

        double minDist = Double.MAX_VALUE;
        PolylineResult closestRoad = null;

        for (PolylineResult road : roads) {
            List<GeoPoint> points = road.getPoints();
            for (int i = 0; i < points.size() - 1; i++) {
                GeoPoint a = points.get(i);
                GeoPoint b = points.get(i + 1);
                double dist = distanceToSegment(point, a, b);

                if (dist < minDist) {
                    minDist = dist;
                    closestRoad = road;
                }
            }
        }

        if (closestRoad != null && minDist < 100) {
            Map<String, String> tags = closestRoad.getTags();
            String name = tags.get("name");
            if (name != null && !name.isEmpty()) {
                return name;
            }

            String ref = tags.get("ref");
            if (ref != null && !ref.isEmpty()) {
                return ref;
            }

            String highway = tags.get("highway");
            if (highway != null) {
                return highway.substring(0, 1).toUpperCase() + highway.substring(1) + " Road";
            }
        }

        return null;
    }

    private double distanceToSegment(GeoPoint p, GeoPoint a, GeoPoint b) {
        double ax = a.getLongitude(), ay = a.getLatitude();
        double bx = b.getLongitude(), by = b.getLatitude();
        double px = p.getLongitude(), py = p.getLatitude();

        double dx = bx - ax, dy = by - ay;
        if (dx == 0 && dy == 0) return p.distanceToAsDouble(a);

        double t = Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)));
        GeoPoint projected = new GeoPoint(ay + t * dy, ax + t * dx);
        return p.distanceToAsDouble(projected);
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