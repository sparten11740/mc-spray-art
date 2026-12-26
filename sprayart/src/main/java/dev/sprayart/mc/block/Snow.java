package dev.sprayart.mc.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;

/** Snow in blocks and layers. One layer is nothing to bump into, and yet it is no plant. */
final class Snow implements BlockKind {
    @Override
    public boolean has(Block block) {
        return block instanceof SnowLayerBlock || block == Blocks.SNOW_BLOCK || block == Blocks.POWDER_SNOW;
    }
}
