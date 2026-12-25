#!/usr/bin/env node
// Run inside the shared GPU queue. Use an isolated, muted dev client and a fresh disposable world.
import assert from "node:assert/strict";
import { spawn, spawnSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { setTimeout as sleep } from "node:timers/promises";
import { parseArgs } from "node:util";
import {
  checkedIn, LOADED_ON, LOADER_NAMES, loaderOf, nodeDir, nodeProperties, nodes, ROOT,
} from "./nodes.mjs";
import { aim, spray, strokes } from "./writing.mjs";

const { values } = parseArgs({ options: {
  node: { type: "string", default: checkedIn() },
  "blockpilot-jar": { type: "string" },
  mods: { type: "string" },
} });
const node = values.node;
assert(nodes().includes(node), `Unknown node ${node}`);
const run = join(nodeDir(node), "run");
/** The game rule that moves the time of day, which has another name since 1.21.11. */
const CLOCK = nodeProperties(node).minecraft_version.localeCompare("1.21.11", "en", { numeric: true }) < 0
  ? "doDaylightCycle" : "advance_time";
const launcher = join(run, "blockpilot/blockpilot");
const world = `sprayart-test-${Date.now()}`;
const mods = values.mods?.split(",").map((file) => resolve(file)) ?? [];
const blockpilot = values["blockpilot-jar"];
for (const jar of [...mods, ...(blockpilot ? [blockpilot] : [])]) {
  assert(jar.endsWith(".jar") && existsSync(jar), `Missing jar ${jar}`);
}

function ready() {
  return existsSync(launcher) && spawnSync(launcher, ["--json", "status"], { timeout: 5000 }).status === 0;
}

/** Runs Blockpilot's steps, says where the pictures they take are, and gives the last step's reply. */
function play(script, pictures = []) {
  const result = spawnSync(launcher, ["--json", "--timeout", "120", script], { encoding: "utf8", timeout: 130000 });
  assert.equal(result.status, 0, `${script}\n${result.stderr}\n${result.stdout}`);
  const replies = JSON.parse(result.stdout).results;
  assert(replies.every((reply) => reply.ok !== false), result.stdout);
  const files = replies.map((reply) => reply.file).filter(Boolean);
  pictures.forEach((name, index) => console.log(`${name}: ${files[index]}`));
  return replies.at(-1);
}

/** The creative inventory must offer the can. */
function checkListed() {
  const tabs = play("server gamemode creative @p; key press key.inventory; wait 10t; screen full").rows;
  const search = tabs.find((row) => row.kind === "tab" && row.label === "Search Items");
  const [x, y, width, height] = search.bounds;
  play(`click ${x + Math.floor(width / 2)},${y + Math.floor(height / 2)}; wait 5t; type spray can; wait 10t`);
  const found = play("screen full").rows;
  assert(found.some((row) => row.item === "sprayart:spray_can"), `No spray can listed: ${JSON.stringify(found)}`);
  play("close; wait 5t");
}

function picture(name, clean = "") {
  play(`settle; wait 10t; screenshot 1280${clean}`, [name]);
}

/** Sprays a word on a wall to the south, takes a stroke back, and comes back to the world to find the rest. */
function checkPainting() {
  const [wall, eye, away] = [4, -58.38, 2.2];
  play(`server time set 6000; server gamerule ${CLOCK} false; `
    + `server fill -6 -60 ${wall} 6 -56 ${wall} stone_bricks; `
    + `server tp @p 0.5 -60 ${wall - away} 0 0; server item replace entity @p weapon.mainhand with sprayart:spray_can; `
    + "wait 20t");
  for (const [index, letter] of strokes("SPRAY").entries()) {
    if (index > 0) {
      choose(...LETTER_PAINTS[index - 1]);
    }
    for (const stroke of letter) {
      play(spray(stroke.map(([x, y]) => [x, y - 58.7 - eye]), away));
    }
  }
  play("turn 0 0; wait 5t");
  picture("Sprayed");
  // In one go, as Blockpilot lets go of every key where a script ends.
  play("turn 20 12; wait 5t; key down key.use; wait 2t; turn -4 12 12t; wait 4t; screenshot 1280; "
    + `camera at 3,-57.8,${wall - 2.6} look 0,-58.4,${wall - 0.9}; wait 4t; screenshot 1280 hud=clean; camera reset; `
    + "key up key.use; wait 10t; key press key.sprayart.undo; wait 5t; turn 0 0; wait 5t",
  ["Mist", "Mist from outside"]);
  play(`camera at 4.5,-57,${wall - 5} look 0,-58.2,${wall}`);
  picture("From the side", " hud=clean");
  play("camera reset");
  play("key press key.sprayart.undo; wait 10t");
  picture("The last stroke taken back");
  play(`leave; wait 10t; join world ${world}; wait 40t`);
  picture("After coming back");
  const [[[x, y]]] = strokes("SPRAY")[0];
  checkWheel(aim([x, y - 58.7 - eye], away));
  checkWasher([[-2.6, 0.4], [0.4, 0.4]].map(([right, up]) => aim([right, up - 58.3 - eye], away)));
  checkPush();
}

/** What each letter after the first is sprayed with: the number of the kind, the place on its wheel, and the paint. */
const LETTER_PAINTS = [
  [2, 1, "glitter.yellow"], [3, 6, "neon.green"], [1, 5, "matte.light_blue"], [3, 7, "neon.purple"],
];

/** The can's paint, as the server has it on the item. */
function canPaint() {
  const reply = JSON.stringify(play("server data get entity @p SelectedItem"));
  return /sprayart:paint\W+([a-z_.]+)/.exec(reply)?.[1];
}

/** The step of the can's width, from 0 on, as the server has it on the item. */
function canWidth() {
  return Number(/sprayart:width\W+(\d)/.exec(JSON.stringify(play("server data get entity @p SelectedItem")))?.[1]);
}

/** The middle of the screen while the wheel is open, in the pixels of the interface. */
function middle() {
  return play("key down key.sprayart.color; wait 8t; screen full").size.map((side) => Math.floor(side / 2));
}

/** Holds the wheel open for some steps, and says which paint the can has then. */
function wheel(steps, pictures = []) {
  play(`key down key.sprayart.color; wait 8t; ${steps}; wait 3t; ${pictures.length ? "screenshot 1280; " : ""}`
    + "key up key.sprayart.color; wait 5t", pictures);
  return canPaint();
}

/** Takes a paint as a player does, by the key of its kind and a flick to its place, counted from the top. */
function choose(kind, place, paint, pictures) {
  const [x, y] = middle();
  const turn = place * Math.PI / 4;
  const flick = `cursor ${x + Math.round(40 * Math.sin(turn))},${y - Math.round(40 * Math.cos(turn))}`;
  assert.equal(wheel(`key press ${kind}; ${flick}`, pictures), paint);
}

/** The wheel sets the paint and the width, and picking paint off the wall, at the angles given, takes the same. */
function checkWheel(red) {
  const [x, y] = middle();
  choose(1, 3, "matte.red", ["Wheel of paint"]);
  choose(2, 5, "glitter.light_blue", ["Wheel of glitter"]);
  choose(3, 2, "neon.orange", ["Wheel of neon"]);
  play("key press key.sprayart.color; wait 5t");
  assert.equal(canPaint(), "glitter.light_blue", "A tap goes back to the paint before");
  assert.equal(wheel("key press 1"), "matte.red", "A kind's last paint is taken without a flick");
  // Its can is the last of the three below the wheel.
  assert.equal(wheel(`scroll 2; click ${x + 42},${y + 84}`, ["Wide jet"]), "neon.orange");
  assert.equal(canWidth(), 2, "Scrolling up makes it wide");
  // Held no longer than a tap, which keeps the paint where the size was changed.
  play("key down key.sprayart.color; wait 2t; key press c; wait 1t; key up key.sprayart.color; wait 5t");
  assert.equal(canWidth(), 0, "After the widest comes the finest");
  assert.equal(canPaint(), "neon.orange");
  // The dot in the middle of the three, right of the cans.
  wheel(`key press c; key press c; wait 1t; click ${x + 91},${y + 84}`, ["Sizes"]);
  assert.equal(canWidth(), 1, "A click on a dot takes its size");
  play(`turn ${red.join(" ")}; wait 3t; key press key.pickItem; wait 5t`);
  assert.equal(canPaint(), "matte.red");
}

/** The washer's jet over the first letters, seen by the player and from the side, and the wall after it. */
function checkWasher(points) {
  play("server item replace entity @p hotbar.1 with sprayart:eraser; "
    + "server item replace entity @p hotbar.2 with sprayart:pressure_washer; key press key.hotbar.3; wait 5t");
  const [from, to] = points.map((angles) => angles.map((angle) => angle.toFixed(2)).join(" "));
  play(`turn ${from}; wait 3t; key down key.use; wait 2t; turn ${to} 30t; screenshot 1280; `
    + `camera at 3,-57.8,1.4 look 0,-58.4,3.1; wait 2t; screenshot 1280 hud=clean; camera reset; key up key.use`,
  ["Washer", "Washer from outside"]);
  play("turn 0 0; wait 5t");
  picture("Washed");
}

/** The washer's jet pushes a pig away, to the east along the wall. */
function checkPush() {
  const pig = "@e[tag=pushed,limit=1]";
  play("server summon pig 3.5 -60 1.8 {Tags:[pushed]}; wait 5t; turn -90 18; wait 3t; key down key.use; wait 12t; "
    + "screenshot 1280; key up key.use; wait 10t", ["Pushed"]);
  const reply = JSON.stringify(play(`server data get entity ${pig} Pos`));
  const east = Number(/\[(-?[\d.]+)d/.exec(reply)?.[1]);
  assert(east > 4.5, `The pig was not pushed: ${reply}`);
  play(`server kill ${pig}; turn 0 0`);
}

/** Whether Luminel's integration was entered exactly where Luminel is installed. */
function checkLuminel(log) {
  const [present, absent] = ["Spray Art works with Luminel", "Spray Art runs without Luminel"];
  assert(log.includes(mods.length ? present : absent), "The log lacks what Spray Art does with Luminel");
  assert(!log.includes(mods.length ? absent : present), "The log says the wrong thing about Luminel");
}

assert(!ready(), "Close the existing client for this node first");
mkdirSync(run, { recursive: true });
const file = join(run, "options.txt");
const options = existsSync(file) ? readFileSync(file, "utf8") : "";
const ours = ["soundCategory_master:0.0", "tutorialStep:none", "onboardAccessibility:false"];
const names = ours.map((line) => line.slice(0, line.indexOf(":") + 1));
const kept = options.split("\n").filter((line) => line && !names.some((name) => line.startsWith(name)));
writeFileSync(file, [...kept, ...ours, ""].join("\n"));
const args = [`:sprayart:${node}:runClient`, "--console=plain", blockpilot
  ? `-Psprayart.blockpilotJar=${resolve(blockpilot)}` : "-Psprayart.blockpilot=1.10.0"];
if (mods.length) args.push(`-Psprayart.runMods=${mods.join(",")}`);
const client = spawn("./gradlew", args, { cwd: ROOT, stdio: "inherit" });
const deadline = Date.now() + 600000;
try {
  while (!ready()) {
    assert(client.exitCode === null && client.signalCode === null, "Client exited during startup");
    assert(Date.now() < deadline, "Client startup timed out");
    await sleep(2000);
  }
  const log = readFileSync(join(run, "logs/latest.log"), "utf8");
  assert(log.includes(`${LOADED_ON} ${LOADER_NAMES[loaderOf(node)]}`));
  checkLuminel(log);
  play(`create world ${world} flat peaceful; wait 40t`);
  checkListed();
  checkPainting();
  play(`leave; delete world ${world}`);
  console.log(`Passed ${node} with${mods.length ? "" : "out"} Luminel`);
} finally {
  if (ready()) spawnSync(launcher, ["quit"], { timeout: 15000 });
  else if (client.exitCode === null) client.kill();
}
