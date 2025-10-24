package be.kuleuven.gt.grvlfinder.mud_analysis;

import org.osmdroid.util.GeoPoint;

/**
 * Enhanced soil data structure with all properties from GeoTIFF rasters
 * Includes properties from both 0-5cm and 5-15cm depths
 */
public class EnhancedSoilData {
    public GeoPoint location;

    // Texture (0-5cm depth, in %)
    public double clayPercent;
    public double siltPercent;
    public double sandPercent;

    // Bulk density (0-5cm, in g/cm³)
    public double bulkDensity;

    // Coarse fragments (0-5cm, in %)
    public double coarseFragmentsPercent;

    // Organic carbon (both depths, in g/kg)
    public double organicCarbon0_5;
    public double organicCarbon5_15;

    // Volumetric water content at field capacity (0-5cm, in cm³/cm³)
    public double volWater33kPa;

    // Volumetric water content at wilting point (0-5cm, in cm³/cm³)
    public double volWater1500kPa;

    // Derived properties
    public double fineParticleFraction;  // (clay + silt) / (clay + silt + sand)
    public String textureClass;

    public EnhancedSoilData() {
        this.clayPercent = 0.0;
        this.siltPercent = 0.0;
        this.sandPercent = 0.0;
        this.bulkDensity = 0.0;
        this.coarseFragmentsPercent = 0.0;
        this.organicCarbon0_5 = 0.0;
        this.organicCarbon5_15 = 0.0;
        this.volWater33kPa = 0.0;
        this.volWater1500kPa = 0.0;
    }

    /**
     * Calculate derived properties
     */
    public void calculateDerivedValues() {
        double total = clayPercent + siltPercent + sandPercent;

        if (total > 0) {
            fineParticleFraction = (clayPercent + siltPercent) / total;
            textureClass = determineTextureClass();
        } else {
            fineParticleFraction = 0.0;
            textureClass = "Unknown";
        }
    }

    /**
     * Determine USDA texture class from percentages
     */
    private String determineTextureClass() {
        double total = clayPercent + siltPercent + sandPercent;
        if (total < 10) return "Unknown";

        // Normalize to 100%
        double clay = (clayPercent / total) * 100;
        double silt = (siltPercent / total) * 100;
        double sand = (sandPercent / total) * 100;

        // Simplified USDA texture triangle
        if (clay >= 40) {
            if (silt >= 40) return "Silty Clay";
            if (sand >= 45) return "Sandy Clay";
            return "Clay";
        } else if (clay >= 27) {
            if (sand >= 20 && sand < 45) return "Clay Loam";
            if (sand >= 45) return "Sandy Clay Loam";
            if (silt >= 40) return "Silty Clay Loam";
            return "Clay Loam";
        } else if (clay >= 20) {
            if (sand >= 45) return "Sandy Clay Loam";
            return "Loam";
        } else if (silt >= 80) {
            return "Silt";
        } else if (silt >= 50) {
            return "Silt Loam";
        } else if (sand >= 85) {
            return "Sand";
        } else if (sand >= 70) {
            return "Loamy Sand";
        } else if (sand >= 52) {
            return "Sandy Loam";
        } else {
            return "Loam";
        }
    }

    /**
     * Get available water capacity (AWC)
     * AWC = Field capacity - Wilting point
     */
    public double getAvailableWaterCapacity() {
        return Math.max(0, volWater33kPa - volWater1500kPa);
    }

    /**
     * Check if data is valid
     */
    public boolean isValid() {
        return (clayPercent > 0 || siltPercent > 0 || sandPercent > 0);
    }

    @Override
    public String toString() {
        return String.format("Soil: %s (Clay=%.1f%%, Silt=%.1f%%, Sand=%.1f%%, OC=%.2f g/kg, BD=%.2f g/cm³, AWC=%.3f)",
                textureClass, clayPercent, siltPercent, sandPercent,
                (organicCarbon0_5 + organicCarbon5_15) / 2.0,
                bulkDensity, getAvailableWaterCapacity());
    }
}