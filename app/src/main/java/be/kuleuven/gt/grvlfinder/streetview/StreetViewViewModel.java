package be.kuleuven.gt.grvlfinder.streetview;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage;
import be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence;
import be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository;

/**
 * ViewModel for Street View functionality
 */
public class StreetViewViewModel extends AndroidViewModel {

    private static final String TAG = "StreetViewViewModel";

    // LiveData
    private final MutableLiveData<StreetViewState> stateLiveData = new MutableLiveData<>(StreetViewState.INACTIVE);
    private final MutableLiveData<StreetViewMode> modeLiveData = new MutableLiveData<>(StreetViewMode.SEQUENCE);
    private final MutableLiveData<CoverageData> coverageLiveData = new MutableLiveData<>();
    private final MutableLiveData<MapillarySequence> sequenceLiveData = new MutableLiveData<>();
    private final MutableLiveData<String> errorLiveData = new MutableLiveData<>();

    private final MapillaryRepository repository;

    public StreetViewViewModel(@NonNull Application application) {
        super(application);
        this.repository = new MapillaryRepository();
    }

    // ==================== OBSERVABLE DATA ====================

    public LiveData<StreetViewState> getState() {
        return stateLiveData;
    }

    public LiveData<StreetViewMode> getMode() {
        return modeLiveData;
    }

    public LiveData<CoverageData> getCoverage() {
        return coverageLiveData;
    }

    public LiveData<MapillarySequence> getSequence() {
        return sequenceLiveData;
    }

    public LiveData<String> getError() {
        return errorLiveData;
    }

    // ==================== STATE MANAGEMENT ====================

    public void toggleStreetViewMode() {
        StreetViewState current = stateLiveData.getValue();
        if (current == StreetViewState.ACTIVE) {
            deactivateStreetView();
        } else {
            activateStreetView();
        }
    }

    public void activateStreetView() {
        stateLiveData.postValue(StreetViewState.ACTIVE);
    }

    public void deactivateStreetView() {
        stateLiveData.postValue(StreetViewState.INACTIVE);
        coverageLiveData.postValue(null); // Clear coverage
    }

    public void setMode(StreetViewMode mode) {
        modeLiveData.postValue(mode);
    }

    public boolean isActive() {
        return stateLiveData.getValue() == StreetViewState.ACTIVE;
    }

    public boolean isSequenceMode() {
        return modeLiveData.getValue() == StreetViewMode.SEQUENCE;
    }

    // ==================== COVERAGE FETCHING ====================

    public void fetchCoverage(GeoPoint center, double radiusMeters) {
        stateLiveData.postValue(StreetViewState.LOADING_COVERAGE);

        // In a real implementation, you'd call MapillaryRepository
        // For now, we'll simulate with a placeholder
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            // This would be replaced with actual API call
            CoverageData data = new CoverageData();
            data.imageCount = 0;
            data.points = new ArrayList<>();

            coverageLiveData.postValue(data);
            stateLiveData.postValue(StreetViewState.ACTIVE);
        }, 500);
    }

    // ==================== IMAGE FETCHING ====================

    public void findNearestImage(GeoPoint location) {
        stateLiveData.postValue(StreetViewState.LOADING_IMAGE);

        repository.findNearestImage(location, new MapillaryRepository.ImageCallback() {
            @Override
            public void onImageFound(MapillaryImage image) {
                // Create single-image sequence
                List<MapillaryImage> images = new ArrayList<>();
                images.add(image);
                MapillarySequence sequence = new MapillarySequence(images);

                sequenceLiveData.postValue(sequence);
                stateLiveData.postValue(StreetViewState.ACTIVE);
            }

            @Override
            public void onNoImageFound() {
                errorLiveData.postValue("No street view images found within 50m");
                stateLiveData.postValue(StreetViewState.ACTIVE);
            }

            @Override
            public void onError(String error) {
                errorLiveData.postValue(error);
                stateLiveData.postValue(StreetViewState.ACTIVE);
            }
        });
    }

    public void findSequenceForRoad(List<GeoPoint> roadPoints) {
        if (roadPoints == null || roadPoints.isEmpty()) {
            errorLiveData.postValue("No road data available");
            return;
        }

        stateLiveData.postValue(StreetViewState.LOADING_SEQUENCE);

        // Use midpoint to find sequence
        GeoPoint midpoint = roadPoints.get(roadPoints.size() / 2);

        repository.findNearestImage(midpoint, new MapillaryRepository.ImageCallback() {
            @Override
            public void onImageFound(MapillaryImage image) {
                // In real implementation, fetch full sequence
                List<MapillaryImage> images = new ArrayList<>();
                images.add(image);
                MapillarySequence sequence = new MapillarySequence(images);

                sequenceLiveData.postValue(sequence);
                stateLiveData.postValue(StreetViewState.ACTIVE);
            }

            @Override
            public void onNoImageFound() {
                errorLiveData.postValue("No street view coverage for this road");
                stateLiveData.postValue(StreetViewState.ACTIVE);
            }

            @Override
            public void onError(String error) {
                errorLiveData.postValue(error);
                stateLiveData.postValue(StreetViewState.ACTIVE);
            }
        });
    }

    // ==================== UTILITY ====================

    public GeoPoint findClosestPoint(List<GeoPoint> roadPoints, GeoPoint clickLocation) {
        if (roadPoints == null || roadPoints.isEmpty()) return null;

        GeoPoint closest = roadPoints.get(0);
        double minDistance = clickLocation.distanceToAsDouble(closest);

        for (GeoPoint point : roadPoints) {
            double distance = clickLocation.distanceToAsDouble(point);
            if (distance < minDistance) {
                minDistance = distance;
                closest = point;
            }
        }

        return closest;
    }

    // ==================== ENUMS ====================

    public enum StreetViewState {
        INACTIVE,
        ACTIVE,
        LOADING_COVERAGE,
        LOADING_IMAGE,
        LOADING_SEQUENCE
    }

    public enum StreetViewMode {
        SEQUENCE,
        SINGLE_IMAGE
    }

    // ==================== DATA CLASSES ====================

    public static class CoverageData {
        public int imageCount;
        public List<GeoPoint> points;
    }
}