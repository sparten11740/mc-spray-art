package dev.sprayart.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;

/** Which faces hold paint. */
final class Walls {
    private Walls() {
    }

    /** Whether a face can have a canvas: a full one of a solid block. */
    static boolean holds(BlockGetter level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        return state.canOcclude() && state.isFaceSturdy(level, pos, side);
    }

    /** Whether paint stays as a block becomes another: where it is switched, waxed, scraped or oxidizes, say. */
    static boolean isSame(BlockState before, BlockState after) {
        return before.is(after.getBlock()) || fresh(before.getBlock()) == fresh(after.getBlock());
    }

    /** Copper as it was placed, without wax. Any other block as it is. */
    private static Block fresh(Block block) {
        return WeatheringCopper.getFirst(HoneycombItem.WAX_OFF_BY_BLOCK.get().getOrDefault(block, block));
    }
}
