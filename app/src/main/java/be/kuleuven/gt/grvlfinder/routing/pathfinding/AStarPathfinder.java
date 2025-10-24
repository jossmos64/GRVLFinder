package be.kuleuven.gt.grvlfinder.routing.pathfinding;

import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import be.kuleuven.gt.grvlfinder.routing.graph.RoadGraphEdge;
import be.kuleuven.gt.grvlfinder.routing.graph.RoadGraphNode;

/**
 * A* pathfinding algorithm implementation
 */
public class AStarPathfinder {
    private static final String TAG = "AStarPathfinder";
    private static final int MAX_ITERATIONS = 10000;

    /**
     * Find shortest path between two nodes
     */
    public List<GeoPoint> findPath(RoadGraphNode start, RoadGraphNode end) {
        if (start == null || end == null) {
            Log.w(TAG, "Start or end node is null");
            return null;
        }

        PriorityQueue<PathNode> openSet = new PriorityQueue<>(
                (a, b) -> Double.compare(a.getFScore(), b.getFScore())
        );

        Map<RoadGraphNode, PathNode> allNodes = new HashMap<>();
        Set<RoadGraphNode> closedSet = new HashSet<>();

        double heuristic = start.distanceTo(end);
        PathNode startNode = new PathNode(start, null, 0, heuristic);
        openSet.add(startNode);
        allNodes.put(start, startNode);

        int iterations = 0;

        while (!openSet.isEmpty() && iterations < MAX_ITERATIONS) {
            iterations++;

            PathNode current = openSet.poll();

            if (current.getNode().equals(end)) {
                Log.d(TAG, "Path found in " + iterations + " iterations");
                return reconstructPath(current);
            }

            closedSet.add(current.getNode());

            // Explore neighbors
            for (RoadGraphEdge edge : current.getNode().getEdges()) {
                RoadGraphNode neighbor = edge.getToNode();

                if (closedSet.contains(neighbor)) {
                    continue;
                }

                double tentativeG = current.getGScore() + edge.getWeight();
                PathNode neighborNode = allNodes.get(neighbor);

                if (neighborNode == null) {
                    double h = neighbor.distanceTo(end);
                    neighborNode = new PathNode(neighbor, current, tentativeG, tentativeG + h);
                    allNodes.put(neighbor, neighborNode);
                    openSet.add(neighborNode);
                } else if (tentativeG < neighborNode.getGScore()) {
                    neighborNode.setGScore(tentativeG);
                    neighborNode.setFScore(tentativeG + neighbor.distanceTo(end));
                    neighborNode.setParent(current);

                    // Update priority queue
                    openSet.remove(neighborNode);
                    openSet.add(neighborNode);
                }
            }
        }

        Log.w(TAG, "No path found after " + iterations + " iterations");
        return null;
    }

    /**
     * Find path and include detailed road segments
     */
    public List<GeoPoint> findDetailedPath(RoadGraphNode start, RoadGraphNode end,
                                           GeoPoint actualStart, GeoPoint actualEnd) {
        List<PathNode> nodePath = findNodePath(start, end);
        if (nodePath == null || nodePath.isEmpty()) {
            return null;
        }

        List<GeoPoint> detailedPath = new ArrayList<>();
        detailedPath.add(actualStart);

        // Extract road segments between nodes
        for (int i = 0; i < nodePath.size() - 1; i++) {
            RoadGraphNode from = nodePath.get(i).getNode();
            RoadGraphNode to = nodePath.get(i + 1).getNode();

            // Find connecting edge
            RoadGraphEdge connectingEdge = findEdge(from, to);
            if (connectingEdge != null && connectingEdge.getRoad() != null) {
                List<GeoPoint> roadPoints = connectingEdge.getRoad().getPoints();
                List<GeoPoint> segment = extractSegment(roadPoints, from.getPoint(), to.getPoint());
                detailedPath.addAll(segment);
            }
        }

        detailedPath.add(actualEnd);
        return detailedPath;
    }

    private List<PathNode> findNodePath(RoadGraphNode start, RoadGraphNode end) {
        PriorityQueue<PathNode> openSet = new PriorityQueue<>(
                (a, b) -> Double.compare(a.getFScore(), b.getFScore())
        );

        Map<RoadGraphNode, PathNode> allNodes = new HashMap<>();
        Set<RoadGraphNode> closedSet = new HashSet<>();

        PathNode startNode = new PathNode(start, null, 0, start.distanceTo(end));
        openSet.add(startNode);
        allNodes.put(start, startNode);

        int iterations = 0;

        while (!openSet.isEmpty() && iterations < MAX_ITERATIONS) {
            iterations++;
            PathNode current = openSet.poll();

            if (current.getNode().equals(end)) {
                return reconstructNodePath(current);
            }

            closedSet.add(current.getNode());

            for (RoadGraphEdge edge : current.getNode().getEdges()) {
                RoadGraphNode neighbor = edge.getToNode();
                if (closedSet.contains(neighbor)) continue;

                double tentativeG = current.getGScore() + edge.getWeight();
                PathNode neighborNode = allNodes.get(neighbor);

                if (neighborNode == null) {
                    double h = neighbor.distanceTo(end);
                    neighborNode = new PathNode(neighbor, current, tentativeG, tentativeG + h);
                    allNodes.put(neighbor, neighborNode);
                    openSet.add(neighborNode);
                } else if (tentativeG < neighborNode.getGScore()) {
                    neighborNode.setGScore(tentativeG);
                    neighborNode.setFScore(tentativeG + neighbor.distanceTo(end));
                    neighborNode.setParent(current);
                    openSet.remove(neighborNode);
                    openSet.add(neighborNode);
                }
            }
        }

        return null;
    }

    private List<GeoPoint> reconstructPath(PathNode endNode) {
        List<GeoPoint> path = new ArrayList<>();
        PathNode current = endNode;

        while (current != null) {
            path.add(current.getNode().getPoint());
            current = current.getParent();
        }

        Collections.reverse(path);
        return path;
    }

    private List<PathNode> reconstructNodePath(PathNode endNode) {
        List<PathNode> path = new ArrayList<>();
        PathNode current = endNode;

        while (current != null) {
            path.add(current);
            current = current.getParent();
        }

        Collections.reverse(path);
        return path;
    }

    private RoadGraphEdge findEdge(RoadGraphNode from, RoadGraphNode to) {
        for (RoadGraphEdge edge : from.getEdges()) {
            if (edge.getToNode().equals(to)) {
                return edge;
            }
        }
        return null;
    }

    private List<GeoPoint> extractSegment(List<GeoPoint> roadPoints,
                                          GeoPoint startPoint, GeoPoint endPoint) {
        int startIdx = findClosestIndex(roadPoints, startPoint);
        int endIdx = findClosestIndex(roadPoints, endPoint);

        List<GeoPoint> segment = new ArrayList<>();

        if (startIdx <= endIdx) {
            for (int i = startIdx; i <= endIdx && i < roadPoints.size(); i++) {
                segment.add(roadPoints.get(i));
            }
        } else {
            for (int i = startIdx; i >= endIdx && i >= 0; i--) {
                segment.add(roadPoints.get(i));
            }
        }

        return segment;
    }

    private int findClosestIndex(List<GeoPoint> points, GeoPoint target) {
        int closestIdx = 0;
        double minDist = Double.MAX_VALUE;

        for (int i = 0; i < points.size(); i++) {
            double dist = points.get(i).distanceToAsDouble(target);
            if (dist < minDist) {
                minDist = dist;
                closestIdx = i;
            }
        }

        return closestIdx;
    }
}