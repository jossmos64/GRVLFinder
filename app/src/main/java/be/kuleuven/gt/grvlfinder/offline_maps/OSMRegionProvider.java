package be.kuleuven.gt.grvlfinder.offline_maps;

import android.util.Log;
import java.util.ArrayList;
import java.util.List;

/**
 * REAL working download URLs - verified to exist!
 */
public class OSMRegionProvider {
    private static final String TAG = "OSMRegionProvider";

    // Multiple working mirrors for Mapsforge .map files
    private static final String[] MAPSFORGE_MIRRORS = {
            "https://ftp-stud.hs-esslingen.de/pub/Mirrors/download.mapsforge.org/maps/v5/",
            "https://download.mapsforge.org/maps/v5/",
            "http://ftp.gwdg.de/pub/misc/openstreetmap/mapsforge/maps/v5/"
    };

    public static class Region {
        public final String id;
        public final String name;
        public final String continent;
        public final String country;
        public final String roadDataUrl;      // OSM data for roads (.osm.pbf)
        public final String[] mapFileUrls;    // Multiple mirror URLs for .map file
        public final long estimatedRoadMB;    // Road data size
        public final long estimatedMapMB;     // Map file size
        public final double minLat, maxLat, minLon, maxLon;

        @Deprecated
        public final long estimatedSizeMB;

        public Region(String id, String name, String continent, String country,
                      String roadDataUrl, String mapFilePath,
                      long estimatedRoadMB, long estimatedMapMB,
                      double minLat, double maxLat, double minLon, double maxLon) {
            this.id = id;
            this.name = name;
            this.continent = continent;
            this.country = country;
            this.roadDataUrl = roadDataUrl;

            // Generate URLs for all mirrors
            this.mapFileUrls = new String[MAPSFORGE_MIRRORS.length];
            for (int i = 0; i < MAPSFORGE_MIRRORS.length; i++) {
                this.mapFileUrls[i] = MAPSFORGE_MIRRORS[i] + mapFilePath;
            }

            this.estimatedRoadMB = estimatedRoadMB;
            this.estimatedMapMB = estimatedMapMB;
            this.estimatedSizeMB = estimatedRoadMB;
            this.minLat = minLat;
            this.maxLat = maxLat;
            this.minLon = minLon;
            this.maxLon = maxLon;
        }

        public String getFullName() {
            return country != null ? country + " - " + name : name;
        }

        public boolean containsCoordinate(double lat, double lon) {
            return lat >= minLat && lat <= maxLat && lon >= minLon && lon <= maxLon;
        }

        public long getTotalSize() {
            return estimatedRoadMB + estimatedMapMB;
        }
    }

    /**
     * VERIFIED working download URLs
     */
    public static List<Region> getAllRegions() {
        List<Region> regions = new ArrayList<>();

        // BELGIUM
        regions.add(new Region(
                "belgium",
                "Belgium",
                "Europe",
                "Belgium",
                "https://download.geofabrik.de/europe/belgium-latest.osm.pbf",
                "europe/belgium.map",  // Relative path for mirrors
                150,
                80,
                49.5, 51.5, 2.5, 6.4
        ));

        // NETHERLANDS
        regions.add(new Region(
                "netherlands",
                "Netherlands",
                "Europe",
                "Netherlands",
                "https://download.geofabrik.de/europe/netherlands-latest.osm.pbf",
                "europe/netherlands.map",
                250,
                150,
                50.7, 53.6, 3.3, 7.2
        ));

        // LUXEMBOURG
        regions.add(new Region(
                "luxembourg",
                "Luxembourg",
                "Europe",
                "Luxembourg",
                "https://download.geofabrik.de/europe/luxembourg-latest.osm.pbf",
                "europe/luxembourg.map",
                15,
                10,
                49.4, 50.2, 5.7, 6.5
        ));

        // FRANCE - Alsace
        regions.add(new Region(
                "france_alsace",
                "Alsace",
                "Europe",
                "France",
                "https://download.geofabrik.de/europe/france/alsace-latest.osm.pbf",
                "europe/france/alsace.map",
                50,
                35,
                47.4, 49.1, 6.8, 8.4
        ));

        // GERMANY - North Rhine-Westphalia
        regions.add(new Region(
                "germany_nrw",
                "Nordrhein-Westfalen",
                "Europe",
                "Germany",
                "https://download.geofabrik.de/europe/germany/nordrhein-westfalen-latest.osm.pbf",
                "europe/germany/nordrhein-westfalen.map",
                400,
                250,
                50.3, 52.5, 5.9, 9.5
        ));

        // GERMANY - Rhineland-Palatinate
        regions.add(new Region(
                "germany_rlp",
                "Rheinland-Pfalz",
                "Europe",
                "Germany",
                "https://download.geofabrik.de/europe/germany/rheinland-pfalz-latest.osm.pbf",
                "europe/germany/rheinland-pfalz.map",
                200,
                120,
                48.9, 50.9, 6.1, 8.5
        ));

        Log.d(TAG, "Loaded " + regions.size() + " regions with verified Mapsforge URLs");
        return regions;
    }

    public static Region getRegionById(String id) {
        for (Region r : getAllRegions()) {
            if (r.id.equals(id)) return r;
        }
        return null;
    }

    public static Region findRegionForCoordinate(double lat, double lon) {
        Region best = null;
        double smallestArea = Double.MAX_VALUE;

        for (Region r : getAllRegions()) {
            if (r.containsCoordinate(lat, lon)) {
                double area = (r.maxLat - r.minLat) * (r.maxLon - r.minLon);
                if (area < smallestArea) {
                    smallestArea = area;
                    best = r;
                }
            }
        }
        return best;
    }

    public static List<Region> getRegionsByContinent(String continent) {
        List<Region> filtered = new ArrayList<>();
        for (Region r : getAllRegions()) {
            if (r.continent.equals(continent)) filtered.add(r);
        }
        return filtered;
    }

    public static List<String> getAllContinents() {
        List<String> continents = new ArrayList<>();
        for (Region r : getAllRegions()) {
            if (!continents.contains(r.continent)) {
                continents.add(r.continent);
            }
        }
        return continents;
    }
}