package be.kuleuven.gt.grvlfinder.weather.analyzer;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

/**
 * Calculates weather-based score penalties for different road surfaces
 */
public class WeatherScoreCalculator {
    private static final int MIN_RAINY_DAYS = 2;

    /**
     * Calculate weather-based score penalty for roads
     * Returns negative value to penalize muddy conditions on unpaved roads
     */
    public int calculatePenalty(WeatherCondition condition, String surfaceType) {
        if (condition == null || !condition.isMuddy() || surfaceType == null) {
            return 0;
        }

        String surface = surfaceType.toLowerCase();

        // Dirt/unpaved roads get heavy penalty when muddy
        if (isDirtSurface(surface)) {
            int excessDays = condition.getRainyDaysCount() - MIN_RAINY_DAYS;
            return -15 - (excessDays * 5); // -15 to -35 penalty
        }

        // Gravel roads get moderate penalty when muddy
        if (isGravelSurface(surface)) {
            int excessDays = condition.getRainyDaysCount() - MIN_RAINY_DAYS;
            return -8 - (excessDays * 2); // -8 to -16 penalty
        }

        // Paved roads not affected
        return 0;
    }

    /**
     * Get warning message for specific surface type
     */
    public String getWarningForSurface(WeatherCondition condition, String surfaceType) {
        if (condition == null || !condition.isMuddy() || surfaceType == null) {
            return null;
        }

        String surface = surfaceType.toLowerCase();

        if (isDirtSurface(surface)) {
            return String.format("⚠️ High mud risk - %d rainy days recently",
                    condition.getRainyDaysCount());
        }

        if (isGravelSurface(surface)) {
            return String.format("⚠️ Moderate mud risk - %d rainy days recently",
                    condition.getRainyDaysCount());
        }

        return null;
    }

    private boolean isDirtSurface(String surface) {
        return surface.contains("dirt") ||
                surface.contains("ground") ||
                surface.contains("earth") ||
                surface.contains("unpaved");
    }

    private boolean isGravelSurface(String surface) {
        return surface.contains("gravel") ||
                surface.contains("compacted");
    }
}