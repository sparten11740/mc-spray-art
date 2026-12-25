package dev.sprayart.client;

import dev.sprayart.mc.Aim;
import dev.sprayart.net.PaintMessage;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Glow;
import dev.sprayart.paint.Texel;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The paint the server told this client of, in the level it is in. */
final class ClientPaint {
    private final Map<Long, PaintedChunk> chunks = new HashMap<>();
    /** Goes up as paint changes, or comes into view or out of it. */
    private long version;

    /** A chunk's canvases, by their keys. */
    static final class PaintedChunk {
        final int x;
        final int z;
        final Map<Integer, ClientCanvas> canvases = new HashMap<>();

        PaintedChunk(int x, int z) {
            this.x = x;
            this.z = z;
        }
    }

    /** One canvas: what is on it, where it is, and what its drawing needs to know. */
    static final class ClientCanvas {
        final BlockPos pos;
        final Face face;
        final Direction side;
        byte[] look;
        /** Its tiles of the atlas, or -1: for the paint in the light of its place, and for neon, which has its own. */
        int tile = -1;
        int neonTile = -1;
        /** The texels where its glitter flashes, counted in rows. */
        int[] glints = {};
        /** Whether the tiles and glints show an older look. */
        boolean stale = true;
        final Glow.Place place;
        /** The light of its neon, or null, and whether that is an older look's. */
        Glow glow;
        boolean glowStale = true;
        /** The block it was last seen on. */
        BlockState state;
        /** Whether its block is there and open to view, and the light on it, both looked up now and then. */
        boolean shown;
        int light;

        ClientCanvas(BlockPos pos, Face face) {
            this.pos = pos;
            this.face = face;
            side = Direction.from3DDataValue(face.ordinal());
            place = new Glow.Place(new Face.Cell(pos.getX(), pos.getY(), pos.getZ()), face);
        }
    }

    Collection<PaintedChunk> chunks() {
        return chunks.values();
    }

    /** Never the same again after paint has changed. */
    long version() {
        return version;
    }

    /** To be called as a canvas comes into view, or out of it. */
    void changed() {
        version++;
    }

    /** Takes in what the server said. Canvases that go are handed to the atlas, to free their tiles. */
    void apply(PaintMessage message, PaintAtlas atlas) {
        changed();
        long at = place(message.x(), message.z());
        if (message.forget()) {
            PaintedChunk gone = chunks.remove(at);
            if (gone != null) {
                gone.canvases.values().forEach(atlas::free);
            }
            return;
        }
        PaintedChunk chunk = chunks.computeIfAbsent(at, key -> new PaintedChunk(message.x(), message.z()));
        message.canvases().forEach((key, look) -> put(chunk, key, look, atlas));
        if (chunk.canvases.isEmpty()) {
            chunks.remove(at);
        }
    }

    private static void put(PaintedChunk chunk, int key, byte[] look, PaintAtlas atlas) {
        if (look.length == 0) {
            ClientCanvas gone = chunk.canvases.remove(key);
            if (gone != null) {
                atlas.free(gone);
            }
            return;
        }
        ClientCanvas canvas = chunk.canvases.computeIfAbsent(key, made -> new ClientCanvas(
            new BlockPos((chunk.x << 4) + ChunkPaint.x(key), ChunkPaint.y(key), (chunk.z << 4) + ChunkPaint.z(key)),
            Face.of(ChunkPaint.face(key))));
        canvas.look = look;
        canvas.stale = true;
        canvas.glowStale = true;
    }

    /** What is painted where a player looks. */
    byte texel(Aim aim) {
        PaintedChunk chunk = chunks.get(place(aim.block().getX() >> 4, aim.block().getZ() >> 4));
        ClientCanvas canvas = chunk == null ? null : chunk.canvases.get(aim.key());
        Canvas look = canvas == null ? null : Canvas.unpack(canvas.look);
        return look == null ? Texel.BARE : aim.texel(look);
    }

    private static long place(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }

    void clear() {
        changed();
        chunks.clear();
    }
}
