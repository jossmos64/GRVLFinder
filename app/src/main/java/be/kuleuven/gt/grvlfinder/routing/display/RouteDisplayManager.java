package be.kuleuven.gt.grvlfinder.routing.display;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages visual display of routes on map
 */
public class RouteDisplayManager {
    private static final int ROUTE_COLOR = Color.BLUE;
    private static final float ROUTE_WIDTH = 5.0f;
    private static final int SNAP_MARKER_DURATION_MS = 1000;

    private final MapView mapView;
    private final Context context;
    private final Handler handler;

    private Polyline routePolyline;
    private Marker startMarker;
    private Marker endMarker;

    public RouteDisplayManager(MapView mapView) {
        this.mapView = mapView;
        this.context = mapView.getContext();
        this.handler = new Handler();
    }

    /**
     * Update route display on map
     */
    public void updateRouteDisplay(List<GeoPoint> route) {
        clearOverlays();

        if (route == null || route.isEmpty()) {
            mapView.invalidate();
            return;
        }

        // Draw route polyline
        routePolyline = new Polyline();
        routePolyline.setPoints(new ArrayList<>(route));
        routePolyline.setColor(ROUTE_COLOR);
        routePolyline.setWidth(ROUTE_WIDTH);
        mapView.getOverlays().add(routePolyline);

        // Add start marker
        startMarker = createMarker(
                route.get(0),
                "Start",
                android.R.drawable.ic_menu_mylocation
        );
        mapView.getOverlays().add(startMarker);

        // Add end marker if route has multiple points
        if (route.size() > 1) {
            endMarker = createMarker(
                    route.get(route.size() - 1),
                    "End",
                    android.R.drawable.ic_menu_compass
            );
            mapView.getOverlays().add(endMarker);
        }

        mapView.invalidate();
    }

    /**
     * Show temporary snap indicator
     */
    public void showSnapMarker(GeoPoint point) {
        Marker snapMarker = createMarker(
                point,
                null,
                android.R.drawable.presence_online
        );
        snapMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);

        mapView.getOverlays().add(snapMarker);
        mapView.invalidate();

        // Remove after delay
        handler.postDelayed(() -> {
            mapView.getOverlays().remove(snapMarker);
            mapView.invalidate();
        }, SNAP_MARKER_DURATION_MS);
    }

    /**
     * Update polyline color
     */
    public void setRouteColor(int color) {
        if (routePolyline != null) {
            routePolyline.setColor(color);
            mapView.invalidate();
        }
    }

    /**
     * Clear all route overlays
     */
    public void clearOverlays() {
        if (routePolyline != null) {
            mapView.getOverlays().remove(routePolyline);
            routePolyline = null;
        }
        if (startMarker != null) {
            mapView.getOverlays().remove(startMarker);
            startMarker = null;
        }
        if (endMarker != null) {
            mapView.getOverlays().remove(endMarker);
            endMarker = null;
        }
    }

    private Marker createMarker(GeoPoint position, String title, int iconResId) {
        Marker marker = new Marker(mapView);
        marker.setPosition(position);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        if (title != null) {
            marker.setTitle(title);
        }
        marker.setIcon(context.getResources().getDrawable(iconResId));
        return marker;
    }
}