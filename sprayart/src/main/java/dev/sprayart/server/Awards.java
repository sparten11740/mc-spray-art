package dev.sprayart.server;

import dev.sprayart.mc.PaintItem;
import dev.sprayart.paint.Patch;
import dev.sprayart.paint.Spot;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiPredicate;
//? if >=1.21 {
import net.minecraft.advancements.AdvancementHolder;
//?} else
/*import net.minecraft.advancements.Advancement;*/
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;

/**
 * The advancements that a player earns with paint. Those for paint on a wall are looked for in each stroke until they
 * have them, and no longer. Others are given where it happens. Data packs
 * may change or drop them, as with the game's own.
 */
final class Awards {
    /** What each advancement asks for by its file. Only this code can tell that it was done. */
    private static final String DONE = "done";
    /** One may spray for hours without letting go. Then some blocks are looked at once more. */
    private static final int MOST_KNOWN = 1000;
    /** Those the player lacked as they began to use a tool. */
    private final Set<Award> missing = EnumSet.noneOf(Award.class);
    /** What the player's stroke did in this tick to canvases that it painted, and to those that it left bare. */
    private final Set<Patch> painted = new HashSet<>();
    private final Set<Patch> bared = new HashSet<>();
    /** The blocks that they painted in their stroke, and whether one of this tick is in a village. */
    private final Set<BlockPos> known = new HashSet<>();
    private boolean inVillage;

    /** Those for paint on a wall. Each has a file of its name. */
    enum Award {
        FRESH_PAINT((done, player) -> !done.painted.isEmpty()),
        GOING_OVER((done, player) -> done.painted.stream().anyMatch(Patch::isOnOthers)),
        LOCAL_ARTIST((done, player) -> done.inVillage),
        CLEAN_SLATE((done, player) -> done.bared.stream().anyMatch(Patch::isOnOthers));

        /** Whether what the player did to paint in this tick earns it. */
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
    boolean note(boolean changed, ServerLevel level, BlockPos pos, Spot.Tool tool, Patch patch, boolean bare) {
        if (!changed || missing.isEmpty()) {
            return changed;
        }
        if (tool == Spot.Tool.CAN) {
            painted.add(patch);
            look(level, pos);
        } else if (bare) {
            bared.add(patch);
        }
        return true;
    }

    /** Looks at a block once in a stroke. */
    private void look(ServerLevel level, BlockPos pos) {
        if (known.size() == MOST_KNOWN) {
            known.clear();
        }
        if (known.add(pos) && missing.contains(Award.LOCAL_ARTIST)) {
            inVillage |= isInVillage(level, pos);
        }
    }

    /** The player begins to use a tool. Someone may have taken an advancement from them, or given it. */
    void begin(ServerPlayer player) {
        missing.clear();
        known.clear();
        for (Award award : Award.values()) {
            var file = file(player, award.file());
            if (file != null && !player.getAdvancements().getOrStartProgress(file).isDone()) {
                missing.add(award);
            }
        }
    }

    /** Ends a tick. */
    void give(ServerPlayer player) {
        if (painted.isEmpty() && bared.isEmpty()) {
            return;
        }
        for (Award award : Set.copyOf(missing)) {
            if (award.test.test(this, player)) {
                missing.remove(award);
                give(player, award.file());
            }
        }
        painted.clear();
        bared.clear();
        inVillage = false;
    }

    /** In one of its houses, or on its streets. */
    private static boolean isInVillage(ServerLevel level, BlockPos pos) {
        var village = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        //? if >=26.4 {
        /*return village != null;
        *///?} else
        return village.isValid();
    }

    /** Gives one by its file's name. Who has it keeps it, and hears nothing. */
    static void give(ServerPlayer player, String award) {
        var file = file(player, award);
        if (file != null) {
            player.getAdvancements().award(file, DONE);
        }
    }

    /** Null where a data pack dropped it. */
    //? if >=1.21 {
    private static AdvancementHolder file(ServerPlayer player, String award) {
        return player.level().getServer().getAdvancements().get(PaintItem.id(award));
    }
    //?} else {
    /*private static Advancement file(ServerPlayer player, String award) {
        return player.level().getServer().getAdvancements().getAdvancement(PaintItem.id(award));
    }
    *///?}
}
