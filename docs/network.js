"use strict";

// JavaScript port of the Java classes Network, Routing and Impact.
// Same rules, same algorithms (CLRS Ch. 6, 22, 24); runs only in memory.

const MAX_NODES = 1000;
const NAME_PATTERN = /^[A-Za-z0-9_-]{1,32}$/;

/** Binary min-heap keyed on entry.dist (CLRS, Ch. 6). */
class MinHeap {
  constructor() {
    this.items = [];
  }

  get size() {
    return this.items.length;
  }

  push(entry) {
    this.items.push(entry);
    this.siftUp(this.items.length - 1);
  }

  pop() {
    const top = this.items[0];
    const last = this.items.pop();
    if (this.items.length > 0) {
      this.items[0] = last;
      this.siftDown(0);
    }
    return top;
  }

  siftUp(i) {
    while (i > 0) {
      const parent = (i - 1) >> 1;
      if (this.items[i].dist >= this.items[parent].dist) {
        break;
      }
      this.swap(i, parent);
      i = parent;
    }
  }

  siftDown(i) {
    const n = this.items.length;
    for (;;) {
      const left = 2 * i + 1;
      const right = left + 1;
      let smallest = i;
      if (left < n && this.items[left].dist < this.items[smallest].dist) {
        smallest = left;
      }
      if (right < n && this.items[right].dist < this.items[smallest].dist) {
        smallest = right;
      }
      if (smallest === i) {
        return;
      }
      this.swap(i, smallest);
      i = smallest;
    }
  }

  swap(i, j) {
    [this.items[i], this.items[j]] = [this.items[j], this.items[i]];
  }
}

/** Undirected weighted graph with failure injection (CLRS, Sec. 22.1). */
class Network {
  constructor() {
    this.adj = new Map(); // node -> Map(neighbour -> latency in ms)
    this.downNodes = new Set();
    this.downLinks = new Set();
  }

  /** Order-independent key; names cannot contain '|'. */
  static linkKey(a, b) {
    return a < b ? `${a}|${b}` : `${b}|${a}`;
  }

  static checkName(name) {
    if (typeof name !== "string" || !NAME_PATTERN.test(name)) {
      throw new Error(`invalid node name: ${name}`);
    }
  }

  static checkLatency(value) {
    if (typeof value !== "number" || !Number.isFinite(value) || value <= 0) {
      throw new Error(`latency must be a positive number: ${value}`);
    }
  }

  requireNode(name) {
    if (!this.adj.has(name)) {
      throw new Error(`unknown node: ${name}`);
    }
  }

  requireLink(a, b) {
    this.requireNode(a);
    this.requireNode(b);
    if (!this.adj.get(a).has(b)) {
      throw new Error(`no link between ${a} and ${b}`);
    }
  }

  addNode(name) {
    Network.checkName(name);
    if (this.adj.has(name)) {
      return;
    }
    if (this.adj.size >= MAX_NODES) {
      throw new Error("node limit reached");
    }
    this.adj.set(name, new Map());
  }

  /** Adds a link; if it already exists, its latency is replaced. */
  addLink(a, b, latencyMs) {
    Network.checkName(a);
    Network.checkName(b);
    Network.checkLatency(latencyMs);
    if (a === b) {
      throw new Error("self-links are not allowed");
    }
    const newNodes = (this.adj.has(a) ? 0 : 1) + (this.adj.has(b) ? 0 : 1);
    if (this.adj.size + newNodes > MAX_NODES) {
      throw new Error("node limit reached");
    }
    this.addNode(a);
    this.addNode(b);
    this.adj.get(a).set(b, latencyMs);
    this.adj.get(b).set(a, latencyMs);
  }

  failNode(name) {
    this.requireNode(name);
    this.downNodes.add(name);
  }

  restoreNode(name) {
    this.requireNode(name);
    this.downNodes.delete(name);
  }

  failLink(a, b) {
    this.requireLink(a, b);
    this.downLinks.add(Network.linkKey(a, b));
  }

  restoreLink(a, b) {
    this.requireLink(a, b);
    this.downLinks.delete(Network.linkKey(a, b));
  }

  isUp(name) {
    this.requireNode(name);
    return !this.downNodes.has(name);
  }

  isLinkUp(a, b) {
    this.requireLink(a, b);
    return !this.downLinks.has(Network.linkKey(a, b));
  }

  /** All nodes that are currently up. */
  nodes() {
    return [...this.adj.keys()].filter((name) => !this.downNodes.has(name));
  }

  /** Working links from a working node to working neighbours. */
  neighbors(name) {
    this.requireNode(name);
    if (this.downNodes.has(name)) {
      return [];
    }
    const result = [];
    for (const [other, latencyMs] of this.adj.get(name)) {
      if (this.downNodes.has(other) || this.downLinks.has(Network.linkKey(name, other))) {
        continue;
      }
      result.push({ to: other, latencyMs });
    }
    return result;
  }
}

/** Lowest-latency routing with Dijkstra (CLRS, Sec. 24.3), O((V + E) log V). */
class Routing {
  /**
   * Returns { nodes, totalLatencyMs }, or null if the target is unreachable.
   * Throws if either node is unknown.
   */
  static shortestPath(net, source, target) {
    if (!net.isUp(source) || !net.isUp(target)) {
      return null;
    }
    const dist = new Map([[source, 0]]);
    const prev = new Map();
    const heap = new MinHeap();
    heap.push({ node: source, dist: 0 });

    while (heap.size > 0) {
      const current = heap.pop();
      if (current.dist > dist.get(current.node)) {
        continue; // stale entry: a shorter route was already found
      }
      if (current.node === target) {
        break;
      }
      for (const edge of net.neighbors(current.node)) {
        const candidate = current.dist + edge.latencyMs;
        if (candidate < (dist.has(edge.to) ? dist.get(edge.to) : Infinity)) {
          dist.set(edge.to, candidate);
          prev.set(edge.to, current.node);
          heap.push({ node: edge.to, dist: candidate });
        }
      }
    }

    if (!dist.has(target)) {
      return null;
    }
    const nodes = [];
    for (let at = target; at !== undefined; at = prev.get(at)) {
      nodes.push(at);
    }
    nodes.reverse();
    return { nodes, totalLatencyMs: dist.get(target) };
  }
}

/** Failure impact analysis with BFS (CLRS, Sec. 22.2), O(V + E). */
class Impact {
  /** Working nodes reachable from the source; empty if the source is down. */
  static reachableFrom(net, source) {
    const seen = new Set();
    if (!net.isUp(source)) {
      return seen;
    }
    const queue = [source];
    seen.add(source);
    for (let head = 0; head < queue.length; head++) {
      for (const edge of net.neighbors(queue[head])) {
        if (!seen.has(edge.to)) {
          seen.add(edge.to);
          queue.push(edge.to);
        }
      }
    }
    return seen;
  }

  /** Working nodes that cannot reach the gateway, in network order. */
  static cutOff(net, gateway) {
    const reachable = Impact.reachableFrom(net, gateway);
    return net.nodes().filter((name) => !reachable.has(name));
  }

  /** Nodes that would be cut off if `node` failed; the network is left unchanged. */
  static impactOfNodeFailure(net, gateway, node) {
    const wasUp = net.isUp(node);
    if (wasUp) {
      net.failNode(node);
    }
    try {
      return Impact.cutOff(net, gateway);
    } finally {
      if (wasUp) {
        net.restoreNode(node);
      }
    }
  }

  /** Working nodes whose failure would cut off at least one other node. */
  static criticalNodes(net, gateway) {
    net.isUp(gateway); // rejects an unknown gateway
    return net.nodes().filter(
      (name) => name !== gateway && Impact.impactOfNodeFailure(net, gateway, name).length > 0
    );
  }
}
