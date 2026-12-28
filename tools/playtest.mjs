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
  /** The names of the scenes to play, with commas. All of them where it is left out. */
  only: { type: "string" },
} });
const node = values.node;
assert(nodes().includes(node), `Unknown node ${node}`);
const run = join(nodeDir(node), "run");
/** The game rule that moves the time of day, which has another name since 1.21.11. */
const CLOCK = isAtLeast("1.21.11") ? "advance_time" : "doDaylightCycle";
const launcher = join(run, "blockpilot/blockpilot");
const world = `sprayart-test-${Date.now()}`;
const mods = values.mods?.split(",").map((file) => resolve(file)) ?? [];
const blockpilot = values["blockpilot-jar"];
for (const jar of [...mods, ...(blockpilot ? [blockpilot] : [])]) {
  assert(jar.endsWith(".jar") && existsSync(jar), `Missing jar ${jar}`);
}

function isAtLeast(version) {
  return nodeProperties(node).minecraft_version.localeCompare(version, "en", { numeric: true }) >= 0;
}

function ready() {
  return existsSync(launcher) && spawnSync(launcher, ["--json", "status"], { timeout: 5000 }).status === 0;
}

/** Runs Blockpilot's steps, says where the pictures they take are, and gives the last step's reply. */
function play(script, pictures = []) {
  const result = spawnSync(launcher, ["--json", "--timeout", "120", script], { encoding: "utf8", timeout: 130000 });
  const said = `${script}\n${result.stderr}\n${result.stdout}`;
  assert(result.stdout.startsWith("{"), said);
  const replies = JSON.parse(result.stdout).results;
  // A step that starts with a question mark may fail.
  const steps = script.split(";").map((step) => step.trim());
  assert.equal(replies.length, steps.length, said);
  assert(replies.every((reply, at) => !reply.skip && (reply.ok !== false || steps[at].startsWith("?"))), said);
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
  play(`server time set 6000; ?server gamerule ${CLOCK} false; `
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

/** On a slow network a player's paint is on the wall long before the server has heard of it, and it stays. */
function checkSlowNetwork() {
  // A part of the picture just left of its middle, where the stroke comes from.
  const red = "assert pixels wall=0.42,0.49,0.46,0.51 wall.g<80";
  play("?server fill -6 -60 4 6 -56 4 stone_bricks; server tp @p 0.5 -60 1.8 0 0; "
    + "server item replace entity @p weapon.mainhand with sprayart:spray_can; wait 10t; load net 300; wait 20t; "
    + `key down key.use; turn 24 0 6t; screenshot 1280; ${red}; wait 20t; ${red}; key up key.use; wait 20t; ${red}; `
    + "load off; turn 0 0; wait 5t", ["Sprayed 300 ms ago on a slow network"]);
}

/** What each letter after the first is sprayed with: the number of the kind, the place on its wheel, and the paint. */
const LETTER_PAINTS = [
  [2, 1, "glitter.yellow"], [3, 6, "neon.green"], [1, 5, "matte.light_blue"], [3, 7, "neon.purple"],
];

/** The can's paint, as the server has it on the item. A new one has red in it, and no word of it. */
function canPaint() {
  const reply = JSON.stringify(play("server data get entity @p SelectedItem"));
  assert(reply.includes("sprayart:spray_can"), `There is no can in the hand: ${reply}`);
  return /sprayart:paint\W+([a-z0-9_.]+)/.exec(reply)?.[1] ?? "matte.red";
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
  // No frame is drawn between the flick and letting go, as it happens to quick players with slow computers.
  play(`key down key.sprayart.color; wait 8t; cursor ${x + 40},${y}; key up key.sprayart.color; wait 5t`);
  assert.equal(canPaint(), "matte.orange", "The end of a flick counts");
  // Its can is the last of the three right of the wheel.
  assert.equal(wheel(`scroll 2; click ${x + 108},${y + 13}`, ["Wide jet"]), "neon.orange");
  assert.equal(canWidth(), 2, "Scrolling up makes it wide");
  // Held no longer than a tap, which keeps the paint where the size was changed.
  play("key down key.sprayart.color; wait 2t; key press c; wait 1t; key up key.sprayart.color; wait 5t");
  assert.equal(canWidth(), 0, "After the widest comes the finest");
  assert.equal(canPaint(), "neon.orange");
  // The dot in the middle of the three, below the cans.
  wheel(`key press c; key press c; wait 1t; click ${x + 108},${y + 52}`, ["Sizes"]);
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

/** Sprays from one side to the other, once for each paint, so many degrees down. */
function sprayAcross(...lines) {
  for (const [down, ...paint] of lines) {
    choose(...paint);
    play(`turn 48 ${down}; wait 5t; key down key.use; wait 2t; turn -48 ${down} 40t; key up key.use; wait 3t`);
  }
  play("turn 0 0; wait 5t");
}

/** Paint on glass is seen from both sides. */
function checkGlass() {
  play("server fill -6 -60 4 6 -56 4 smooth_stone; server fill 1 -59 4 3 -57 4 glass; "
    + "server fill -1 -59 4 0 -57 4 orange_stained_glass; "
    + "server fill -4 -59 4 -2 -57 4 glass_pane[east=true,west=true]; "
    + "server item replace entity @p weapon.mainhand with sprayart:spray_can; wait 10t");
  sprayAcross([-8, 1, 3, "matte.red"], [6, 2, 5, "glitter.light_blue"], [20, 3, 6, "neon.green"]);
  picture("Glass");
  play("camera at 2.5,-57.6,8 look 0,-58.2,4");
  picture("Glass from behind", " hud=clean");
  play("camera reset; server fill -6 -60 4 6 -56 4 air; wait 5t");
}

/** Puts blocks side by side from the left, as many as fit before the player, and as high as asked. */
function row(z, high, blocks) {
  play(blocks.map((block, index) => `server fill ${2 - index} -60 ${z} ${2 - index} ${high - 61} ${z} ${block}`)
    .join("; ") + "; wait 10t");
}

/** Paint is on the parts of blocks that are there, and between the leaves of plants. */
function checkShapes() {
  row(4, 3, ["oak_leaves[persistent=true]", "spruce_leaves[persistent=true]",
    "stone_brick_stairs[facing=south]", "smooth_stone_slab", "oak_fence"]);
  sprayAcross([-8, 1, 0, "matte.white"], [6, 2, 5, "glitter.light_blue"], [20, 3, 6, "neon.green"]);
  picture("Shapes");
  play("camera at 3,-57.6,1.5 look -0.4,-58.8,4.2");
  picture("Shapes from the side", " hud=clean");
  play("camera reset; server fill -6 -60 4 6 -56 4 air");
  row(3, 1, ["poppy", "fern", "dandelion", "cornflower", "azure_bluet"]);
  sprayAcross([44, 1, 0, "matte.white"], [38, 3, 6, "neon.green"]);
  play("camera at 0.5,-58.7,2 look 0.5,-59.6,3.4");
  picture("Flowers", " hud=clean");
  play("camera reset; turn 0 0; server fill -6 -60 3 6 -60 3 air; wait 5t");
}

/** Paint lies in a groove in snow, whose far wall is seen from wherever the camera is. */
function checkSnow() {
  play("?server fill -6 -60 4 6 -56 4 air; server fill -4 -60 2 4 -60 6 snow[layers=3]; server tp @p 0.5 -60 1.8 0 0; "
    + "server item replace entity @p weapon.mainhand with sprayart:spray_can; wait 10t");
  sprayAcross([54, 1, 3, "matte.red"], [40, 2, 5, "glitter.light_blue"], [30, 3, 6, "neon.green"]);
  play("turn 0 42; wait 5t");
  picture("Snow");
  play("camera at 0.2,-58.7,2 look 0.6,-59.6,3.4");
  picture("Snow up close", " hud=clean");
  play("camera at -2.4,-58.6,5.9 look 0.4,-59.6,3.4");
  picture("Snow from the other side", " hud=clean");
  // Paint on paint, across the seams between blocks.
  play("camera reset; wait 2t");
  sprayAcross([44, 1, 0, "matte.white"], [50, 1, 5, "matte.light_blue"], [35, 1, 5, "matte.light_blue"]);
  play("turn -30 30; wait 2t; key down key.use; wait 2t; turn 40 58 40t; key up key.use; wait 3t; turn 0 42; wait 5t");
  picture("Colors in snow", " hud=clean");
  play("camera reset; turn 0 0; server fill -6 -60 2 6 -60 6 air; server fill -6 -60 4 6 -56 4 snow_block; wait 5t");
  sprayAcross([-12, 1, 3, "matte.red"], [4, 2, 5, "glitter.light_blue"], [20, 3, 6, "neon.green"]);
  play("camera at -1.6,-58,2.2 look 0.4,-58.5,4");
  picture("Wall of snow", " hud=clean");
  play("camera reset; server fill -6 -60 4 6 -56 4 air; wait 5t");
}

/** With improved transparency the game draws paint in another way, and yet it is before its block and in one piece. */
function checkTransparency() {
  play("option improvedTransparency true; wait 20t; server tp @p 0.5 -60 1.8 0 0; "
    + "server item replace entity @p weapon.mainhand with sprayart:spray_can; "
    + "server fill -6 -60 4 6 -56 4 stone_bricks; server fill -6 -60 4 -1 -56 4 snow_block; wait 10t");
  sprayAcross([-12, 1, 3, "matte.red"], [4, 2, 5, "glitter.light_blue"], [20, 3, 6, "neon.green"]);
  picture("Improved transparency", " hud=clean");
  play("camera at 5,-58.2,2.8 look -2,-58.6,4");
  picture("Improved transparency from the side", " hud=clean");
  play("camera at 0.5,-58,-14 look 0.5,-58.4,4");
  picture("Improved transparency from afar", " hud=clean");
  play("camera reset; option improvedTransparency false; server fill -6 -60 4 6 -56 4 air; wait 5t");
}

/** Clicks the first thing on the screen whose label has a text. */
function press(text) {
  const find = (rows, label) => rows.find((row) => row.bounds && row.label?.includes(label));
  let rows = play("screen full").rows;
  const search = find(rows, "Search");
  if (!find(rows, text) && search) {
    // A long list goes on below the screen.
    play(`click ${search.key}; wait 2t; type ${text}; wait 10t`);
    rows = play("screen full").rows;
  }
  const [x, y, width, height] = find(rows, text)?.bounds ?? [];
  assert(x !== undefined, `There is no ${text} on ${JSON.stringify(rows)}`);
  play(`click ${x + Math.floor(width / 2)},${y + Math.floor(height / 2)}; wait 5t`);
}

/** With the key held, a wet sponge wipes and stays in the hand. Once it was up, a press places it on the bare wall. */
function checkSponge() {
  play("?server fill -6 -60 4 6 -56 4 stone_bricks; server gamemode survival @p; server tp @p 0.5 -60 1.8 0 0; "
    + "server item replace entity @p weapon.mainhand with sprayart:spray_can; wait 10t");
  play("server gamemode creative @p; key down key.use; wait 10t; key up key.use; wait 5t; "
    + "server gamemode survival @p; server item replace entity @p weapon.mainhand with wet_sponge; wait 10t; "
    + "key down key.use; wait 40t; key up key.use; wait 10t; server execute if block 0 -59 3 air");
  picture("Wiped with a sponge");
  play("key press key.use; wait 10t; server execute if block 0 -59 3 wet_sponge; server setblock 0 -59 3 air; wait 5t");
}

/** A press on a full cauldron fills the washer, and another one sprays. */
function checkTank() {
  play("server setblock 0 -59 3 water_cauldron[level=3]; server item replace entity @p weapon.mainhand with "
    + "sprayart:pressure_washer; wait 10t; key press key.use; wait 10t; server execute if block 0 -59 3 cauldron; "
    + "key down key.use; wait 20t; screenshot 1280; key up key.use; wait 5t", ["Full washer"]);
  play("server setblock 0 -59 3 air; server gamemode creative @p; wait 5t");
}

/** Spraying leaves its colors on the hands, also on the bare arm that players see of their own. */
function checkHands() {
  play("?server fill -6 -60 4 6 -56 4 stone_bricks; server gamemode creative @p; server tp @p 0.5 -60 1 0 0; "
    + "server item replace entity @p weapon.mainhand with sprayart:spray_can; wait 10t; "
    + "key down key.use; wait 80t; key up key.use; wait 5t");
  choose(3, 6, "neon.green");
  play("key down key.use; wait 80t; key up key.use; wait 5t; "
    + "server item replace entity @p weapon.mainhand with air; wait 15t");
  picture("Stained hand");
  play("key press key.togglePerspective; key press key.togglePerspective; wait 5t");
  picture("Stained hands on the model");
  play("key press key.togglePerspective; wait 5t; server fill -6 -60 4 6 -56 4 air; wait 5t");
}

/** Where the middle of the wheel is across, and where what is beside it begins, as Places.spread has them. */
function spread(width, between) {
  const taken = 132 + between + 42;
  const apart = Math.min(44, Math.floor((width - taken) / 4));
  const left = Math.floor((width - taken) / 2) - apart;
  return [left + 66, left + 132 + apart];
}

/** In Creative, E on the wheel opens a screen that puts another paint at a place of it. */
function checkPalette() {
  play("server gamemode creative @p; server item replace entity @p weapon.mainhand with sprayart:spray_can; wait 10t");
  play("key down key.sprayart.color; wait 8t; key press key.keyboard.e; wait 5t; key up key.sprayart.color; wait 5t");
  picture("Paints on the wheel");
  const { size } = play("screen full");
  const [x, y] = size.map((side) => Math.floor(side / 2));
  const [middle, paints] = spread(size[0], 92);
  // The place at the top, and the third square, which is magenta.
  play(`click ${middle},${y - 52}; wait 2t; click ${paints + 58},${y - 36}; wait 5t`);
  picture("Magenta on top of the wheel");
  play("key press key.keyboard.e; wait 5t");
  assert.equal(wheel(`cursor ${x},${y - 40}`, ["Wheel with magenta"]), "matte.magenta");
}

/** A bench fills the can in hand with a color typed in, and in Survival only for its dyes. Neon goes with ink. */
function checkBench() {
  play("server gamemode survival @p; ?server clear @p; server setblock 0 -60 3 sprayart:color_mixing_bench; "
    + "server tp @p 0.5 -60 0.8 0 32; server item replace entity @p weapon.mainhand with sprayart:spray_can; "
    + "server give @p red_dye; server give @p yellow_dye; wait 10t");
  picture("Bench");
  play("use; wait 5t; key press key.keyboard.3; wait 5t");
  picture("Bench without all of its price");
  play("server give @p blue_dye; server give @p glow_ink_sac; wait 5t");
  const { size, rows } = play("screen full");
  const click = (label) => {
    const [x, y, width, height] = rows.find((row) => row.label === label).bounds;
    return `click ${x + Math.floor(width / 2)},${y + Math.floor(height / 2)}; wait 2t; `;
  };
  play(`${click("Color as Six Digits")}type 12a5b7; wait 5t; `
    + `click ${spread(size[0], 100)[0]},${Math.floor(size[1] / 2) - 52}; wait 2t`);
  picture("Color typed in at the bench");
  play(`${click("Fill")}wait 10t`);
  picture("Filled at the bench");
  assert.equal(canPaint(), "neon.12a5b7");
  play(`server gamemode creative @p; wait 5t; key press key.keyboard.1; wait 2t; ${click("Fill")}wait 10t`);
  picture("Filled at the bench in Creative");
  assert.equal(canPaint(), "matte.12a5b7");
  const isOpen = () => Boolean(play("?screen full").rows?.some((row) => row.label === "Fill"));
  assert(isOpen(), "The bench's screen closed by itself");
  play("server setblock 0 -60 3 air; wait 5t");
  assert(!isOpen(), "The bench's screen is still open without a bench");
  play("?server fill -6 -60 4 6 -56 4 stone_bricks; server tp @p 0.5 -60 1.8 0 0; wait 10t; "
    + "turn -20 0; key down key.use; turn 20 0 15t; key up key.use; wait 10t");
  picture("A wall in a mixed color");
  play("server fill -6 -60 4 6 -56 4 air; wait 5t");
}

/** The settings, found from the list of mods, change the look at once and are kept. The next run starts with it. */
function checkSettings() {
  const kept = join(run, "config/sprayart.json");
  const before = existsSync(kept) && JSON.parse(readFileSync(kept, "utf8")).pixelated;
  play("?server fill -6 -60 4 6 -56 4 stone_bricks; server tp @p 0.5 -60 1.8 0 0; "
    + "server item replace entity @p weapon.mainhand with sprayart:spray_can; wait 10t");
  sprayAcross([-8, 1, 3, "matte.red"], [6, 2, 5, "glitter.light_blue"], [20, 3, 6, "neon.green"]);
  picture(before ? "Pixelated since the last run" : "Fine");
  play("key press key.keyboard.escape; wait 10t");
  press("Mods");
  press("Spray Art");
  press("Config");
  press("Paint Pixels");
  picture("Settings");
  assert.equal(JSON.parse(readFileSync(kept, "utf8")).pixelated, !before);
  play("close; wait 5t; ?close; wait 5t; ?close; wait 10t");
  picture(before ? "Fine again" : "Pixelated");
}

/** Puts items in the 2 x 2 grid by hand, the first of a kind that the player has, and takes what comes out. */
function craftByHand(items) {
  play("key press key.inventory; wait 5t");
  items.forEach((item, index) => {
    const { rows } = play("screen full");
    const from = rows.find((row) => row.item === item && Number(row.key.slice(1)) > 4)?.key;
    assert(from, `There is no ${item} to craft with in ${JSON.stringify(rows)}`);
    // One of them goes to the grid, whose slots are 1 to 4, and the rest back.
    play(`click ${from}; wait 1t; click s${index + 1} right; wait 1t; click ${from}; wait 1t`);
  });
  play("wait 3t; screenshot 1280", ["Loading a can"]);
  // Slot 36 is the first of the hotbar.
  play("click s0; wait 1t; click s36; wait 3t; close; wait 3t; key press key.hotbar.1; wait 5t");
}

/** How much paint the can has, of each it has any of. The server has it on the item, each after its paint's number. */
function canLoad() {
  const reply = JSON.stringify(play("server data get entity @p SelectedItem"));
  const numbers = /sprayart:load\W+I;([\d, ]+)/.exec(reply)?.[1].split(",").map(Number) ?? [];
  return numbers.filter((left, at) => at % 2 === 1 && left > 0);
}

/** In Survival a can is crafted empty, loaded with dyes and used up, as the wheel shows. */
function checkSurvival() {
  play("server clear @p; server gamemode survival @p; wait 2t; "
    + "?server fill -6 -60 4 6 -56 4 stone_bricks; server setblock 2 -60 1 crafting_table; "
    + "server tp @p 0.5 -60 1.8 0 0; server give @p iron_ingot 3; server give @p gunpowder; "
    + "server give @p stone_button; wait 10t; craft sprayart:spray_can; wait 5t; ?close; "
    + "server setblock 2 -60 1 air; turn 0 0; wait 5t; "
    + "select sprayart:spray_can; wait 3t; key down key.use; wait 10t; screenshot 1280; key up key.use", ["Empty can"]);
  assert.deepEqual(canLoad(), [], "A new can is empty");
  play(["red_dye 2", "yellow_dye", "magenta_dye", "lime_dye", "glow_ink_sac"]
    .map((item) => `server give @p ${item}`).join("; ") + "; wait 5t");
  const [can, red] = ["sprayart:spray_can", "red_dye"];
  craftByHand([can, red, red, "yellow_dye"]);
  assert.equal(canPaint(), "matte.red");
  assert.deepEqual(canLoad().sort((a, b) => a - b), [120, 240]);
  craftByHand([can, "lime_dye", "magenta_dye", "glow_ink_sac"]);
  assert.equal(canLoad().length, 4);
  play("turn -20 0; wait 2t; key down key.use; wait 2t; turn 20 0 98t; key up key.use; wait 5t; turn 0 0; wait 5t");
  const left = Math.max(...canLoad());
  assert(left >= 218 && left <= 221, `100 ticks take 20 puffs of 240, not ${240 - left}`);
  picture("Sprayed in Survival");
  wheel("wait 5t", ["Wheel in Survival"]);
  // The place at the top has white, which was never loaded.
  const [x, y] = middle();
  assert.equal(wheel(`cursor ${x},${y - 40}`, ["Empty color"]), "matte.white");
  play("server gamemode creative @p; server clear @p; wait 5t");
}

const failed = [];

/** Plays a scene, and goes on to the next where it fails, as a turn in the queue is long to wait for. */
function scene(name, check) {
  if (values.only && !values.only.split(",").includes(name)) return;
  try {
    check();
  } catch (error) {
    failed.push(name);
    console.error(`Failed at ${name}:`, error);
    play("?close; ?load off; camera reset; turn 0 0; server gamemode creative @p; "
      + "?server fill -6 -60 1 6 -56 6 air; wait 5t");
  }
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
  play(`create world ${world} flat peaceful; wait 40t; server gamemode creative @p; server time set 6000; `
    + `?server gamerule ${CLOCK} false; server tp @p 0.5 -60 1.8 0 0; wait 5t`);
  // Newer versions put the mouse where the real one is, until the script has moved it once.
  play("key press key.inventory; wait 5t; cursor 1,1; wait 2t; key press escape; wait 5t");
  scene("the inventory", checkListed);
  scene("painting", checkPainting);
  scene("a slow network", checkSlowNetwork);
  scene("glass", checkGlass);
  scene("shapes", checkShapes);
  scene("snow", checkSnow);
  if (isAtLeast("26.3")) scene("improved transparency", checkTransparency);
  scene("Survival", checkSurvival);
  scene("a sponge", checkSponge);
  scene("a washer's tank", checkTank);
  scene("stained hands", checkHands);
  scene("the paints on the wheel", checkPalette);
  scene("a bench", checkBench);
  if (loaderOf(node) !== "fabric") scene("the settings", checkSettings);
  play(`leave; delete world ${world}`);
  assert.deepEqual(failed, [], "Some scenes failed, as told above");
  console.log(`Passed ${node} with${mods.length ? "" : "out"} Luminel`);
} finally {
  if (ready()) spawnSync(launcher, ["quit"], { timeout: 15000 });
  else if (client.exitCode === null) client.kill();
}
