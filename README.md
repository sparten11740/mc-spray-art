# <img src="docs/branding/icon.gif" width="48" height="48" align="absmiddle" alt=""> Spray Art

Spray graffiti on almost any block in Minecraft: brick walls, stairs, glass, leaves, even snow. Other players see it
too.

<img src="docs/images/city.webp" width="850" alt="A ruined street at night with a green zombie face, STAY AWAY, TURN BACK and a crossed-out SAFE ZONE in neon paint">

*Neon paint glows in the dark. With [Luminel](https://github.com/sparten11740/mc-luminel), as shown here, it also
lights up its surroundings.*

## Grab a can

<img src="docs/images/crafting.png" width="246" alt="A button above gunpowder, with iron ingots to the left, to the right and below, makes a spray can.">

A new can is empty. Craft it with dyes to fill it, and add an amethyst shard for glitter or a glow ink sac for neon.
In Creative, paint never runs out.

| Control | What it does |
| --- | --- |
| Hold right-click | Sprays. Get close for sharp lines, or step back for soft edges. |
| Hold **V** | Opens the color wheel. Flick toward a color and let go. |
| **1**, **2**, **3** on the wheel | Switches between plain paint, glitter and neon. |
| **C** or scroll on the wheel | Changes the brush size. |
| Tap **V** | Goes back to your previous paint. |
| Pick block | Takes the paint you're looking at. |
| **Z** | Undoes your last stroke nearby. |

![The color wheel with eight glitter colors, and the three cans and brush sizes to its right](docs/images/wheel.webp)

## Mix your own color

<img src="docs/images/crafting-bench.png" width="246" alt="Red, yellow and blue dye above five planks make a Color Mixing Bench.">

Use a can on a **Color Mixing Bench**, then pick a color by eye or enter RGB values or a hex code. In Survival, each fill
takes one red, one yellow and one blue dye.

## Clean it up

- The **Eraser** is for small corrections.
- A wet sponge wipes one side of a block clean.
- The **Pressure Washer** clears whole walls. It also pushes mobs away and puts out fires. Fill it at a water source
  or a cauldron.

Operators can run `/sprayart who` to see who painted the wall they're looking at, and `/sprayart clean 20` to remove all
paint within 20 blocks. Add a player's name to remove only their paint, or `@s` for your own. `/sprayart ban` keeps a
player from painting.

## Installation

Install the same version of Spray Art on the server and on every player's client. Fabric also needs Fabric API. Luminel
is optional and only goes on the client.

On 1.21.1, paint also works on the ships of Sable, and so of Create Aeronautics. Neither is needed.

See [supported versions](CONTRIBUTING.md#supported-versions) for Fabric, Forge and NeoForge, and the
[design](docs/design.md) for how it works.

<sub>[PolyForm Perimeter 1.0.1](LICENSE). Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.</sub>
