package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Paint;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The paint in a can, which is filled in a crafting grid. In Creative it neither needs any nor uses it up. */
public final class CanLoad implements Supply {
    private static final String KEY = SprayArt.MOD_ID + ":load";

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

    @Override
    public boolean has(Player player, ItemStack tool) {
        return hasPaint(player, tool);
    }

    @Override
    public boolean use(Player player, ItemStack can) {
        if (!hasPaint(player, can)) {
            return false;
        }
        if (!player.getAbilities().instabuild) {
            set(can, of(can).used(CanPaint.of(can)));
        }
        return true;
    }

    @Override
    public float left(ItemStack tool) {
        return (float) of(tool).left(CanPaint.of(tool)) / Load.MOST;
    }

    @Override
    public int color(ItemStack tool) {
        return CanPaint.of(tool).rgb();
    }

    @Override
    public Component missing() {
        return Component.translatable("message.sprayart.empty");
    }

    /** Has a paint take a place on the wheel, as is up to its player in Creative. */
    public static void place(ItemStack can, int place, Paint paint) {
        set(can, of(can).placed(place, paint));
    }

    /** Puts a mixed paint in, at a place of the wheel that its player chose. Whether there was room. */
    static boolean mix(ItemStack can, int place, Paint paint, int puffs) {
        Optional<Load> mixed = of(can).mixed(place, paint, puffs);
        mixed.ifPresent(load -> set(can, load));
        return mixed.isPresent();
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
