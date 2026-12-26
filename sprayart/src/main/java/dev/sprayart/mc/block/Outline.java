package dev.sprayart.mc.block;

import dev.sprayart.SprayArt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tells what stands from what lies by a block's outline, for any that one does not bump into. A mod's block that has no
 * outline without a world does neither.
 */
final class Outline {
    /** What is no larger than this in some way, in blocks, lies on the ground or hangs on a wall. */
    private static final double FLAT = 0.25;

    private Outline() {
    }

    /** Whether it is wide and high. */
    static boolean stands(Block block) {
        return height(block) > FLAT;
    }

    /** Whether it is wide and flat. */
    static boolean lies(Block block) {
        return height(block) <= FLAT;
    }

    /** How high it is, or not a number where it is not wide or can't tell. */
    private static double height(Block block) {
        try {
            return isWide(block) ? size(block, Direction.Axis.Y) : Double.NaN;
        } catch (RuntimeException e) {
            SprayArt.LOG.debug("Paint takes {} to be of no special kind", block, e);
            return Double.NaN;
        }
    }

    private static boolean isWide(Block block) {
        return block.defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()
            && Math.min(size(block, Direction.Axis.X), size(block, Direction.Axis.Z)) > FLAT;
    }

    private static double size(Block block, Direction.Axis axis) {
        BlockState state = block.defaultBlockState();
        VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return shape.isEmpty() ? 0 : shape.max(axis) - shape.min(axis);
    }
}
