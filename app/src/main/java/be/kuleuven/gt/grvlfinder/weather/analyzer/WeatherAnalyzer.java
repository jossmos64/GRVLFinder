package be.kuleuven.gt.grvlfinder.weather.analyzer;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Analyzes weather conditions and determines impact on roads
 */
public class WeatherAnalyzer {
    private static final int MIN_RAINY_DAYS = 2;

    /**
     * Analyze weather condition and set muddy status
     */
    public void analyzeCondition(WeatherCondition condition) {
        if (condition == null) {
            return;
        }

        condition.setMuddy(condition.getRainyDaysCount() >= MIN_RAINY_DAYS);

        if (condition.isMuddy()) {
            condition.setWarningMessage(String.format(
                    "⚠️ Recent rain (%d days): Unpaved roads may be muddy",
                    condition.getRainyDaysCount()));
        } else {
            condition.setWarningMessage("✓ Good conditions: Limited recent rain");
        }
    }

    /**
     * Check if conditions are suitable for riding
     */
    public boolean isGoodForRiding(WeatherCondition condition) {
        return condition != null && !condition.isMuddy();
    }

    /**
     * Get severity level (0-3) where 0 is no impact, 3 is severe
     */
    public int getSeverityLevel(WeatherCondition condition) {
        if (condition == null || !condition.isMuddy()) {
            return 0;
        }

        int rainyDays = condition.getRainyDaysCount();
        if (rainyDays >= 5) {
            return 3; // Severe
        } else if (rainyDays >= 3) {
            return 2; // Moderate
        } else {
            return 1; // Mild
        }
    }
}