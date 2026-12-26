package dev.sprayart.server;

import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Platform;
import dev.sprayart.net.PaintMessage;
import dev.sprayart.paint.ChunkPaint;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Keeps the clients' paint like the server's. Whoever has a chunk is told how its canvases look, first all of them, a
 * part each tick, then each that changed. As a canvas is sent whole and as it is at that moment, no order of the two
 * can leave an old look behind.
 */
final class PaintSync {
    /** What a player is sent at most a tick of the paint that was there before, in bytes. */
    private static final int BYTES_A_TICK = 16 * 1024;
    /** What a message has about at most, in bytes. The client takes several times as much. */
    private static final int BYTES_A_MESSAGE = 64 * 1024;
    /** How often it looks who has a chunk. */
    private static final int LOOK_EVERY = 5;
    private static final byte[] BARE = {};
    private final Map<LevelChunk, PaintedChunk> chunks = new HashMap<>();
    private final Map<UUID, Deque<Backlog>> backlogs = new HashMap<>();
    /** Where each player was a tick ago. */
    private final Map<UUID, ServerLevel> levels = new HashMap<>();
    private int ticks;

    /** The canvases of a chunk that a player has yet to be sent. */
    private record Backlog(PaintedChunk painted, Iterator<Integer> keys) {
    }

    PaintedChunk watch(ServerLevel level, LevelChunk chunk) {
        return chunks.computeIfAbsent(chunk, loaded -> new PaintedChunk(level, loaded));
    }

    /** What is known of a loaded chunk, or null where it has had no paint. */
    PaintedChunk painted(LevelChunk chunk) {
        return chunks.get(chunk);
    }

    Collection<PaintedChunk> all() {
        return chunks.values();
    }

    /** Someone painted on a canvas, or tried to. */
    void touched(ServerLevel level, LevelChunk chunk, int key, boolean changed) {
        PaintedChunk painted = watch(level, chunk);
        painted.touched = true;
        if (changed) {
            painted.changed.add(key);
        }
    }

    void tick(MinecraftServer server) {
        follow(server);
        boolean look = ticks++ % LOOK_EVERY == 0;
        for (Iterator<PaintedChunk> all = chunks.values().iterator(); all.hasNext();) {
            PaintedChunk painted = all.next();
            boolean loaded = painted.isLoaded();
            // Who paints has to have the paint before the answer, also where they have just come to the chunk.
            if (look || !loaded || painted.touched) {
                look(painted, loaded);
            }
            if (loaded) {
                sendChanges(painted);
            } else {
                all.remove();
            }
        }
        backlogs.entrySet().removeIf(each ->
            !sendBacklog(server.getPlayerList().getPlayer(each.getKey()), each.getValue()));
    }

    /**
     * Whoever is in another level now sees no more of the one before. Their client dropped its paint by itself, and
     * would take a word about it to be about the chunk at the same place in the new level.
     */
    private void follow(MinecraftServer server) {
        levels.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel now = (ServerLevel) player.level();
            ServerLevel before = levels.put(player.getUUID(), now);
            if (before != null && before != now) {
                backlogs.remove(player.getUUID());
                // One who respawned counts as the same, as the game compares players by their number.
                chunks.values().forEach(painted -> painted.viewers.remove(player));
            }
        }
    }

    private static void sendChanges(PaintedChunk painted) {
        if (!painted.touched) {
            return;
        }
        painted.touched = false;
        ChunkPaint paint = PaintStorage.get().existing(painted.chunk);
        Iterator<Integer> changed = painted.changed.iterator();
        while (!painted.viewers.isEmpty() && changed.hasNext()) {
            byte[] message = message(painted, paint, changed, BYTES_A_MESSAGE).encode();
            painted.viewers.forEach(viewer -> Platform.get().sendPaint(viewer, message));
        }
        painted.changed.clear();
        if (paint != null) {
            paint.rest();
        }
    }

    /** Finds who came to have the chunk and who no longer has it. */
    private void look(PaintedChunk painted, boolean loaded) {
        Collection<ServerPlayer> now = loaded
            ? painted.level.getChunkSource().chunkMap.getPlayers(painted.chunk.getPos(), false) : List.of();
        if (painted.viewers.size() == now.size() && painted.viewers.containsAll(now)) {
            return;
        }
        for (ServerPlayer viewer : List.copyOf(painted.viewers)) {
            if (!now.contains(viewer)) {
                painted.viewers.remove(viewer);
                Platform.get().sendPaint(viewer, PaintMessage.forget(painted.x, painted.z).encode());
            }
        }
        ChunkPaint paint = loaded ? PaintStorage.get().existing(painted.chunk) : null;
        for (ServerPlayer viewer : now) {
            if (painted.viewers.add(viewer) && paint != null) {
                backlogs.computeIfAbsent(viewer.getUUID(), id -> new ArrayDeque<>())
                    .add(new Backlog(painted, List.copyOf(paint.keys()).iterator()));
            }
        }
    }

    /** Sends a tick's share of what the player has yet to see. Whether there is more. A player who left gets none. */
    private static boolean sendBacklog(ServerPlayer player, Deque<Backlog> backlog) {
        int left = player == null ? 0 : BYTES_A_TICK;
        while (left > 0 && !backlog.isEmpty()) {
            Backlog next = backlog.peek();
            if (!next.keys.hasNext() || !next.painted.viewers.contains(player)) {
                backlog.remove();
                continue;
            }
            ChunkPaint paint = PaintStorage.get().existing(next.painted.chunk);
            byte[] message = message(next.painted, paint, next.keys, left).encode();
            Platform.get().sendPaint(player, message);
            left -= message.length;
        }
        return player != null && !backlog.isEmpty();
    }

    /** How canvases look now, as many as fit. One always does. */
    private static PaintMessage message(PaintedChunk painted, ChunkPaint paint, Iterator<Integer> keys, int most) {
        Map<Integer, byte[]> canvases = new LinkedHashMap<>();
        int bytes = 0;
        while (keys.hasNext() && bytes < most) {
            int key = keys.next();
            byte[] look = paint == null ? null : paint.look(key);
            canvases.put(key, look == null ? BARE : look);
            bytes += PaintMessage.bytes(canvases.get(key));
        }
        return new PaintMessage(painted.x, painted.z, false, canvases);
    }
}
