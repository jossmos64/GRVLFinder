package be.kuleuven.gt.grvlfinder.routing.graph;

import android.util.Log;

import org.osmdroid.util.GeoPoint;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * Road network graph builder and manager
 */
public class RoadNetworkGraph {
    private static final String TAG = "RoadNetworkGraph";
    private static final double SNAP_DISTANCE_METERS = 100.0;
    private static final int COORDINATE_PRECISION = 6;

    private final Map<String, RoadGraphNode> nodes;

    public RoadNetworkGraph() {
        this.nodes = new HashMap<>();
    }

    /**
     * Build graph from road polylines
     */
    public void buildFromRoads(List<PolylineResult> roads) {
        nodes.clear();

        for (PolylineResult road : roads) {
            List<GeoPoint> points = road.getPoints();

            for (int i = 0; i < points.size() - 1; i++) {
                GeoPoint p1 = points.get(i);
                GeoPoint p2 = points.get(i + 1);

                RoadGraphNode n1 = getOrCreateNode(p1);
                RoadGraphNode n2 = getOrCreateNode(p2);

                double distance = p1.distanceToAsDouble(p2);

                // Bidirectional edges
                n1.addEdge(new RoadGraphEdge(n2, distance, road));
                n2.addEdge(new RoadGraphEdge(n1, distance, road));
            }
        }

        Log.d(TAG, "Built graph with " + nodes.size() + " nodes");
    }

    /**
     * Build weighted graph based on road scores
     */
    public void buildWeightedGraph(List<PolylineResult> roads) {
        nodes.clear();

        for (PolylineResult road : roads) {
            List<GeoPoint> points = road.getPoints();
            int score = road.getScore();

            for (int i = 0; i < points.size() - 1; i++) {
                GeoPoint p1 = points.get(i);
                GeoPoint p2 = points.get(i + 1);

                RoadGraphNode n1 = getOrCreateNode(p1);
                RoadGraphNode n2 = getOrCreateNode(p2);

                double distance = p1.distanceToAsDouble(p2);

                // Weight = distance / score_factor
                // Higher score = lower weight = preferred
                double scoreFactor = Math.max(1.0, (score + 30.0) / 30.0);
                double weight = distance / scoreFactor;

                n1.addEdge(new RoadGraphEdge(n2, weight, road));
                n2.addEdge(new RoadGraphEdge(n1, weight, road));
            }
        }

        Log.d(TAG, "Built weighted graph with " + nodes.size() + " nodes");
    }

    /**
     * Find nearest node to a point
     */
    public RoadGraphNode findNearestNode(GeoPoint point) {
        RoadGraphNode nearest = null;
        double minDistance = Double.MAX_VALUE;

        for (RoadGraphNode node : nodes.values()) {
            double distance = point.distanceToAsDouble(node.getPoint());
            if (distance < minDistance) {
                minDistance = distance;
                nearest = node;
            }
        }

        return (minDistance <= SNAP_DISTANCE_METERS) ? nearest : null;
    }

    private RoadGraphNode getOrCreateNode(GeoPoint point) {
        String key = pointToKey(point);
        return nodes.computeIfAbsent(key, k -> new RoadGraphNode(point));
    }

    private String pointToKey(GeoPoint point) {
        return String.format("%." + COORDINATE_PRECISION + "f,%." + COORDINATE_PRECISION + "f",
                point.getLatitude(), point.getLongitude());
    }

    public int getNodeCount() {
        return nodes.size();
    }

    public boolean isEmpty() {
        return nodes.isEmpty();
    }
}