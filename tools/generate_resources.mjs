#!/usr/bin/env node
// The item models and recipes in five data formats, plus the item definition required since 1.21.4. Writes
// src/generated afresh, so nothing it no longer makes stays behind.
import { mkdirSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { ITEMS, TREE, treeProperties } from "./nodes.mjs";

const { mod_id: mod } = treeProperties();
const GENERATED = join(TREE, "src/generated");
const FORMATS = ["1.20.1", "1.21.1", "1.21.4", "26.1", "26.3"];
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
/** The washer in use points ahead, its trigger below: toward what one looks at, and in another's hand at the hip. */
const AHEAD = {
  thirdperson_righthand: { rotation: [72, 95, -38], translation: [-0.4, 4, 0.4], scale: [0.85, 0.85, 0.85] },
  thirdperson_lefthand: { rotation: [72, -85, 38], translation: [-0.4, 4, 0.4], scale: [0.85, 0.85, 0.85] },
  firstperson_righthand: { rotation: [0, 107, -34], translation: [0, 3, 0], scale: [0.68, 0.68, 0.68] },
  firstperson_lefthand: { rotation: [0, -73, 34], translation: [0, 3, 0], scale: [0.68, 0.68, 0.68] },
};

/** Whether a format is this one or a later one. */
function isSince(format, first) {
  return FORMATS.indexOf(format) >= FORMATS.indexOf(first);
}

function write(format, path, data) {
  const file = join(GENERATED, format, path);
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, `${JSON.stringify(data, null, 2)}\n`);
}

/** The recipes, and what puts them in the recipe book. The one that loads a can is code. */
function recipes(format) {
  const old = format === "1.20.1";
  const ingredient = (id) => isSince(format, "1.21.4") ? id : id.startsWith("#") ? { tag: id.slice(1) } : { item: id };
  const unlocked = (recipe) => isSince(format, "26.3") ? { recipes: [recipe] } : { recipe };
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
        has_the_recipe: { trigger: "minecraft:recipe_unlocked", conditions: unlocked(item) },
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

/** The advancements and their pictures. The code says when a player has one, as no trigger of the game knows. */
const ADVANCEMENTS = Object.entries({
  fresh_paint: `${mod}:spray_can`,
  going_over: "minecraft:magenta_dye",
  local_artist: "minecraft:bell",
  clean_slate: "minecraft:wet_sponge",
  caught_red_handed: "minecraft:red_dye",
  gotcha: `${mod}:pressure_washer`,
});

function advancements(format) {
  const old = format === "1.20.1";
  const background = isSince(format, "1.21.4") ? "minecraft:block/bricks" : "minecraft:textures/block/bricks.png";
  const [[root]] = ADVANCEMENTS;
  for (const [name, item] of ADVANCEMENTS) {
    const text = (part) => ({ translate: `advancements.${mod}.${name}.${part}` });
    write(format, `data/${mod}/${old ? "advancements" : "advancement"}/${name}.json`, {
      ...(name !== root && { parent: `${mod}:${root}` }),
      display: { icon: old ? { item } : { id: item }, title: text("title"), description: text("description"),
        ...(name === root && { background }) },
      criteria: { done: { trigger: "minecraft:impossible" } },
    });
  }
}

/** The washer's model, and the one for while it is in use. */
function washer(format) {
  const model = `${mod}:item/pressure_washer`;
  const held = { parent: "minecraft:item/handheld", textures: { layer0: model } };
  const defined = isSince(format, "1.21.4");
  // Before items had definitions, a model names another for where a property that the code sets is 1.
  const overrides = [{ predicate: { [`${mod}:in_use`]: 1 }, model: `${model}_in_use` }];
  write(format, `assets/${mod}/models/item/pressure_washer.json`, defined ? held : { ...held, overrides });
  write(format, `assets/${mod}/models/item/pressure_washer_in_use.json`, { ...held, display: AHEAD });
  if (defined) {
    const shown = (name) => ({ type: "minecraft:model", model: name });
    write(format, `assets/${mod}/items/pressure_washer.json`, { model: { type: "minecraft:condition",
      property: "minecraft:using_item", on_true: shown(`${model}_in_use`), on_false: shown(model) } });
  }
}

rmSync(GENERATED, { recursive: true, force: true });
for (const format of FORMATS) {
  washer(format);
  for (const item of ITEMS.filter((name) => name !== "pressure_washer")) {
    const model = `${mod}:item/${item}`;
    const can = item === "spray_can";
    const label = can ? { layer1: `${model}_label` } : {};
    write(format, `assets/${mod}/models/item/${item}.json`,
      { parent: "minecraft:item/generated", textures: { layer0: model, ...label }, ...(can && { display: UPRIGHT }) });
    if (isSince(format, "1.21.4")) {
      const tints = can ? { tints: TINTS } : {};
      write(format, `assets/${mod}/items/${item}.json`, { model: { type: "minecraft:model", model, ...tints } });
    }
  }
  recipes(format);
  advancements(format);
  // Forge 1.20.1 loads a mod's files as a pack only with this beside them.
  if (format === "1.20.1") {
    write(format, "pack.mcmeta", { pack: { description: "Spray Art's assets and data", pack_format: 15 } });
  }
}
