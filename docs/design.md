# Spray Art design

Status: draft 3, 2026-12-25, after the game and rendering reviews. Only the scaffold is built. Numbers marked (guess) need a measurement.

## Supported matrix

Source of truth: Luminel's `v1.6.0` tag (`origin/main`, released 2026-12-25), its `settings.gradle.kts`,
`luminel/versions/*/gradle.properties` and release assets. 15 jars serve 21 game and loader combinations.

| Minecraft | Fabric | NeoForge | Forge | Java |
| --- | --- | --- | --- | --- |
| 1.20.1 | own jar | the Forge jar, on NeoForge 47.1 | own jar | 17 |
| 1.21.1 | own jar | own jar | - | 21 |
| 1.21.11 | own jar | own jar | - | 21 |
| 26.1, 26.1.1 | the 26.1.2 jar | the 26.1.2 jar (beta loader) | - | 25 |
| 26.1.2 | own jar | own jar | - | 25 |
| 26.2 | own jar | own jar | - | 25 |
| 26.3 | own jar | own jar | - | 25 |
| 26.4 | own jar | own jar (beta loader) | - | 25 |
| 26.4.1 | own jar | the 26.4 jar (beta loader) | - | 25 |

Gaps and traps:

- No jar of its own for 26.4.1 on NeoForge. The 26.4 jar covers it from Luminel 1.6.0; 1.5.2 did not support it.
- NeoForge for 26.4 and 26.4.1 has beta releases only.
- Forge exists for 1.20.1 alone, as in Luminel. Versions between the listed ones (1.21.4, say) are not covered.
- Mining Helmet's committed state lacks 26.4.1 on NeoForge. Its uncommitted 1.3.0 work has it.

## Luminel stays optional

Mining Helmet is the template, but three things in it must not be copied:

- `release.yml` uploads with `luminel:required`, to CurseForge and Modrinth. Here it is `luminel:optional`.
- `fabric.mod.json` has `breaks` on Luminel's version, and the Forge and NeoForge metadata have a bounded version
  range. Either one stops the game when another Luminel is installed. Here the metadata accepts any version, and the
  code enters the integration only with a version that fits (as Neon Art's `compat/VersionFit` does).
- Luminel's own README tells mods to mark it required on CurseForge. This project's rule overrides that.

All use of `dev.luminel` lives in `compat/luminel/client`. A unit test fails on an import elsewhere, and the jar audit
fails on a required dependency or a bundled Luminel class. The lowest version the code works with is set per node,
from Luminel's guide: 1.2.5 on 26.1.x, 1.2.6 on 26.4 (a crash fix), 1.6.0 on 26.4.1 with NeoForge. Every node is booted and playtested with and without it.
The first use: fluorescent paint casts its color as light. Without Luminel it is only drawn at full brightness.
Luminel draws at most 256 lights a frame, so one light serves the canvases of a section and face, 64 at most.

## Gameplay, first version

- A spray can per dye color. Hold use to spray, within 4 blocks (guess). Distance widens and thins the spot.
- Sneaking starts a stroke on a block that opens when used, such as a crafting table.
- Paint sits on full, sturdy faces of blocks that occlude. Glass comes later, as paint is drawn before it. Aiming at any other face shows that it can't be painted.
- More of the same paint builds up. Other paint takes a texel over by chance, the likelier the thicker it lands, and never
  makes it thinner. Edges are speckled and thin paint covers in the end. Nothing blends, as a byte can't hold two colors.
- Undo takes back a player's last strokes, one at a time, up to 20 strokes and 128 canvases. A texel someone
  else changes since is theirs, even where it looks the same, so undo never touches it. Each texel has its strokes in a stack, and undo takes one
  out: it is as if that stroke had never been, whoever undoes first. Water thins anew what
  is then below it. Paint keeps the look it got when it was sprayed, even where it built up on what is now gone.
  Two known limits, as exact answers would take layers without end: water that a stroke puts on a texel again after
  someone else painted it counts only once, and the water of a player who left goes with the stroke below it.
  Removing a canvas for good, or replacing its block, clears it from every history. What is left on a canvas is
  credited to who painted it. Of a stroke over more canvases, the newest part can be undone. It works for cans, eraser and
  washer alike, after the same permission checks, and only where the block is still the same. Leaving forgets it.
- An eraser takes off paint within a sharp edge, for fine corrections.
- The can's and the eraser's width is adjustable, by scrolling while sneaking. The server holds it to the allowed range.
- A pressure washer cleans large pieces. Hold use for a jet of water that thins paint until the wall is
  bare, wider than a can's spot and from farther away, 8 blocks (guess). Its jet is a stroke like the can's, so it takes
  the same server checks, claims, rate limit, prediction and sync. A canvas washed bare is removed.
- The washer has a water tank, refilled at water or a water cauldron. In Creative it never runs out. It has spray, mist
  and a hiss, and dripping colored water where it takes paint off.
- Later, after undo, eraser and width: the jet is a tool for more than paint. It pushes mobs, dropped items, boats and minecarts away, harder up
  close, and less with knockback resistance. It does no damage of its own. Like a splash of water it puts out fires,
  campfires and burning mobs, and hurts blazes and endermen. It stops at the first block or entity it hits.
- The server alone decides what the jet pushes, from the strokes it accepts, at most once a tick for each washer. Players
  are pushed only where PvP is on, teams and claims allow it, and a server setting can turn that off. The search for
  entities covers only the jet's own length.
- A wet sponge is the cheap way to clean: it wipes one painted face instead of being placed.
- Survival still needs a recipe, charges and refill, sounds, particles and an advancement. Stencils, drips and a color
  mixer come later.

### When a block changes

A mixin in `LevelChunk.setBlockState` sees every change and exits at once in a chunk without paint. It only notes the
place. The paint is judged at the end of the tick, against the block that is there by then, as a claim or another mod may
put the block back after the call. Only the server deletes paint. A client hides it while the block doesn't match.
Each canvas saves which block it was painted on, so a swap made past the hook is found when the chunk loads.

| Change | Paint |
| --- | --- |
| Same block, face still sturdy (a lamp or furnace switching) | stays |
| Copper oxidizes, is waxed or scraped | stays |
| Another block, air, or the face is no longer sturdy | goes |
| Moved by a piston, blown up, `/fill` | goes |
| Covered by another block | stays, not drawn |
| Written past `setBlockState` by a tool | checked when the chunk loads |

## Data

- A canvas is one block face: 16 x 16 or 32 x 32 texels (open), one byte each. The byte holds 16 colors, normal or
  fluorescent, at 7 levels of coverage, and 0 for bare: 225 values. The size is part of the format.
- The server owns it, in chunk attachments on Fabric and NeoForge and a capability on Forge 1.20.1. These only store.
  Their built-in sync is not used, as it resends the whole value.
- One platform interface reads, writes and calls `markDirty(chunk)`, which sets the chunk unsaved itself. Fabric's
  `setAttached` skips an equal value from 1.21.11 on, so an edit in place would never be saved.
- The codec never fails, because the loaders drop an attachment that does. A newer format is kept as it is, written back
  untouched, and its chunk takes no paint. Removing the mod and saving the world loses the paint, and the docs say so.
- Each canvas is compressed by itself, on the server, the client and in packets, and is raw only while drawn or being
  changed. A change then costs one canvas and not its section, which took 75 ms for 1,024 canvases in the rendering
  review's measurement. The client also has a cap on all its paint: 64 MiB.
- A chunk's bytes: format, texels a canvas, a table of painters, then each canvas's place, first and last painter and
  packed texels. A canvas that can't be read is kept beside the others. Every canvas in a chunk has the same size.
- The record is the same on every version of a loader, so paint survives a world's upgrade. Still open: Forge 1.20.1 saves
  under `ForgeCaps`, which NeoForge 1.21.1 doesn't read, so that upgrade needs a step of its own.
- At most 1,024 canvases a chunk (guess). Past that the can refuses and says so.

## Network

- The client sends numbered strokes, not texels: quantized points on faces, color and distance, at most one packet a tick.
- The server rasterizes and acknowledges the last stroke it handled, refused ones too. The client keeps the server's
  state and its own pending strokes, and replays those on top, so prediction neither flickers nor leaves ghosts.
- A stroke is a line between its points, not dots, so fast movement leaves no gaps.
- Part of the budget is kept for snapshots, so live edits can't starve them. A client that dropped or missed a canvas asks
  for it again by revision.
- The server checks each stroke: rate, held can, loaded chunk, reach, line of sight and a paintable face. Offsets are cut
  to the face they are on as a packet is read, so a spot touches 9 faces at most.
- An acknowledgment goes with the changes it covers or after them, never ahead under the byte budget.
- Permission is checked for every block a spot touches, not the one aimed at: `mayInteract`, `mayUseItemAt`, then the
  loader's break check and Common Protection API. A claim's answer is cached per player and block for a second.
- NeoForge's break event was replaced between 26.1.1 and 26.1.2. That call is isolated, and the jar boots on all three.
- Changes go once a tick to the players tracking the chunk: per canvas, the dirty rectangle, compressed.
- A chunk's paint goes out once the chunk itself was sent: NeoForge's `ChunkWatchEvent.Sent`, Forge's `Watch`, a mixin on
  Fabric. The queue holds canvas keys, not bytes, and reads the state as it sends. A canvas still queued gets no
  deltas. Unwatching, changing dimension and leaving cancel it. Packets carry the dimension and a chunk epoch.
- At most 16 KiB a tick per player (320 KiB/s), live edits first, then snapshots of the nearest chunks. A change is
  encoded once and shared by everyone who sees it. A player sends at most 4 points a tick.
- A client with the mod can join a server without it: channels are optional and the can does nothing there.

## Moderation

A canvas names its first and last painter. Clients are never told who. Operators can inspect paint and clear it by radius or
player. A game rule turns spraying off, and each player has a budget of canvases per chunk.

## Rendering

- Our own atlas and buffers, never the chunk mesher. A page holds 1,024 tiles of 32 texels in RGBA8. Tile *i* of a page
  is also quad *i* of its vertex buffer, so a page is one draw, a changed canvas rewrites one tile, and a freed slot
  becomes an empty quad. All pages share one origin, moved after
  512 blocks, so a frame has one transform. Pages aren't culled, as 8,192 quads are cheap for the GPU to clip.
- At most 8 pages, made as needed: 42.7 MiB with mipmaps, and about 1 MiB of vertices. They hold the 8,192 nearest
  canvases by distance, never by view, so turning around evicts nothing. A newcomer must be 10% nearer to take a tile.
- Mip levels 0 to 5, averaged from premultiplied color. Aligned tiles of 32 shrink to one texel without bleeding.
- Uploads happen while the level is extracted, never at the draw: newer versions throw inside an open pass. At most 64
  tiles a frame, nearest first, neighbors merged.
- Light, face shade and ambient occlusion are baked per vertex. `ClientChunkCache.onLightUpdate` marks sections, and at
  most 256 quads a frame are lit again. Time of day needs no rebuild.
- The game's block shaders, whose fog is right for cached meshes. Depth write is off, as Luminel reads normals from
  depth. Polygon offset flips sign with reversed depth, on 26.3 and later (26.2 to be checked).
- Fluorescent texels go in a second tile on pages of their own, at full light, as light is per vertex. Those are drawn
  blended, then their solid texels again unblended, so Luminel's full-bright mark survives. A mixed canvas takes two of
  the 8,192 tiles.
- Which canvases are nearest is worked out again after moving 8 blocks or when paint comes or goes, by section.
- Shader packs: whether one is on is part of the mesh's key, as Iris widens vertices, and toggling rebuilds. The shadow
  pass is skipped. The first slice hides paint under a pack, as 26.3 and later still need an answer.
- No allocation or sorting in the steady state. A level change, resource reload or disconnect frees every GPU object.

| Version | Draw on Fabric | Draw on Forge and NeoForge |
| --- | --- | --- |
| 1.20.1, 1.21.1 | `BEFORE_ENTITIES` | `AFTER_CUTOUT_BLOCKS` |
| 1.21.11 | `BEFORE_ENTITIES` | `AfterOpaqueBlocks` |
| 26.1 and later | `AFTER_OPAQUE_TERRAIN` | `AfterOpaqueBlocks` |

## First slice

It runs on 1.20.1-forge (OpenGL), 1.21.11-neoforge (the GPU API up to 26.2) and 26.4.1-fabric (RenderPearl).
1.21.1-neoforge gets a smoke test, and 1.20.1-fabric the storage and sync tests. Every node compiles from the start.

One decision is open: 16 or 32 texels a block. The game review prefers 16, the rendering review 32. The size is in the
format, and the slice shows both, to choose from. The rendering numbers here are for 32.

## Budgets

The difference from the same scene without paint, at 1080p. All are targets, not measurements.

| Measure | Limit |
| --- | --- |
| Render thread, 2,000 canvases in view, steady | 0.2 ms median, 0.5 ms p99 |
| GPU time, same scene | 0.3 ms |
| Allocation in the steady state | under 4 KiB a frame, however much paint (the game's own calls allocate) |
| Draws | 1 a page, 2 with fluorescent paint |
| Uploads | 64 tiles and 0.5 ms a frame |
| A frame crossing chunks or relighting | under 2 ms added |
| GPU and client memory | 48 MiB and 64 MiB |
| Network | 16 KiB a tick per player |
| Server, 20 canvases changing a tick | 0.5 ms |
| After 20 reloads and 20 reconnects | GPU objects back to where they started |

## Profiling plan

- 0, 1,000, 8,000 and 30,000 canvases, both together on walls and scattered one a section, with 2,000 in view.
- CPU and GPU time apart, median and p99, 30 s after warm-up, 3 alternating rounds. Allocation, draws, uploads,
  evictions and relights a frame.
- Spinning in place at 30,000 canvases must evict nothing. If far paint is missing there, add tiles of 8 texels.
- Flying across chunk borders, and switching a torch beside 2,000 canvases.
- Resource reload, dimension change, disconnect, and a shader pack switched on and off.
- With and without Luminel, Sodium or Embeddium, and Iris or Oculus. Fabulous graphics or improved transparency. OpenGL
  and Vulkan on 26.4.1.
- Pictures at 8, 24, 64 and 128 blocks, for shimmer, depth fighting and fog.
