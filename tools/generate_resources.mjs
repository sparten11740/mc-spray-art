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
/** The can is held upright, its nozzle toward the wall. */
const UPRIGHT = {
  thirdperson_righthand: { rotation: [72, 0, 0], translation: [0, 2, 1], scale: [0.45, 0.45, 0.45] },
  firstperson_righthand: { rotation: [0, -28, 8], translation: [-3.3, 2.9, 0], scale: [0.4, 0.4, 0.4] },
};

function write(format, path, data) {
  const file = join(GENERATED, format, path);
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, `${JSON.stringify(data, null, 2)}\n`);
}

rmSync(GENERATED, { recursive: true, force: true });
for (const format of FORMATS) {
  for (const item of ITEMS) {
    const model = `${mod}:item/${item}`;
    const can = item === "spray_can";
    const label = can ? { layer1: `${model}_label` } : {};
    const parent = item === "pressure_washer" ? "handheld" : "generated";
    write(format, `assets/${mod}/models/item/${item}.json`,
      { parent: `minecraft:item/${parent}`, textures: { layer0: model, ...label }, ...(can && { display: UPRIGHT }) });
    if (format === "1.21.4" || format === "26.1") {
      const tints = can ? { tints: TINTS } : {};
      write(format, `assets/${mod}/items/${item}.json`, { model: { type: "minecraft:model", model, ...tints } });
    }
  }
  // Forge 1.20.1 loads a mod's files as a pack only with this beside them.
  if (format === "1.20.1") {
    write(format, "pack.mcmeta", { pack: { description: "Spray Art's assets and data", pack_format: 15 } });
  }
}
