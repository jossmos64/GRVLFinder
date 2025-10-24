package be.kuleuven.gt.grvlfinder.mud_analysis;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Soil data service using ISRIC SoilGrids v2.0 API
 * Retrieves sand, silt, clay, and organic carbon content for mud susceptibility analysis
 *
 * Data: © ISRIC (CC-BY 4.0)
 * API Docs: https://rest.isric.org/soilgrids/v2.0/docs
 */
/**
 * @deprecated Use {@link EnhancedOfflineSoilService} instead.
 * API-based soil service. Offline GeoTIFF service is preferred.
 */
@Deprecated
public class SoilService {
    private static final String TAG = "SoilService";
    private static final String SOILGRIDS_URL = "https://rest.isric.org/soilgrids/v2.0/properties/query";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    // Soil properties to fetch (0-5cm depth)
    private static final String PROPERTIES = "sand,silt,clay,soc"; // soc = soil organic carbon
    private static final String DEPTH = "0-5cm"; // Surface layer most relevant for mud

    public interface SoilCallback {
        void onSoilDataReceived(SoilData soilData);
        void onError(String error);
    }

    /**
     * Soil data container with texture components
     */
    public static class SoilData {
        public double sandPercent;      // Coarse particles (0.05-2mm)
        public double siltPercent;      // Medium particles (0.002-0.05mm)
        public double clayPercent;      // Fine particles (<0.002mm)
        public double organicCarbon;    // Organic carbon content (g/kg)
        public GeoPoint location;

        // Derived values
        public double fineParticleFraction; // silt + clay
        public String textureClass;

        public SoilData() {
            this.sandPercent = 0;
            this.siltPercent = 0;
            this.clayPercent = 0;
            this.organicCarbon = 0;
        }

        /**
         * Calculate fine particle fraction (silt + clay)
         * Higher values = more prone to mud
         */
        public void calculateDerivedValues() {
            fineParticleFraction = siltPercent + clayPercent;
            textureClass = determineTextureClass();
        }

        /**
         * Determine USDA soil texture class
         */
        private String determineTextureClass() {
            if (clayPercent >= 40) {
                return "Clay";
            } else if (clayPercent >= 27 && siltPercent < 40) {
                return "Clay Loam";
            } else if (clayPercent >= 20 && siltPercent >= 40) {
                return "Silty Clay Loam";
            } else if (siltPercent >= 80) {
                return "Silt";
            } else if (siltPercent >= 50) {
                return "Silt Loam";
            } else if (sandPercent >= 85) {
                return "Sand";
            } else if (sandPercent >= 70) {
                return "Loamy Sand";
            } else if (sandPercent >= 43) {
                return "Sandy Loam";
            } else {
                return "Loam";
            }
        }

        /**
         * Get mud susceptibility based on texture alone
         * 0.0 = low (sandy), 1.0 = very high (heavy clay)
         */
        public double getTextureMudFactor() {
            // Fine particles (silt + clay) are primary factor
            // Clay is more problematic than silt
            double fineFactor = (siltPercent * 0.6 + clayPercent * 1.0) / 100.0;

            // Organic matter can increase water retention
            double organicFactor = Math.min(organicCarbon / 50.0, 0.2); // Max 0.2 contribution

            return Math.min(fineFactor + organicFactor, 1.0);
        }

        public String getSummary() {
            return String.format(Locale.US,
                    "Texture: %s\n" +
                            "Sand: %.1f%% | Silt: %.1f%% | Clay: %.1f%%\n" +
                            "Organic C: %.1f g/kg\n" +
                            "Fine particles: %.1f%% (mud-forming)",
                    textureClass,
                    sandPercent, siltPercent, clayPercent,
                    organicCarbon,
                    fineParticleFraction);
        }
    }

    /**
     * Fetch soil data for a specific location
     */
    public static void fetchSoilData(GeoPoint location, SoilCallback callback) {
        if (location == null) {
            if (callback != null) {
                new Handler(Looper.getMainLooper()).post(() ->
                        callback.onError("No location provided"));
            }
            return;
        }

        Log.d(TAG, String.format("Fetching soil data for: %.6f, %.6f",
                location.getLatitude(), location.getLongitude()));

        executor.execute(() -> {
            fetchSoilDataWithRetry(location, callback, 0, 3); // Max 3 retries
        });
    }

    private static void fetchSoilDataWithRetry(GeoPoint location, SoilCallback callback,
                                               int attemptNumber, int maxAttempts) {
        try {
            // Build API URL
            String urlStr = String.format(Locale.US,
                    "%s?lon=%.6f&lat=%.6f&property=%s&depth=%s&value=mean",
                    SOILGRIDS_URL,
                    location.getLongitude(),
                    location.getLatitude(),
                    PROPERTIES,
                    DEPTH);

            Log.d(TAG, "SoilGrids API attempt " + (attemptNumber + 1) + ": " + urlStr);

            // Fetch data
            String response = fetchUrl(urlStr);

            // Parse response
            SoilData soilData = parseSoilResponse(response);
            soilData.location = location;
            soilData.calculateDerivedValues();

            Log.d(TAG, String.format("✓ Soil data retrieved: Sand=%.1f%% Silt=%.1f%% Clay=%.1f%%",
                    soilData.sandPercent, soilData.siltPercent, soilData.clayPercent));

            // Success - return on main thread
            if (callback != null) {
                new Handler(Looper.getMainLooper()).post(() ->
                        callback.onSoilDataReceived(soilData));
            }

        } catch (Exception e) {
            Log.e(TAG, "Attempt " + (attemptNumber + 1) + " failed: " + e.getMessage());

            // Retry logic
            if (attemptNumber < maxAttempts - 1) {
                int delayMs = (int) Math.pow(2, attemptNumber) * 1000; // 1s, 2s, 4s
                Log.d(TAG, "Retrying in " + delayMs + "ms...");

                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }

                fetchSoilDataWithRetry(location, callback, attemptNumber + 1, maxAttempts);
            } else {
                // All retries failed
                Log.e(TAG, "All retry attempts failed", e);
                if (callback != null) {
                    new Handler(Looper.getMainLooper()).post(() ->
                            callback.onError("Soil data unavailable: " + e.getMessage()));
                }
            }
        }
    }

    /**
     * Fetch URL content
     */
    private static String fetchUrl(String urlStr) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", "GRVLFinder-Android/1.0");
            conn.setRequestProperty("Accept", "application/json");

            int responseCode = conn.getResponseCode();
            if (responseCode != 200) {
                throw new Exception("HTTP " + responseCode);
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream()));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            return response.toString();

        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /**
     * Parse SoilGrids JSON response
     * Format: { "properties": { "layers": [ { "name": "sand", "depths": [...], "values": [...] } ] } }
     */
    private static SoilData parseSoilResponse(String jsonStr) throws Exception {
        SoilData data = new SoilData();

        JSONObject root = new JSONObject(jsonStr);

        // Check if we have properties
        if (!root.has("properties")) {
            throw new Exception("No soil data available for this location");
        }

        JSONObject properties = root.getJSONObject("properties");

        if (!properties.has("layers")) {
            throw new Exception("Invalid soil data structure");
        }

        // Parse each layer (sand, silt, clay, soc)
        org.json.JSONArray layers = properties.getJSONArray("layers");

        for (int i = 0; i < layers.length(); i++) {
            JSONObject layer = layers.getJSONObject(i);
            String name = layer.getString("name");

            // Get depths array to find 0-5cm
            org.json.JSONArray depths = layer.getJSONArray("depths");

            for (int j = 0; j < depths.length(); j++) {
                JSONObject depth = depths.getJSONObject(j);
                String range = depth.getString("range");

                if (range.equals(DEPTH)) {
                    JSONObject values = depth.getJSONObject("values");
                    double mean = values.getDouble("mean");

                    // Convert from g/kg to percentage for sand/silt/clay
                    // SOC is already in g/kg
                    switch (name) {
                        case "sand":
                            data.sandPercent = mean / 10.0; // g/kg to %
                            break;
                        case "silt":
                            data.siltPercent = mean / 10.0;
                            break;
                        case "clay":
                            data.clayPercent = mean / 10.0;
                            break;
                        case "soc":
                            data.organicCarbon = mean; // Already in g/kg
                            break;
                    }
                    break;
                }
            }
        }

        return data;
    }

    /**
     * Quick check if soil is likely to be muddy based on texture
     */
    public static boolean isHighMudRisk(SoilData soil) {
        return soil.fineParticleFraction > 60; // >60% silt+clay = high mud risk
    }

    /**
     * Get mud risk category
     */
    public static String getMudRiskCategory(SoilData soil) {
        double finePercent = soil.fineParticleFraction;

        if (finePercent > 70) {
            return "Very High";
        } else if (finePercent > 50) {
            return "High";
        } else if (finePercent > 30) {
            return "Moderate";
        } else {
            return "Low";
        }
    }
}