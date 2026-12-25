package dev.sprayart.server;

import dev.sprayart.paint.ChunkPaint;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** A loaded chunk that has paint, or had some since it was loaded. */
final class PaintedChunk {
    final ServerLevel level;
    final LevelChunk chunk;
    final int x;
    final int z;
    /** Who was told of its paint. */
    final Set<ServerPlayer> viewers = new HashSet<>();
    /** The canvases to tell them of. */
    final Set<Integer> changed = new LinkedHashSet<>();
    /** The blocks that were set this tick, each as it was before. */
    final Map<BlockPos, BlockState> replaced = new HashMap<>();
    /** Whether canvases may be open. */
    boolean touched;

    PaintedChunk(ServerLevel level, LevelChunk chunk) {
        this.level = level;
        this.chunk = chunk;
        x = chunk.getPos().getMinBlockX() >> 4;
        z = chunk.getPos().getMinBlockZ() >> 4;
    }

    boolean isLoaded() {
        return level.getChunkSource().getChunkNow(x, z) == chunk;
    }

    /** Where a canvas's block is. */
    BlockPos pos(int key) {
        return new BlockPos((x << 4) + ChunkPaint.x(key), ChunkPaint.y(key), (z << 4) + ChunkPaint.z(key));
    }
}
