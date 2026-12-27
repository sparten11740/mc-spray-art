package dev.sprayart.mc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.sprayart.SprayArt;
import dev.sprayart.paint.ChunkPaint;
import java.nio.ByteBuffer;
import java.util.Objects;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.LevelChunk;

/** Where a chunk's paint is kept, which each loader does its own way. It is saved, loaded and let go with its chunk. */
public abstract class PaintStorage {
    /** The name it is saved under. */
    public static final String PATH = "paint";
    /** The one key in what is saved, whose bytes ChunkPaint alone understands. */
    private static final String BYTES = "bytes";
    /**
     * The same record on every version, so a world keeps its paint as it moves to a newer one. A later loader asks for
     * the fields, an earlier one for the whole. It never fails, as the loader would drop what else it holds.
     */
    public static final MapCodec<ChunkPaint> FIELDS = Codec.BYTE_BUFFER.fieldOf(BYTES).orElse(ByteBuffer.allocate(0))
        .xmap(PaintStorage::read, paint -> ByteBuffer.wrap(paint.save()));
    public static final Codec<ChunkPaint> CODEC = FIELDS.codec();
    private static PaintStorage storage;

    /** The loader's storage, set once as the mod starts. */
    public static void use(PaintStorage loaders) {
        storage = loaders;
    }

    public static PaintStorage get() {
        return Objects.requireNonNull(storage, "storage");
    }

    public static ResourceLocation id() {
        //? if <1.21 {
        /*return new ResourceLocation(SprayArt.MOD_ID, PATH);
        *///?} else
        return ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, PATH);
    }

    private static ChunkPaint read(ByteBuffer buffer) {
        byte[] bytes = new byte[buffer.remaining()];
        buffer.duplicate().get(bytes);
        return load(bytes);
    }

    public static CompoundTag save(ChunkPaint paint) {
        CompoundTag tag = new CompoundTag();
        tag.putByteArray(BYTES, paint.save());
        return tag;
    }

    /** A tag of any version of the mod holds the bytes and nothing beside them. */
    public static ChunkPaint load(CompoundTag tag) {
        return load(tag.get(BYTES) instanceof ByteArrayTag bytes ? bytes.getAsByteArray() : new byte[0]);
    }

    private static ChunkPaint load(byte[] bytes) {
        ChunkPaint paint = bytes.length == 0 ? new ChunkPaint() : ChunkPaint.load(bytes);
        if (!paint.isReadable()) {
            SprayArt.LOG.warn("A chunk's paint is of a newer version or broken. It is kept, but can't be shown");
        }
        return paint;
    }

    /** Where the loader keeps what mods save with a chunk, one of those that OtherLoaders knows. */
    protected abstract String place();

    /** The chunk's paint, or null where it has none. */
    public abstract ChunkPaint existing(LevelChunk chunk);

    /** The chunk's paint, made where it had none. */
    public abstract ChunkPaint orCreate(LevelChunk chunk);

    /** Takes the chunk's record away. */
    protected abstract void drop(LevelChunk chunk);

    /** Has the chunk saved, and drops a record left empty. Call it after every change, as no loader notices one. */
    public final void changed(LevelChunk chunk) {
        ChunkPaint paint = existing(chunk);
        if (paint != null && paint.isEmpty()) {
            drop(chunk);
        }
        //? if >=1.21.4 {
        /*chunk.markUnsaved();
        *///?} else
        chunk.setUnsaved(true);
    }
}
