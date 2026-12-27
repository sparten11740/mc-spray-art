package dev.sprayart.mc;

import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * Paint of a world that another loader saved, as when it moves from Forge 1.20.1 to NeoForge. Every loader keeps the
 * same record in a chunk, but each in a place of its own, and drops what it finds in another's at the next save.
 */
public final class OtherLoaders {
    /** Where each of them keeps what mods save with a chunk. */
    public static final List<String> PLACES = List.of("neoforge:attachments", "fabric:attachments", "ForgeCaps");

    private OtherLoaders() {
    }

    /** Puts the paint where this loader is about to look for it. Paint that is there already stays. */
    public static void adopt(CompoundTag chunk) {
        String own = PaintStorage.get().place();
        if (record(chunk, own) != null) {
            return;
        }
        for (String place : PLACES) {
            CompoundTag record = record(chunk, place);
            if (record != null) {
                CompoundTag records = chunk.get(own) instanceof CompoundTag known ? known : new CompoundTag();
                records.put(PaintStorage.id().toString(), record);
                chunk.put(own, records);
                return;
            }
        }
    }

    /** The paint kept in a place, or null where there is none. Forge saves an empty record with every chunk. */
    private static CompoundTag record(CompoundTag chunk, String place) {
        if (chunk.get(place) instanceof CompoundTag records
            && records.get(PaintStorage.id().toString()) instanceof CompoundTag record) {
            return record.isEmpty() ? null : record;
        }
        return null;
    }
}
