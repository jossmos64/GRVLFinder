package be.kuleuven.gt.grvlfinder.offline_maps;

/**
 * Interfaces for OSM download components
 * SIMPLIFIED: Removed IOSMFileDownloader since we no longer download tile files
 */

/**
 * Interface for progress updates during download
 */
interface ProgressCallback {
    void onProgress(int percentage, String status);
}

// Removed IOSMFileDownloader - no longer needed
// Removed IOSMRegionChecker - replaced by direct database checks