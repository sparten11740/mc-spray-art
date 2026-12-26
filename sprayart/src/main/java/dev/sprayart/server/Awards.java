package dev.sprayart.server;

import dev.sprayart.mc.PaintItem;
import dev.sprayart.paint.Patch;
import dev.sprayart.paint.Spot;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;

/**
 * The advancements that a player earns with paint. Each is looked for until they have it, and no longer. Data packs
 * may change or drop them, as with the game's own.
 */
final class Awards {
    /** What each advancement asks for by its file. Only this code can tell that it was done. */
    private static final String DONE = "done";
    private final Set<Award> missing = EnumSet.allOf(Award.class);
    /** What the player's stroke did in this tick to canvases that it painted, and to those that it left bare. */
    private final Set<Patch> painted = new HashSet<>();
    private final Set<Patch> bared = new HashSet<>();
    /** Where they painted last in this tick, or null. */
    private BlockPos place;

    /** Each has a file of its name. */
    private enum Award {
        FRESH_PAINT, GOING_OVER, LOCAL_ARTIST, CLEAN_SLATE;

        String file() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * The player's stroke went over a side of a block.
     *
     * @param changed whether that changed anything, which is handed back
     * @param patch all that the stroke did there
     * @param bare whether no paint is left there
     */
    boolean note(boolean changed, BlockPos pos, Spot.Tool tool, Patch patch, boolean bare) {
        if (!changed || missing.isEmpty()) {
            return changed;
        }
        if (tool == Spot.Tool.CAN) {
            place = pos;
            painted.add(patch);
        } else if (bare) {
            bared.add(patch);
        }
        return true;
    }

    /** Ends a tick. */
    void give(ServerPlayer player) {
        if (painted.isEmpty() && bared.isEmpty()) {
            return;
        }
        for (Award award : Set.copyOf(missing)) {
            if (isEarned(player, award)) {
                missing.remove(award);
                give(player, award);
            }
        }
        painted.clear();
        bared.clear();
    }

    private boolean isEarned(ServerPlayer player, Award award) {
        return switch (award) {
            case FRESH_PAINT -> !painted.isEmpty();
            case GOING_OVER -> painted.stream().anyMatch(Patch::isOnOthers);
            case LOCAL_ARTIST -> !painted.isEmpty() && isInVillage((ServerLevel) player.level(), place);
            case CLEAN_SLATE -> bared.stream().anyMatch(Patch::isOnOthers);
        };
    }

    /** In one of its houses, or on its streets. */
    private static boolean isInVillage(ServerLevel level, BlockPos pos) {
        var village = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        //? if >=26.4 {
        /*return village != null;
        *///?} else
        return village.isValid();
    }

    private static void give(ServerPlayer player, Award award) {
        var all = player.level().getServer().getAdvancements();
        //? if >=1.21 {
        var advancement = all.get(PaintItem.id(award.file()));
        //?} else
        /*var advancement = all.getAdvancement(PaintItem.id(award.file()));*/
        if (advancement != null) {
            player.getAdvancements().award(advancement, DONE);
        }
    }
}
