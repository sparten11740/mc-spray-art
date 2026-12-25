import assert from "node:assert/strict";
import { test } from "node:test";
import { aim, spray, strokes } from "./writing.mjs";

test("a word is centered", () => {
  const points = strokes("SAY").flat(2).map(([x]) => x);
  assert(Math.abs(Math.min(...points) + Math.max(...points)) < 0.11, points.join());
});

test("right of the eye is a greater yaw, and up a lesser pitch", () => {
  assert.deepEqual(aim([0, 0], 2).map(Math.abs), [0, 0]);
  assert.equal(Math.round(aim([2, 0], 2)[0]), 45);
  assert.equal(Math.round(aim([0, 2], 2)[1]), -45);
});

test("a stroke holds the key from its first point to its last", () => {
  assert.equal(spray([[0, 0], [0, 1]], 2),
    "turn 0.00 0.00; wait 2t; key down key.use; wait 2t; turn 0.00 -26.57 13t; wait 5t; key up key.use; wait 2t");
});
