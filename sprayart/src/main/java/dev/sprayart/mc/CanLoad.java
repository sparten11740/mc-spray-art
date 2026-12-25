package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Paint;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The paint in a can. In Creative it neither needs any nor uses it up. */
public final class CanLoad {
    private static final String KEY = SprayArt.MOD_ID + ":load";

    private CanLoad() {
    }

    public static Load of(ItemStack can) {
        //? if >=1.21.5 {
        /*return Load.of(ToolData.read(can).getIntArray(KEY).orElseGet(() -> new int[0]));
        *///?} else
        return Load.of(ToolData.read(can).getIntArray(KEY));
    }

    private static void set(ItemStack can, Load load) {
        ToolData.change(can, data -> data.putIntArray(KEY, load.saved()));
    }

    /** Whether a player's can sprays the paint it is set to. */
    public static boolean hasPaint(Player player, ItemStack can) {
        return hasPaint(player, can, CanPaint.of(can));
    }

    public static boolean hasPaint(Player player, ItemStack can, Paint paint) {
        return player.getAbilities().instabuild || of(can).left(paint) > 0;
    }

    /** Uses up a puff of the paint a player's can is set to. Whether there was one. */
    static boolean use(Player player, ItemStack can) {
        if (!hasPaint(player, can)) {
            return false;
        }
        if (!player.getAbilities().instabuild) {
            set(can, of(can).used(CanPaint.of(can)));
        }
        return true;
    }

    /** Puts a dye's worth of a paint in, and sets a can to it that has run out. Whether there was room. */
    static boolean fill(ItemStack can, Paint paint) {
        Optional<Load> filled = of(can).filled(paint);
        filled.ifPresent(load -> {
            set(can, load);
            if (load.left(CanPaint.of(can)) == 0) {
                CanPaint.set(can, paint);
            }
        });
        return filled.isPresent();
    }
}
