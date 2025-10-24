package be.kuleuven.gt.grvlfinder.weather.model;

import org.osmdroid.util.GeoPoint;
import java.util.ArrayList;
import java.util.List;

/**
 * Model class representing weather conditions over a period
 */
public class WeatherCondition {
    private static final int DAYS_TO_ANALYZE = 7;

    private int rainyDaysCount;
    private double totalPrecipitationMm;
    private boolean isMuddy;
    private String warningMessage;
    private List<DailyWeather> dailyData;
    private GeoPoint location;

    public WeatherCondition() {
        this.dailyData = new ArrayList<>();
    }

    public int getRainyDaysCount() {
        return rainyDaysCount;
    }

    public void setRainyDaysCount(int rainyDaysCount) {
        this.rainyDaysCount = rainyDaysCount;
    }

    public double getTotalPrecipitationMm() {
        return totalPrecipitationMm;
    }

    public void setTotalPrecipitationMm(double totalPrecipitationMm) {
        this.totalPrecipitationMm = totalPrecipitationMm;
    }

    public boolean isMuddy() {
        return isMuddy;
    }

    public void setMuddy(boolean muddy) {
        isMuddy = muddy;
    }

    public String getWarningMessage() {
        return warningMessage;
    }

    public void setWarningMessage(String warningMessage) {
        this.warningMessage = warningMessage;
    }

    public List<DailyWeather> getDailyData() {
        return dailyData;
    }

    public void setDailyData(List<DailyWeather> dailyData) {
        this.dailyData = dailyData;
    }

    public void addDailyWeather(DailyWeather day) {
        this.dailyData.add(day);
    }

    public GeoPoint getLocation() {
        return location;
    }

    public void setLocation(GeoPoint location) {
        this.location = location;
    }

    public void addPrecipitation(double amount) {
        this.totalPrecipitationMm += amount;
    }

    public void incrementRainyDays() {
        this.rainyDaysCount++;
    }

    public String getDetailedReport() {
        StringBuilder report = new StringBuilder();
        report.append(String.format("Past %d days:\n", DAYS_TO_ANALYZE));
        report.append(String.format("• Rainy days: %d\n", rainyDaysCount));
        report.append(String.format("• Total precipitation: %.1f mm\n", totalPrecipitationMm));

        if (isMuddy) {
            report.append("\n⚠️ Warning: Unpaved roads may be muddy");
        }

        return report.toString();
    }
}