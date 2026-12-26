package dev.sprayart.mc;

import dev.sprayart.paint.Brush;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Spot;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The spot on a wall that a player looks at.
 *
 * @param distance from the player's eyes, in blocks
 */
public record Aim(BlockPos block, Direction side, Brush.Point point, double distance) {
    /** How far a hit may be off the side of a block, or of a pane, to count as on it. */
    private static final double ON_FACE = 1e-4;

    /** None where nothing is in reach, or only the inner side of stairs, say, which no canvas is on. */
    public static Optional<Aim> of(Player player, double reach) {
        Vec3 eye = player.getEyePosition();
        // Where the client says it looks. The game's own view goes by the head, which turns a tick later.
        Vec3 look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(look.scale(reach)),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || player.isSpectator()
            || !isOnFace(hit, Walls.within(player.level().getBlockState(hit.getBlockPos())))) {
            return Optional.empty();
        }
        Vec3 at = hit.getLocation();
        BlockPos block = hit.getBlockPos().immutable();
        Face face = Face.of(hit.getDirection().get3DDataValue());
        Brush.Point point = new Brush.Point(face, face.depth(new Face.Cell(block.getX(), block.getY(), block.getZ())),
            face.across(at.x, at.y, at.z), face.down(at.x, at.y, at.z));
        return Optional.of(new Aim(block, hit.getDirection(), point, eye.distanceTo(at)));
    }

    /** The canvas's key in its chunk. */
    public int key() {
        return ChunkPaint.key(block.getX() & 15, block.getY(), block.getZ() & 15, side.get3DDataValue());
    }

    /** What the canvas has where the player looks. */
    public byte texel(Canvas canvas) {
        return canvas.get(texel(point.across()), texel(point.down()));
    }

    private static int texel(long at) {
        return (int) Math.floorMod(at, (long) Spot.BLOCK) * Canvas.SIZE / Spot.BLOCK;
    }

    /** @param within how far within its block the face is */
    private static boolean isOnFace(BlockHitResult hit, double within) {
        Direction side = hit.getDirection();
        BlockPos pos = hit.getBlockPos();
        double at = side.getAxis().choose(hit.getLocation().x - pos.getX(), hit.getLocation().y - pos.getY(),
            hit.getLocation().z - pos.getZ());
        double face = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - within : within;
        return Math.abs(at - face) < ON_FACE;
    }
}
