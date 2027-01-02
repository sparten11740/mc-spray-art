package dev.sprayart.server;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.Aim;
import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.Mixing;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Ships;
import dev.sprayart.mc.Sponge;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.ToolWidth;
import dev.sprayart.mc.Walls;
import dev.sprayart.net.ToolMessage;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Histories;
import dev.sprayart.paint.Patch;
import dev.sprayart.paint.Stain;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;

/** All that happens to paint on a running server. Only the server's thread may use it. */
public final class Graffiti {
    /** Beside the world's own files. */
    private static final String BANS = "sprayart-banned.txt";
    private static final String HANDS = "sprayart-hands.txt";
    /** Who cleans where no player asked for it. */
    private static final UUID NOBODY = new UUID(0, 0);
    /** The server of this process. A client has one after another, one for each world it opens. */
    private static Graffiti running;
    private final MinecraftServer server;
    private final Map<UUID, Sprayer> sprayers = new HashMap<>();
    private final Histories<Place> histories = new Histories<>();
    private final Arrivals arrivals = new Arrivals();
    private final PaintSync sync = new PaintSync();
    private final Stains stains = new Stains();
    private final Smudges smudges;
    private final Bans bans;

    /** A canvas on this server. */
    record Place(ResourceKey<Level> level, int chunkX, int chunkZ, int key) {
    }

    private Graffiti(MinecraftServer server) {
        this.server = server;
        Path folder = server.getWorldPath(LevelResource.ROOT);
        bans = readBans(folder.resolve(BANS));
        smudges = Smudges.read(folder.resolve(HANDS));
    }

    private static Bans readBans(Path file) {
        try {
            return Bans.read(file);
        } catch (IOException e) {
            SprayArt.LOG.error("Could not read who may not paint, so everyone may", e);
            return new Bans(file);
        }
    }

    public static Graffiti of(MinecraftServer server) {
        if (running == null || running.server != server) {
            running = new Graffiti(server);
        }
        return running;
    }

    /** The player starts to use a tool. */
    public void begin(ServerPlayer player) {
        sprayer(player).begin(player);
        histories.begin(player.getUUID());
    }

    /** Whether the player may go on with what they began, or else is to stop. */
    public boolean goesOn(ServerPlayer player) {
        return sprayer(player).goesOn(player);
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
            case PAINT -> {
                // A stroke has one paint, of which the can has some as it starts.
                player.stopUsingItem();
                SprayTool.held(player).filter(SprayTool::isCan)
                    .ifPresent(can -> CanPaint.set(can, message.paint()));
            }
            case PLACE -> SprayTool.held(player)
                .filter(can -> SprayTool.isCan(can) && player.getAbilities().instabuild)
                .ifPresent(can -> CanLoad.place(can, message.place(), message.paint()));
            case WIDTH -> SprayTool.held(player).ifPresent(tool -> ToolWidth.set(tool, message.value()));
            case TICK -> sprayer(player).heard(message.value());
            case LET_GO -> Sponge.letGo(player);
            case MIX -> Mixing.ask(player, message.place(), message.paint());
        }
    }

    private Sprayer sprayer(ServerPlayer player) {
        return sprayers.computeIfAbsent(player.getUUID(), id -> new Sprayer(this));
    }

    /**
     * A block is about to be set, perhaps to what it is. Called for every one on this process, so it is quick to tell
     * those apart that have nothing to do with paint. What becomes of the paint is up to how the block is when the tick
     * ends, as whoever protects the land may put it back.
     */
    public static void replacing(LevelChunk chunk, BlockPos pos) {
        Graffiti now = running;
        PaintedChunk painted = now != null && now.server.isSameThread() ? now.sync.painted(chunk) : null;
        if (painted != null) {
            painted.replaced.putIfAbsent(pos.immutable(), chunk.getBlockState(pos));
        }
    }

    /**
     * Another mod just moved blocks to other places, all at once and turned alike, as it does with those that become a
     * ship, and none of them to where another one was. They take their paint along.
     *
     * @param way where a block went
     */
    public static void moved(ServerLevel from, ServerLevel to, Iterable<BlockPos> blocks,
        UnaryOperator<BlockPos> way) {
        Graffiti now = running;
        if (now != null && now.server.isSameThread()) {
            new Removal(now, now.sync, from, to, way).take(blocks);
        }
    }

    /** Takes off the paint whose block was replaced this tick. */
    private void judge(PaintedChunk painted) {
        painted.replaced.forEach((pos, before) -> {
            BlockState after = painted.chunk.getBlockState(pos);
            if (before != after) {
                keep(painted, pos, before, after);
            }
        });
        painted.replaced.clear();
    }

    /** Leaves paint on the sides that are the same as before. */
    private void keep(PaintedChunk painted, BlockPos pos, BlockState before, BlockState after) {
        for (Direction side : Direction.values()) {
            if (!Walls.keeps(before, after, side)) {
                remove(painted, ChunkPaint.key(pos.getX() & 15, pos.getY(), pos.getZ() & 15, side.get3DDataValue()));
            }
        }
    }

    /** Takes a canvas away for good, so that no undo brings it back, also not one that was cleaned before. */
    void remove(PaintedChunk painted, int key) {
        histories.forgetPlace(new Place(painted.level.dimension(), painted.x, painted.z, key));
        ChunkPaint paint = PaintStorage.get().existing(painted.chunk);
        if (paint != null && paint.remove(key)) {
            PaintStorage.get().changed(painted.chunk);
            sync.touched(painted.level, painted.chunk, key, true);
        }
    }

    /** Ends every tick, once all strokes of the tick are done. */
    public void tick() {
        sync.all().stream().filter(painted -> !painted.replaced.isEmpty()).forEach(this::judge);
        for (UUID player : List.copyOf(sprayers.keySet())) {
            if (server.getPlayerList().getPlayer(player) == null) {
                sprayers.remove(player);
                histories.forget(player);
            }
        }
        for (ServerPlayer player : arrivals.tick(server)) {
            sync.arrived(player);
            stains.arrived(player);
            smudges.arrived(player);
        }
        sync.tick(server);
        stains.tick(server);
        smudges.tick(server);
        sprayers.forEach((id, sprayer) -> sprayer.answer(server.getPlayerList().getPlayer(id)));
    }

    /** The server stops, and the world is saved. */
    public void stop() {
        smudges.save();
    }

    /** A chunk was loaded, perhaps with paint in it. */
    public void loaded(ServerLevel level, LevelChunk chunk) {
        ChunkPaint paint = PaintStorage.get().existing(chunk);
        if (paint != null && !paint.isEmpty()) {
            PaintedChunk painted = sync.watch(level, chunk);
            // A tool may have changed the blocks while the chunk was not loaded.
            List.copyOf(paint.keys()).stream().filter(key -> !Walls.keeps(chunk.getBlockState(painted.pos(key))))
                .forEach(key -> remove(painted, key));
        }
    }

    Stains stains() {
        return stains;
    }

    /** The paint on a player, or null. */
    public Stain stain(ServerPlayer player) {
        return stains.on(player);
    }

    Smudges smudges() {
        return smudges;
    }

    /** Whether spraying left paint on a player's hands. */
    public boolean hasStainedHands(ServerPlayer player) {
        return smudges.isOn(player);
    }

    Bans bans() {
        return bans;
    }

    /** How many texels each painter has on the canvas that a player looks at, most first. */
    Map<UUID, Integer> painters(ServerLevel level, Aim aim) {
        ChunkPaint paint = PaintStorage.get().existing(level.getChunkAt(aim.block()));
        return paint == null ? Map.of() : paint.painters(aim.key());
    }

    /**
     * Takes paint off every block around a place whose chunk is loaded. It is a stroke of the player who asks, who can
     * undo the newest part of it.
     *
     * @param painter whose paint goes, and everyone's where that is null
     * @param cleaner null where it is no player
     * @return how many canvases changed
     */
    int clean(ServerLevel level, BlockPos middle, int radius, UUID painter, ServerPlayer cleaner) {
        UUID owner = cleaner == null ? NOBODY : cleaner.getUUID();
        histories.begin(owner);
        int changed = 0;
        for (PaintedChunk painted : List.copyOf(sync.all())) {
            ChunkPaint paint = painted.level == level ? PaintStorage.get().existing(painted.chunk) : null;
            if (paint != null) {
                changed += (int) List.copyOf(paint.keys()).stream().filter(key ->
                    isWithin(painted, key, middle, radius) && clean(painted, key, painter, owner)).count();
                // All chunks together would unpack a lot by the end of the tick.
                paint.rest();
            }
        }
        histories.begin(owner);
        histories.forget(NOBODY);
        return changed;
    }

    private static boolean isWithin(PaintedChunk painted, int key, BlockPos middle, int radius) {
        BlockPos pos = painted.pos(key);
        return BlockPos.containing(Ships.middle(painted.level, pos)).closerThan(middle, radius);
    }

    /** Whether any paint is seen there, on whichever side it is. */
    public static boolean isPainted(ServerLevel level, Aim aim) {
        LevelChunk chunk = level.getChunkAt(aim.block());
        return aim.sides(level).stream().anyMatch(side -> hasPaint(chunk, aim.key(side)));
    }

    /** Takes all paint off that is seen on a side of a block, in a stroke of its own. Whether the player may. */
    public boolean wipe(ServerPlayer player, ItemStack sponge, Aim aim) {
        return sprayer(player).wipe(player, sponge, aim);
    }

    private boolean clean(PaintedChunk painted, int key, UUID painter, UUID owner) {
        Place place = new Place(painted.level.dimension(), painted.x, painted.z, key);
        return change(painted.level, painted.chunk, key,
            paint -> histories.record(owner, place, patch -> paint.clear(key, painter, patch)));
    }

    Histories<Place> histories() {
        return histories;
    }

    static boolean hasPaint(LevelChunk chunk, int key) {
        ChunkPaint paint = PaintStorage.get().existing(chunk);
        return paint != null && paint.keys().contains(key);
    }

    static boolean hasRoom(LevelChunk chunk, int key) {
        ChunkPaint paint = PaintStorage.get().existing(chunk);
        return paint == null || paint.hasRoom(key);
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
