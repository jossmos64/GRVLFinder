package be.kuleuven.gt.grvlfinder.routing.pathfinding;

import be.kuleuven.gt.grvlfinder.routing.graph.RoadGraphNode;

/**
 * Node used in A* pathfinding algorithm
 */
public class PathNode {
    private final RoadGraphNode node;
    private PathNode parent;
    private double gScore; // Cost from start
    private double fScore; // Total estimated cost

    public PathNode(RoadGraphNode node, PathNode parent, double gScore, double fScore) {
        this.node = node;
        this.parent = parent;
        this.gScore = gScore;
        this.fScore = fScore;
    }

    public RoadGraphNode getNode() {
        return node;
    }

    public PathNode getParent() {
        return parent;
    }

    public void setParent(PathNode parent) {
        this.parent = parent;
    }

    public double getGScore() {
        return gScore;
    }

    public void setGScore(double gScore) {
        this.gScore = gScore;
    }

    public double getFScore() {
        return fScore;
    }

    public void setFScore(double fScore) {
        this.fScore = fScore;
    }
}