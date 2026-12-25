#!/usr/bin/env node
// The item models in four data formats, plus the item definition required since 1.21.4. Writes src/generated afresh,
// so nothing it no longer makes stays behind.
import { mkdirSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { ITEMS, TREE, treeProperties } from "./nodes.mjs";

const { mod_id: mod } = treeProperties();
const GENERATED = join(TREE, "src/generated");
const FORMATS = ["1.20.1", "1.21.1", "1.21.4", "26.1"];
/** The can as it is, and its label in the color that the code puts on the item, or in red as a new one sprays. */
const TINTS = [
  { type: "minecraft:constant", value: 0xffffff },
  { type: "minecraft:custom_model_data", index: 0, default: 0xb02e26 },
];

function write(format, path, data) {
  const file = join(GENERATED, format, path);
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, `${JSON.stringify(data, null, 2)}\n`);
}

rmSync(GENERATED, { recursive: true, force: true });
for (const format of FORMATS) {
  for (const item of ITEMS) {
    const model = `${mod}:item/${item}`;
    const label = item === "spray_can" ? { layer1: `${model}_label` } : {};
    const parent = item === "pressure_washer" ? "handheld" : "generated";
    write(format, `assets/${mod}/models/item/${item}.json`,
      { parent: `minecraft:item/${parent}`, textures: { layer0: model, ...label } });
    if (format === "1.21.4" || format === "26.1") {
      const tints = item === "spray_can" ? { tints: TINTS } : {};
      write(format, `assets/${mod}/items/${item}.json`, { model: { type: "minecraft:model", model, ...tints } });
    }
  }
  // Forge 1.20.1 loads a mod's files as a pack only with this beside them.
  if (format === "1.20.1") {
    write(format, "pack.mcmeta", { pack: { description: "Spray Art's assets and data", pack_format: 15 } });
  }
}
