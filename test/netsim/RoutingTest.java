package netsim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RoutingTest {

    private Network net;

    // A --1-- B --1-- D
    //  \             /
    //   5---- C ---1
    @BeforeEach
    void setUp() {
        net = new Network();
        net.addLink("A", "B", 1);
        net.addLink("B", "D", 1);
        net.addLink("A", "C", 5);
        net.addLink("C", "D", 1);
    }

    @Test
    void findsLowestLatencyRoute() {
        Routing.Path path = Routing.shortestPath(net, "A", "D").orElseThrow();
        assertEquals(List.of("A", "B", "D"), path.nodes());
        assertEquals(2, path.totalLatencyMs());
    }

    @Test
    void reroutesAroundFailedNode() {
        net.failNode("B");
        Routing.Path path = Routing.shortestPath(net, "A", "D").orElseThrow();
        assertEquals(List.of("A", "C", "D"), path.nodes());
        assertEquals(6, path.totalLatencyMs());
    }

    @Test
    void reroutesAroundFailedLink() {
        net.failLink("B", "D");
        Routing.Path path = Routing.shortestPath(net, "A", "D").orElseThrow();
        assertEquals(List.of("A", "C", "D"), path.nodes());
    }

    @Test
    void prefersLowerLatencyOverFewerHops() {
        Network n = new Network();
        n.addLink("A", "D", 10);
        n.addLink("A", "B", 1);
        n.addLink("B", "C", 1);
        n.addLink("C", "D", 1);
        Routing.Path path = Routing.shortestPath(n, "A", "D").orElseThrow();
        assertEquals(List.of("A", "B", "C", "D"), path.nodes());
        assertEquals(3, path.totalLatencyMs());
    }

    @Test
    void returnsEmptyWhenUnreachable() {
        net.failNode("B");
        net.failNode("C");
        assertEquals(Optional.empty(), Routing.shortestPath(net, "A", "D"));
    }

    @Test
    void returnsEmptyWhenEndpointIsDown() {
        net.failNode("A");
        assertTrue(Routing.shortestPath(net, "A", "D").isEmpty());
        net.restoreNode("A");
        net.failNode("D");
        assertTrue(Routing.shortestPath(net, "A", "D").isEmpty());
    }

    @Test
    void routeToSelfIsTrivial() {
        Routing.Path path = Routing.shortestPath(net, "A", "A").orElseThrow();
        assertEquals(List.of("A"), path.nodes());
        assertEquals(0, path.totalLatencyMs());
    }

    @Test
    void restoredNetworkUsesShortRouteAgain() {
        net.failNode("B");
        net.restoreNode("B");
        Routing.Path path = Routing.shortestPath(net, "A", "D").orElseThrow();
        assertEquals(List.of("A", "B", "D"), path.nodes());
    }

    @Test
    void rejectsUnknownNodes() {
        assertThrows(IllegalArgumentException.class, () -> Routing.shortestPath(net, "A", "Z"));
        assertThrows(IllegalArgumentException.class, () -> Routing.shortestPath(net, "Z", "A"));
    }
}