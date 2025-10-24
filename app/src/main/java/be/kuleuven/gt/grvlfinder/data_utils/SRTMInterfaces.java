package be.kuleuven.gt.grvlfinder.data_utils;

import java.io.File;
import java.util.Set;

/**
 * Interface for calculating SRTM zone codes
 */
interface IZoneCalculator {
    Set<String> getZonesForRegion(double minLat, double maxLat, double minLon, double maxLon);
    String getZoneCode(int lat, int lon);
}

/**
 * Interface for downloading files
 */
interface IFileDownloader {
    boolean downloadAndExtractZone(String zoneCode);
}

/**
 * Interface for checking zone availability
 */
interface IZoneChecker {
    boolean isZoneDownloaded(String zoneCode);
}

/**
 * Interface for HTTP downloads
 */
interface IHttpDownloader {
    boolean downloadFile(String url, File destination);
}

/**
 * Interface for ZIP extraction
 */
interface IZipExtractor {
    int extractAllHgtFromZip(File zipFile);
}