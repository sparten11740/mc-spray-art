# Contributing

Use Node 24 and the Gradle wrapper, which needs a JDK to start. Stonecutter checks in the 1.21.1 NeoForge view. Keep the loader entry points and event wiring in `platform/`, Minecraft API differences in `mc/`, and rendering in `client/`. Forge and NeoForge share deferred registration. Server code must load without Luminel.

- `./gradlew build` runs unit tests and headless GameTests across all 15 targets. Jars land in `build/libs/`.
- `node tools/generate_resources.mjs` writes item models and definitions for the four data formats.
- `node --test tools/*.test.mjs` checks the tooling. `node tools/audit.mjs` checks the jars and their metadata.
- `node tools/boot.mjs` starts the packaged jars on all 21 dedicated server combinations. It downloads server files and writes `eula=true` to the isolated test servers. Run it only if you accept the Minecraft EULA.
- Gradle activates the Git hooks. They lint staged code and commit messages. Run `node tools/gate.mjs` before a push,
  which is refused without it.

To check the mod in a muted dev client, run it once without Luminel and once with it.

```sh
node tools/playtest.mjs --node 26.4.1-fabric
node tools/playtest.mjs --node 26.4.1-fabric --mods /absolute/path/to/luminel-1.7.0+26.4.1-fabric.jar
```

The harness uses Blockpilot in a new flat world.

## Luminel

Luminel is optional. Keep every use of it in `compat/luminel/`, declare it optional at any version in the loader metadata, and never mark it required on CurseForge or Modrinth. `BoundariesTest` and `tools/audit.mjs` check this.

## Release workflow

The manual build runs the checks and dedicated server boots. A matching version tag builds the release described in [CHANGELOG.md](CHANGELOG.md). Alphas stay on GitHub. Non-alpha releases target CurseForge and optionally Modrinth for the two 26.1.x jars. Configure the `release` environment with `CURSEFORGE_PROJECT_ID` and `CURSEFORGE_TOKEN` before a non-alpha release. To enable the Modrinth uploads add `MODRINTH_PROJECT_ID` and `MODRINTH_TOKEN`. Project IDs are variables and tokens are secrets.

## Supported versions

The same 15 jars and 21 combinations as Luminel 1.7.0.

| Minecraft | Jars | Java |
| --- | --- | --- |
| 1.20.1 | Fabric, Forge (also NeoForge 47.1) | 17 |
| 1.21.1, 1.21.11 | Fabric, NeoForge | 21 |
| 26.1, 26.1.1, 26.1.2 | One 26.1.2 jar per loader for Fabric and NeoForge | 25 |
| 26.2, 26.3 | Fabric, NeoForge | 25 |
| 26.4 | Fabric, NeoForge | 25 |
| 26.4.1 | Fabric, NeoForge (the 26.4 jar) | 25 |
