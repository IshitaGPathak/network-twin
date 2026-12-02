package netsim;

import java.util.Optional;

/** Demo: builds a small access network, injects failures, and reports the effect. */
public final class Main {

    private static final String GATEWAY = "CORE";

    private Main() { }

    public static void main(String[] args) {
        Network net = buildSampleNetwork();

        System.out.println("== Healthy network ==");
        printRoute(net, "TOWER-B");
        System.out.println("Single points of failure: " + Impact.criticalNodes(net, GATEWAY));

        System.out.println();
        System.out.println("== Failure: AGG-2 goes down ==");
        System.out.println("Predicted impact: " + Impact.impactOfNodeFailure(net, GATEWAY, "AGG-2"));
        net.failNode("AGG-2");
        printRoute(net, "TOWER-B");
        printRoute(net, "TOWER-D");
        System.out.println("Cut off from " + GATEWAY + ": " + Impact.cutOff(net, GATEWAY));

        System.out.println();
        System.out.println("== Recovery: AGG-2 restored ==");
        net.restoreNode("AGG-2");
        printRoute(net, "TOWER-B");
        System.out.println("Cut off from " + GATEWAY + ": " + Impact.cutOff(net, GATEWAY));
    }

    private static Network buildSampleNetwork() {
        Network net = new Network();
        net.addLink("CORE", "AGG-1", 2);
        net.addLink("CORE", "AGG-2", 3);
        net.addLink("AGG-1", "AGG-2", 1);
        net.addLink("AGG-1", "TOWER-A", 4);
        net.addLink("AGG-1", "TOWER-B", 5);
        net.addLink("AGG-2", "TOWER-B", 2);
        net.addLink("AGG-2", "TOWER-C", 6);
        net.addLink("TOWER-C", "TOWER-D", 3);
        return net;
    }

    private static void printRoute(Network net, String target) {
        Optional<Routing.Path> path = Routing.shortestPath(net, GATEWAY, target);
        if (path.isPresent()) {
            System.out.println(GATEWAY + " -> " + target + ": "
                    + String.join(" -> ", path.get().nodes())
                    + " (" + path.get().totalLatencyMs() + " ms)");
        } else {
            System.out.println(GATEWAY + " -> " + target + ": unreachable");
        }
    }
}