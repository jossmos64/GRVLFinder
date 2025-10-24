package be.kuleuven.gt.grvlfinder.data_utils;

import android.content.Context;

/**
 * Factory for creating SRTMTileDownloader with all dependencies
 * Follows Dependency Inversion Principle - makes testing easier
 */
public class SRTMDownloaderFactory {

    /**
     * Create a standard SRTM downloader with default dependencies
     */
    public static SRTMTileDownloader create(Context context) {
        return new SRTMTileDownloader(context);
    }

    /**
     * Create a downloader with custom dependencies (for testing)
     */
    public static SRTMTileDownloader createCustom(
            Context context,
            SRTMZoneCalculator calculator,
            SRTMFileDownloader fileDownloader,
            SRTMZoneChecker checker) {
        return new SRTMTileDownloader(context, calculator, fileDownloader, checker);
    }
}