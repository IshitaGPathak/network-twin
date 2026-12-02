package netsim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Network topology as an undirected weighted graph stored as adjacency
 * lists (CLRS, Ch. 22). Nodes are devices; edge weights are link
 * latencies in milliseconds. Failed nodes and links are tracked
 * separately so they can be restored later.
 */
public final class Network {

    public static final int MAX_NODES = 100_000;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    /** A usable link seen from one endpoint. */
    public record Edge(String to, double latencyMs) { }

    // LinkedHashMap keeps insertion order, so output is reproducible.
    private final Map<String, Map<String, Double>> adj = new LinkedHashMap<>();
    private final Set<String> downNodes = new HashSet<>();
    private final Set<String> downLinks = new HashSet<>();

    // ---- validation helpers ----

    private static void checkName(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("invalid node name: " + name);
        }
    }

    private static void checkLatency(double value) {
        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(
                    "latency must be a positive number: " + value);
        }
    }

    private void requireNode(String name) {
        if (name == null || !adj.containsKey(name)) {
            throw new IllegalArgumentException("unknown node: " + name);
        }
    }

    private void requireLink(String a, String b) {
        requireNode(a);
        requireNode(b);
        if (!adj.get(a).containsKey(b)) {
            throw new IllegalArgumentException(
                    "no link between " + a + " and " + b);
        }
    }

    /** Order-independent key. Names cannot contain '|', so it is unambiguous. */
    private static String linkKey(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    // ---- building the graph ----

    public void addNode(String name) {
        checkName(name);
        if (adj.containsKey(name)) {
            return;
        }
        if (adj.size() >= MAX_NODES) {
            throw new IllegalStateException("node limit reached");
        }
        adj.put(name, new LinkedHashMap<>());
    }

    /** Adds a link; if it already exists, its latency is replaced. */
    public void addLink(String a, String b, double latencyMs) {
        checkName(a);
        checkName(b);
        checkLatency(latencyMs);
        if (a.equals(b)) {
            throw new IllegalArgumentException("self-links are not allowed");
        }
        // Check capacity up front so a failure never leaves a stray node.
        int newNodes = (adj.containsKey(a) ? 0 : 1) + (adj.containsKey(b) ? 0 : 1);
        if (adj.size() + newNodes > MAX_NODES) {
            throw new IllegalStateException("node limit reached");
        }
        addNode(a);
        addNode(b);
        adj.get(a).put(b, latencyMs);
        adj.get(b).put(a, latencyMs);
    }

    // ---- failure injection ----

    public void failNode(String name) {
        requireNode(name);
        downNodes.add(name);
    }

    public void restoreNode(String name) {
        requireNode(name);
        downNodes.remove(name);
    }

    public void failLink(String a, String b) {
        requireLink(a, b);
        downLinks.add(linkKey(a, b));
    }

    public void restoreLink(String a, String b) {
        requireLink(a, b);
        downLinks.remove(linkKey(a, b));
    }

    // ---- queries ----

    public boolean isUp(String name) {
        requireNode(name);
        return !downNodes.contains(name);
    }

    /** All nodes that are currently up. */
    public List<String> nodes() {
        List<String> result = new ArrayList<>();
        for (String name : adj.keySet()) {
            if (!downNodes.contains(name)) {
                result.add(name);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Working links from a working node to working neighbours. */
    public List<Edge> neighbors(String name) {
        requireNode(name);
        List<Edge> result = new ArrayList<>();
        if (downNodes.contains(name)) {
            return Collections.unmodifiableList(result);
        }
        for (Map.Entry<String, Double> e : adj.get(name).entrySet()) {
            String other = e.getKey();
            if (downNodes.contains(other) || downLinks.contains(linkKey(name, other))) {
                continue;
            }
            result.add(new Edge(other, e.getValue()));
        }
        return Collections.unmodifiableList(result);
    }
}