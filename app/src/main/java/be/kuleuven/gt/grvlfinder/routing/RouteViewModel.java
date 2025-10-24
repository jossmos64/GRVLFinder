package be.kuleuven.gt.grvlfinder.routing;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * ViewModel for Route Drawing functionality
 */
public class RouteViewModel extends AndroidViewModel {

    private static final String TAG = "RouteViewModel";

    // LiveData
    private final MutableLiveData<List<GeoPoint>> routeLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<RouteStats> statsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> hasRouteLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> messageLiveData = new MutableLiveData<>();

    private RouteManager routeManager;

    public RouteViewModel(@NonNull Application application) {
        super(application);
    }

    // ==================== INITIALIZATION ====================

    public void initialize(RouteManager routeManager) {
        this.routeManager = routeManager;
    }

    // ==================== OBSERVABLE DATA ====================

    public LiveData<List<GeoPoint>> getRoute() {
        return routeLiveData;
    }

    public LiveData<RouteStats> getStats() {
        return statsLiveData;
    }

    public LiveData<Boolean> getHasRoute() {
        return hasRouteLiveData;
    }

    public LiveData<String> getMessage() {
        return messageLiveData;
    }

    // ==================== ROUTE OPERATIONS ====================

    public void addPointToRoute(GeoPoint point) {
        if (routeManager != null) {
            routeManager.addPointToRoute(point);
            updateRoute();
        }
    }

    public void undoLastSegment() {
        if (routeManager != null) {
            routeManager.undoLastSegment();
            updateRoute();
            messageLiveData.postValue("Last segment removed");
        }
    }

    public void clearRoute() {
        if (routeManager != null) {
            routeManager.clearRoute();
            routeLiveData.postValue(new ArrayList<>());
            statsLiveData.postValue(null);
            hasRouteLiveData.postValue(false);
        }
    }

    public void setRoadNetwork(List<PolylineResult> roads) {
        if (routeManager != null) {
            routeManager.setRoadNetwork(roads);
        }
    }

    private void updateRoute() {
        if (routeManager != null) {
            List<GeoPoint> route = routeManager.getDrawnRoute();
            routeLiveData.postValue(route);
            hasRouteLiveData.postValue(route != null && route.size() > 0);

            if (route != null && route.size() > 1) {
                calculateStats(route);
            }
        }
    }

    private void calculateStats(List<GeoPoint> route) {
        RouteStats stats = new RouteStats();
        stats.pointCount = route.size();
        stats.distanceKm = calculateDistance(route) / 1000.0;

        // Calculate elevation stats if available
        double totalAscent = 0;
        double totalDescent = 0;

        for (int i = 1; i < route.size(); i++) {
            double prevAlt = route.get(i - 1).getAltitude();
            double currAlt = route.get(i).getAltitude();

            if (prevAlt != 0 && currAlt != 0) {
                double diff = currAlt - prevAlt;
                if (diff > 0) {
                    totalAscent += diff;
                } else {
                    totalDescent += Math.abs(diff);
                }
            }
        }

        stats.elevationGainM = totalAscent;
        stats.elevationLossM = totalDescent;

        statsLiveData.postValue(stats);
    }

    private double calculateDistance(List<GeoPoint> route) {
        double distance = 0;
        for (int i = 1; i < route.size(); i++) {
            distance += route.get(i - 1).distanceToAsDouble(route.get(i));
        }
        return distance;
    }

    // ==================== EXPORT ====================

    public List<GeoPoint> getRouteForExport() {
        if (routeManager != null) {
            return routeManager.getDrawnRoute();
        }
        return new ArrayList<>();
    }

    public boolean hasRoute() {
        Boolean hasRoute = hasRouteLiveData.getValue();
        return hasRoute != null && hasRoute;
    }

    // ==================== DATA CLASSES ====================

    public static class RouteStats {
        public int pointCount;
        public double distanceKm;
        public double elevationGainM;
        public double elevationLossM;

        public String getFormattedDistance() {
            return String.format("%.1f km", distanceKm);
        }

        public String getFormattedElevation() {
            return String.format("↗ %.0fm ↘ %.0fm", elevationGainM, elevationLossM);
        }
    }
}