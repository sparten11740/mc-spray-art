package dev.sprayart.platform.fabric;

import dev.sprayart.mc.PaintStorage;
import dev.sprayart.paint.ChunkPaint;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.level.chunk.LevelChunk;

/** Paint in Fabric API's chunk attachments. */
final class FabricPaintStorage extends PaintStorage {
    private static final AttachmentType<ChunkPaint> PAINT = AttachmentRegistry.createPersistent(id(), CODEC);

    @Override
    protected String place() {
        return AttachmentTarget.NBT_ATTACHMENT_KEY;
    }

    @Override
    public ChunkPaint existing(LevelChunk chunk) {
        return ((AttachmentTarget) chunk).getAttached(PAINT);
    }

    @Override
    public ChunkPaint orCreate(LevelChunk chunk) {
        ChunkPaint paint = existing(chunk);
        if (paint == null) {
            paint = new ChunkPaint();
            ((AttachmentTarget) chunk).setAttached(PAINT, paint);
        }
        return paint;
    }

    @Override
    protected void drop(LevelChunk chunk) {
        ((AttachmentTarget) chunk).removeAttached(PAINT);
    }
}
