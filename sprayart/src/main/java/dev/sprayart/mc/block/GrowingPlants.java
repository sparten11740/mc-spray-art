package dev.sprayart.mc.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Kelp and the vines of caves and the Nether. As one grows, its tip becomes another block, and keeps its paint. */
final class GrowingPlants extends Upright {
    @Override
    public boolean has(Block block) {
        return block instanceof GrowingPlantBlock;
    }

    @Override
    public boolean keeps(BlockState before, BlockState after, Direction side) {
        return has(after.getBlock());
    }
}
