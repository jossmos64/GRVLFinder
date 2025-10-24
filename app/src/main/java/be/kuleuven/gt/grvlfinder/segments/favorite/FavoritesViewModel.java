package be.kuleuven.gt.grvlfinder.segments.favorite;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.osmdroid.util.GeoPoint;

import java.util.List;

import be.kuleuven.gt.grvlfinder.category.CategoryManager;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

/**
 * ViewModel for Favorites functionality
 */
public class FavoritesViewModel extends AndroidViewModel {

    private static final String TAG = "FavoritesViewModel";

    // LiveData
    private final MutableLiveData<List<FavoriteSegment>> segmentsLiveData = new MutableLiveData<>();
    private final MutableLiveData<FavoriteState> stateLiveData = new MutableLiveData<>(FavoriteState.IDLE);
    private final MutableLiveData<String> messageLiveData = new MutableLiveData<>();
    private final MutableLiveData<String> errorLiveData = new MutableLiveData<>();

    private FavoriteSegmentManager manager;

    public FavoritesViewModel(@NonNull Application application) {
        super(application);
    }

    // ==================== INITIALIZATION ====================

    public void initialize(FavoriteSegmentManager manager) {
        this.manager = manager;
        refreshSegments();
    }

    // ==================== OBSERVABLE DATA ====================

    public LiveData<List<FavoriteSegment>> getSegments() {
        return segmentsLiveData;
    }

    public LiveData<FavoriteState> getState() {
        return stateLiveData;
    }

    public LiveData<String> getMessage() {
        return messageLiveData;
    }

    public LiveData<String> getError() {
        return errorLiveData;
    }

    // ==================== SEGMENT OPERATIONS ====================

    public void refreshSegments() {
        if (manager != null) {
            manager.refreshSegments();
            segmentsLiveData.postValue(manager.getAllSegments());
        }
    }

    public void saveSegment(List<GeoPoint> points, String name, String categoryId) {
        stateLiveData.postValue(FavoriteState.SAVING);

        manager.saveSegment(points, name, categoryId,
                new FavoriteSegmentManager.SaveCallback() {
                    @Override
                    public void onSuccess(String message) {
                        stateLiveData.postValue(FavoriteState.IDLE);
                        messageLiveData.postValue(message);
                        refreshSegments();
                    }

                    @Override
                    public void onError(String error) {
                        stateLiveData.postValue(FavoriteState.IDLE);
                        errorLiveData.postValue(error);
                    }
                });
    }

    public void deleteSegment(String segmentId) {
        stateLiveData.postValue(FavoriteState.DELETING);

        manager.deleteSegment(segmentId,
                new FavoriteSegmentManager.DeleteCallback() {
                    @Override
                    public void onSuccess(String message) {
                        stateLiveData.postValue(FavoriteState.IDLE);
                        messageLiveData.postValue(message);
                        refreshSegments();
                    }

                    @Override
                    public void onError(String error) {
                        stateLiveData.postValue(FavoriteState.IDLE);
                        errorLiveData.postValue(error);
                    }
                });
    }

    public void renameSegment(String segmentId, String newName) {
        manager.renameSegment(segmentId, newName);
        messageLiveData.postValue("Segment renamed");
        refreshSegments();
    }

    // ==================== SELECTION MODE ====================

    public void startSelectingMode() {
        stateLiveData.postValue(FavoriteState.SELECTING_ROAD);
        manager.setSelectingMode(true);
    }

    public void exitSelectingMode() {
        stateLiveData.postValue(FavoriteState.IDLE);
        manager.setSelectingMode(false);
    }

    public void startDrawingMode() {
        stateLiveData.postValue(FavoriteState.DRAWING);
    }

    public void exitDrawingMode() {
        stateLiveData.postValue(FavoriteState.IDLE);
    }

    public boolean isInSelectingMode() {
        return manager.isInSelectingMode();
    }

    // ==================== CATEGORY OPERATIONS ====================

    public List<FavoriteSegment> getSegmentsByCategory(String categoryId) {
        return manager.getSegmentsByCategory(categoryId);
    }

    public CategoryManager getCategoryManager() {
        return manager.getCategoryManager();
    }

    // ==================== VISIBILITY ====================

    public void toggleSegmentVisibility(String segmentId) {
        // Implement visibility toggle
        refreshSegments();
    }

    // ==================== UTILITY ====================

    public String getSuggestedName(List<GeoPoint> points, List<PolylineResult> roadNetwork) {
        if (points == null || points.isEmpty() || roadNetwork == null) {
            return "My Favorite Section";
        }

        GeoPoint midPoint = points.get(points.size() / 2);
        String roadName = manager.getRoadNameAtPoint(midPoint, roadNetwork);

        if (roadName != null && !roadName.isEmpty()) {
            return roadName;
        }

        roadName = manager.getRoadNameAtPoint(points.get(0), roadNetwork);
        if (roadName != null && !roadName.isEmpty()) {
            return roadName;
        }

        return "My Favorite Section";
    }

    // ==================== ENUMS ====================

    public enum FavoriteState {
        IDLE,
        SELECTING_ROAD,
        DRAWING,
        SAVING,
        DELETING
    }
}