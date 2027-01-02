# Spray Art design

Status: draft 4, 2026-12-25. Each section says what is built and what is planned. Numbers marked (guess) need a
measurement.

## Supported matrix

Source of truth: Luminel's `v1.7.0` tag (released 2026-12-26), its `settings.gradle.kts`,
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
from Luminel's guide: 1.2.5 on 26.1.x, 1.2.6 on 26.4 (a crash fix), 1.6.0 on 26.4.1 with NeoForge. Every node is
booted and playtested with and without it.
The one use: neon paint casts its color as light. Without Luminel it is only drawn at full brightness.
The canvases in a square of 2 x 2 blocks on a wall share a light. Four times the neon makes it twice as bright, so a
small tag glows and a mural doesn't dazzle. The square and the reach never change with the amount of neon, or all lights
would jump. The nearest 48 within 48 blocks shine, out of the 256 that Luminel draws a frame, with the lowest priority,
and dimmer toward the farthest of them. They are worked out again, once in 5 ticks at most, only when neon changed or
the camera moved 4 blocks. New canvases are searched for neon 60 a tick.
Measured before a wall of 1,280 canvases full of neon, on 1.21.1 with NeoForge and Luminel 1.6.0 on an M1 Max: 0.8 ms of
GPU time a frame without lights, 2.6 to 3.3 ms with one and 2.6 to 3.1 ms with 48. So it is Luminel's pass that costs,
and a place with any other lamp has paid for it already. Without Luminel the neon costs 0.05 ms.

## Ships

Sable, which Create Aeronautics builds on, makes ships of blocks that fly, turn and fall. It is there for 1.21.1 only.
A ship keeps its blocks in the same level, about 20 million blocks out, and is shown where it is by a pose. So a block
has two places: where the level has it, and where players see it.

- Paint is kept where the level has the block, as any other, so saving, sync and the format know nothing of ships.
- `mc/Ships` alone turns one place into the other. Each mod with ships gives it its own (`Ships.Fleet`), and without
  any everything is at its own place. What reckons with distances or directions in the world asks it: the aim, the jet of
  the washer, water on fires and plants, undo, `clean`, the bench and the mist.
- A look that hits something far off its way counts as a miss. Mods with ships have the game's own search give such hits,
  of blocks and also of minecarts and snow golems, which Sable keeps on deck. Before, the washer went on for all of those
  20 million blocks and loaded every chunk on the way, which hung the server. This holds on every version, also where the
  integration is off.
- When blocks become a ship, leave one or go from one to another, Sable moves them all in one method. A mixin there has
  their paint go along (`server/Removal`), turned with them: the paint of floors and ceilings is turned too. Undo knows a
  stroke by its place, so paint from before a move can't be undone. `clean` and the tools take it off. Paint that was
  where a block lands is gone, and with it all that undo knew of the place.
- The client sees each ship's paint from the deck: the camera's place is turned into that of the deck once a frame, and
  all distances and sides are measured there. A frame draws a ship's paint with its turn, in the same one go as the
  rest. Lights stay where the level has the blocks, as Luminel itself draws those on ships. They are worked out again
  when a ship moved 4 blocks against the camera.

All use of Sable lives in `compat/sable` and `mixin/sable`, and a unit test fails on a mention elsewhere. It is asked
through its companion, a small mod inside it that is made for that, and only where a version fits. The mixins name their
targets as text, so nothing is built against Sable itself. It stays optional, as Luminel does. Every node's GameTests
play with a turned ship of their own, and with Sable's own ones where it is passed to the run:
`./gradlew :sprayart:1.21.1-neoforge:runGameTestServer -Psprayart.runMods=<its jar>`.

## Gameplay, first version

Built:

- One spray can with plain paint, glitter and neon. Its label shows the color. Hold use to spray a wall within 6
  blocks, a little farther than hands reach: farther away the spot is wider and thinner. A mist in the can's color flies
  to the wall, and the can hisses. Everyone nearby sees and hears it.
- Others see a tool in use held out with a straight arm, toward what the player looks at. As that alone says where the
  tool is, `client/Grip` knows it without the model, and mist and water start at the nozzle in every pose.
- Holding V opens a wheel with eight colors of one kind of paint. A flick of the mouse turns a jet of paint to one,
  however far it goes, and letting go takes it. The keys 1 to 3, or a click on one of the three cans right of it, show
  the wheel of another kind, where the same direction is about the same color. Letting go without a flick takes the last
  color of that kind, which the can remembers. A tap on V goes back to the paint before. Three dots below the cans show
  the size, fine, normal or wide. C goes to the next one, and scrolling or a click on a dot sets it too. The wheel fits
  an interface 240 pixels high, the lowest there is. In Survival the wheel shows what the can holds: a blot shrinks as
  its color is used up, and is a ring when it is empty, with no jet.
- Picking a painted block takes its paint, also one that is not on the wheels.
- Paint sits on any block with a model, also of other mods: cubes, slabs, stairs, fences, leaves, plants. Each side of a
  block has one canvas, and its paint is on every part of the model that faces that way, as if sprayed from straight
  ahead. Leaves and plants take color between their holes, and their pattern shows through. An upright plant is sprayed
  on the side that faces the player, where they look through the middle of it. As each of its leaves has the paint of two
  sides, the eraser and the washer clean all four there. The washer's water also goes on to the wall behind a plant.
- Special kinds of blocks: paint on glass, ice and slime is seen from behind too, and is drawn before the see-through
  blocks, which tint it from there. Spray goes past torches, rails, wires, signs and the like onto the wall behind them.
  Chests, beds and others that the game draws as it does creatures hold none.
- Paint presses into snow and lies in a groove, 3 texels deep. Nothing can be drawn behind the snow that the game has
  drawn by then. So the groove's openings are drawn as windows, with what the eye sees through them: the floor, moved
  toward the eye, or the far wall. Past the edge of a block that is the paint of the next one. It takes a second look of
  the canvas in the atlas and no shader. The floor moves no farther than 4 texels, or paint far off would be all walls,
  and from 24 blocks on the groove is flat. Paint too thin to press the snow down is on top of it. As the floor is moved,
  paint on paint in a groove is seen up to those 4 texels nearer than where one aims, and past a ridge of snow thinner
  than that, the paint behind it is seen. The limit goes by the canvas, so a line across the edge of a block may jump by a
  texel or two. Depth is extra: paint that has no room in the atlas takes that of the grooves.
- What sticks out of its block, as the head of another mod's snowman may, takes the paint near that edge as in a mirror.
  It can't be aimed at, as it is outside of the block's outline.
- Known gaps: where a leaf has paint of two sides, the newer is on top only until the chunk is sent again. A model is
  asked as the loader's plain interface has it, so on Fabric one that draws itself through the renderer API shows no
  paint, and on Forge 1.20.1 one that goes by its neighbors may have paint on other parts than are drawn. On NeoForge
  such a model is asked again only once its own block changes.
- More of the same paint builds up. Other paint takes a texel over by chance, the likelier the thicker it lands, and
  never makes it thinner. Edges are speckled and thin paint covers in the end. Nothing blends, as a byte can't hold two
  colors.
- In Survival a can is made of iron, gunpowder and a button, and is empty. Dyes beside it in a crafting grid load it, as
  many at once as fit there: one amethyst shard makes glitter of them all, and one glow ink sac neon. A dye lasts for 30
  seconds of spraying, and a color holds 8 (guesses). A can has eight places for each kind of paint. A color that runs
  out keeps its place until another needs it, which then takes the empty place whose color is most like its own.
- Paint is used up by the quarter of a second, and paid for as it begins. So the item changes, and is sent, 4 times a
  second and not 20. The bar below its picture shows how much is left of the color it is set to.
- In Creative a can needs no paint and uses none up. E on its wheel opens a screen that puts any of the 16 colors at a
  place of the wheel, or of the 14 of neon.
- At a color mixing bench a can takes colors of a player's own, in each of the three kinds. The bench has nothing in it:
  use on it opens a screen for the can in hand, which has its wheel, a field to mix a color in, bars for red, green and
  blue, and six digits as in web pages. A fill takes a red, a yellow and a blue dye, with an amethyst shard for glitter
  or a glow ink sac for neon, and lasts as long as three dyes. Paint that has to make room moves to an empty place of
  the wheel, or is poured out where there is none, which the screen says before. The client asks and
  changes nothing by itself. The server remembers which bench a player used, checks that they are still at it, and takes
  the dyes. In Creative it takes none. The screen closes when the bench is gone or too far away.
- An eraser with a sharp edge, for fine corrections. It is made of a sponge and a slimeball, the washer of three iron
  ingots, a piston and a bucket.
- A pressure washer for large pieces: a jet of water, about a block wide and from 8 blocks away (guess), that thins
  paint until the wall is bare. Paint falls in drops where it is taken off. The jet is a stroke like the can's, with the
  same checks, undo and sync.
- The washer has a tank for 60 seconds, empty when new. Use on still water fills it, and on a cauldron too, which gives a
  third of the tank a level, where the player may use it. In Creative it needs no water. What a tool uses up is a
  `mc/Supply`, so the tool itself doesn't know whether it is paint or water.
- A wet sponge wipes all paint off the side of a block it is used on, in place of being placed there. That is a stroke,
  to be undone like any other. Who sneaks places it. It is not placed either while the key that wiped is still held, and
  the client says when that is up. On plants it wipes all sides, as their leaves show the paint of each.
- The jet stops at the first creature, dropped item, boat or minecart it hits and speeds it up to 0.7 blocks a tick,
  0.3 at the end of its reach, and less with knockback resistance. It puts out fires, candles, campfires and burning
  creatures, and hurts blazes and endermen as a splash of water does. All of that, but for putting out creatures, needs
  the permission to use a tool there. Players are pushed only where PvP is on and their team allows it, and nothing is
  that a player steers.
- Paint sprayed at another player is on them and not on the wall behind. Speckles cover their skin, below any armor,
  within a second, wear off in 20 seconds, and go at once in water, by a washer or by death. That works in Creative and
  without PvP too. Where they may be harmed, by PvP, their team and their game mode, the edge of their own view gets
  speckles as well, and its middle stays clear. The newest paint colors all of it. The server decides and tells everyone
  in the level (`paint/Stain`, `server/Stains`), no more than every other tick, and clients let it wear off. PvP rules
  that another mod adds are not asked, as to ask would count as an attack.
- Spraying leaves paint on the player's own hands, in up to four of the colors used: a few specks at first, all over
  after a minute of it. Neon glows faintly. Everyone nearby sees it, and the player on their bare arm. It fades five
  minutes after the last spray, also while the player is away (`sprayart-hands.txt` in the world's folder). Water and
  a filled cauldron take it off in two seconds, rain in half a minute, and someone else's washer at once
  (`paint/Hands`, `server/Smudges`).
- Six advancements: for a first wall, for painting over someone else's graffiti, for spraying in a village, for taking
  all of someone else's graffiti off a side of a block, for being near another player with paint on the hands, and for
  washing it off someone. `server/Awards` looks for those about walls until the player has them.
- Undo (Z) takes back a player's last strokes, one at a time, up to 20 strokes and 128 canvases. It takes the newest
  that has a part within 16 blocks of the player and leaves those farther away, as nobody sees what they undo there. A
  message says when none is near. Each texel has its strokes in a stack, and undo takes one out: it is as if that stroke
  had never been, whoever undoes first. A texel that someone else changed since keeps their paint. Paint that a stroke
  hid under water stays hidden while that water is there. Undo needs the same permission as painting. Leaving forgets it.

Planned, in this order:

- A server setting for whether the washer pushes players.
- Aiming at a face that can't be painted shows so. Sneaking sprays on a block that opens when used.

Stencils and drips come later.

### When a block changes

A client hides paint while its face is covered, or where its block has no part that faces that way for now, as with an
open door. The server alone takes it away.

A mixin in `LevelChunk.setBlockState` sees every change and exits at once in a chunk without paint. It only notes the
place. The paint is judged at the end of the tick, against the block that is there by then, as a claim or another mod
may put the block back after the call. A swap made past the hook is found when the chunk
loads, if the block there holds no paint. The block is not saved with the paint, as ids get new names between
versions and the paint would go with them.

| Change | Paint |
| --- | --- |
| Same block in another state (a lamp or a door switching, snow that grows) | stays |
| Copper oxidizes, is waxed or scraped | stays |
| Kelp or a cave's vine grows, which makes its tip another block | stays |
| A second slab comes onto the paint of a first | goes |
| Another block, or air | goes |
| Moved by a piston, blown up, `/fill` | goes |
| Covered by another block | stays, not drawn |
| Written past `setBlockState` by a tool | checked when the chunk loads |

## Data

Built:

- A canvas is one block face: 32 x 32 texels, one byte each. The byte holds a paint at 5 levels of coverage, or 0 for
  bare: 241 values. There are three kinds of paint: matte and glitter in the 16 dye colors, and neon in 14 colors of
  its own, from the palette of Neon Art. Gray and light gray have no neon.
- Paint can be of any color as well, in each of the three kinds. A canvas with such paint begins with a table of all the
  paints on it, and its texels name a place there. They take two bytes each only where more than 51 paints meet. A
  canvas without a mixed color is saved as before, and versions from before there were any keep the others unseen.
- Beside each texel the server keeps who painted it, as a number for the player's id. Clients are never sent it.
- The server owns the paint, in chunk attachments on Fabric and NeoForge and a capability on Forge 1.20.1. These only
  store. Their built-in sync is not used, as it resends the whole value.
- The codec never fails, because the loaders drop an attachment that does. Paint that can't be read, or is of a newer
  format, is kept as it is and written back untouched, and its chunk takes no paint. Removing the mod and saving the
  world loses the paint.
- Each canvas is compressed by itself, on the server, the client and in packets, and is raw only while drawn or being
  changed. A change then costs one canvas and not its chunk.
- A chunk's bytes: the format, a table of painters, then each canvas's place, packed texels and packed painters. A
  canvas with a wrong place is left out, and the others load.
- At most 1,024 canvases a chunk (guess). Past that the can paints nothing new there.

A world may move to another loader, as from Forge 1.20.1 to NeoForge 1.21.1. Each loader keeps the same record in a place
of its own in the chunk and drops the others' at the next save, so before a chunk is read, its record is put where this
loader looks. Tried on real servers of 1.20.1 to 26.4.1, up through the versions and between the loaders: every canvas
came through byte for byte, and so did what cans and washers in a chest are set to.

Open: the client has no cap on its paint yet.

## Network

Built:

- A client sends no strokes. The server knows who holds use with a can, and where they look, so it aims itself, once a
  tick. All a client sends is undo, the paint, the width and the number of each tick it sprays in, 3 bytes for a tick. The
  server refuses paint that does not exist, such as gray neon.
- A stroke is a line between its points, not dots, so fast movement leaves no gaps. Curves drawn very fast get corners.
- The server checks the held can, the loaded chunk, reach, line of sight and a paintable face. Permission is checked for
  every block a spot touches, not only the one aimed at, with the game's own checks and the loader's event for using an
  item on a block. The answer is kept for a second.
- Canvases that changed go to the players who see the chunk, whole and packed, as most are a few hundred bytes. The
  queue holds places, not bytes, and reads the state as it sends, so a canvas that changes twice is sent once.
- At most 16 KiB a tick for each player, and at most 16 spots a tick from each.
- Messages name a chunk by its place alone, so a player in another level hears no more of the one before.
- A client with the mod can join a server without it, and the other way round.

A painter sees their own paint at once. Their client works out the same stroke with the same code (`mc/Stroke`), and
puts it on top of what the server told (`paint/Sketch`). Speckles come from the place on the wall and the number of the
client's tick, so both sides have the same ones. After the paint of a tick the server sends the number of the last tick
it heard of, and the client drops its guesses up to there: what the server sent holds, right or wrong. Mostly it is what
was guessed, and nothing is drawn anew. Without an answer they go after 5 seconds, and there are no new ones after 2.
The same byte says whether the player may not paint where they aimed, for a ban or protected land. The client guesses
nothing then, until it hears that they may. Along the border of a claim the refused side may flicker while the other is
painted. Undo, others' paint and what paint costs are the server's alone.

## Moderation

Built: who painted each texel is saved. `/sprayart` lets operators ask who painted the wall they look at (`who`), take
off everyone's paint or one player's within a radius (`clean 20`, `clean 20 @s`), and keep a player from painting (`ban`
and `pardon`, for admins). `clean` reaches loaded chunks only. It is a stroke of the operator, who can undo the last 128
faces of it. The bans are in `sprayart-banned.txt` in the world's folder.

Planned: `clean` by time, which needs the time of painting in the save, and for chunks whose paint can't be read. Game
rules turn spraying off, set who may clean what others painted, and limit the canvases of a player.

## Rendering

Built, the simplest that works on every version:

- One texture of 2,048 x 2,048 on the graphics card, with 4,096 tiles, made with the first paint. A canvas that changed
  uploads its own tile alone. Glitter gets its white, lighter and darker specks there, in the same places each time.
- Every frame, a square for each canvas within 128 blocks that faces the camera, all in one draw. It is drawn like the
  text on signs, which has an offset against flicker, light and fog on every version.
- Neon has a tile of its own, drawn in the same call at full light and without shade. In an atlas with one tile left,
  it shares that of the other paint and is no brighter.
- At most 64 canvases are written to the atlas a frame, so a large mural appears over some frames.
- Where there is more paint than tiles, the nearest has them: every 5 ticks it is found how far 3,073 tiles go for the
  paint that can be seen from the player's place, and what can't be, or is farther away, gives its tiles up. Paint
  without a tile gets one only as far as four fifths of them go, against flicker at the edge. It goes by place and never
  by view, so turning around evicts nothing.
- Up to four white specks of a canvas of glitter flash as small stars, by time and as the camera moves, within 16
  blocks. They are squares in the same call, and only those that are lit are drawn. A star grows and shrinks and is
  never half-transparent, as the game sorts the squares and would draw some before their paint.
- Light and whether a face is covered are looked up again every 5 ticks, a fifth of the chunks at a time.
- A plain cube's side is one square. For any other block the client takes the parts of its model that face the canvas,
  once when the block changes, and maps the canvas onto them. The server has no models and goes by outlines alone.
- Those parts are a `Relief`, which blocks that look alike share. It knows which part is in front at each texel: that one
  decides where there is a hole, how deep a star of glitter lies, and where the light of neon comes from. A canvas has
  the 64 largest parts of a model at most, and a frame has 16,384.
- A model that fails, as one of another mod may, shows no paint and is noted in the log once.
- What is special about a kind of block is a class in `mc/block/`, behind `BlockKind`: whether it holds paint, what
  changes of the block the paint outlasts, which side is sprayed and which are cleaned, whether it is clear, and an
  `Effect` on the look of each texel. Aiming, saving and drawing know only the interface, which `BoundariesTest` checks.
  A new kind is a new class and its place in `BlockKinds`. A way to cover a side that blocks of any kind may have, as with
  a second slab, is a `Covering` beside them.
- A player may have all paint shown in pixels as large as those of the game's blocks, 16 across, in the mod's settings.
  Each merges 2 x 2 texels as they are written to the atlas: the paint there is most of, with a hard edge, or none where
  they are covered by less than two fifths. The world keeps the fine paint, others see it as they like, and drawing costs
  the same. The choice is in `config/sprayart.json`. The settings open from the list of mods, on Fabric with Mod Menu.

Planned, as far as measurements ask for it:

- Vertices kept on the graphics card and rebuilt only where paint changed, with no work or allocation for a wall that
  stays as it is.
- Mip levels, against shimmer far away.
- The nearest canvases first, where more than 64 wait for the atlas.
- Shader packs: to be tried with Iris and Oculus.

## Budgets

The difference from the same scene without paint, at 1080p. All are targets, not
measurements.

Measured on 1.21.1 with NeoForge on an M1 Max, on a floor of real graffiti at night, while other programs were at work:
0.2 ms of the render thread a frame with 1,024 canvases, 0.5 ms with 4,096, and no more than that with 10,000 and
30,000. The GPU time did not differ from that without paint.

| Measure | Limit |
| --- | --- |
| Render thread, 2,000 canvases in view, steady | 0.2 ms median, 0.5 ms p99 |
| GPU time, same scene | 0.3 ms |
| Allocation in the steady state | under 4 KiB a frame, however much paint (the game's own calls allocate) |
| Draws | 1 a page |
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
