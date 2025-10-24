package be.kuleuven.gt.grvlfinder.routing.graph;

import org.osmdroid.util.GeoPoint;
import java.util.ArrayList;
import java.util.List;

/**
 * Node in the road network graph
 */
public class RoadGraphNode {
    private final GeoPoint point;
    private final List<RoadGraphEdge> edges;

    public RoadGraphNode(GeoPoint point) {
        this.point = point;
        this.edges = new ArrayList<>();
    }

    public void addEdge(RoadGraphEdge edge) {
        edges.add(edge);
    }

    public GeoPoint getPoint() {
        return point;
    }

    public List<RoadGraphEdge> getEdges() {
        return edges;
    }

    public double distanceTo(RoadGraphNode other) {
        return point.distanceToAsDouble(other.point);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RoadGraphNode)) return false;
        RoadGraphNode that = (RoadGraphNode) o;
        return point.equals(that.point);
    }

    @Override
    public int hashCode() {
        return point.hashCode();
    }
}