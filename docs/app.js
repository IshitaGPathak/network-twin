"use strict";

// Dashboard: draws the network and wires clicks to the engine in network.js.
// All text is set with textContent, so nothing here is parsed as HTML.

const SVG_NS = "http://www.w3.org/2000/svg";
const GATEWAY = "CORE";
const NODE_WIDTH = 96;
const NODE_HEIGHT = 32;

// [from, to, latency in ms]
const LINKS = [
  ["CORE", "AGG-1", 2],
  ["CORE", "AGG-2", 3],
  ["AGG-1", "AGG-2", 1],
  ["AGG-1", "TOWER-A", 4],
  ["AGG-1", "TOWER-B", 5],
  ["AGG-2", "TOWER-B", 2],
  ["AGG-2", "TOWER-C", 6],
  ["TOWER-C", "TOWER-D", 3],
];

// Hand-placed layout inside a 640 x 400 viewBox.
const POSITIONS = {
  "CORE": [320, 40],
  "AGG-1": [160, 140],
  "AGG-2": [480, 140],
  "TOWER-A": [70, 270],
  "TOWER-B": [320, 270],
  "TOWER-C": [570, 270],
  "TOWER-D": [570, 350],
};

const map = document.getElementById("map");
const targetSelect = document.getElementById("target");
const routeOut = document.getElementById("route");
const cutOut = document.getElementById("cut");
const criticalOut = document.getElementById("critical");
const resetButton = document.getElementById("reset");

let net = buildNetwork();
let target = "TOWER-B";
let lastFocus = null; // key of the element to refocus after a redraw
let focusable = new Map(); // key -> element, rebuilt on every draw

function buildNetwork() {
  const network = new Network();
  for (const [a, b, latencyMs] of LINKS) {
    network.addLink(a, b, latencyMs);
  }
  return network;
}

function svgElement(name, attributes, text) {
  const element = document.createElementNS(SVG_NS, name);
  for (const [key, value] of Object.entries(attributes)) {
    element.setAttribute(key, String(value));
  }
  if (text !== undefined) {
    element.textContent = text;
  }
  return element;
}

/** Makes an SVG element behave like a button for mouse and keyboard. */
function makeActivatable(element, key, label, action) {
  element.setAttribute("tabindex", "0");
  element.setAttribute("role", "button");
  element.setAttribute("aria-label", label);
  element.addEventListener("click", () => {
    lastFocus = key;
    action();
  });
  element.addEventListener("keydown", (event) => {
    if (event.key === "Enter" || event.key === " ") {
      event.preventDefault();
      lastFocus = key;
      action();
    }
  });
  focusable.set(key, element);
}

function toggleNode(name) {
  if (net.isUp(name)) {
    net.failNode(name);
  } else {
    net.restoreNode(name);
  }
  render();
}

function toggleLink(a, b) {
  if (net.isLinkUp(a, b)) {
    net.failLink(a, b);
  } else {
    net.restoreLink(a, b);
  }
  render();
}

function nodeStatus(name, cut) {
  if (!net.isUp(name)) {
    return "DOWN";
  }
  if (name === GATEWAY) {
    return "GATEWAY";
  }
  return cut.has(name) ? "CUT OFF" : "UP";
}

function drawLinks(routeLinks) {
  for (const [a, b, latencyMs] of LINKS) {
    const [x1, y1] = POSITIONS[a];
    const [x2, y2] = POSITIONS[b];
    const up = net.isLinkUp(a, b);
    const onRoute = routeLinks.has(Network.linkKey(a, b));
    const classes = ["link-line", up ? "" : "down", onRoute ? "on-route" : ""];

    map.appendChild(svgElement("line", {
      x1, y1, x2, y2, class: classes.filter(Boolean).join(" "),
    }));
    map.appendChild(svgElement("text", {
      x: (x1 + x2) / 2, y: (y1 + y2) / 2 - 6, class: "latency",
    }, `${latencyMs} ms`));

    const hit = svgElement("line", { x1, y1, x2, y2, class: "link-hit" });
    const label = `Link ${a} to ${b}, ${up ? "working" : "failed"}. Activate to ${up ? "fail" : "restore"} it.`;
    makeActivatable(hit, `link:${Network.linkKey(a, b)}`, label, () => toggleLink(a, b));
    map.appendChild(hit);
  }
}

function drawNodes(cut) {
  for (const [name, [x, y]] of Object.entries(POSITIONS)) {
    const status = nodeStatus(name, cut);
    const group = svgElement("g", { class: `node ${status.toLowerCase().replace(" ", "")}` });

    group.appendChild(svgElement("rect", {
      x: x - NODE_WIDTH / 2, y: y - NODE_HEIGHT / 2,
      width: NODE_WIDTH, height: NODE_HEIGHT, rx: 6,
    }));
    group.appendChild(svgElement("text", { x, y: y + 5, class: "name" }, name));
    group.appendChild(svgElement("text", { x, y: y + NODE_HEIGHT / 2 + 14, class: "status" }, status));

    const label = `Node ${name}, ${status}. Activate to ${net.isUp(name) ? "fail" : "restore"} it.`;
    makeActivatable(group, `node:${name}`, label, () => toggleNode(name));
    map.appendChild(group);
  }
}

function showList(listElement, names) {
  listElement.replaceChildren();
  const items = names.length > 0 ? names : ["None"];
  for (const name of items) {
    const item = document.createElement("li");
    item.textContent = name;
    listElement.appendChild(item);
  }
}

function render() {
  const cut = new Set(Impact.cutOff(net, GATEWAY));
  const route = Routing.shortestPath(net, GATEWAY, target);

  const routeLinks = new Set();
  if (route) {
    for (let i = 0; i + 1 < route.nodes.length; i++) {
      routeLinks.add(Network.linkKey(route.nodes[i], route.nodes[i + 1]));
    }
  }

  map.replaceChildren();
  focusable = new Map();
  drawLinks(routeLinks);
  drawNodes(cut);

  routeOut.textContent = route
    ? `${route.nodes.join(" \u2192 ")} (${route.totalLatencyMs} ms)`
    : `${GATEWAY} \u2192 ${target}: unreachable`;
  showList(cutOut, [...cut]);
  showList(criticalOut, Impact.criticalNodes(net, GATEWAY));

  // The whole map was rebuilt, so give focus back to what the user just used.
  const previous = focusable.get(lastFocus);
  if (previous) {
    previous.focus();
  }
}

function setUpTargetMenu() {
  for (const name of Object.keys(POSITIONS)) {
    if (name === GATEWAY) {
      continue;
    }
    const option = document.createElement("option");
    option.value = name;
    option.textContent = name;
    targetSelect.appendChild(option);
  }
  targetSelect.value = target;
  targetSelect.addEventListener("change", () => {
    if (Object.hasOwn(POSITIONS, targetSelect.value)) {
      target = targetSelect.value;
      render();
    }
  });
}

resetButton.addEventListener("click", () => {
  net = buildNetwork();
  lastFocus = null;
  render();
});

setUpTargetMenu();
render();
