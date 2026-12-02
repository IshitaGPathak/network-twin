package netsim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ImpactTest {

    private Network net;

    // G -- A -- B -- C
    // |
    // D
    @BeforeEach
    void setUp() {
        net = new Network();
        net.addLink("G", "A", 1);
        net.addLink("A", "B", 1);
        net.addLink("B", "C", 1);
        net.addLink("G", "D", 1);
    }

    @Test
    void everythingReachableWhenHealthy() {
        assertEquals(Set.of("G", "A", "B", "C", "D"), Impact.reachableFrom(net, "G"));
        assertTrue(Impact.cutOff(net, "G").isEmpty());
    }

    @Test
    void failedNodeCutsOffEverythingBehindIt() {
        net.failNode("A");
        assertEquals(List.of("B", "C"), Impact.cutOff(net, "G"));
    }

    @Test
    void failedLinkCutsOffEverythingBehindIt() {
        net.failLink("A", "B");
        assertEquals(List.of("B", "C"), Impact.cutOff(net, "G"));
    }

    @Test
    void redundantLinkKeepsNodesConnected() {
        net.addLink("G", "B", 1);
        net.failNode("A");
        assertTrue(Impact.cutOff(net, "G").isEmpty());
    }

    @Test
    void impactOfNodeFailureLeavesNetworkUnchanged() {
        assertEquals(List.of("B", "C"), Impact.impactOfNodeFailure(net, "G", "A"));
        assertTrue(net.isUp("A"));
        assertTrue(Impact.cutOff(net, "G").isEmpty());
    }

    @Test
    void impactDoesNotRestoreANodeThatWasAlreadyDown() {
        net.failNode("A");
        assertEquals(List.of("B", "C"), Impact.impactOfNodeFailure(net, "G", "A"));
        assertFalse(net.isUp("A"));
    }

    @Test
    void gatewayDownCutsOffEveryoneElse() {
        net.failNode("G");
        assertEquals(List.of("A", "B", "C", "D"), Impact.cutOff(net, "G"));
    }

    @Test
    void findsSinglePointsOfFailure() {
        assertEquals(List.of("A", "B"), Impact.criticalNodes(net, "G"));
        assertTrue(net.isUp("A") && net.isUp("B")); // network untouched
    }

    @Test
    void redundancyRemovesOneCriticalNode() {
        net.addLink("G", "B", 1); // A is now bypassed; C still depends on B
        assertEquals(List.of("B"), Impact.criticalNodes(net, "G"));
    }

    @Test
    void rejectsUnknownNodes() {
        assertThrows(IllegalArgumentException.class, () -> Impact.cutOff(net, "Z"));
        assertThrows(IllegalArgumentException.class, () -> Impact.impactOfNodeFailure(net, "G", "Z"));
        assertThrows(IllegalArgumentException.class, () -> Impact.criticalNodes(net, "Z"));
    }
}