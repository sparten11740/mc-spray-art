#!/usr/bin/env node
// Audits the jars a build made, before anyone plays them: every node has its jar, and each jar holds
// only what its own loader and game version should load. It carries its loader's metadata and no other's, that
// metadata pins the node's Minecraft versions, and it holds none of the other loaders' classes, no GameTests, nothing
// of Blockpilot's and none of Luminel's API, which Spray Art compiles against and never bundles.
// Luminel must be optional in the metadata and in the release uploads.
//
//   node tools/audit.mjs
//
// Reads build/libs as ./gradlew assemble leaves it. The exit code is 0 when every jar holds up and 1 when one does not.
import { spawnSync } from "node:child_process";
import { existsSync, readdirSync, readFileSync } from "node:fs";
import { basename, join, relative } from "node:path";
import { ITEMS, jarOf, loaderOf, nodeProperties, nodes, ROOT, supportedReleases, TREE, treeProperties }
  from "./nodes.mjs";

const LIBS = join(ROOT, "build", "libs");

// Each loader's metadata file, how it names the Minecraft versions the jar accepts, and the halves of
// dev/sprayart/platform its jar must not hold: the other loaders', and forgelike/ outside NeoForge and Forge.
const METADATA = {
  fabric: {
    file: "fabric.mod.json", pins: (text, range) => JSON.parse(text).depends?.minecraft === range,
    foreign: ["neoforge", "forge", "forgelike"],
  },
  neoforge: {
    file: "META-INF/neoforge.mods.toml", pins: (text, range) => dependencyRange(text, "minecraft") === range,
    foreign: ["fabric", "forge"],
  },
  forge: {
    file: "META-INF/mods.toml", pins: (text, range) => dependencyRange(text, "minecraft") === range,
    foreign: ["fabric", "neoforge"],
  },
};
// The most output an unzip may give, in bytes: far more than a jar's listing or any one entry of it.
const UNZIP_OUTPUT = 1 << 26;

// What no jar may hold: the GameTests, which stay in development, Blockpilot, which only plays them, and Luminel's
// classes, which Luminel's own jar brings.
const NEVER = [/^dev\/sprayart\/gametest\//, /SprayArtGameTests/, /Checks\.class$/,
  /\/structures?\/empty\.nbt$/, /blockpilot/i, /^dev\/luminel\//];

const failures = [];

/** Records a jar's fault. */
function fault(jar, what) {
  failures.push(`${jar}: ${what}`);
}

/** Read a loader dependency without matching the jar's own mod declaration. */
function dependencyRange(toml, id) {
  const block = toml.split("[[dependencies.").slice(1).find((part) => part.match(/modId\s*=\s*"([^"]*)"/)?.[1] === id);
  return block?.match(/versionRange\s*=\s*"([^"]*)"/)?.[1];
}

/** A shared jar must admit the oldest tested runtime as well as the version it was built against. */
function auditShared(name, loader, properties, text) {
  const releases = supportedReleases(properties);
  if (releases.length < 2) return;
  const first = releases[0];
  const from = first.minecraft_version;
  const to = releases.at(-1).minecraft_version;
  const fabric = loader === "fabric";
  const range = fabric ? `>=${from} <=${to}` : `[${from},${to}]`;
  if (properties.minecraft_version_range !== range) {
    fault(name, `expected Minecraft ${range} for the advertised versions`);
  }
  const metadata = fabric ? JSON.parse(text) : null;
  const required = fabric ? metadata.depends?.["fabric-api"] : dependencyRange(text, "neoforge");
  const expected = fabric ? `>=${first.fabric_api_version.split("+")[0]}` : `[${first.neo_version},)`;
  if (required !== expected) {
    fault(name, `expected ${fabric ? "Fabric API" : "NeoForge"} ${expected} for Minecraft ${from}, found ${required}`);
  }
}

/** Luminel must stay optional at any version: nothing may require it, bound its version or refuse one. */
function auditLuminel(name, loader, text) {
  if (loader === "fabric") {
    const { suggests, ...others } = JSON.parse(text);
    const named = ["depends", "recommends", "breaks", "conflicts"].filter((key) => others[key]?.luminel !== undefined);
    if (suggests?.luminel !== "*" || named.length) {
      fault(name, `expected Luminel only suggested, at any version${named.map((key) => `, found it in ${key}`)}`);
    }
    return;
  }
  const block = text.split("[[dependencies.").slice(1).find((part) => /modId\s*=\s*"luminel"/.test(part)) ?? "";
  const optional = loader === "forge" ? /^mandatory=false$/m : /^type="optional"$/m;
  if (!optional.test(block) || dependencyRange(text, "luminel") !== "[0,)") {
    fault(name, "expected Luminel optional, at any version");
  }
}

/** No upload may mark Luminel as anything but optional on CurseForge or Modrinth. */
function auditRelease() {
  const workflow = readFileSync(join(ROOT, ".github/workflows/release.yml"), "utf8");
  const relations = [...workflow.matchAll(/luminel:(\w+)/g)].map((match) => match[1]);
  if (relations.length !== 2 || relations.some((relation) => relation !== "optional")) {
    fault("release.yml", `expected luminel:optional in both uploads, found ${relations.join(", ") || "none"}`);
  }
}

/** The icon the mod list shows, under the one key its loader reads: NeoForge 26.2 and later warn about logoFile. */
function auditIcon(name, loader, properties, text) {
  const [major, minor] = properties.minecraft_version.split(".").map(Number);
  const key = loader === "neoforge" && (major > 26 || (major === 26 && minor >= 2)) ? "iconFile" : "logoFile";
  const found = loader === "fabric" ? `icon=${JSON.parse(text).icon}`
    : [...text.matchAll(/^(logoFile|iconFile)="([^"]+)"/gm)].map(([, field, path]) => `${field}=${path}`).join(", ");
  const expected = `${loader === "fabric" ? "icon" : key}=assets/sprayart/icon.png`;
  if (found !== expected) fault(name, `expected ${expected}, found ${found || "no icon"}`);
}

/** The classes a loader's half must hold. */
function loaderClasses(loader) {
  return {
    fabric: ["fabric/FabricEntrypoint", "fabric/FabricPaintStorage", "fabric/client/FabricClientEntrypoint"],
    neoforge: ["neoforge/NeoForgeEntrypoint", "neoforge/NeoForgePaintStorage", "forgelike/ForgeRegistration"],
    forge: ["forge/ForgeEntrypoint", "forge/ForgePaintStorage", "forgelike/ForgeRegistration"],
  }[loader].map((name) => `platform/${name}`);
}

/** The files below a folder, by their path in it. */
function filesIn(folder) {
  return readdirSync(folder, { recursive: true, withFileTypes: true }).filter((entry) => entry.isFile())
    .map((entry) => relative(folder, join(entry.parentPath, entry.name)).replaceAll("\\", "/"));
}

/** Check the classes, and every resource written or generated for this format, in the final remapped jar. */
function auditContents(name, paths, loader, format) {
  const classes = ["SprayArt", "BuildInfo", "mc/PaintStorage", "mc/PaintItem", "mc/MixingBench", "paint/ChunkPaint",
    "mixin/LevelChunkMixin", "compat/Compat", "compat/VersionFit",
    "compat/luminel/client/LuminelIntegration", ...loaderClasses(loader)];
  const required = [...classes.map((path) => `dev/sprayart/${path}.class`), "dev/sprayart/build.properties",
    "sprayart.mixins.json", ...(loader === "forge" ? ["sprayart.refmap.json"] : []),
    ...filesIn(join(TREE, "src/main/resources")), ...filesIn(join(TREE, "src/generated", format)),
    ...ITEMS.map((item) => `assets/sprayart/textures/item/${item}.png`)];
  required.filter((entry) => !paths.includes(entry)).forEach((entry) => fault(name, `missing ${entry}`));
}

/** The paths of the entries in a jar. */
function entries(jar) {
  const listing = spawnSync("unzip", ["-Z1", jar], { encoding: "utf8", maxBuffer: UNZIP_OUTPUT });
  return listing.stdout.split("\n").filter(Boolean);
}

/** One entry of a jar, as text. */
function entryText(jar, path) {
  return spawnSync("unzip", ["-p", jar, path], { encoding: "utf8", maxBuffer: UNZIP_OUTPUT }).stdout;
}

/**
 * The hook on a block being set must name the method as the game that players run does, or it does nothing and says
 * nothing: Forge finds the name in the refmap, and Fabric up to 1.21.x has its own in the class.
 */
function auditMixin(name, jar, loader, properties) {
  const [file, method] = loader === "forge" ? ["sprayart.refmap.json", "m_6978_"]
    : ["dev/sprayart/mixin/LevelChunkMixin.class",
      loader === "fabric" && properties.minecraft_version.startsWith("1.") ? "method_12010" : "setBlockState"];
  if (!entryText(jar, file).includes(`${method}(Lnet/minecraft/`)) fault(name, `expected ${method} in ${file}`);
}

/** Audits one node's jar against its node's loader and Minecraft versions. */
function audit(node) {
  const jar = jarOf(node);
  const name = basename(jar);
  if (!existsSync(jar)) {
    fault(name, "missing");
    return;
  }
  const loader = loaderOf(node);
  const properties = nodeProperties(node);
  const range = properties.minecraft_version_range;
  const paths = entries(jar);
  auditContents(name, paths, loader, properties.data_format);
  auditMixin(name, jar, loader, properties);
  const own = METADATA[loader];
  if (!paths.includes(own.file)) {
    fault(name, `no ${own.file}`);
  } else {
    const text = entryText(jar, own.file);
    if (!own.pins(text, range)) fault(name, `${own.file} does not pin Minecraft ${range}`);
    auditShared(name, loader, properties, text);
    auditLuminel(name, loader, text);
    auditIcon(name, loader, properties, text);
  }
  const othersMetadata = Object.entries(METADATA).filter(([other]) => other !== loader).map(([, meta]) => meta.file);
  const strays = paths.filter((path) => othersMetadata.includes(path)
    || own.foreign.some((half) => path.startsWith(`dev/sprayart/platform/${half}/`))
    || NEVER.some((pattern) => pattern.test(path)));
  strays.forEach((path) => fault(name, `holds ${path}`));
}

function main() {
  const every = nodes();
  every.forEach(audit);
  auditRelease();
  const expected = new Set(every.map((node) => basename(jarOf(node))));
  const built = existsSync(LIBS) ? readdirSync(LIBS) : [];
  const ofThisVersion = built.filter((name) => name.startsWith(`sprayart-${treeProperties().mod_version}+`));
  ofThisVersion.filter((name) => !expected.has(name)).forEach((name) => fault(name, "belongs to no node"));
  console.log(failures.length === 0
    ? `Every jar holds up: ${every.length} nodes.`
    : `${failures.length} faults:\n  ${failures.join("\n  ")}`);
  return failures.length === 0 ? 0 : 1;
}

process.exit(main());
