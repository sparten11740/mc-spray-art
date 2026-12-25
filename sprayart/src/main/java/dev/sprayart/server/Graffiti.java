package dev.sprayart.server;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.CanColor;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.ToolWidth;
import dev.sprayart.net.ToolMessage;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Histories;
import dev.sprayart.paint.PaintColor;
import dev.sprayart.paint.Patch;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

/** All that happens to paint on a running server. Only the server's thread may use it. */
public final class Graffiti {
    /** The server of this process. A client has one after another, one for each world it opens. */
    private static Graffiti running;
    private final MinecraftServer server;
    private final Map<UUID, Sprayer> sprayers = new HashMap<>();
    private final Histories<Place> histories = new Histories<>();
    private final PaintSync sync = new PaintSync();

    /** A canvas on this server. */
    record Place(ResourceKey<Level> level, int chunkX, int chunkZ, int key) {
    }

    private Graffiti(MinecraftServer server) {
        this.server = server;
    }

    public static Graffiti of(MinecraftServer server) {
        if (running == null || running.server != server) {
            running = new Graffiti(server);
        }
        return running;
    }

    /** The player starts to use a tool. */
    public void begin(ServerPlayer player) {
        sprayer(player).begin();
        histories.begin(player.getUUID());
    }

    /** The player used a tool for another tick. */
    public void spray(ServerPlayer player, SprayTool tool) {
        sprayer(player).spray(player, tool);
    }

    /** The player's client asks something. What is no message of ours is left be. */
    public void heard(ServerPlayer player, byte[] bytes) {
        ToolMessage message;
        try {
            message = ToolMessage.decode(bytes);
        } catch (IllegalArgumentException e) {
            SprayArt.LOG.debug("{} sent something else than a tool message", player.getUUID(), e);
            return;
        }
        switch (message.kind()) {
            case UNDO -> sprayer(player).undo(player);
            case COLOR -> SprayTool.held(player).filter(SprayTool::isCan)
                .ifPresent(can -> CanColor.set(can, PaintColor.of(message.value())));
            case WIDTH -> SprayTool.held(player).ifPresent(tool -> ToolWidth.set(tool, message.value()));
        }
    }

    private Sprayer sprayer(ServerPlayer player) {
        return sprayers.computeIfAbsent(player.getUUID(), id -> new Sprayer(this));
    }

    /** Ends every tick, once all strokes of the tick are done. */
    public void tick() {
        for (UUID player : List.copyOf(sprayers.keySet())) {
            if (server.getPlayerList().getPlayer(player) == null) {
                sprayers.remove(player);
                histories.forget(player);
            }
        }
        sync.tick(server);
    }

    /** A chunk was loaded, perhaps with paint in it. */
    public void loaded(ServerLevel level, LevelChunk chunk) {
        ChunkPaint paint = PaintStorage.get().existing(chunk);
        if (paint != null && !paint.isEmpty()) {
            sync.watch(level, chunk);
        }
    }

    Histories<Place> histories() {
        return histories;
    }

    /** Changes a canvas in a loaded chunk, has it saved and tells who sees it. Whether anything changed. */
    boolean change(ServerLevel level, LevelChunk chunk, int key, Change change) {
        ChunkPaint paint = PaintStorage.get().orCreate(chunk);
        boolean changed = change.make(paint);
        if (changed || paint.isEmpty()) {
            PaintStorage.get().changed(chunk);
        }
        sync.touched(level, chunk, key, changed);
        return changed;
    }

    /** A change to a chunk's paint. It says whether it did anything. */
    @FunctionalInterface
    interface Change {
        boolean make(ChunkPaint paint);
    }

    /** Undoes a patch, where its chunk is loaded. */
    void undo(ServerLevel level, Place place, Patch patch) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(place.chunkX, place.chunkZ);
        if (chunk != null) {
            change(level, chunk, place.key, paint -> paint.undo(place.key, patch));
        }
    }

    static BlockPos pos(Place place) {
        return new BlockPos((place.chunkX << 4) + ChunkPaint.x(place.key), ChunkPaint.y(place.key),
            (place.chunkZ << 4) + ChunkPaint.z(place.key));
    }
}
