package dev.sprayart.mc.block;

import dev.sprayart.mc.Aim;
import dev.sprayart.mc.Ship;
import dev.sprayart.mc.Ships;
import dev.sprayart.paint.Spot;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plants and the like: leaves that stand in the middle of the block and face all around, but not up. So their paint is
 * on the side that is turned to the player, wherever their outline is hit.
 */
class Upright implements BlockKind {
    /** The least part of a look that goes ahead, as one straight down never gets there. */
    private static final double STEEP = 1e-3;
    private static final List<Direction> AROUND = Direction.Plane.HORIZONTAL.stream().toList();

    @Override
    public boolean has(Block block) {
        return Outline.stands(block);
    }

    @Override
    public BlockHitResult sprayed(BlockHitResult hit, Player player) {
        BlockPos pos = hit.getBlockPos();
        Ship ship = Ships.at(player.level(), pos);
        Vec3 look = ship == null ? Aim.look(player) : ship.turnedBack(Aim.look(player));
        Direction side = Direction.fromYRot(ship == null ? player.getYRot() : yaw(look)).getOpposite();
        Vec3 out = new Vec3(side.getStepX(), side.getStepY(), side.getStepZ());
        Vec3 middle = Vec3.atCenterOf(pos)
            .add(Aim.offset(player.level().getBlockState(pos), player.level(), pos));
        // Where one looks through the leaves, on average. Straight from above that is at the foot of the plant.
        double way = middle.subtract(hit.getLocation()).dot(out) / Math.min(look.dot(out), -STEEP);
        return new BlockHitResult(hit.getLocation().add(look.scale(way)), side, pos, false);
    }

    private static double yaw(Vec3 look) {
        return Math.toDegrees(Math.atan2(-look.x, look.z));
    }

    /** All around, as leaves show the paint of each. What is on top is meant for the ground beside the plant. */
    @Override
    public List<Direction> sides(Direction side) {
        return side.getAxis().isVertical() ? List.of(side) : AROUND;
    }

    /**
     * A leaf has the paint of two sides, and one can't tell which. It has the same place on both, and from behind on
     * the other two. Of these the one across is cleaned as well, as its paint would show at the rim.
     */
    @Override
    public void clean(Direction side, Spot spot, BiConsumer<Direction, Spot> canvas) {
        for (Direction each : sides(side)) {
            canvas.accept(each, each == side.getOpposite() ? spot.mirrored() : spot);
        }
    }
}
