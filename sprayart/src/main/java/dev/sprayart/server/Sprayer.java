package dev.sprayart.server;

import dev.sprayart.mc.Aim;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.Jet;
import dev.sprayart.mc.Overlay;
import dev.sprayart.mc.Platform;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.Stroke;
import dev.sprayart.mc.Walls;
import dev.sprayart.net.DoneMessage;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Patch;
import dev.sprayart.paint.Spot;
import dev.sprayart.server.Graffiti.Place;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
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
    /** How near a stroke must be to be undone, in blocks, so that nobody undoes one that they don't see. */
    private static final double UNDO_REACH = 16;
    /** How long an answer of the mods that protect land holds, in ticks. */
    private static final int ANSWER_HOLDS = 20;
    /** How near another player must be to see paint on hands, in blocks. */
    private static final double CAUGHT_WITHIN = 5;
    private static final int NONE = -1;
    private final Graffiti graffiti;
    private final Map<BlockHit, Answer> answers = new HashMap<>();
    private final Stroke stroke = new Stroke();
    private final Awards awards = new Awards();
    /** The tick of the player's client to answer. */
    private int ticked = NONE;
    /** The number of the tick to spray next. The client's last one, or one more for each that it sent none for. */
    private int tick;
    /** Whether the player was not allowed to paint any of what they aimed at last. */
    private boolean denied;
    /** Where the stroke began. */
    private ServerLevel level;

    /** One side of a block. */
    private record BlockHit(ServerLevel level, BlockPos pos, Direction side) {
    }

    /** What the mods that protect land said, and the game time until which it holds. */
    private record Answer(boolean yes, long until) {
    }

    Sprayer(Graffiti graffiti) {
        this.graffiti = graffiti;
    }

    void begin(ServerPlayer player) {
        stroke.begin();
        level = (ServerLevel) player.level();
        denied = false;
    }

    /** Whether the stroke is not over. Before 1.21.11 a tool stays in use as its player dies or goes elsewhere. */
    boolean goesOn(ServerPlayer player) {
        return player.isAlive() && player.level() == level;
    }

    void spray(ServerPlayer player, SprayTool tool) {
        if (isBanned(player)) {
            denied = true;
            return;
        }
        Jet jet = tool.jet(player);
        if (tool.tool() == Spot.Tool.WATER) {
            splash(player, level, jet, tool.reach());
        } else if (tool.tool() == Spot.Tool.CAN) {
            smear(player, jet, CanPaint.of(player.getUseItem()));
        }
        long now = level.getGameTime();
        answers.values().removeIf(answer -> answer.until <= now);
        Set<Boolean> allowed = new HashSet<>();
        stroke.go(player, tool, tick, jet.free(tool.reach()),
            (pos, side, spot) -> allowed.add(paint(player, new BlockHit(level, pos, side), spot)));
        denied = allowed.isEmpty() ? denied : !allowed.contains(true);
        tick = (tick + 1) % DoneMessage.TICKS;
    }

    /** The player's client wants to hear when the server is done with one of its ticks. */
    void heard(int number) {
        ticked = number;
        tick = number;
    }

    /** Ends a tick, once its paint was sent. A mod may have kept the player from using the tool at all. */
    void answer(ServerPlayer player) {
        if (awards.isMissing(Awards.Award.CAUGHT_RED_HANDED) && isCaught(player)) {
            awards.earn(Awards.Award.CAUGHT_RED_HANDED);
        }
        awards.give(player);
        if (ticked >= 0) {
            Platform.get().sendPaint(player, new DoneMessage(ticked, denied || !player.isUsingItem()).encode());
            ticked = NONE;
        }
    }

    /** Whether someone is near enough to see the paint on the player's hands. It looks once a second. */
    private boolean isCaught(ServerPlayer player) {
        return player.tickCount % 20 == 0 && graffiti.smudges().isOn(player) && player.level().players().stream()
            .anyMatch(other -> other != player && !other.isSpectator() && other.closerThan(player, CAUGHT_WITHIN));
    }

    /** What paint does before it gets to the wall. */
    private void smear(ServerPlayer player, Jet jet, Paint paint) {
        graffiti.smudges().spray(player, paint);
        if (jet.entity() instanceof ServerPlayer other) {
            graffiti.stains().spray(player, other, paint);
        }
    }

    /** What water does on its way to the wall. */
    private void splash(ServerPlayer player, ServerLevel level, Jet jet, double reach) {
        Predicate<BlockPos> may = pos -> mayUse(player, new BlockHit(level, pos, Direction.UP));
        Water.dowse(player, level, jet, may);
        if (jet.entity() != null) {
            Water.hit(player, level, jet, reach, may);
        }
        if (jet.entity() instanceof ServerPlayer other) {
            graffiti.stains().wash(other);
            if (graffiti.smudges().wash(other)) {
                awards.earn(Awards.Award.GOTCHA);
            }
        }
    }

    /** The newest stroke nearby, on every canvas where the player may still paint. The rest of it is given up. */
    void undo(ServerPlayer player) {
        if (isBanned(player)) {
            return;
        }
        stroke.begin();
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
        Direction side = Direction.from3DDataValue(ChunkPaint.face(place.key()));
        BlockHit block = new BlockHit(level, Graffiti.pos(place), side);
        if (place.level().equals(level.dimension()) && mayPaint(player, block)) {
            graffiti.undo(level, place, patch);
        }
    }

    /** Whether the player may paint there, and the chunk has room for it, also where the spot changes nothing. */
    private boolean paint(ServerPlayer player, BlockHit block, Spot spot) {
        BlockPos pos = block.pos;
        LevelChunk chunk = block.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || !mayUse(player, block)) {
            return false;
        }
        int key = key(block);
        if (spot.tool() == Spot.Tool.CAN || Graffiti.hasPaint(chunk, key)) {
            change(player, block, chunk, spot.tool(), (paint, patch) -> paint.paint(key, spot, patch));
        }
        return spot.tool() != Spot.Tool.CAN || Graffiti.hasRoom(chunk, key);
    }

    /** Takes all paint off a side of a block, where the player may, in a stroke of its own. Whether there was any. */
    boolean wipe(ServerPlayer player, Aim aim) {
        BlockHit block = new BlockHit((ServerLevel) player.level(), aim.block(), aim.side());
        LevelChunk chunk = block.level.getChunkAt(block.pos);
        boolean painted = Graffiti.hasPaint(chunk, aim.key());
        if (painted && !isBanned(player) && mayPaint(player, block)) {
            graffiti.histories().begin(player.getUUID());
            change(player, block, chunk, Spot.Tool.ERASER, (paint, patch) -> paint.clear(aim.key(), null, patch));
            graffiti.histories().begin(player.getUUID());
        }
        return painted;
    }

    /**
     * Changes a canvas as part of the player's stroke.
     *
     * @param change whether it did anything
     */
    private void change(ServerPlayer player, BlockHit block, LevelChunk chunk, Spot.Tool tool,
        BiPredicate<ChunkPaint, Patch> change) {
        int key = key(block);
        Place place = new Place(block.level.dimension(), block.pos.getX() >> 4, block.pos.getZ() >> 4, key);
        graffiti.change(block.level, chunk, key, paint -> graffiti.histories().record(player.getUUID(), place,
            patch -> awards.note(change.test(paint, patch), block.pos, tool, patch, !paint.keys().contains(key))));
    }

    private static int key(BlockHit block) {
        BlockPos pos = block.pos;
        return ChunkPaint.key(pos.getX() & 15, pos.getY(), pos.getZ() & 15, block.side.get3DDataValue());
    }

    private boolean mayPaint(ServerPlayer player, BlockHit block) {
        return block.level.isInWorldBounds(block.pos) && Walls.isOpen(block.level, block.pos, block.side)
            && mayUse(player, block);
    }

    /** Whether the player may use a tool there, by the game and by the mods that protect land. */
    private boolean mayUse(ServerPlayer player, BlockHit block) {
        return Stroke.isAllowed(player, block.pos, block.side) && isAllowed(player, block);
    }

    private boolean isAllowed(ServerPlayer player, BlockHit block) {
        long now = block.level.getGameTime();
        return answers.compute(block, (asked, known) -> known != null && known.until > now ? known
            : new Answer(ask(player, asked), now + ANSWER_HOLDS)).yes;
    }

    private static boolean ask(ServerPlayer player, BlockHit block) {
        Vec3 middle = Vec3.atCenterOf(block.pos).relative(block.side, 0.5);
        return Platform.get().mayUse(player, player.getUsedItemHand(),
            new BlockHitResult(middle, block.side, block.pos, false));
    }
}
