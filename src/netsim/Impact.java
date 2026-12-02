package netsim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Failure impact analysis. The gateway is the node that connects the
 * network to the outside (for example a core router); a node that can no
 * longer reach it is "cut off".
 *
 * Reachability uses breadth-first search (CLRS, Sec. 22.2), O(V + E).
 */
public final class Impact {

    private Impact() { }

    /**
     * All working nodes reachable from the source over working links,
     * including the source itself. Empty if the source is down.
     *
     * @throws IllegalArgumentException if the source is unknown
     */
    public static Set<String> reachableFrom(Network net, String source) {
        Set<String> seen = new LinkedHashSet<>();
        if (!net.isUp(source)) {
            return seen;
        }
        Deque<String> queue = new ArrayDeque<>();
        seen.add(source);
        queue.add(source);
        while (!queue.isEmpty()) {
            String node = queue.poll();
            for (Network.Edge edge : net.neighbors(node)) {
                if (seen.add(edge.to())) {
                    queue.add(edge.to());
                }
            }
        }
        return seen;
    }

    /**
     * Working nodes that cannot reach the gateway, in network order.
     * If the gateway itself is down, every working node is cut off.
     */
    public static List<String> cutOff(Network net, String gateway) {
        Set<String> reachable = reachableFrom(net, gateway);
        List<String> result = new ArrayList<>();
        for (String node : net.nodes()) {
            if (!reachable.contains(node)) {
                result.add(node);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Nodes that would be cut off if the given node failed. The network
     * is left exactly as it was. The failed node itself is not listed.
     */
    public static List<String> impactOfNodeFailure(Network net, String gateway, String node) {
        boolean wasUp = net.isUp(node); // also rejects unknown nodes
        if (wasUp) {
            net.failNode(node);
        }
        try {
            return cutOff(net, gateway);
        } finally {
            if (wasUp) {
                net.restoreNode(node);
            }
        }
    }

    /**
     * Single points of failure: working nodes (other than the gateway)
     * whose failure would cut off at least one other node.
     * Runs one BFS per node, O(V (V + E)).
     */
    public static List<String> criticalNodes(Network net, String gateway) {
        net.isUp(gateway); // rejects an unknown gateway
        List<String> result = new ArrayList<>();
        for (String node : net.nodes()) { // nodes() returns a copy, so this is safe
            if (!node.equals(gateway) && !impactOfNodeFailure(net, gateway, node).isEmpty()) {
                result.add(node);
            }
        }
        return Collections.unmodifiableList(result);
    }
}