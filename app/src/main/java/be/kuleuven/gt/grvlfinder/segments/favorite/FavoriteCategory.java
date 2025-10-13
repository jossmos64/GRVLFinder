package be.kuleuven.gt.grvlfinder.segments.favorite;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FavoriteCategory {
    private String id;
    private String name;
    private List<String> segmentIds; // References to segment IDs in this category
    private long timestamp;

    public FavoriteCategory(String name) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.segmentIds = new ArrayList<>();
        this.timestamp = System.currentTimeMillis();
    }

    public FavoriteCategory(String id, String name, List<String> segmentIds, long timestamp) {
        this.id = id;
        this.name = name;
        this.segmentIds = new ArrayList<>(segmentIds);
        this.timestamp = timestamp;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public List<String> getSegmentIds() { return new ArrayList<>(segmentIds); }
    public long getTimestamp() { return timestamp; }

    public void setName(String name) {
        this.name = name;
    }

    public void addSegment(String segmentId) {
        if (!segmentIds.contains(segmentId)) {
            segmentIds.add(segmentId);
        }
    }

    public void removeSegment(String segmentId) {
        segmentIds.remove(segmentId);
    }

    public boolean containsSegment(String segmentId) {
        return segmentIds.contains(segmentId);
    }

    public int getSegmentCount() {
        return segmentIds.size();
    }
}