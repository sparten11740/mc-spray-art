// node --test tools/*.test.mjs
// The language files naming the same things, each key the code asks for among them.

import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { test } from "node:test";
import { BLOCKS, ITEMS, TREE } from "./nodes.mjs";

const LANG = join(TREE, "src/main/resources/assets/sprayart/lang");
const CODE = join(TREE, "src/main/java");
const DATA = join(TREE, "src/generated/1.21.1/data/sprayart/advancement");
const read = (name) => JSON.parse(readFileSync(join(LANG, name), "utf8"));

test("every language names what English does, with the same placeholders", () => {
  const english = read("en_us.json");
  for (const file of readdirSync(LANG)) {
    const other = read(file);
    assert.deepEqual(Object.keys(other).sort(), Object.keys(english).sort(), file);
    for (const [key, text] of Object.entries(other)) {
      assert.equal(text.split("%s").length, english[key].split("%s").length, `${file} ${key}`);
    }
  }
});

test("English names every key the code asks for", () => {
  const english = read("en_us.json");
  const sources = readdirSync(CODE, { recursive: true }).filter((file) => file.endsWith(".java"))
    .map((file) => readFileSync(join(CODE, file), "utf8")).join("\n");
  const asked = [...sources.matchAll(/"((?:key|item|message|paint|screen)\.sprayart\.[a-z_.]*[a-z_])"/g)]
    .map((match) => match[1]);
  asked.push(...ITEMS.map((item) => `item.sprayart.${item}`), ...BLOCKS.map((block) => `block.sprayart.${block}`));
  // The colors with neon, each a constant with its dye's color and the neon one's.
  const neons = [...sources.matchAll(/\b([A-Z_]+)\(0x[0-9A-F]{6}, 0x[0-9A-F]{6}\)/g)];
  assert.equal(neons.length, 14);
  asked.push(...neons.map((match) => `paint.sprayart.neon.${match[1].toLowerCase()}`));
  // The advancements, whose texts their files name.
  const files = readdirSync(DATA).filter((file) => file.endsWith(".json"));
  const shown = files.map((file) => JSON.parse(readFileSync(join(DATA, file), "utf8")).display);
  assert.ok(shown.length > 0);
  asked.push(...shown.flatMap(({ title, description }) => [title.translate, description.translate]));
  asked.forEach((key) => assert.ok(key in english, key));
});

/** The game reads over a name that it doesn't know, so the wrong one would go unnoticed. */
test("a block may be lost in an explosion, as each version of the game writes it", () => {
  const made = join(TREE, "src/generated");
  const isNew = (file) => file.split("/")[0].localeCompare("26.3", "en", { numeric: true }) >= 0;
  const tables = readdirSync(made, { recursive: true }).filter((file) => /loot_tables?\/blocks\/\w+\.json$/.test(file));
  assert(tables.some(isNew) && !tables.every(isNew));
  for (const file of tables) {
    const [pool] = JSON.parse(readFileSync(join(made, file), "utf8")).pools;
    const survives = "minecraft:survives_explosion";
    assert.deepEqual(isNew(file) ? pool.condition : pool.conditions,
      isNew(file) ? { type: survives } : [{ condition: survives }], file);
  }
});
