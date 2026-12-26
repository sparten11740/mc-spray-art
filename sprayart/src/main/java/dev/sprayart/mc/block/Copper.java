package dev.sprayart.mc.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;

/** Copper, whose paint stays as it oxidizes, or is waxed or scraped, which makes another block of it each time. */
final class Copper implements BlockKind {
    @Override
    public boolean has(Block block) {
        return block instanceof WeatheringCopper || HoneycombItem.WAX_OFF_BY_BLOCK.get().containsKey(block);
    }

    @Override
    public boolean keeps(BlockState before, BlockState after, Direction side) {
        return fresh(before.getBlock()) == fresh(after.getBlock()) && !Slabs.isCovered(before, after, side);
    }

    /** As it was placed, without wax. Any other block as it is. */
    private static Block fresh(Block block) {
        return WeatheringCopper.getFirst(HoneycombItem.WAX_OFF_BY_BLOCK.get().getOrDefault(block, block));
    }
}
