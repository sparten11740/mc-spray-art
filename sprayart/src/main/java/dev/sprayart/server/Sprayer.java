package dev.sprayart.server;

import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.Jet;
import dev.sprayart.mc.Overlay;
import dev.sprayart.mc.Platform;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.Stroke;
import dev.sprayart.mc.Walls;
import dev.sprayart.net.DoneMessage;
import dev.sprayart.paint.ChunkPaint;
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
    /** How near a stroke must be to be undone, in blocks, so that nobody undoes one that they don't see. */
    private static final double UNDO_REACH = 16;
    /** How long an answer of the mods that protect land holds, in ticks. */
    private static final int ANSWER_HOLDS = 20;
    private static final int NONE = -1;
    private final Graffiti graffiti;
    private final Map<BlockHit, Answer> answers = new HashMap<>();
    private final Stroke stroke = new Stroke();
    /** The tick of the player's client to answer. */
    private int ticked = NONE;
    /** The number of the tick to spray next. The client's last one, or one more for each that it sent none for. */
    private int tick;
    /** Where the stroke began. */
    private ServerLevel level;

    /** One side of a block. */
    private record BlockHit(BlockPos pos, Direction side) {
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
    }

    /** Whether the stroke is not over. Before 1.21.11 a tool stays in use as its player dies or goes elsewhere. */
    boolean goesOn(ServerPlayer player) {
        return player.isAlive() && player.level() == level;
    }

    void spray(ServerPlayer player, SprayTool tool) {
        if (isBanned(player)) {
            return;
        }
        Jet jet = tool.jet(player);
        if (tool.tool() == Spot.Tool.WATER) {
            splash(player, level, jet, tool.reach());
        } else if (jet.entity() instanceof ServerPlayer other) {
            graffiti.stains().spray(player, other, CanPaint.of(player.getUseItem()));
        }
        stroke.go(player, tool, tick, jet.free(tool.reach()),
            (pos, side, spot) -> paint(player, level, new BlockHit(pos, side), spot));
        tick = (tick + 1) % DoneMessage.TICKS;
    }

    /** The player's client wants to hear when the server is done with one of its ticks. */
    void heard(int number) {
        ticked = number;
        tick = number;
    }

    /** Ends a tick, once its paint was sent. */
    void answer(ServerPlayer player) {
        if (ticked >= 0) {
            Platform.get().sendPaint(player, new DoneMessage(ticked).encode());
            ticked = NONE;
        }
    }

    /** What water does on its way to the wall. */
    private void splash(ServerPlayer player, ServerLevel level, Jet jet, double reach) {
        Predicate<BlockPos> may = pos -> mayUse(player, level, new BlockHit(pos, Direction.UP));
        Water.dowse(player, level, jet, may);
        if (jet.entity() != null) {
            Water.hit(player, level, jet, reach, may);
        }
        if (jet.entity() instanceof ServerPlayer other) {
            graffiti.stains().wash(other);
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
        BlockHit block = new BlockHit(Graffiti.pos(place), Direction.from3DDataValue(ChunkPaint.face(place.key())));
        if (place.level().equals(level.dimension()) && mayPaint(player, level, block)) {
            graffiti.undo(level, place, patch);
        }
    }

    private void paint(ServerPlayer player, ServerLevel level, BlockHit block, Spot spot) {
        BlockPos pos = block.pos;
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || !isAllowed(player, level, block)) {
            return;
        }
        int key = ChunkPaint.key(pos.getX() & 15, pos.getY(), pos.getZ() & 15, block.side.get3DDataValue());
        Place place = new Place(level.dimension(), pos.getX() >> 4, pos.getZ() >> 4, key);
        graffiti.change(level, chunk, key, paint -> graffiti.histories().record(player.getUUID(), place,
            patch -> paint.paint(key, spot, patch)));
    }

    private boolean mayPaint(ServerPlayer player, ServerLevel level, BlockHit block) {
        return level.isInWorldBounds(block.pos) && Walls.isOpen(level, block.pos, block.side)
            && mayUse(player, level, block);
    }

    /** Whether the player may use a tool there, by the game and by the mods that protect land. */
    private boolean mayUse(ServerPlayer player, ServerLevel level, BlockHit block) {
        return Stroke.isAllowed(player, block.pos, block.side) && isAllowed(player, level, block);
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
}
