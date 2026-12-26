package dev.sprayart.mc.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Slabs. A second one covers the paint between the two, and that must not come out on top. */
final class Slabs implements BlockKind {
    @Override
    public boolean has(Block block) {
        return block instanceof SlabBlock;
    }

    @Override
    public boolean keeps(BlockState before, BlockState after, Direction side) {
        return before.is(after.getBlock()) && !isCovered(before, after, side);
    }

    /** Whether a second slab came onto this side of a first one. */
    static boolean isCovered(BlockState before, BlockState after, Direction side) {
        if (!before.hasProperty(SlabBlock.TYPE) || !after.hasProperty(SlabBlock.TYPE)) {
            return false;
        }
        SlabType first = before.getValue(SlabBlock.TYPE);
        Direction inner = first == SlabType.TOP ? Direction.DOWN : Direction.UP;
        return first != SlabType.DOUBLE && first != after.getValue(SlabBlock.TYPE) && side == inner;
    }
}
