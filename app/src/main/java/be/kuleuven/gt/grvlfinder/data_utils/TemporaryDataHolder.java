package be.kuleuven.gt.grvlfinder.data_utils;

import be.kuleuven.gt.grvlfinder.gpx_analysis.MemoryOptimizedGpxEvaluator;

/**
 * Add these methods to your existing TemporaryDataHolder class
 */
public class TemporaryDataHolder {
    private static TemporaryDataHolder instance;

    private GpxParser.GpxRoute route;
    private String routeName;
    private MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis;

    private TemporaryDataHolder() {
    }

    public static TemporaryDataHolder getInstance() {
        if (instance == null) {
            instance = new TemporaryDataHolder();
        }
        return instance;
    }

    // Existing methods for route
    public void setRoute(GpxParser.GpxRoute route, String routeName) {
        this.route = route;
        this.routeName = routeName;
    }

    public boolean hasRoute() {
        return route != null;
    }

    public GpxParser.GpxRoute getRoute() {
        return route;
    }

    public String getRouteName() {
        return routeName;
    }

    // NEW: Methods for analysis
    public void setAnalysis(MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis analysis) {
        this.analysis = analysis;
    }

    public boolean hasAnalysis() {
        return analysis != null;
    }

    public MemoryOptimizedGpxEvaluator.OptimizedRouteAnalysis getAnalysis() {
        return analysis;
    }

    public void clearAnalysis() {
        this.analysis = null;
    }

    // Clear everything
    public void clear() {
        route = null;
        routeName = null;
        analysis = null;
    }
}