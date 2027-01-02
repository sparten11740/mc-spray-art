package dev.sprayart.server;

import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Walls;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Turn;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Carries the paint of blocks that were moved after them. The blocks are already there. What they left behind is known
 * to have been replaced, as all blocks are that go, so the end of the tick clears away the rest.
 */
final class Removal {
    private final Graffiti graffiti;
    private final PaintSync sync;
    private final ServerLevel from;
    private final ServerLevel to;
    private final UnaryOperator<BlockPos> way;
    /** The chunk looked at last, as many blocks in a row are in the same one. */
    private PaintedChunk last;
    private int lastX;
    private int lastZ;
    private boolean looked;

    /** @param way where a block went */
    Removal(Graffiti graffiti, PaintSync sync, ServerLevel from, ServerLevel to, UnaryOperator<BlockPos> way) {
        this.graffiti = graffiti;
        this.sync = sync;
        this.from = from;
        this.to = to;
        this.way = way;
    }

    void take(Iterable<BlockPos> blocks) {
        for (BlockPos pos : blocks) {
            PaintedChunk painted = painted(pos.getX() >> 4, pos.getZ() >> 4);
            ChunkPaint paint = painted == null ? null : PaintStorage.get().existing(painted.chunk);
            if (paint != null && !paint.isEmpty()) {
                take(painted, paint, pos.immutable());
            }
        }
    }

    /** What is known of the paint of a chunk, or null where it has none, as most do. */
    private PaintedChunk painted(int x, int z) {
        if (!looked || x != lastX || z != lastZ) {
            LevelChunk chunk = from.getChunkSource().getChunkNow(x, z);
            last = chunk == null ? null : sync.painted(chunk);
            lastX = x;
            lastZ = z;
            looked = true;
        }
        return last;
    }

    private void take(PaintedChunk painted, ChunkPaint paint, BlockPos pos) {
        List<Face> faces = Arrays.stream(Face.values()).filter(face -> paint.keys().contains(key(pos, face))).toList();
        BlockPos there = way.apply(pos);
        LevelChunk chunk = to.getChunkSource().getChunkNow(there.getX() >> 4, there.getZ() >> 4);
        // The block may have broken off at once.
        if (faces.isEmpty() || chunk == null || !Walls.keeps(chunk.getBlockState(there))) {
            return;
        }
        PaintedChunk target = sync.watch(to, chunk);
        // The paint of the block that was there went with it, and so does all that undo knows of the place.
        Arrays.stream(Face.values()).forEach(face -> graffiti.remove(target, key(there, face)));
        // It was replaced too, by the block that brings its paint.
        target.replaced.remove(there);
        BlockPos north = way.apply(pos.north());
        Turn turn = Turn.northTo(north.getX() - there.getX(), north.getZ() - there.getZ());
        faces.forEach(face -> put(painted, paint, key(pos, face), chunk, key(there, turn.face(face)), turn));
    }

    private void put(PaintedChunk painted, ChunkPaint paint, int key, LevelChunk chunk, int toKey, Turn turn) {
        if (paint.move(key, PaintStorage.get().orCreate(chunk), toKey, turn)) {
            PaintStorage.get().changed(painted.chunk);
            sync.touched(from, painted.chunk, key, true);
            PaintStorage.get().changed(chunk);
            sync.touched(to, chunk, toKey, true);
        }
    }

    private static int key(BlockPos pos, Face face) {
        return ChunkPaint.key(pos.getX() & 15, pos.getY(), pos.getZ() & 15, face.ordinal());
    }
}
