// node --test tools/*.test.mjs
// The language files naming the same things, each key the code asks for among them.

import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { test } from "node:test";
import { ITEMS, TREE } from "./nodes.mjs";

const LANG = join(TREE, "src/main/resources/assets/sprayart/lang");
const CODE = join(TREE, "src/main/java");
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
  const asked = [...sources.matchAll(/"((?:key|item|message)\.sprayart\.[a-z_.]+)"/g)].map((match) => match[1]);
  asked.push(...ITEMS.map((item) => `item.sprayart.${item}`));
  asked.forEach((key) => assert.ok(key in english, key));
});
