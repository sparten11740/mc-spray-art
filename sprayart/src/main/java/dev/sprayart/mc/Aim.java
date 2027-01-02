package dev.sprayart.mc;

import dev.sprayart.paint.Brush;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Spot;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The spot on a wall that a player looks at.
 *
 * @param at where in the world their look meets the block
 * @param out the way out of the block's side in the world
 * @param distance of the spot from the player's eyes, in blocks
 */
public record Aim(BlockPos block, Direction side, Brush.Point point, Vec3 at, Vec3 out, double distance) {
    /** How far from the edge of its block a spot is at least, so that it is not on the next one. */
    private static final double EDGE = 1e-6;

    /** None where nothing that holds paint is in reach. */
    public static Optional<Aim> of(Player player, double reach) {
        return of(player, sight(player, reach));
    }

    /** The same past anything that one does not bump into, such as grass before a wall. */
    public static Optional<Aim> past(Player player, double reach) {
        return of(player, firm(player, reach));
    }

    /** Where a hit is that the game found. */
    static Optional<Aim> of(Player player, BlockHitResult hit) {
        Level level = player.level();
        BlockPos block = hit.getBlockPos().immutable();
        BlockState state = level.getBlockState(block);
        if (hit.getType() != HitResult.Type.BLOCK || player.isSpectator() || !Walls.holds(state)) {
            return Optional.empty();
        }
        BlockHitResult sprayed = Walls.kind(state).sprayed(hit, player);
        Face face = Face.of(sprayed.getDirection().get3DDataValue());
        Vec3 offset = offset(state, level, block);
        Vec3 at = sprayed.getLocation().subtract(offset);
        double x = within(at.x, block.getX()) + offset.x;
        double y = within(at.y, block.getY()) + offset.y;
        double z = within(at.z, block.getZ()) + offset.z;
        Brush.Point point = new Brush.Point(face, face.depth(new Face.Cell(block.getX(), block.getY(), block.getZ())),
            face.across(x, y, z), face.down(x, y, z));
        Direction side = sprayed.getDirection();
        Vec3 way = new Vec3(side.getStepX(), side.getStepY(), side.getStepZ());
        Ship ship = Ships.at(level, block);
        Vec3 met = ship == null ? hit.getLocation() : ship.toWorld(hit.getLocation());
        return Optional.of(new Aim(block, side, point, met, ship == null ? way : ship.turned(way),
            player.getEyePosition().distanceTo(met)));
    }

    /** What ends a spray from a player's eyes: the first that holds paint, or that one bumps into. */
    public static BlockHitResult sight(Player player, double reach) {
        return hit(player, reach, (from, to) -> new Sight(from, to, player));
    }

    /** What a player bumps into who goes straight to where they look. */
    static BlockHitResult firm(Player player, double reach) {
        return hit(player, reach, (from, to) -> new ClipContext(from, to, ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, player));
    }

    private static BlockHitResult hit(Player player, double reach, BiFunction<Vec3, Vec3, ClipContext> look) {
        Vec3 eye = player.getEyePosition();
        return Ships.hit(player.level(), eye, eye.add(look(player).scale(reach)), look);
    }

    /** Where in the world a player's look ends that hit something, or nothing. */
    public static Vec3 end(Player player, BlockHitResult hit) {
        return Ships.toWorld(player.level(), hit.getBlockPos(), hit.getLocation());
    }

    /** Where the client says it looks. The game's own view goes by the head, which turns a tick later. */
    public static Vec3 look(Player player) {
        return Vec3.directionFromRotation(player.getXRot(), player.getYRot());
    }

    /** A spot as it is on a block's canvas. A flower's is where the flower is, not in the middle of its block. */
    public static Spot on(BlockGetter level, BlockPos pos, Direction side, Spot spot) {
        Vec3 offset = offset(level.getBlockState(pos), level, pos);
        Face face = Face.of(side.get3DDataValue());
        return spot.moved((int) -face.across(offset.x, offset.y, offset.z),
            (int) -face.down(offset.x, offset.y, offset.z));
    }

    /** How far from its place the game draws a block, as it does with most plants. */
    public static Vec3 offset(BlockState state, BlockGetter level, BlockPos pos) {
        //? if >=1.21.11 {
        /*return state.getOffset(pos);
        *///?} else
        return state.getOffset(level, pos);
    }

    private static double within(double at, int block) {
        return Math.max(block + EDGE, Math.min(block + 1 - EDGE, at));
    }

    /** The sides of the block whose paint is seen here: on some blocks not only that of this one. */
    public List<Direction> sides(BlockGetter level) {
        return Walls.kind(level.getBlockState(block)).sides(side);
    }

    /** The key in its chunk of the canvas on a side of the block. */
    public int key(Direction of) {
        return ChunkPaint.key(block.getX() & 15, block.getY(), block.getZ() & 15, of.get3DDataValue());
    }

    /** The canvas's key in its chunk. */
    public int key() {
        return key(side);
    }

    /** What the canvas has where the player looks. */
    public int texel(BlockGetter level, Canvas canvas) {
        Vec3 offset = offset(level.getBlockState(block), level, block);
        return canvas.get(texel(point.across() - point.face().across(offset.x, offset.y, offset.z)),
            texel(point.down() - point.face().down(offset.x, offset.y, offset.z)));
    }

    private static int texel(long at) {
        return (int) Math.floorMod(at, (long) Spot.BLOCK) * Canvas.SIZE / Spot.BLOCK;
    }

    /** Meets whatever holds paint, and is stopped by what one bumps into. */
    private static final class Sight extends ClipContext {
        /** Grass around one's head does not get in the way. */
        private final BlockPos head;

        Sight(Vec3 from, Vec3 to, Player player) {
            super(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
            head = BlockPos.containing(from);
        }

        @Override
        public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
            return pos.equals(head) && state.getCollisionShape(level, pos).isEmpty() ? Shapes.empty()
                : Walls.target(state, level, pos);
        }
    }
}
