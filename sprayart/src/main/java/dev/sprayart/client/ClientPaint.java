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
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The paint the server told this client of, in the level it is in. */
final class ClientPaint {
    private final Map<Long, PaintedChunk> chunks = new HashMap<>();
    /** Those whose look has changed since they were searched for neon, the oldest first. */
    private final Set<ClientCanvas> unsearched = new LinkedHashSet<>();
    /** Goes up as neon changes, or comes into view or out of it. */
    private long neonVersion;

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
        /** Whether the tiles and glints show an older look, and the texels across a pixel there. */
        boolean stale = true;
        int pixel = 1;
        /** The light of its neon, or null, and with which others it shines. */
        Glow glow;
        Glow.Cell cell;
        /** The block it was last seen on. */
        BlockState state;
        /** Whether its block is there and open to view, and the light on it, both looked up now and then. */
        boolean shown;
        int light;
        /** Whether it is seen through its block from behind, and how far within that it is, in blocks. */
        boolean clear;
        double within;
        /** Whether the camera is behind it in this frame. */
        boolean behind;

        ClientCanvas(BlockPos pos, Face face) {
            this.pos = pos;
            this.face = face;
            side = Direction.from3DDataValue(face.ordinal());
        }
    }

    Collection<PaintedChunk> chunks() {
        return chunks.values();
    }

    /** Never the same again after neon has changed. */
    long neonVersion() {
        return neonVersion;
    }

    /** To be called as a canvas comes into view, or out of it. */
    void changed(ClientCanvas canvas) {
        if (canvas.glow != null) {
            neonVersion++;
        }
    }

    /** Finds the neon on so many canvases that have changed. */
    void searchForNeon(int most) {
        Iterator<ClientCanvas> next = unsearched.iterator();
        for (int searched = 0; searched < most && next.hasNext(); searched++) {
            ClientCanvas canvas = next.next();
            next.remove();
            changed(canvas);
            Canvas look = Canvas.unpack(canvas.look);
            Face.Cell block = new Face.Cell(canvas.pos.getX(), canvas.pos.getY(), canvas.pos.getZ());
            canvas.glow = look == null ? null : Glow.of(look, block, canvas.face);
            canvas.cell = canvas.glow == null ? null : Glow.Cell.of(block, canvas.face);
            changed(canvas);
        }
    }

    /** Takes in what the server said. Canvases that go are handed to the atlas, to free their tiles. */
    void apply(PaintMessage message, PaintAtlas atlas) {
        long at = place(message.x(), message.z());
        if (message.forget()) {
            PaintedChunk gone = chunks.remove(at);
            if (gone != null) {
                gone.canvases.values().forEach(canvas -> drop(canvas, atlas));
            }
            return;
        }
        PaintedChunk chunk = chunks.computeIfAbsent(at, key -> new PaintedChunk(message.x(), message.z()));
        message.canvases().forEach((key, look) -> put(chunk, key, look, atlas));
        if (chunk.canvases.isEmpty()) {
            chunks.remove(at);
        }
    }

    private void drop(ClientCanvas gone, PaintAtlas atlas) {
        atlas.free(gone);
        unsearched.remove(gone);
        changed(gone);
    }

    private void put(PaintedChunk chunk, int key, byte[] look, PaintAtlas atlas) {
        if (look.length == 0) {
            ClientCanvas gone = chunk.canvases.remove(key);
            if (gone != null) {
                drop(gone, atlas);
            }
            return;
        }
        ClientCanvas canvas = chunk.canvases.computeIfAbsent(key, made -> new ClientCanvas(
            new BlockPos((chunk.x << 4) + ChunkPaint.x(key), ChunkPaint.y(key), (chunk.z << 4) + ChunkPaint.z(key)),
            Face.of(ChunkPaint.face(key))));
        canvas.look = look;
        canvas.stale = true;
        if (NeonLight.mayShine()) {
            unsearched.add(canvas);
        }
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
        chunks.clear();
        unsearched.clear();
        neonVersion++;
    }
}
