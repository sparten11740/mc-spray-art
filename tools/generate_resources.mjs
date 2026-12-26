#!/usr/bin/env node
// The item models and recipes in four data formats, plus the item definition required since 1.21.4. Writes
// src/generated afresh, so nothing it no longer makes stays behind.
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

/** The recipes, and what puts them in the recipe book. The one that loads a can is code. */
function recipes(format) {
  const old = format === "1.20.1";
  const plain = format === "1.21.4" || format === "26.1";
  const ingredient = (id) => plain ? id : id.startsWith("#") ? { tag: id.slice(1) } : { item: id };
  const [folder, unlocks] = old ? ["recipes", "advancements"] : ["recipe", "advancement"];
  // Having the item named by unlock shows the recipe.
  const craft = (name, unlock, shape) => {
    const item = `${mod}:${name}`;
    write(format, `data/${mod}/${folder}/${name}.json`,
      { ...shape, category: "equipment", result: old ? { item } : { id: item } });
    write(format, `data/${mod}/${unlocks}/recipes/tools/${name}.json`, {
      parent: "minecraft:recipes/root",
      criteria: {
        [`has_${unlock}`]: {
          trigger: "minecraft:inventory_changed",
          conditions: { items: [{ items: [`minecraft:${unlock}`] }] },
        },
        has_the_recipe: { trigger: "minecraft:recipe_unlocked", conditions: { recipe: item } },
      },
      requirements: [["has_the_recipe", `has_${unlock}`]],
      rewards: { recipes: [item] },
    });
  };
  const iron = ingredient("minecraft:iron_ingot");
  write(format, `data/${mod}/${folder}/load_can.json`, { type: `${mod}:load_can` });
  craft("spray_can", "gunpowder", {
    type: "minecraft:crafting_shaped",
    pattern: [" B ", "IGI", " I "],
    key: { B: ingredient("#minecraft:buttons"), G: ingredient("minecraft:gunpowder"), I: iron },
  });
  craft("pressure_washer", "piston", {
    type: "minecraft:crafting_shaped",
    pattern: ["III", " PB"],
    key: { I: iron, P: ingredient("minecraft:piston"), B: ingredient("minecraft:bucket") },
  });
  craft("eraser", "sponge", {
    type: "minecraft:crafting_shapeless",
    ingredients: ["minecraft:sponge", "minecraft:slime_ball"].map(ingredient),
  });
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
  recipes(format);
  // Forge 1.20.1 loads a mod's files as a pack only with this beside them.
  if (format === "1.20.1") {
    write(format, "pack.mcmeta", { pack: { description: "Spray Art's assets and data", pack_format: 15 } });
  }
}
