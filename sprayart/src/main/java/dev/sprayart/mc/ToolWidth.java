package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** How wide a tool is set to: fine, as it is by itself, or wide. */
public final class ToolWidth {
    /** Each step in percent of the tool's own width. */
    private static final List<Integer> PERCENT = List.of(40, 100, 200);
    public static final int STEPS = PERCENT.size();
    /** The step of a new tool. */
    private static final int MIDDLE = 1;
    private static final String KEY = SprayArt.MOD_ID + ":width";

    private ToolWidth() {
    }

    public static int of(ItemStack tool) {
        CompoundTag data = ToolData.read(tool);
        if (!data.contains(KEY)) {
            return MIDDLE;
        }
        //? if >=1.21.5 {
        /*int step = data.getIntOr(KEY, MIDDLE);
        *///?} else
        int step = data.getInt(KEY);
        return within(step);
    }

    public static void set(ItemStack tool, int step) {
        ToolData.change(tool, data -> data.putInt(KEY, within(step)));
    }

    /** The nearest step there is. */
    public static int within(int step) {
        return Math.max(0, Math.min(STEPS - 1, step));
    }

    /** A length at a step, given what it is at the tool's own width. */
    public static int scale(int length, int step) {
        return Math.max(1, length * PERCENT.get(step) / 100);
    }
}
