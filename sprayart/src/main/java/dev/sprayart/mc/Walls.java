package dev.sprayart.mc;

import dev.sprayart.mc.block.BlockKind;
import dev.sprayart.mc.block.BlockKinds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Which blocks hold paint, and which of their faces are open to it. What is special about some is in block/. */
public final class Walls {
    private Walls() {
    }

    /** How paint behaves on a block. */
    public static BlockKind kind(BlockState state) {
        return BlockKinds.of(state.getBlock());
    }

    /** Whether a block can have canvases: any with a model that is seen, unless it is of a kind that holds no paint. */
    public static boolean holds(BlockState state) {
        return state.getRenderShape() == RenderShape.MODEL && kind(state).holdsPaint();
    }

    /**
     * Whether paint that a block has may stay on it. Beside those that it can come onto, that is any that is not seen
     * now, as a mod may draw one in another way for a time, or since an update.
     */
    public static boolean keeps(BlockState state) {
        return kind(state).holdsPaint();
    }

    /** Whether the paint on a side of a block stays as another takes its place, or it changes. */
    public static boolean keeps(BlockState before, BlockState after, Direction side) {
        return keeps(after) && BlockKinds.keeps(before, after, side);
    }

    /** What spray hits of a block: all that is seen of it where it holds paint, or else what one bumps into. */
    static VoxelShape target(BlockState state, BlockGetter level, BlockPos pos) {
        return holds(state) ? state.getShape(level, pos) : state.getCollisionShape(level, pos);
    }

    /** Whether nothing gets between a face of a block and one just like it on the next block. Rails cover no floor. */
    private static boolean isFull(BlockGetter level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        return state.isFaceSturdy(level, pos, side) || Block.isFaceFull(state.getCollisionShape(level, pos), side);
    }

    /** Whether a side of a block takes paint: not where a whole face of it is right behind another block's. */
    public static boolean isOpen(BlockGetter level, BlockPos pos, Direction side) {
        return holds(level.getBlockState(pos))
            && !(isFull(level, pos, side) && isFull(level, pos.relative(side), side.getOpposite()));
    }

    /** Whether a block's face hides what is right before it, by what the game says of it when it draws. */
    public static boolean hides(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        //? if >=1.21.11 {
        /*VoxelShape face = state.getFaceOcclusionShape(side);
        *///?} else
        VoxelShape face = state.getFaceOcclusionShape(level, pos, side);
        return state.canOcclude() && Block.isShapeFullBlock(face);
    }

    /** Whether a block is a cube without holes, as most are. */
    public static boolean isCube(BlockState state, BlockGetter level, BlockPos pos) {
        //? if >=1.21.11 {
        /*return state.isSolidRender();
        *///?} else
        return state.isSolidRender(level, pos);
    }
}
