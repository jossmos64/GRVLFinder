package be.kuleuven.gt.grvlfinder.routing.display;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.MotionEvent;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages draggable route points on the map
 * Uses a custom overlay to intercept touch events before they reach the map
 */
public class RoutePointManager implements DraggableRoutePoint.RoutePointDragListener {
    private static final String TAG = "RoutePointManager";

    private final MapView mapView;
    private final Context context;
    private final List<DraggableRoutePoint> routePoints;
    private final RoutePointTouchOverlay touchOverlay;
    private RoutePointUpdateListener updateListener;

    public interface RoutePointUpdateListener {
        void onRoutePointMoved(int pointIndex, GeoPoint oldPosition, GeoPoint newPosition);
        void onRoutePointDragInProgress(int pointIndex, GeoPoint currentPosition);
    }

    public RoutePointManager(MapView mapView) {
        this.mapView = mapView;
        this.context = mapView.getContext();
        this.routePoints = new ArrayList<>();
        this.touchOverlay = new RoutePointTouchOverlay();

        // Add touch overlay at the top of the overlay stack
        mapView.getOverlays().add(touchOverlay);
    }

    public void setUpdateListener(RoutePointUpdateListener listener) {
        this.updateListener = listener;
    }

    /**
     * Custom overlay to intercept touch events for route points
     */
    private class RoutePointTouchOverlay extends Overlay {
        private DraggableRoutePoint activeMarker = null;

        @Override
        public boolean onTouchEvent(MotionEvent event, MapView mapView) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    // Check if any route point was touched
                    for (DraggableRoutePoint marker : routePoints) {
                        if (marker.onTouchEvent(event, mapView)) {
                            activeMarker = marker;
                            return true; // Consume event, prevent map panning
                        }
                    }
                    activeMarker = null;
                    return false; // Let map handle the event

                case MotionEvent.ACTION_MOVE:
                    if (activeMarker != null && activeMarker.isBeingDragged()) {
                        activeMarker.onTouchEvent(event, mapView);
                        return true; // Consume event, prevent map panning
                    }
                    return false;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (activeMarker != null && activeMarker.isBeingDragged()) {
                        activeMarker.onTouchEvent(event, mapView);
                        activeMarker = null;
                        return true; // Consume event
                    }
                    activeMarker = null;
                    return false;
            }

            return false;
        }
    }

    /**
     * Add route points for a given route
     */
    public void updateRoutePoints(List<GeoPoint> route) {
        clearRoutePoints();

        if (route == null || route.isEmpty()) {
            return;
        }

        // Create draggable markers for each waypoint
        for (int i = 0; i < route.size(); i++) {
            GeoPoint point = route.get(i);
            DraggableRoutePoint marker = createRoutePoint(point, i, route.size());
            routePoints.add(marker);

            // Add marker to map (but touch events are handled by our overlay)
            mapView.getOverlays().add(marker);
        }

        // Ensure touch overlay stays on top
        mapView.getOverlays().remove(touchOverlay);
        mapView.getOverlays().add(touchOverlay);

        mapView.invalidate();
        Log.d(TAG, "Created " + routePoints.size() + " route points");
    }

    /**
     * Add a single route point
     */
    public void addRoutePoint(GeoPoint position, int index, int totalPoints) {
        DraggableRoutePoint marker = createRoutePoint(position, index, totalPoints);
        routePoints.add(marker);
        mapView.getOverlays().add(marker);

        // Ensure touch overlay stays on top
        mapView.getOverlays().remove(touchOverlay);
        mapView.getOverlays().add(touchOverlay);

        mapView.invalidate();
    }

    /**
     * Create a draggable route point marker with appropriate icon
     */
    private DraggableRoutePoint createRoutePoint(GeoPoint position, int index, int totalPoints) {
        DraggableRoutePoint marker = new DraggableRoutePoint(mapView, index);
        marker.setPosition(position);
        marker.setDragListener(this);

        // Set appropriate icon based on position
        Drawable icon;
        if (index == 0) {
            // Start point - green circle
            icon = createCircleDrawable(Color.parseColor("#4CAF50"), 18); // Material Green
            marker.setTitle("Start");
        } else if (index == totalPoints - 1) {
            // End point - red circle
            icon = createCircleDrawable(Color.parseColor("#F44336"), 18); // Material Red
            marker.setTitle("End");
        } else {
            // Intermediate point - orange circle (smaller)
            icon = createCircleDrawable(Color.parseColor("#FF9800"), 14); // Material Orange
            marker.setTitle("Waypoint " + index);
        }

        marker.setMarkerIcon(icon);

        return marker;
    }

    /**
     * Create a circular drawable for markers
     */
    private Drawable createCircleDrawable(int color, int sizeDp) {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(color);
        circle.setStroke(4, Color.WHITE); // White border (thicker)

        // Add shadow effect
        circle.setAlpha(255);

        // Convert dp to pixels
        float density = context.getResources().getDisplayMetrics().density;
        int sizePixels = (int) (sizeDp * density);

        circle.setSize(sizePixels, sizePixels);
        return circle;
    }

    /**
     * Update position of specific route point
     */
    public void updateRoutePointPosition(int index, GeoPoint newPosition) {
        if (index >= 0 && index < routePoints.size()) {
            routePoints.get(index).updatePosition(newPosition);
            mapView.invalidate();
        }
    }

    /**
     * Remove all route points from map
     */
    public void clearRoutePoints() {
        for (DraggableRoutePoint marker : routePoints) {
            mapView.getOverlays().remove(marker);
        }
        routePoints.clear();
        mapView.invalidate();
    }

    /**
     * Get all current route point positions
     */
    public List<GeoPoint> getRoutePointPositions() {
        List<GeoPoint> positions = new ArrayList<>();
        for (DraggableRoutePoint marker : routePoints) {
            positions.add(marker.getPosition());
        }
        return positions;
    }

    // DraggableRoutePoint.RoutePointDragListener implementation

    @Override
    public void onPointDragStart(int pointIndex) {
        Log.d(TAG, "Started dragging point " + pointIndex);
    }

    @Override
    public void onPointDragging(int pointIndex, GeoPoint newPosition) {
        if (updateListener != null) {
            updateListener.onRoutePointDragInProgress(pointIndex, newPosition);
        }
    }

    @Override
    public void onPointDragEnd(int pointIndex, GeoPoint finalPosition) {
        Log.d(TAG, "Finished dragging point " + pointIndex + " to " + finalPosition);

        if (updateListener != null && pointIndex >= 0 && pointIndex < routePoints.size()) {
            GeoPoint oldPosition = routePoints.get(pointIndex).getPosition();
            updateListener.onRoutePointMoved(pointIndex, oldPosition, finalPosition);
        }
    }

    public int getRoutePointCount() {
        return routePoints.size();
    }

    public DraggableRoutePoint getRoutePoint(int index) {
        if (index >= 0 && index < routePoints.size()) {
            return routePoints.get(index);
        }
        return null;
    }

    /**
     * Clean up resources
     */
    public void cleanup() {
        mapView.getOverlays().remove(touchOverlay);
        clearRoutePoints();
    }
}