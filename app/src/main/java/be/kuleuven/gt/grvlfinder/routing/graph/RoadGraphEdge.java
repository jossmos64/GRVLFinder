package be.kuleuven.gt.grvlfinder.routing.graph;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * Edge connecting two nodes in the road network
 */
public class RoadGraphEdge {
    private final RoadGraphNode toNode;
    private final double weight;
    private final PolylineResult road;

    public RoadGraphEdge(RoadGraphNode toNode, double weight, PolylineResult road) {
        this.toNode = toNode;
        this.weight = weight;
        this.road = road;
    }

    public RoadGraphNode getToNode() {
        return toNode;
    }

    public double getWeight() {
        return weight;
    }

    public PolylineResult getRoad() {
        return road;
    }

    public double getDistance() {
        return weight;
    }
}