// Letters for the playtest to spray: each a list of strokes, each stroke the points it goes through, in units of a
// letter one wide with its foot at 0.
const LETTERS = {
  A: [[[0, 0], [0.5, 1.5], [1, 0]], [[0.22, 0.6], [0.78, 0.6]]],
  P: [[[0.1, 0], [0.1, 1.5], [0.6, 1.5], [0.9, 1.3], [0.9, 1], [0.6, 0.8], [0.1, 0.8]]],
  R: [[[0.1, 0], [0.1, 1.5], [0.6, 1.5], [0.9, 1.3], [0.9, 1], [0.6, 0.8], [0.1, 0.8], [0.9, 0]]],
  S: [[[0.9, 1.3], [0.5, 1.5], [0.1, 1.2], [0.3, 0.85], [0.7, 0.65], [0.9, 0.3], [0.5, 0], [0.1, 0.2]]],
  Y: [[[0, 1.5], [0.5, 0.75], [1, 1.5]], [[0.5, 0.75], [0.5, 0]]],
};
/** From one letter to the next. */
const ADVANCE = 1.25;
/** How far the aim goes in a tick, in blocks. The server sees it once a tick, so faster than this cuts corners. */
const SPEED = 0.08;

/** The strokes of each letter of a word, with the word's middle at 0. */
export function strokes(word) {
  const left = -(word.length * ADVANCE - (ADVANCE - 1)) / 2;
  return [...word].map((letter, index) => LETTERS[letter].map((stroke) =>
    stroke.map(([x, y]) => [left + index * ADVANCE + x, y])));
}

/** The angles from an eye to a point of a wall to its south, given how far right, up and away it is. */
export function aim([right, up], away) {
  const degrees = 180 / Math.PI;
  return [Math.atan2(right, away) * degrees, -Math.atan2(up, Math.hypot(right, away)) * degrees];
}

/** Blockpilot's steps to spray a stroke on that wall with the use key held. */
export function spray(stroke, away) {
  const turn = (point, ticks) => `turn ${aim(point, away).map((angle) => angle.toFixed(2)).join(" ")}${ticks}`;
  const steps = [turn(stroke[0], ""), "wait 2t", "key down key.use", "wait 2t"];
  stroke.slice(1).forEach((point, index) => {
    const [x, y] = stroke[index];
    const ticks = Math.max(1, Math.round(Math.hypot(point[0] - x, point[1] - y) / SPEED));
    steps.push(turn(point, ` ${ticks}t`));
  });
  return [...steps, "wait 5t", "key up key.use", "wait 2t"].join("; ");
}
