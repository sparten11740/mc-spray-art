package dev.sprayart.mc.block;

import dev.sprayart.mc.Aim;
import dev.sprayart.paint.Spot;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.NetherSproutsBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plants and the like: leaves that stand in the middle of the block and face all around, but not up. So their paint is
 * on the side that is turned to the player, wherever their outline is hit.
 */
class Upright implements BlockKind {
    /** The least part of a look that goes ahead, as one straight down never gets there. */
    private static final double STEEP = 1e-3;
    /** Those whose outline is too low or thin to tell. */
    private static final List<Class<? extends Block>> SMALL = List.of(AttachedStemBlock.class, CropBlock.class,
        MangrovePropaguleBlock.class, NetherSproutsBlock.class, NetherWartBlock.class, StemBlock.class);

    @Override
    public boolean has(Block block) {
        return SMALL.stream().anyMatch(kind -> kind.isInstance(block)) || Outline.stands(block);
    }

    @Override
    public BlockHitResult sprayed(BlockHitResult hit, Player player) {
        BlockPos pos = hit.getBlockPos();
        Direction side = Direction.fromYRot(player.getYRot()).getOpposite();
        Vec3 look = Aim.look(player);
        Vec3 out = new Vec3(side.getStepX(), side.getStepY(), side.getStepZ());
        Vec3 middle = Vec3.atCenterOf(pos)
            .add(Aim.offset(player.level().getBlockState(pos), player.level(), pos));
        // Where one looks through the leaves, on average. Straight from above that is at the foot of the plant.
        double way = middle.subtract(hit.getLocation()).dot(out) / Math.min(look.dot(out), -STEEP);
        return new BlockHitResult(hit.getLocation().add(look.scale(way)), side, pos, false);
    }

    /** A leaf has the paint of two sides, and one can't tell which. */
    @Override
    public void clean(Direction side, Spot spot, BiConsumer<Direction, Spot> canvas) {
        for (Direction each : Direction.Plane.HORIZONTAL) {
            canvas.accept(each, spot);
            canvas.accept(each, spot.mirrored());
        }
    }
}
