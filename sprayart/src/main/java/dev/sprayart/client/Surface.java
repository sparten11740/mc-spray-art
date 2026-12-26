package dev.sprayart.client;

import dev.sprayart.paint.Relief;
import net.minecraft.world.phys.Vec3;

/**
 * What a canvas is on where its block is no plain cube.
 *
 * @param offset how far from its place the block is drawn
 */
record Surface(Relief relief, Vec3 offset) {
}
