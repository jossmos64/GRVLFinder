package be.kuleuven.gt.grvlfinder.strava.presentation;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import java.util.List;

import be.kuleuven.gt.grvlfinder.data_utils.GpxParser;
import be.kuleuven.gt.grvlfinder.strava.model.StravaRoute;
import be.kuleuven.gt.grvlfinder.strava.network.StravaCallback;
import be.kuleuven.gt.grvlfinder.strava.repository.StravaRepository;
import be.kuleuven.gt.grvlfinder.strava.utils.GpxValidator;

import java.io.ByteArrayInputStream;

/**
 * Presenter/ViewModel for Strava integration.
 * Handles all business logic, keeping the Activity as a thin UI layer.
 *
 * Responsibilities:
 * - Coordinate repository operations
 * - Handle authentication flow
 * - Process route data
 * - Parse GPX content
 * - Notify view of state changes
 */
public class StravaPresenter {
    private static final String TAG = "StravaPresenter";

    private final StravaRepository repository;
    private final StravaView view;

    public interface StravaView {
        void showProgress(String message);
        void hideProgress();
        void showError(String message);
        void showSuccess(String message);
        void updateAuthenticationState(boolean isAuthenticated);
        void displayRoutes(List<StravaRoute> routes);
        void showNoRoutesMessage();
        void navigateToRouteAnalysis(GpxParser.GpxRoute route, String routeName);
        void showRouteNotFoundDialog(StravaRoute route);
        void showPrivateRouteDialog(StravaRoute route);
    }

    public StravaPresenter(Context context, StravaView view) {
        this.repository = new StravaRepository(context);
        this.view = view;
    }

    // ==================== Authentication ====================

    public boolean isAuthenticated() {
        return repository.getAuthManager().isAuthenticated();
    }

    public Intent createAuthIntent() {
        return repository.getAuthManager().createAuthIntent();
    }

    public void handleAuthCallback(Uri uri) {
        view.showProgress("Connecting to Strava...");

        repository.getAuthManager().handleAuthCallback(uri, new StravaCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                view.hideProgress();
                view.showSuccess("✅ Connected to Strava!");
                view.updateAuthenticationState(true);
                loadRoutes(); // Auto-load routes after login
            }

            @Override
            public void onError(String error) {
                view.hideProgress();
                view.showError("Connection failed: " + error);
                view.updateAuthenticationState(false);
            }
        });
    }

    public void logout() {
        repository.clearAllData();
        view.updateAuthenticationState(false);
        view.showSuccess("Disconnected from Strava");
    }

    // ==================== Routes ====================

    public void loadRoutes() {
        if (!isAuthenticated()) {
            view.showError("Please connect to Strava first");
            return;
        }

        view.showProgress("Loading your Strava routes...");

        repository.fetchUserRoutes(new StravaCallback<List<StravaRoute>>() {
            @Override
            public void onSuccess(List<StravaRoute> routes) {
                view.hideProgress();

                if (routes.isEmpty()) {
                    view.showNoRoutesMessage();
                } else {
                    view.displayRoutes(routes);
                    view.showSuccess("✅ Loaded " + routes.size() + " routes");
                }
            }

            @Override
            public void onError(String error) {
                view.hideProgress();
                handleRoutesError(error);
            }
        });
    }

    private void handleRoutesError(String error) {
        Log.e(TAG, "Failed to load routes: " + error);

        if (error.contains("401") || error.contains("unauthorized")) {
            repository.clearAllData();
            view.updateAuthenticationState(false);
            view.showError("Session expired - please reconnect");
        } else if (error.contains("429")) {
            view.showError("Rate limit reached - please wait and try again");
        } else {
            view.showError("Failed to load routes: " + error);
        }
    }

    // ==================== Download & Analyze Route ====================

    public void downloadAndAnalyzeRoute(StravaRoute route) {
        view.showProgress("Downloading route: " + route.getName());

        repository.downloadRouteGpx(route.getId(), new StravaCallback<String>() {
            @Override
            public void onSuccess(String gpxData) {
                view.hideProgress();
                processGpxData(gpxData, route);
            }

            @Override
            public void onError(String error) {
                view.hideProgress();
                handleGpxDownloadError(error, route);
            }
        });
    }

    private void processGpxData(String gpxData, StravaRoute route) {
        try {
            if (!GpxValidator.isValidGpxContent(gpxData)) {
                view.showError("Invalid GPX data received");
                return;
            }

            ByteArrayInputStream inputStream = new ByteArrayInputStream(
                    gpxData.getBytes("UTF-8"));
            GpxParser.GpxRoute gpxRoute = GpxParser.parseGpxFile(inputStream);
            inputStream.close();

            if (gpxRoute == null || gpxRoute.getPoints().isEmpty()) {
                view.showError("No route data found in GPX");
                return;
            }

            // Set route name if missing
            if (gpxRoute.getName() == null || gpxRoute.getName().trim().isEmpty()) {
                gpxRoute.setName(route.getName());
            }

            view.navigateToRouteAnalysis(gpxRoute, route.getName());

        } catch (Exception e) {
            Log.e(TAG, "Error parsing GPX", e);
            view.showError("Error parsing route: " + e.getMessage());
        }
    }

    private void handleGpxDownloadError(String error, StravaRoute route) {
        Log.e(TAG, "Failed to download GPX: " + error);

        if (error.contains("404")) {
            view.showRouteNotFoundDialog(route);
        } else if (error.contains("403")) {
            view.showPrivateRouteDialog(route);
        } else {
            view.showError("Download failed: " + error);
        }
    }

    // ==================== Cleanup ====================

    public void onDestroy() {
        // Clean up resources if needed in the future
    }
}