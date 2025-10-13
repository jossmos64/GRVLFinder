package be.kuleuven.gt.grvlfinder.segments.favorite;

import org.osmdroid.util.GeoPoint;
import java.util.ArrayList;
import java.util.List;

public class FavoriteSegment {
    private String id;
    private String name;
    private List<GeoPoint> points;
    private long timestamp;

    public FavoriteSegment(String id, String name, List<GeoPoint> points) {
        this.id = id;
        this.name = name;
        this.points = new ArrayList<>(points);
        this.timestamp = System.currentTimeMillis();
    }

    public FavoriteSegment(String id, String name, List<GeoPoint> points, long timestamp) {
        this.id = id;
        this.name = name;
        this.points = new ArrayList<>(points);
        this.timestamp = timestamp;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public List<GeoPoint> getPoints() { return points; }
    public long getTimestamp() { return timestamp; }

    public void setName(String name) { this.name = name; }
}