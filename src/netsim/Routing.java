package netsim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;

/**
 * Lowest-latency routing with Dijkstra's algorithm (CLRS, Sec. 24.3).
 *
 * Java's PriorityQueue has no decrease-key, so a node may be queued more
 * than once; stale entries are skipped when they are polled. With a
 * binary heap (CLRS, Ch. 6) the running time is O((V + E) log V).
 * Dijkstra is correct because every latency is positive, which
 * Network enforces.
 */
public final class Routing {

    private Routing() { }

    /** A route and its total latency in milliseconds. */
    public record Path(List<String> nodes, double totalLatencyMs) {
        public Path {
            nodes = List.copyOf(nodes);
        }
    }

    private record Entry(String node, double dist) { }

    /**
     * Finds the lowest-latency route over working nodes and links.
     *
     * @return the route, or empty if the target cannot be reached
     * @throws IllegalArgumentException if either node is unknown
     */
    public static Optional<Path> shortestPath(Network net, String source, String target) {
        // isUp also rejects unknown nodes.
        if (!net.isUp(source) || !net.isUp(target)) {
            return Optional.empty();
        }

        Map<String, Double> dist = new HashMap<>();
        Map<String, String> prev = new HashMap<>();
        PriorityQueue<Entry> queue =
                new PriorityQueue<>((x, y) -> Double.compare(x.dist(), y.dist()));

        dist.put(source, 0.0);
        queue.add(new Entry(source, 0.0));

        while (!queue.isEmpty()) {
            Entry current = queue.poll();
            if (current.dist() > dist.get(current.node())) {
                continue; // stale entry: a shorter route was already found
            }
            if (current.node().equals(target)) {
                break;
            }
            for (Network.Edge edge : net.neighbors(current.node())) {
                double candidate = current.dist() + edge.latencyMs();
                if (candidate < dist.getOrDefault(edge.to(), Double.POSITIVE_INFINITY)) {
                    dist.put(edge.to(), candidate);
                    prev.put(edge.to(), current.node());
                    queue.add(new Entry(edge.to(), candidate));
                }
            }
        }

        if (!dist.containsKey(target)) {
            return Optional.empty();
        }
        return Optional.of(new Path(buildRoute(prev, source, target), dist.get(target)));
    }

    /** Walks the predecessor chain back from the target (CLRS, Sec. 22.2). */
    private static List<String> buildRoute(Map<String, String> prev, String source, String target) {
        List<String> route = new ArrayList<>();
        for (String at = target; at != null; at = prev.get(at)) {
            route.add(at);
        }
        Collections.reverse(route);
        return route;
    }
}