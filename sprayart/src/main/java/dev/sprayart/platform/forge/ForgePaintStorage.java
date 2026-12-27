package dev.sprayart.platform.forge;

import dev.sprayart.mc.PaintStorage;
import dev.sprayart.paint.ChunkPaint;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Paint in a capability of Forge's. */
final class ForgePaintStorage extends PaintStorage {
    private static final Capability<Holder> HOLDER = CapabilityManager.get(new CapabilityToken<>() { });

    ForgePaintStorage(IEventBus modBus) {
        modBus.addListener((RegisterCapabilitiesEvent event) -> event.register(Holder.class));
        MinecraftForge.EVENT_BUS.addGenericListener(LevelChunk.class,
            (AttachCapabilitiesEvent<LevelChunk> event) -> event.addCapability(id(), new Holder()));
    }

    /** What every chunk gets, empty until it is painted. */
    private static final class Holder implements ICapabilitySerializable<CompoundTag> {
        private final LazyOptional<Holder> self = LazyOptional.of(() -> this);
        private ChunkPaint paint;

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
            return HOLDER.orEmpty(capability, self);
        }

        /** Never null, which Forge would fail to save. */
        @Override
        public CompoundTag serializeNBT() {
            return paint == null || paint.isEmpty() ? new CompoundTag() : save(paint);
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            paint = tag.isEmpty() ? null : load(tag);
        }
    }

    @Override
    protected String place() {
        return "ForgeCaps";
    }

    @Override
    public ChunkPaint existing(LevelChunk chunk) {
        Holder holder = chunk.getCapability(HOLDER).orElse(null);
        return holder == null ? null : holder.paint;
    }

    @Override
    public ChunkPaint orCreate(LevelChunk chunk) {
        Holder holder = chunk.getCapability(HOLDER).orElseThrow(IllegalStateException::new);
        if (holder.paint == null) {
            holder.paint = new ChunkPaint();
        }
        return holder.paint;
    }

    @Override
    protected void drop(LevelChunk chunk) {
        chunk.getCapability(HOLDER).ifPresent(holder -> holder.paint = null);
    }
}
