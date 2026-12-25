package dev.sprayart.server;

import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Platform;
import dev.sprayart.net.PaintMessage;
import dev.sprayart.paint.ChunkPaint;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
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
    /** How often it looks who has a chunk. */
    private static final int LOOK_EVERY = 5;
    private static final byte[] BARE = {};
    private final Map<LevelChunk, Watched> chunks = new HashMap<>();
    private final Map<UUID, Deque<Backlog>> backlogs = new HashMap<>();
    private int ticks;

    /** A chunk that has paint, or had some since it was loaded. */
    private static final class Watched {
        private final ServerLevel level;
        private final LevelChunk chunk;
        private final int x;
        private final int z;
        private final Set<ServerPlayer> viewers = new HashSet<>();
        private final Set<Integer> changed = new LinkedHashSet<>();
        /** Whether canvases may be open. */
        private boolean touched;

        private Watched(ServerLevel level, LevelChunk chunk) {
            this.level = level;
            this.chunk = chunk;
            x = chunk.getPos().getMinBlockX() >> 4;
            z = chunk.getPos().getMinBlockZ() >> 4;
        }

        private boolean isLoaded() {
            return level.getChunkSource().getChunkNow(x, z) == chunk;
        }
    }

    /** The canvases of a chunk that a player has yet to be sent. */
    private record Backlog(Watched watched, Iterator<Integer> keys) {
    }

    void watch(ServerLevel level, LevelChunk chunk) {
        chunks.computeIfAbsent(chunk, loaded -> new Watched(level, loaded));
    }

    /** Someone painted on a canvas, or tried to. */
    void touched(ServerLevel level, LevelChunk chunk, int key, boolean changed) {
        watch(level, chunk);
        Watched watched = chunks.get(chunk);
        watched.touched = true;
        if (changed) {
            watched.changed.add(key);
        }
    }

    void tick(MinecraftServer server) {
        boolean look = ticks++ % LOOK_EVERY == 0;
        for (Iterator<Watched> all = chunks.values().iterator(); all.hasNext();) {
            Watched watched = all.next();
            boolean loaded = watched.isLoaded();
            if (loaded) {
                sendChanges(watched);
            } else {
                all.remove();
            }
            if (look || !loaded) {
                look(watched, loaded);
            }
        }
        backlogs.entrySet().removeIf(each ->
            !sendBacklog(server.getPlayerList().getPlayer(each.getKey()), each.getValue()));
    }

    private static void sendChanges(Watched watched) {
        if (!watched.touched) {
            return;
        }
        watched.touched = false;
        ChunkPaint paint = PaintStorage.get().existing(watched.chunk);
        if (!watched.viewers.isEmpty() && !watched.changed.isEmpty()) {
            byte[] message = message(watched, paint, watched.changed.iterator(), Integer.MAX_VALUE).encode();
            watched.viewers.forEach(viewer -> Platform.get().sendPaint(viewer, message));
        }
        watched.changed.clear();
        if (paint != null) {
            paint.rest();
        }
    }

    /** Finds who came to have the chunk and who no longer has it. */
    private void look(Watched watched, boolean loaded) {
        Collection<ServerPlayer> now = loaded
            ? watched.level.getChunkSource().chunkMap.getPlayers(watched.chunk.getPos(), false) : List.of();
        for (ServerPlayer viewer : List.copyOf(watched.viewers)) {
            if (!now.contains(viewer)) {
                watched.viewers.remove(viewer);
                Platform.get().sendPaint(viewer, PaintMessage.forget(watched.x, watched.z).encode());
            }
        }
        ChunkPaint paint = loaded ? PaintStorage.get().existing(watched.chunk) : null;
        for (ServerPlayer viewer : now) {
            if (watched.viewers.add(viewer) && paint != null) {
                backlogs.computeIfAbsent(viewer.getUUID(), id -> new ArrayDeque<>())
                    .add(new Backlog(watched, List.copyOf(paint.keys()).iterator()));
            }
        }
    }

    /** Sends a tick's share of what the player has yet to see. Whether there is more. A player who left gets none. */
    private static boolean sendBacklog(ServerPlayer player, Deque<Backlog> backlog) {
        int left = player == null ? 0 : BYTES_A_TICK;
        while (left > 0 && !backlog.isEmpty()) {
            Backlog next = backlog.peek();
            if (!next.keys.hasNext() || !next.watched.viewers.contains(player)) {
                backlog.remove();
                continue;
            }
            ChunkPaint paint = PaintStorage.get().existing(next.watched.chunk);
            byte[] message = message(next.watched, paint, next.keys, left).encode();
            Platform.get().sendPaint(player, message);
            left -= message.length;
        }
        return player != null && !backlog.isEmpty();
    }

    /** How canvases look now, as many as fit. One always does. */
    private static PaintMessage message(Watched watched, ChunkPaint paint, Iterator<Integer> keys, int most) {
        Map<Integer, byte[]> canvases = new LinkedHashMap<>();
        int bytes = 0;
        while (keys.hasNext() && bytes < most) {
            int key = keys.next();
            byte[] look = paint == null ? null : paint.look(key);
            canvases.put(key, look == null ? BARE : look);
            bytes += PaintMessage.bytes(canvases.get(key));
        }
        return new PaintMessage(watched.x, watched.z, false, canvases);
    }
}
