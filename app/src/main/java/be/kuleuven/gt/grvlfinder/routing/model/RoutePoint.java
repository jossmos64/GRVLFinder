package be.kuleuven.gt.grvlfinder.routing.model;

import org.osmdroid.util.GeoPoint;

/**
 * Immutable wrapper for GeoPoint with elevation data
 */
public class RoutePoint {
    private final double latitude;
    private final double longitude;
    private final double altitude;

    public RoutePoint(double latitude, double longitude) {
        this(latitude, longitude, 0.0);
    }

    public RoutePoint(double latitude, double longitude, double altitude) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.altitude = altitude;
    }

    public RoutePoint(GeoPoint geoPoint) {
        this.latitude = geoPoint.getLatitude();
        this.longitude = geoPoint.getLongitude();
        this.altitude = geoPoint.getAltitude();
    }

    public GeoPoint toGeoPoint() {
        GeoPoint point = new GeoPoint(latitude, longitude);
        point.setAltitude(altitude);
        return point;
    }

    public RoutePoint withAltitude(double altitude) {
        return new RoutePoint(latitude, longitude, altitude);
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public double getAltitude() {
        return altitude;
    }

    public double distanceTo(RoutePoint other) {
        GeoPoint thisPoint = new GeoPoint(latitude, longitude);
        GeoPoint otherPoint = new GeoPoint(other.latitude, other.longitude);
        return thisPoint.distanceToAsDouble(otherPoint);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RoutePoint)) return false;
        RoutePoint that = (RoutePoint) o;
        return Double.compare(that.latitude, latitude) == 0 &&
                Double.compare(that.longitude, longitude) == 0;
    }

    @Override
    public int hashCode() {
        long latBits = Double.doubleToLongBits(latitude);
        long lonBits = Double.doubleToLongBits(longitude);
        return (int) (latBits ^ (latBits >>> 32) ^ lonBits ^ (lonBits >>> 32));
    }

    public String toKey() {
        return String.format("%.6f,%.6f", latitude, longitude);
    }
}