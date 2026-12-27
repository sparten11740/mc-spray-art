package dev.sprayart.platform.neoforge;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.paint.ChunkPaint;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Paint in NeoForge's data attachments. */
final class NeoForgePaintStorage extends PaintStorage {
    private final Supplier<AttachmentType<ChunkPaint>> type;

    NeoForgePaintStorage(IEventBus modBus) {
        DeferredRegister<AttachmentType<?>> types =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, SprayArt.MOD_ID);
        type = types.register(PATH, NeoForgePaintStorage::create);
        types.register(modBus);
    }

    private static AttachmentType<ChunkPaint> create() {
        return AttachmentType.builder(ChunkPaint::new)
            //? if >=1.21.11 {
            /*.serialize(FIELDS, Predicate.not(ChunkPaint::isEmpty)).build();
            *///?} else
            .serialize(CODEC, Predicate.not(ChunkPaint::isEmpty)).build();
    }

    @Override
    protected String place() {
        return AttachmentHolder.ATTACHMENTS_NBT_KEY;
    }

    @Override
    public ChunkPaint existing(LevelChunk chunk) {
        return chunk.getExistingDataOrNull(type.get());
    }

    @Override
    public ChunkPaint orCreate(LevelChunk chunk) {
        return chunk.getData(type.get());
    }

    @Override
    protected void drop(LevelChunk chunk) {
        chunk.removeData(type.get());
    }
}
