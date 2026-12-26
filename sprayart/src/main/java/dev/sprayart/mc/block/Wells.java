package dev.sprayart.mc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** The blocks that give water, measured in levels of a cauldron. */
public final class Wells {
    /** What a full cauldron has. */
    public static final int CAULDRON = LayeredCauldronBlock.MAX_FILL_LEVEL;
    /** What still water has, as it does not get less. */
    public static final int ENDLESS = Integer.MAX_VALUE;

    private Wells() {
    }

    /** Whether it is a cauldron with water. In other water one may sit in a boat, and be dry. */
    public static boolean isFilledCauldron(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.WATER_CAULDRON);
    }

    /** How many levels there are. */
    public static int levels(Level level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        if (fluid.is(FluidTags.WATER) && fluid.isSource()) {
            return ENDLESS;
        }
        BlockState state = level.getBlockState(pos);
        return isFilledCauldron(level, pos) ? state.getValue(LayeredCauldronBlock.LEVEL) : 0;
    }

    /** Takes some of the levels there are out of a cauldron. Whether it let go of them. */
    public static boolean take(Level level, BlockPos pos, int levels) {
        BlockState state = level.getBlockState(pos);
        int left = state.getValue(LayeredCauldronBlock.LEVEL) - levels;
        return level.setBlockAndUpdate(pos, left == 0 ? Blocks.CAULDRON.defaultBlockState()
            : state.setValue(LayeredCauldronBlock.LEVEL, left));
    }
}
