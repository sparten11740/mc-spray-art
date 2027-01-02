package dev.sprayart.client;

import dev.sprayart.mc.Aim;
import dev.sprayart.mc.Ship;
import dev.sprayart.mc.Ships;
import dev.sprayart.mc.block.BlockKind;
import dev.sprayart.net.PaintMessage;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Dent;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Glow;
import dev.sprayart.paint.Relief;
import dev.sprayart.paint.Sketch;
import dev.sprayart.paint.Spot;
import dev.sprayart.paint.Texel;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The paint the server told this client of, in the level it is in. */
final class ClientPaint {
    private final Map<Long, PaintedChunk> chunks = new HashMap<>();
    /** Those whose look has changed since they were searched for neon, the oldest first. */
    private final Set<ClientCanvas> unsearched = new LinkedHashSet<>();
    /** Those that the server has yet to answer for. */
    private final Set<ClientCanvas> guessedOn = new LinkedHashSet<>();
    /** Those whose block was never looked at, which are not shown before that. */
    private final Set<ClientCanvas> unseen = new LinkedHashSet<>();
    /** Goes up as neon changes, or comes into view or out of it. */
    private long neonVersion;

    /** A chunk's canvases, by their keys. */
    static final class PaintedChunk {
        final int x;
        final int z;
        /**
         * The last that the server told of is drawn last, as on a leaf that has the paint of two sides the newer one is
         * on top.
         */
        final Map<Integer, ClientCanvas> canvases = new LinkedHashMap<>();
        /** The ship that the chunk is the deck of, as the last frame showed it, or null. */
        Ship ship;
        /** Where the camera was in that frame, as seen from the chunk's blocks: on a ship's deck, where that is one. */
        Vec3 eye = Vec3.ZERO;
        /** Where it was as the light of the chunk's neon was worked out, or null before that. */
        Vec3 litFrom;

        PaintedChunk(int x, int z) {
            this.x = x;
            this.z = z;
        }

        /** To be called for each frame, before anything is measured from where the camera is. */
        void look(Level level, Vec3 camera) {
            ship = Ships.shown(level, x, z);
            eye = ship == null ? camera : ship.toDeck(camera);
        }
    }

    /** Where a look is in the atlas, or -1: the paint in the light of its place, and neon, which has its own. */
    static final class Tiles {
        int lit = -1;
        int neon = -1;

        int count() {
            return (lit < 0 ? 0 : 1) + (neon < 0 ? 0 : 1);
        }
    }

    /** One canvas: what is on it, where it is, and what its drawing needs to know. */
    static final class ClientCanvas {
        final PaintedChunk chunk;
        private final int key;
        final BlockPos pos;
        final Face face;
        final Direction side;
        final Sketch sketch = new Sketch();
        final Tiles tiles = new Tiles();
        /** How many it had last, or is taken to need. */
        int wanted = 1;
        /** Where it lies deeper than the wall, as far as that is known, and the tiles for what is seen there. */
        Dent dent;
        final Tiles dentTiles = new Tiles();
        /** Whether there is no more to know about that. */
        boolean dentKnown;
        /** The texels where its glitter flashes, counted in rows, and how far within the block the stars are. */
        int[] glints = {};
        double[] glintDepths = {};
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
        /** What it is on, or null for a whole side of a cube. */
        Surface surface;
        /** How paint behaves there, or null until it was looked up. */
        BlockKind kind;
        /** Whether the camera is behind it in this frame. */
        boolean behind;
        /** Where the camera is before a dent that is drawn in this frame, or null. */
        Dent.Eye eye;

        ClientCanvas(PaintedChunk chunk, int key) {
            this.chunk = chunk;
            this.key = key;
            pos = new BlockPos((chunk.x << 4) + ChunkPaint.x(key), ChunkPaint.y(key),
                (chunk.z << 4) + ChunkPaint.z(key));
            face = Face.of(ChunkPaint.face(key));
            side = Direction.from3DDataValue(face.ordinal());
        }

        /** How far the middle of its block is from the camera, in blocks. */
        double away() {
            return Math.sqrt(pos.distToCenterSqr(chunk.eye));
        }

        /** How far within its block a texel is, in blocks. Not a number where no paint is seen, whatever is there. */
        double depth(int texel) {
            if (surface == null) {
                return 0;
            }
            Relief relief = surface.relief();
            return kind.isClear() || relief.shade(texel) > 0 ? relief.depth(texel) : Double.NaN;
        }
    }

    Collection<PaintedChunk> chunks() {
        return chunks.values();
    }

    int count() {
        return chunks.values().stream().mapToInt(chunk -> chunk.canvases.size()).sum();
    }

    /** The canvas that goes on so many farther across and down, on the same side of another block, or null. */
    ClientCanvas beside(ClientCanvas canvas, int across, int down) {
        BlockPos pos = canvas.pos;
        Face.Cell next = canvas.face.beside(new Face.Cell(pos.getX(), pos.getY(), pos.getZ()), across, down);
        PaintedChunk chunk = chunks.get(place(next.x() >> 4, next.z() >> 4));
        return chunk == null ? null : chunk.canvases.get(ChunkPaint.key(next.x() & 15, next.y(), next.z() & 15,
            canvas.face.ordinal()));
    }

    /** Hands over so many new canvases, for a first look at their blocks. */
    List<ClientCanvas> takeNew(int most) {
        List<ClientCanvas> taken = unseen.stream().limit(most).toList();
        taken.forEach(unseen::remove);
        return taken;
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

    /** To be called as a canvas changes, or the block behind it. */
    void moved(ClientCanvas canvas) {
        canvas.stale = true;
        if (NeonLight.mayShine()) {
            unsearched.add(canvas);
        }
    }

    /** Finds the neon on so many canvases that have changed. */
    void searchForNeon(int most) {
        Iterator<ClientCanvas> next = unsearched.iterator();
        for (int searched = 0; searched < most && next.hasNext(); searched++) {
            ClientCanvas canvas = next.next();
            next.remove();
            // One whose block is not known yet comes again as it is.
            if (canvas.kind != null) {
                search(canvas);
            }
        }
    }

    private void search(ClientCanvas canvas) {
        changed(canvas);
        Canvas look = canvas.sketch.seen();
        Face.Cell block = new Face.Cell(canvas.pos.getX(), canvas.pos.getY(), canvas.pos.getZ());
        canvas.glow = look == null ? null : Glow.of(look, block, canvas.face, canvas::depth);
        canvas.cell = canvas.glow == null ? null : Glow.Cell.of(block, canvas.face);
        changed(canvas);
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
        unseen.remove(gone);
        guessedOn.remove(gone);
        changed(gone);
    }

    private void put(PaintedChunk chunk, int key, byte[] look, PaintAtlas atlas) {
        ClientCanvas known = chunk.canvases.get(key);
        if (known == null && look.length == 0) {
            return;
        }
        ClientCanvas canvas = known != null ? known : new ClientCanvas(chunk, key);
        chunk.canvases.remove(key);
        canvas.sketch.tell(look);
        show(canvas, atlas);
    }

    /** Has a canvas drawn as it is now, a new one last, or forgets it where there is nothing on it. */
    private void show(ClientCanvas canvas, PaintAtlas atlas) {
        if (canvas.sketch.isBare()) {
            canvas.chunk.canvases.remove(canvas.key);
            drop(canvas, atlas);
            return;
        }
        canvas.chunk.canvases.putIfAbsent(canvas.key, canvas);
        if (canvas.state == null) {
            unseen.add(canvas);
        }
        if (canvas.sketch.takeChange()) {
            moved(canvas);
        }
    }

    /** Puts a spot on a canvas before the server does. */
    void guess(BlockPos pos, Direction side, Spot spot, int tick, PaintAtlas atlas) {
        int key = ChunkPaint.key(pos.getX() & 15, pos.getY(), pos.getZ() & 15, side.get3DDataValue());
        int x = pos.getX() >> 4;
        int z = pos.getZ() >> 4;
        PaintedChunk chunk = chunks.getOrDefault(place(x, z), new PaintedChunk(x, z));
        ClientCanvas known = chunk.canvases.get(key);
        if (known == null && spot.tool() != Spot.Tool.CAN) {
            // There is nothing to clean.
            return;
        }
        ClientCanvas canvas = known != null ? known : new ClientCanvas(chunk, key);
        canvas.sketch.guess(tick, spot);
        if (canvas.sketch.isOpen() && !canvas.sketch.isBare()) {
            chunks.put(place(x, z), chunk);
            guessedOn.add(canvas);
            show(canvas, atlas);
        }
    }

    /** The server is done with a tick of this client, and told all that came of it. */
    void answered(int tick, PaintAtlas atlas) {
        for (ClientCanvas canvas : List.copyOf(guessedOn)) {
            canvas.sketch.answered(tick);
            show(canvas, atlas);
            if (!canvas.sketch.isOpen()) {
                guessedOn.remove(canvas);
            }
            if (canvas.chunk.canvases.isEmpty()) {
                chunks.remove(place(canvas.chunk.x, canvas.chunk.z), canvas.chunk);
            }
        }
    }

    /** Whether the player paints, so that some canvases show more than the server told. */
    boolean isGuessing() {
        return !guessedOn.isEmpty();
    }

    /** Whether any paint is seen there, on whichever side it is. */
    boolean isPainted(BlockGetter level, Aim aim) {
        PaintedChunk chunk = chunks.get(place(aim.block().getX() >> 4, aim.block().getZ() >> 4));
        return chunk != null && aim.sides(level).stream().map(aim::key).anyMatch(chunk.canvases::containsKey);
    }

    private ClientCanvas canvas(Aim aim) {
        PaintedChunk chunk = chunks.get(place(aim.block().getX() >> 4, aim.block().getZ() >> 4));
        return chunk == null ? null : chunk.canvases.get(aim.key());
    }

    /** What is painted where a player looks. */
    int texel(BlockGetter level, Aim aim) {
        ClientCanvas canvas = canvas(aim);
        Canvas look = canvas == null ? null : canvas.sketch.seen();
        return look == null ? Texel.BARE : aim.texel(level, look);
    }

    private static long place(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }

    void clear() {
        chunks.clear();
        unsearched.clear();
        unseen.clear();
        guessedOn.clear();
        neonVersion++;
    }
}
