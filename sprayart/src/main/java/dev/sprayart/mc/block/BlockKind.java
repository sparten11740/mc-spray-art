package dev.sprayart.mc.block;

import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Effect;
import dev.sprayart.paint.Spot;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * How paint behaves on some blocks. As it is here, it does for any block that a mod may bring, of whatever shape. What
 * is special about others is in a class of its own, listed in {@link BlockKinds}. Nothing else asks which block it has.
 */
public interface BlockKind {
    /** Whether a block is of this kind. */
    boolean has(Block block);

    /** Whether paint stays on it. Spray goes past what it does not stay on, unless one bumps into that. */
    default boolean holdsPaint() {
        return true;
    }

    /** Whether the paint on a side stays as the block, which is of this kind, becomes another. */
    default boolean keeps(BlockState before, BlockState after, Direction side) {
        return before.is(after.getBlock());
    }

    /** Whether it is like glass: paint is on it also where its texture has holes, and is seen from behind. */
    default boolean isClear() {
        return false;
    }

    /** The side whose canvas is sprayed, and where on it, for one who hits its outline. */
    default BlockHitResult sprayed(BlockHitResult hit, Player player) {
        return hit;
    }

    /** The sides of the block whose paint is seen on one of them. */
    default List<Direction> sides(Direction side) {
        return List.of(side);
    }

    /**
     * Has a tool that takes paint off do so on every canvas of the block that is seen where it points.
     *
     * @param side the one that it points at
     * @param canvas takes the side of each and the spot on it
     */
    default void clean(Direction side, Spot spot, BiConsumer<Direction, Spot> canvas) {
        canvas.accept(side, spot);
    }

    /**
     * What it does to the look of paint, beside showing its holes.
     *
     * @param pixel the texels across a pixel of the paint, as it is shown
     */
    default Effect effect(Canvas paint, int pixel) {
        return Effect.NONE;
    }
}
