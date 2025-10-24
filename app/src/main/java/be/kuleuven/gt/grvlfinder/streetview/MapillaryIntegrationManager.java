package be.kuleuven.gt.grvlfinder.streetview;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

import be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage;
import be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence;
import be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository;
import be.kuleuven.gt.grvlfinder.streetview.ui.StreetViewDialogBuilder;
import be.kuleuven.gt.grvlfinder.streetview.ui.StreetViewViewer;

/**
 * Main integration manager for Mapillary street view functionality
 * Coordinates between the map, repository, and viewer
 */
public class MapillaryIntegrationManager {
    private static final String TAG = "MapillaryIntegration";

    private final Context context;
    private final MapView mapView;
    private final MapillaryRepository repository;

    private Marker streetViewMarker;
    private StreetViewViewer currentViewer;

    public MapillaryIntegrationManager(Context context, MapView mapView) {
        this.context = context;
        this.mapView = mapView;
        this.repository = new MapillaryRepository();
    }

    /**
     * Show street view for a road - GPX Studio style
     */
    public void showStreetViewForRoad(List<GeoPoint> roadPoints) {
        if (roadPoints == null || roadPoints.isEmpty()) {
            Toast.makeText(context, "No road data available", Toast.LENGTH_SHORT).show();
            return;
        }

        Dialog loadingDialog = StreetViewDialogBuilder.createLoadingDialog(context);
        loadingDialog.show();

        repository.findSequenceAlongRoad(roadPoints, new MapillaryRepository.SequenceCallback() {
            @Override
            public void onSequenceFound(MapillarySequence sequence) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    loadingDialog.dismiss();
                    showSequenceViewer(sequence);
                });
            }

            @Override
            public void onNoImagesFound() {
                new Handler(Looper.getMainLooper()).post(() -> {
                    loadingDialog.dismiss();
                    Toast.makeText(context,
                            "No street view images found for this road",
                            Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onError(String error) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    loadingDialog.dismiss();
                    Toast.makeText(context, "Error: " + error, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    /**
     * Show the sequence viewer
     */
    private void showSequenceViewer(MapillarySequence sequence) {
        if (currentViewer != null) {
            currentViewer.dismiss();
        }

        currentViewer = new StreetViewViewer(context, sequence);
        currentViewer.show();
    }

    /**
     * Clean up resources
     */
    public void cleanup() {
        if (currentViewer != null) {
            currentViewer.dismiss();
            currentViewer = null;
        }

        if (streetViewMarker != null && mapView != null) {
            mapView.getOverlays().remove(streetViewMarker);
            streetViewMarker = null;
        }
    }
}