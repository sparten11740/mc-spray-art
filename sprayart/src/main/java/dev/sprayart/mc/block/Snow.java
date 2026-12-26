package dev.sprayart.mc.block;

import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Effect;
import dev.sprayart.paint.Groove;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;

/** Snow in blocks and layers. Paint presses into it. One layer is nothing to bump into, and yet it is no plant. */
final class Snow implements BlockKind {
    @Override
    public boolean has(Block block) {
        return block instanceof SnowLayerBlock || block == Blocks.SNOW_BLOCK || block == Blocks.POWDER_SNOW;
    }

    @Override
    public Effect effect(Canvas paint, int pixel) {
        return new Groove(paint, pixel);
    }
}
