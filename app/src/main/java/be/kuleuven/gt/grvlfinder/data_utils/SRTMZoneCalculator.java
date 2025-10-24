package be.kuleuven.gt.grvlfinder.data_utils;

import android.util.Log;
import java.util.HashSet;
import java.util.Set;

/**
 * Calculates SRTM zone codes for geographic coordinates
 * Single Responsibility: Zone code calculation logic
 */
public class SRTMZoneCalculator implements IZoneCalculator {
    private static final String TAG = "SRTMZoneCalculator";

    /**
     * Get all zone codes needed for a geographic region
     */
    @Override
    public Set<String> getZonesForRegion(double minLat, double maxLat, double minLon, double maxLon) {
        Set<String> zones = new HashSet<>();

        int minLatFloor = (int) Math.floor(minLat);
        int maxLatCeil = (int) Math.ceil(maxLat);
        int minLonFloor = (int) Math.floor(minLon);
        int maxLonCeil = (int) Math.ceil(maxLon);

        Log.d(TAG, "Region bounds: lat " + minLatFloor + " to " + maxLatCeil +
                ", lon " + minLonFloor + " to " + maxLonCeil);

        for (int lat = minLatFloor; lat <= maxLatCeil; lat++) {
            for (int lon = minLonFloor; lon <= maxLonCeil; lon++) {
                String zone = getZoneCode(lat, lon);
                if (zone != null) {
                    zones.add(zone);
                    Log.d(TAG, "  Lat " + lat + ", Lon " + lon + " -> Zone " + zone);
                }
            }
        }

        Log.d(TAG, "Region requires zones: " + zones);
        return zones;
    }

    /**
     * Get zone code for specific coordinate
     * Format: Letter + Number (e.g., M31, L30)
     */
    @Override
    public String getZoneCode(int lat, int lon) {
        String letter = getLetterForLatitude(lat, lon);
        if (letter == null) {
            return null;
        }

        int lonZone = calculateLongitudeZone(lon);
        String zone = String.format("%02d", lonZone);
        String result = letter + zone;

        Log.d(TAG, "Coordinate (" + lat + "°, " + lon + "°) -> Zone " + result);
        return result;
    }

    private int calculateLongitudeZone(int lon) {
        int lonZone = (lon + 180) / 6;
        if (lonZone < 0) lonZone = 0;
        if (lonZone > 59) lonZone = 59;
        return lonZone;
    }

    /**
     * Get latitude band letter based on viewfinderpanoramas.org tile map
     */
    private String getLetterForLatitude(int lat, int lon) {
        // Europe coverage (priority for Benelux region)
        if (lon >= -12 && lon <= 70) {
            if (lat >= 60 && lat < 66) return "P";
            else if (lat >= 50 && lat < 60) return "M";
            else if (lat >= 40 && lat < 50) return "L";
            else if (lat >= 35 && lat < 40) return "K";
        }

        // North America
        if (lon >= -180 && lon <= -50) {
            if (lat >= 60 && lat < 75) return "R";
            else if (lat >= 50 && lat < 60) return "Q";
            else if (lat >= 40 && lat < 50) return "O";
            else if (lat >= 30 && lat < 40) return "N";
            else if (lat >= 15 && lat < 30) return "I";
        }

        // South America
        if (lon >= -85 && lon <= -30) {
            if (lat >= 0 && lat < 15) return "I";
            else if (lat >= -60 && lat < 0) return "H";
        }

        // Africa
        if (lon >= -20 && lon <= 55) {
            if (lat >= 10 && lat < 40) return "G";
            else if (lat >= -35 && lat < 10) return "F";
        }

        // Asia
        if (lon >= 55 && lon <= 180) {
            if (lat >= 40 && lat < 75) return "E";
            else if (lat >= -10 && lat < 40) return "D";
        }

        // Australia/Oceania
        if (lon >= 110 && lon <= 180 && lat >= -50 && lat < 0) return "C";

        // Antarctica
        if (lat < -60) return "S";

        // Generic fallbacks
        if (lat >= 0) return "A";
        else return "B";
    }
}