package dev.sprayart.gametest;

import dev.sprayart.mc.OtherLoaders;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Histories;
import dev.sprayart.paint.Spot;
import dev.sprayart.paint.Texel;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
//? if >=1.21
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
//? if >=1.21.4 {
/*import net.minecraft.world.level.chunk.storage.SerializableChunkData;
*///?} else
import net.minecraft.world.level.chunk.storage.ChunkSerializer;

/** Paint goes through the game's own saving and loading of a chunk, an edit made in place after a save too. */
final class StorageChecks {
    private static final UUID PAINTER = new UUID(5, 6);
    private static final int RED = 14;
    private static final int BLUE = 11;

    private StorageChecks() {
    }

    static void all(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        LevelChunk chunk = level.getChunkAt(at);
        PaintStorage storage = PaintStorage.get();
        wipe(storage, chunk);
        require(storage.existing(chunk) == null, "a chunk without paint has no record");
        int key = ChunkPaint.key(at.getX() & 15, at.getY(), at.getZ() & 15, 1);
        for (int color : new int[] {RED, BLUE}) {
            save(level, chunk);
            clearUnsaved(chunk);
            ChunkPaint paint = storage.orCreate(chunk);
            Spot spot = new Spot(128, 128, 60, color, Texel.FULL, color);
            new Histories<Integer>().record(PAINTER, key, patch -> paint.paint(key, spot, patch));
            storage.changed(chunk);
            require(chunk.isUnsaved(), "a painted chunk is due to be saved");
            CompoundTag saved = save(level, chunk);
            require(hasRecord(saved), "every version saves the same record, so worlds can move to a newer one");
            ChunkPaint read = storage.existing(load(level, chunk, saved));
            require(read != null && read != storage.existing(chunk), "paint is loaded with its chunk");
            require(Arrays.equals(read.look(key), storage.existing(chunk).look(key)), "paint loads as it was saved");
            require(Texel.paint(read.get(key).get(16, 16)) == color, "the last edit is saved");
            require(PAINTER.equals(read.get(key).painter(16, 16)), "the painter is saved");
            checkOtherLoaders(level, chunk, saved, key);
        }
        storage.existing(chunk).remove(key);
        storage.changed(chunk);
        require(storage.existing(chunk) == null, "an empty record goes");
    }

    /** A world keeps its paint as it moves to another loader, whose place for it this one never writes to. */
    private static void checkOtherLoaders(ServerLevel level, LevelChunk chunk, CompoundTag saved, int key) {
        byte[] look = PaintStorage.get().existing(chunk).look(key);
        for (String place : OtherLoaders.PLACES) {
            CompoundTag theirs = saved.copy();
            CompoundTag records = null;
            for (String known : OtherLoaders.PLACES) {
                records = theirs.get(known) instanceof CompoundTag found ? found : records;
                theirs.remove(known);
            }
            theirs.put(place, records);
            ChunkPaint read = PaintStorage.get().existing(load(level, chunk, theirs));
            require(read != null && Arrays.equals(read.look(key), look), "paint is read from " + place);
        }
    }

    /** A world is kept from run to run, and one that failed may have left paint. */
    private static void wipe(PaintStorage storage, LevelChunk chunk) {
        ChunkPaint paint = storage.orCreate(chunk);
        List.copyOf(paint.keys()).forEach(paint::remove);
        storage.changed(chunk);
    }

    private static void require(boolean holds, String what) {
        if (!holds) {
            throw new IllegalStateException("Expected that " + what);
        }
    }

    /** Whether the loader's part of a saved chunk holds our record: the bytes under their name and nothing else. */
    private static boolean hasRecord(CompoundTag chunk) {
        for (String loaders : OtherLoaders.PLACES) {
            if (chunk.get(loaders) instanceof CompoundTag records
                && records.get(PaintStorage.id().toString()) instanceof CompoundTag record) {
                return record.size() == 1 && record.get("bytes") instanceof ByteArrayTag;
            }
        }
        return false;
    }

    private static void clearUnsaved(LevelChunk chunk) {
        //? if >=1.21.4 {
        /*chunk.tryMarkSaved();
        *///?} else
        chunk.setUnsaved(false);
    }

    private static CompoundTag save(ServerLevel level, LevelChunk chunk) {
        //? if >=1.21.4 {
        /*return SerializableChunkData.copyOf(level, chunk).write();
        *///?} else
        return ChunkSerializer.write(level, chunk);
    }

    private static LevelChunk load(ServerLevel level, LevelChunk chunk, CompoundTag tag) {
        //? if >=1.21
        RegionStorageInfo info = new RegionStorageInfo("test", level.dimension(), "chunk");
        //? if >=1.21.4 {
        /*var read = SerializableChunkData.parse(level, level.palettedContainerFactory(), tag)
            .read(level, level.getPoiManager(), info, chunk.getPos());
        *///?} else if >=1.21 {
        var read = ChunkSerializer.read(level, level.getPoiManager(), info, chunk.getPos(), tag);
        //?} else
        /*var read = ChunkSerializer.read(level, level.getPoiManager(), chunk.getPos(), tag);*/
        return ((ImposterProtoChunk) read).getWrapped();
    }
}
