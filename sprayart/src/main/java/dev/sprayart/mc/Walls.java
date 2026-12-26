package dev.sprayart.mc;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
//? if >=26.4 {
/*import net.minecraft.world.level.block.sounds.BlockSoundSets;
import java.util.Optional;
*///?} else
import net.minecraft.world.level.block.SoundType;

/** Which faces hold paint, and how it is seen there. */
public final class Walls {
    /** How far the side of a pane is within its block. */
    private static final double PANE_WITHIN = 7 / 16.0;

    private Walls() {
    }

    /** Whether a face can have a canvas. */
    public static boolean holds(BlockGetter level, BlockPos pos, Direction side) {
        return holds(level.getBlockState(pos), level, pos, side);
    }

    /** Whether a block's face can have a canvas: a full one of a solid block or of glass, or a pane from end to end. */
    public static boolean holds(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        if (isPane(state)) {
            return switch (side.getAxis()) {
                case X -> runs(state, IronBarsBlock.NORTH, IronBarsBlock.SOUTH);
                case Y -> false;
                case Z -> runs(state, IronBarsBlock.WEST, IronBarsBlock.EAST);
            };
        }
        return (state.canOcclude() || isClear(state)) && state.isFaceSturdy(level, pos, side);
    }

    private static boolean runs(BlockState pane, BooleanProperty from, BooleanProperty to) {
        return pane.getValue(from) && pane.getValue(to);
    }

    /** Whether a block's face hides what is right before it. */
    public static boolean hides(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.canOcclude() && state.isFaceSturdy(level, pos, side);
    }

    /** Whether paint on a block is seen through it from behind: on glass of any kind, and on ice and slime. */
    public static boolean isClear(BlockState state) {
        return state.getBlock() instanceof HalfTransparentBlock || isPane(state);
    }

    /** How far within its block a face with paint is, in blocks. */
    public static double within(BlockState state) {
        return isPane(state) ? PANE_WITHIN : 0;
    }

    /** Iron bars are the same to the game, but for their sound. */
    private static boolean isPane(BlockState state) {
        //? if >=26.4 {
        /*return state.getBlock() instanceof IronBarsBlock
            && state.getSounds().equals(Optional.of(BlockSoundSets.GLASS));
        *///?} else
        return state.getBlock() instanceof IronBarsBlock && state.getSoundType() == SoundType.GLASS;
    }

    /** Whether paint stays as a block becomes another: where it is switched, waxed, scraped or oxidizes, say. */
    public static boolean isSame(BlockState before, BlockState after) {
        return before.is(after.getBlock()) || fresh(before.getBlock()) == fresh(after.getBlock());
    }

    /** Copper as it was placed, without wax. Any other block as it is. */
    private static Block fresh(Block block) {
        return WeatheringCopper.getFirst(HoneycombItem.WAX_OFF_BY_BLOCK.get().getOrDefault(block, block));
    }
}
