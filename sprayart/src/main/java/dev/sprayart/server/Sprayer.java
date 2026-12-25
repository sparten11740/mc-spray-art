package dev.sprayart.server;

import dev.sprayart.mc.CanColor;
import dev.sprayart.mc.Platform;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.paint.Brush;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Patch;
import dev.sprayart.paint.Spot;
import dev.sprayart.server.Graffiti.Place;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * One player with a tool in use. The server aims by itself, along the player's look, so a client can't say where paint
 * goes: it has nothing to forge but the look, which the game checks as ever.
 */
public final class Sprayer {
    /** What one tick may paint at most, however fast the player turns. */
    private static final int PUFFS_A_TICK = 16;
    /** A line longer than this, in 1/256 of a block, starts anew: the player looked elsewhere. */
    private static final int LONGEST_LINE = 3 * Spot.BLOCK;
    /** How long an answer of the mods that protect land holds, in ticks. */
    private static final int ANSWER_HOLDS = 20;
    /** How far a hit may be off the outer side of a block to count as on it. */
    private static final double ON_FACE = 1e-4;
    private final Graffiti graffiti;
    private final Map<BlockHit, Answer> answers = new HashMap<>();
    private Brush.Point last;
    private int seed;

    /** One side of a block. */
    private record BlockHit(BlockPos pos, Direction side) {
    }

    /** What the mods that protect land said, and the game time until which it holds. */
    private record Answer(boolean yes, long until) {
    }

    Sprayer(Graffiti graffiti) {
        this.graffiti = graffiti;
    }

    void begin() {
        last = null;
    }

    void spray(ServerPlayer player, SprayTool tool) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 eye = player.getEyePosition();
        // Where the client says it looks. The game's own view goes by the head, which turns a tick later.
        Vec3 look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        Vec3 end = eye.add(look.scale(tool.reach()));
        BlockHitResult hit =
            level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || player.isSpectator() || !isOnFace(hit)) {
            last = null;
            return;
        }
        Vec3 at = hit.getLocation();
        Face face = Face.of(hit.getDirection().get3DDataValue());
        Brush.Point point = new Brush.Point(face, face.depth(cell(hit.getBlockPos())), face.across(at.x, at.y, at.z),
            face.down(at.x, at.y, at.z));
        Brush brush = tool.brush(eye.distanceTo(at), CanColor.of(player.getUseItem()));
        Brush.Wall wall = (block, spot) -> paint(player, level, new BlockHit(pos(block), hit.getDirection()), spot);
        if (last != null && last.isLevelWith(point) && isNear(last, point)) {
            seed += brush.line(last, point, PUFFS_A_TICK, seed, wall);
        } else {
            brush.puff(point, ++seed, wall);
        }
        last = point;
    }

    /** The newest stroke, on every canvas where the player may still paint. The rest of it is given up. */
    void undo(ServerPlayer player) {
        last = null;
        ServerLevel level = (ServerLevel) player.level();
        graffiti.histories().undo(player.getUUID(), (place, patch) -> undo(player, level, place, patch));
    }

    private void undo(ServerPlayer player, ServerLevel level, Place place, Patch patch) {
        BlockHit block = new BlockHit(Graffiti.pos(place), Direction.from3DDataValue(ChunkPaint.face(place.key())));
        if (place.level().equals(level.dimension()) && mayPaint(player, level, block)) {
            graffiti.undo(level, place, patch);
        }
    }

    private void paint(ServerPlayer player, ServerLevel level, BlockHit block, Spot spot) {
        BlockPos pos = block.pos;
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || !mayPaint(player, level, block)) {
            return;
        }
        int key = ChunkPaint.key(pos.getX() & 15, pos.getY(), pos.getZ() & 15, block.side.get3DDataValue());
        Place place = new Place(level.dimension(), pos.getX() >> 4, pos.getZ() >> 4, key);
        graffiti.change(level, chunk, key, paint -> graffiti.histories().record(player.getUUID(), place,
            patch -> paint.paint(key, spot, patch)));
    }

    private boolean mayPaint(ServerPlayer player, ServerLevel level, BlockHit block) {
        return level.isInWorldBounds(block.pos) && isWall(level, block) && player.mayBuild()
            && level.mayInteract(player, block.pos)
            && player.mayUseItemAt(block.pos, block.side, player.getUseItem()) && isAllowed(player, level, block);
    }

    /** A full face of a solid block, with nothing solid before it. */
    private static boolean isWall(ServerLevel level, BlockHit block) {
        BlockState state = level.getBlockState(block.pos);
        BlockPos before = block.pos.relative(block.side);
        BlockState cover = level.getBlockState(before);
        return state.canOcclude() && state.isFaceSturdy(level, block.pos, block.side)
            && !(cover.canOcclude() && cover.isFaceSturdy(level, before, block.side.getOpposite()));
    }

    private boolean isAllowed(ServerPlayer player, ServerLevel level, BlockHit block) {
        long now = level.getGameTime();
        answers.values().removeIf(answer -> answer.until <= now);
        return answers.computeIfAbsent(block, asked -> new Answer(ask(player, asked), now + ANSWER_HOLDS)).yes;
    }

    private static boolean ask(ServerPlayer player, BlockHit block) {
        Vec3 middle = Vec3.atCenterOf(block.pos).relative(block.side, 0.5);
        return Platform.get().mayUse(player, player.getUsedItemHand(),
            new BlockHitResult(middle, block.side, block.pos, false));
    }

    /** Not the inner side of stairs, say, which no canvas is on. */
    private static boolean isOnFace(BlockHitResult hit) {
        Direction side = hit.getDirection();
        BlockPos pos = hit.getBlockPos();
        double at = side.getAxis().choose(hit.getLocation().x - pos.getX(), hit.getLocation().y - pos.getY(),
            hit.getLocation().z - pos.getZ());
        return Math.abs(at - (side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0)) < ON_FACE;
    }

    private static boolean isNear(Brush.Point from, Brush.Point to) {
        return Math.abs(from.across() - to.across()) <= LONGEST_LINE
            && Math.abs(from.down() - to.down()) <= LONGEST_LINE;
    }

    private static Face.Cell cell(BlockPos pos) {
        return new Face.Cell(pos.getX(), pos.getY(), pos.getZ());
    }

    private static BlockPos pos(Face.Cell cell) {
        return new BlockPos(cell.x(), cell.y(), cell.z());
    }
}
