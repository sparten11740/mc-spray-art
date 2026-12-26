package dev.sprayart.mc.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** A second slab covers the paint between the two, and that must not come out on top. */
final class Slabs implements Covering {
    @Override
    public boolean covers(BlockState before, BlockState after, Direction side) {
        if (!before.hasProperty(SlabBlock.TYPE) || !after.hasProperty(SlabBlock.TYPE)) {
            return false;
        }
        SlabType first = before.getValue(SlabBlock.TYPE);
        Direction inner = first == SlabType.TOP ? Direction.DOWN : Direction.UP;
        return first != SlabType.DOUBLE && first != after.getValue(SlabBlock.TYPE) && side == inner;
    }
}
