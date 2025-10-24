package be.kuleuven.gt.grvlfinder.weather.model;

/**
 * Model class representing weather data for a single day
 */
public class DailyWeather {
    private static final double RAIN_THRESHOLD_MM = 5.0;

    private String date;
    private double precipitationMm;
    private boolean isRainy;

    public DailyWeather(String date, double precipitation) {
        this.date = date;
        this.precipitationMm = precipitation;
        this.isRainy = precipitation >= RAIN_THRESHOLD_MM;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public double getPrecipitationMm() {
        return precipitationMm;
    }

    public void setPrecipitationMm(double precipitationMm) {
        this.precipitationMm = precipitationMm;
        this.isRainy = precipitationMm >= RAIN_THRESHOLD_MM;
    }

    public boolean isRainy() {
        return isRainy;
    }

    public String getShortDate() {
        return date.length() >= 5 ? date.substring(5) : date;
    }
}