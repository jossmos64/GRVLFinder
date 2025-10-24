package be.kuleuven.gt.grvlfinder.weather.api;

import android.util.Log;
import org.osmdroid.util.GeoPoint;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * HTTP client for Open-Meteo weather API
 */
public class WeatherApiClient {
    private static final String TAG = "WeatherApiClient";
    private static final String OPEN_METEO_URL = "https://api.open-meteo.com/v1/forecast";
    private static final int DAYS_TO_ANALYZE = 7;
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 10000;

    /**
     * Build API URL for weather data request
     */
    public String buildApiUrl(GeoPoint location) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        String endDate = dateFormat.format(cal.getTime());

        cal.add(Calendar.DAY_OF_YEAR, -DAYS_TO_ANALYZE);
        String startDate = dateFormat.format(cal.getTime());

        return String.format(Locale.US,
                "%s?latitude=%.6f&longitude=%.6f&start_date=%s&end_date=%s&daily=precipitation_sum&timezone=auto",
                OPEN_METEO_URL,
                location.getLatitude(),
                location.getLongitude(),
                startDate,
                endDate);
    }

    /**
     * Fetch weather data from API
     */
    public String fetchWeatherData(String apiUrl) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(apiUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "GRVLFinder-Android/1.0");

            int responseCode = conn.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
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
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}