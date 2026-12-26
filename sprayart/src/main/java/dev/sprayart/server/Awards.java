package dev.sprayart.server;

import dev.sprayart.mc.PaintItem;
import dev.sprayart.paint.Patch;
import dev.sprayart.paint.Spot;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiPredicate;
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
    /** What they did in this tick that has nothing to do with a canvas. */
    private final Set<Award> earned = EnumSet.noneOf(Award.class);
    /** Where they painted last in this tick, or null. */
    private BlockPos place;

    /** Each has a file of its name. */
    enum Award {
        FRESH_PAINT((done, player) -> !done.painted.isEmpty()),
        GOING_OVER((done, player) -> done.painted.stream().anyMatch(Patch::isOnOthers)),
        LOCAL_ARTIST((done, player) -> done.place != null && isInVillage((ServerLevel) player.level(), done.place)),
        CLEAN_SLATE((done, player) -> done.bared.stream().anyMatch(Patch::isOnOthers)),
        CAUGHT_RED_HANDED((done, player) -> false),
        GOTCHA((done, player) -> false);

        /** Whether what the player did to paint in this tick earns it. Others are earned by themselves. */
        private final BiPredicate<Awards, ServerPlayer> test;

        Award(BiPredicate<Awards, ServerPlayer> test) {
            this.test = test;
        }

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

    /** Whether to look for it still. */
    boolean isMissing(Award award) {
        return missing.contains(award);
    }

    void earn(Award award) {
        earned.add(award);
    }

    /** Ends a tick. */
    void give(ServerPlayer player) {
        if (painted.isEmpty() && bared.isEmpty() && earned.isEmpty()) {
            return;
        }
        for (Award award : Set.copyOf(missing)) {
            if (earned.contains(award) || award.test.test(this, player)) {
                missing.remove(award);
                give(player, award);
            }
        }
        painted.clear();
        bared.clear();
        earned.clear();
        place = null;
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
