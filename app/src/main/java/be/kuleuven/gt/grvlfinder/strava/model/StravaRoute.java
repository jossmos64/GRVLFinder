package be.kuleuven.gt.grvlfinder.strava.model;

import org.json.JSONObject;

/**
 * Model class representing a Strava route.
 * Contains all relevant route information from Strava API.
 */
public class StravaRoute {
    private final String id;
    private final String name;
    private final String description;
    private final double distance;
    private final double elevationGain;
    private final String type;
    private final boolean isPrivate;
    private final String createdAt;
    private final String updatedAt;

    public StravaRoute(JSONObject json) throws Exception {
        this.id = String.valueOf(json.getLong("id"));
        this.name = json.optString("name", "Unnamed Route");
        this.description = json.optString("description", "");
        this.distance = json.optDouble("distance", 0);
        this.elevationGain = json.optDouble("elevation_gain", 0);
        this.type = json.optString("type", "");
        this.isPrivate = json.optBoolean("private", true);
        this.createdAt = json.optString("created_at", "");
        this.updatedAt = json.optString("updated_at", "");
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public double getDistance() {
        return distance;
    }

    public double getElevationGain() {
        return elevationGain;
    }

    public String getType() {
        return type;
    }

    public boolean isPrivate() {
        return isPrivate;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Get formatted distance in kilometers
     */
    public String getDistanceKm() {
        return String.format("%.1f km", distance / 1000);
    }

    /**
     * Get formatted elevation gain
     */
    public String getElevationGainFormatted() {
        return String.format("%.0f m", elevationGain);
    }

    /**
     * Get privacy status as readable string
     */
    public String getPrivacyStatus() {
        return isPrivate ? "Private" : "Public";
    }

    @Override
    public String toString() {
        return name + " (" + getDistanceKm() +
                (isPrivate ? " - Private" : " - Public") + ")";
    }
}