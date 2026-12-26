package dev.sprayart.server;

import dev.sprayart.mc.Aim;
import dev.sprayart.mc.Jet;
import dev.sprayart.mc.Overlay;
import dev.sprayart.mc.Platform;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.Walls;
import dev.sprayart.paint.Brush;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Patch;
import dev.sprayart.paint.Spot;
import dev.sprayart.server.Graffiti.Place;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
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
    /** How near a stroke must be to be undone, in blocks, so that nobody undoes one that they don't see. */
    private static final double UNDO_REACH = 16;
    /** How long an answer of the mods that protect land holds, in ticks. */
    private static final int ANSWER_HOLDS = 20;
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
        if (isBanned(player)) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        double reach = tool.tool() == Spot.Tool.WATER ? splash(player, level, tool.reach()) : tool.reach();
        Aim aim = Aim.of(player, reach).orElse(null);
        if (aim == null) {
            last = null;
            return;
        }
        Brush brush = tool.brush(aim.distance(), player.getUseItem());
        Brush.Wall wall = new Side(player, level, aim.side());
        if (last != null && last.isLevelWith(aim.point()) && isNear(last, aim.point())) {
            seed += brush.line(last, aim.point(), PUFFS_A_TICK, seed, wall);
        } else {
            brush.puff(aim.point(), ++seed, wall);
        }
        last = aim.point();
    }

    /** What water does on its way to the wall. How far it got, which is no farther than some creature or thing. */
    private double splash(ServerPlayer player, ServerLevel level, double reach) {
        Jet jet = Jet.of(player, reach);
        Predicate<BlockPos> may = pos -> mayUse(player, level, new BlockHit(pos, Direction.UP));
        Water.dowse(player, level, jet, may);
        if (jet.entity() == null) {
            return reach;
        }
        Water.hit(player, level, jet, reach, may);
        return jet.length();
    }

    /** The newest stroke nearby, on every canvas where the player may still paint. The rest of it is given up. */
    void undo(ServerPlayer player) {
        if (isBanned(player)) {
            return;
        }
        last = null;
        ServerLevel level = (ServerLevel) player.level();
        if (!graffiti.histories().undo(player.getUUID(), place -> isNearby(player, level, place),
            (place, patch) -> undo(player, level, place, patch))) {
            Overlay.show(player, Component.translatable("message.sprayart.undo"));
        }
    }

    private static boolean isNearby(ServerPlayer player, ServerLevel level, Place place) {
        return place.level().equals(level.dimension())
            && Vec3.atCenterOf(Graffiti.pos(place)).closerThan(player.getEyePosition(), UNDO_REACH);
    }

    /** Tells one who is. */
    private boolean isBanned(ServerPlayer player) {
        boolean banned = graffiti.bans().contains(player.getUUID());
        if (banned) {
            Overlay.show(player, Component.translatable("message.sprayart.banned"));
        }
        return banned;
    }

    private void undo(ServerPlayer player, ServerLevel level, Place place, Patch patch) {
        BlockHit block = new BlockHit(Graffiti.pos(place), Direction.from3DDataValue(ChunkPaint.face(place.key())));
        if (place.level().equals(level.dimension()) && mayPaint(player, level, block)) {
            graffiti.undo(level, place, patch);
        }
    }

    /** The sides of all blocks that face as the one the player aims at. */
    private final class Side implements Brush.Wall {
        private final ServerPlayer player;
        private final ServerLevel level;
        private final Direction side;

        Side(ServerPlayer player, ServerLevel level, Direction side) {
            this.player = player;
            this.level = level;
            this.side = side;
        }

        @Override
        public Spot on(Face.Cell block, Spot spot) {
            BlockPos pos = pos(block);
            return level.isLoaded(pos) ? Aim.on(level, pos, side, spot) : spot;
        }

        @Override
        public void paint(Face.Cell block, Spot spot) {
            BlockPos pos = pos(block);
            if (!level.isLoaded(pos)) {
                return;
            }
            if (spot.tool() == Spot.Tool.CAN) {
                Sprayer.this.paint(player, level, new BlockHit(pos, side), spot);
            } else {
                Walls.kind(level.getBlockState(pos)).clean(side, spot,
                    (each, cleaned) -> Sprayer.this.paint(player, level, new BlockHit(pos, each), cleaned));
            }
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
        return level.isInWorldBounds(block.pos) && isWall(level, block) && mayUse(player, level, block);
    }

    /** Whether the player may use a tool there, by the game and by the mods that protect land. */
    private boolean mayUse(ServerPlayer player, ServerLevel level, BlockHit block) {
        return player.mayBuild() && level.mayInteract(player, block.pos)
            && player.mayUseItemAt(block.pos, block.side, player.getUseItem()) && isAllowed(player, level, block);
    }

    /** A block that holds paint, but not a whole face of it right behind another block's. */
    private static boolean isWall(ServerLevel level, BlockHit block) {
        return Walls.holds(level.getBlockState(block.pos)) && !(Walls.isFull(level, block.pos, block.side)
            && Walls.isFull(level, block.pos.relative(block.side), block.side.getOpposite()));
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

    private static boolean isNear(Brush.Point from, Brush.Point to) {
        return Math.abs(from.across() - to.across()) <= LONGEST_LINE
            && Math.abs(from.down() - to.down()) <= LONGEST_LINE;
    }

    private static BlockPos pos(Face.Cell cell) {
        return new BlockPos(cell.x(), cell.y(), cell.z());
    }
}
