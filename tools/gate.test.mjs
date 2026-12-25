// node --test tools/*.test.mjs
// The push gate reading what a push sends, and booting the jars for what changes how they load, not for the rest.

import assert from "node:assert/strict";
import { test } from "node:test";
import { needsBoot, pushedCommits } from "./gate.mjs";

const NONE = "0".repeat(40);
const ONE = "1".repeat(40);
const TWO = "2".repeat(40);

test("a push's commits, each with what the remote had, a new ref's with nothing, a deletion's left out", () => {
  const lines = `refs/heads/main ${ONE} refs/heads/main ${TWO}\nrefs/tags/v1 ${TWO} refs/tags/v1 ${NONE}\n`
    + `(delete) ${NONE} refs/heads/old ${ONE}\n`;
  assert.deepEqual(pushedCommits(lines), [
    { ref: "refs/heads/main", local: ONE, remote: TWO },
    { ref: "refs/tags/v1", local: TWO, remote: null },
  ]);
});

test("the jars boot for a build script, a node's versions, a metadata template or a loader's half", () => {
  for (const file of ["settings.gradle.kts", "sprayart/build.neoforge.gradle.kts",
    "gradle/wrapper/gradle-wrapper.jar",
    "sprayart/versions/1.20.1-forge/gradle.properties",
    "sprayart/src/main/templates/META-INF/neoforge.mods.toml",
    "sprayart/src/main/java/dev/sprayart/platform/fabric/FabricEntrypoint.java",
    "sprayart/src/main/java/dev/sprayart/mc/PaintItem.java",
    "sprayart/src/generated/26.1/data/sprayart/recipe/spray_can.json"]) {
    assert.ok(needsBoot([file], []), file);
  }
});

test("the jars boot for a changed line registering something", () => {
  const items = "sprayart/src/main/java/dev/sprayart/client/CanKey.java";
  assert.ok(needsBoot([items], [items]));
});

test("the jars do not boot for a rule, a test, a tool or the docs", () => {
  const files = ["sprayart/src/main/java/dev/sprayart/client/PaintMesh.java", "tools/playtest.mjs", "README.md",
    "sprayart/src/test/java/dev/sprayart/BoundariesTest.java"];
  assert.equal(needsBoot(files, []), false);
});
