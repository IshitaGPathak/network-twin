# network-twin

A small network digital twin in Java. It models a telecom access network
as a weighted graph, injects node and link failures, reroutes traffic, and
reports which nodes lose connectivity.

## What it does
- **Graph model** (`Network`): adjacency lists, validated input, failure injection and restore
- **Routing** (`Routing`): lowest-latency path with Dijkstra and a binary heap, avoiding failed elements
- **Impact analysis** (`Impact`): BFS reachability, cut-off nodes, and single points of failure

## Build and run
Requires JDK 17+. No other dependencies.

```
javac -d out src/netsim/*.java
java -cp out netsim.Main
```

## Tests
27 JUnit 5 tests. Download `junit-platform-console-standalone` (1.14.4) from
Maven Central into `lib/` and verify its SHA-1 checksum, then:

```
javac -cp "out;lib/junit-platform-console-standalone-1.14.4.jar" -d out test/netsim/*.java
java -jar lib/junit-platform-console-standalone-1.14.4.jar execute --class-path out --scan-class-path
```
(Use `:` instead of `;` on Linux/macOS.)

## Example output
```
== Failure: AGG-2 goes down ==
Predicted impact: [TOWER-C, TOWER-D]
CORE -> TOWER-B: CORE -> AGG-1 -> TOWER-B (7.0 ms)
CORE -> TOWER-D: unreachable
```

## Design notes
- Latencies must be positive and finite, which Dijkstra requires. Node names are restricted to `[A-Za-z0-9_-]{1,32}`, and the node count is capped.
- Failures are tracked separately from the topology, so restoring is O(1).
- Runs entirely in memory: no network, files or secrets.

## References
CLRS (Cormen, Leiserson, Rivest, Stein), *Introduction to Algorithms*: Ch. 6 (heaps), Ch. 22 (BFS), Ch. 24 (Dijkstra).