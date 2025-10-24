package be.kuleuven.gt.grvlfinder.routing.display;

import android.graphics.drawable.Drawable;
import android.util.Log;
import android.view.MotionEvent;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

/**
 * Draggable marker representing a route waypoint
 * Handles touch events properly to prevent screen jumping
 */
public class DraggableRoutePoint extends Marker {
    private static final String TAG = "DraggableRoutePoint";

    private final int pointIndex;
    private RoutePointDragListener dragListener;
    private boolean isDragging = false;
    private GeoPoint dragStartPosition;

    public interface RoutePointDragListener {
        void onPointDragStart(int pointIndex);
        void onPointDragging(int pointIndex, GeoPoint newPosition);
        void onPointDragEnd(int pointIndex, GeoPoint finalPosition);
    }

    public DraggableRoutePoint(MapView mapView, int pointIndex) {
        super(mapView);
        this.pointIndex = pointIndex;
        setupMarker();
    }

    private void setupMarker() {
        setAnchor(ANCHOR_CENTER, ANCHOR_CENTER);
        setDraggable(false); // We handle dragging manually to prevent default behavior
        setInfoWindow(null); // Disable info window to prevent interference
        setFlat(true); // Prevent rotation with map
    }

    public void setDragListener(RoutePointDragListener listener) {
        this.dragListener = listener;
    }

    public int getPointIndex() {
        return pointIndex;
    }

    @Override
    public boolean onLongPress(MotionEvent event, MapView mapView) {
        // Don't use default long press behavior
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event, MapView mapView) {
        // Don't call super to avoid default marker behavior that causes jumping

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                // Check if touch is on this marker
                if (hitTest(event, mapView)) {
                    dragStartPosition = new GeoPoint(getPosition());

                    // Start dragging immediately on touch down
                    isDragging = true;

                    Log.d(TAG, "Started dragging point " + pointIndex);

                    if (dragListener != null) {
                        dragListener.onPointDragStart(pointIndex);
                    }

                    // Consume the event to prevent map panning
                    return true;
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                if (isDragging) {
                    // Update position while dragging
                    GeoPoint newPosition = (GeoPoint) mapView.getProjection()
                            .fromPixels((int) event.getX(), (int) event.getY());

                    // Update marker position
                    setPosition(newPosition);

                    if (dragListener != null) {
                        dragListener.onPointDragging(pointIndex, newPosition);
                    }

                    // Force map redraw
                    mapView.invalidate();

                    // Consume the event to prevent map panning
                    return true;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isDragging) {
                    // End dragging
                    isDragging = false;

                    GeoPoint finalPosition = getPosition();

                    Log.d(TAG, "Finished dragging point " + pointIndex +
                            " from " + dragStartPosition + " to " + finalPosition);

                    if (dragListener != null) {
                        dragListener.onPointDragEnd(pointIndex, finalPosition);
                    }

                    dragStartPosition = null;

                    // Consume the event
                    return true;
                }
                break;
        }

        return false;
    }

    /**
     * Check if touch event hits this marker
     */
    public boolean hitTest(MotionEvent event, MapView mapView) {
        // Get marker position in screen coordinates
        android.graphics.Point markerScreenPos = mapView.getProjection()
                .toPixels(getPosition(), null);

        // Calculate hit area (48dp touch target - Android recommendation)
        float density = mapView.getContext().getResources().getDisplayMetrics().density;
        int hitRadius = (int) (24 * density); // 48dp diameter = 24dp radius

        // Check if touch is within hit area
        float dx = event.getX() - markerScreenPos.x;
        float dy = event.getY() - markerScreenPos.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);

        boolean hit = distance <= hitRadius;

        if (hit) {
            Log.d(TAG, "Hit test SUCCESS for point " + pointIndex +
                    " (distance: " + distance + ", radius: " + hitRadius + ")");
        }

        return hit;
    }

    public void updatePosition(GeoPoint position) {
        setPosition(position);
    }

    public void setMarkerIcon(Drawable icon) {
        setIcon(icon);
    }

    public boolean isBeingDragged() {
        return isDragging;
    }
}