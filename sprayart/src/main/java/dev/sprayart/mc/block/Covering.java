package dev.sprayart.mc.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A way in which a block gets more to it and covers a side it had, of whatever kind it is. */
interface Covering {
    /** Whether a side of the block before is inside the one after. */
    boolean covers(BlockState before, BlockState after, Direction side);
}
