package netsim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NetworkTest {

    private Network net;

    @BeforeEach
    void setUp() {
        net = new Network();
        net.addLink("A", "B", 10);
        net.addLink("B", "C", 5);
    }

    @Test
    void neighborsListsWorkingLinks() {
        assertEquals(
                List.of(new Network.Edge("A", 10), new Network.Edge("C", 5)),
                net.neighbors("B"));
    }

    @Test
    void failedNodeDisappears() {
        net.failNode("B");
        assertTrue(net.neighbors("A").isEmpty());
        assertTrue(net.neighbors("B").isEmpty());
        assertFalse(net.nodes().contains("B"));
        assertFalse(net.isUp("B"));
    }

    @Test
    void failedLinkIsSkippedInBothDirections() {
        net.failLink("A", "B");
        assertTrue(net.neighbors("A").isEmpty());
        assertEquals(List.of(new Network.Edge("C", 5)), net.neighbors("B"));
    }

    @Test
    void restoreBringsThingsBack() {
        net.failNode("B");
        net.restoreNode("B");
        assertTrue(net.nodes().contains("B"));
        net.failLink("B", "A");
        net.restoreLink("A", "B");
        assertEquals(2, net.neighbors("B").size());
    }

    @Test
    void addLinkReplacesLatency() {
        net.addLink("A", "B", 99);
        assertEquals(new Network.Edge("B", 99), net.neighbors("A").get(0));
    }

    @Test
    void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> net.addLink("A", "A", 1));
        assertThrows(IllegalArgumentException.class, () -> net.addLink("A", "D", -3));
        assertThrows(IllegalArgumentException.class, () -> net.addLink("A", "D", 0));
        assertThrows(IllegalArgumentException.class, () -> net.addLink("A", "D", Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> net.addLink("A", "D", Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> net.addNode("bad name!"));
        assertThrows(IllegalArgumentException.class, () -> net.addNode(null));
        assertThrows(IllegalArgumentException.class, () -> net.addNode("x".repeat(33)));
    }

    @Test
    void rejectsUnknownNodesAndLinks() {
        assertThrows(IllegalArgumentException.class, () -> net.failNode("Z"));
        assertThrows(IllegalArgumentException.class, () -> net.neighbors("Z"));
        assertThrows(IllegalArgumentException.class, () -> net.failLink("A", "C"));
    }

    @Test
    void failedValidationLeavesNoStrayNode() {
        assertThrows(IllegalArgumentException.class, () -> net.addLink("D", "E", -1));
        assertThrows(IllegalArgumentException.class, () -> net.isUp("D"));
    }
}