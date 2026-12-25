package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import dev.sprayart.paint.PaintColor;
//? if >=1.21.4
/*import java.util.List;*/
//? if >=1.21
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
//? if >=1.21
import net.minecraft.world.item.component.CustomData;
//? if >=1.21.4
/*import net.minecraft.world.item.component.CustomModelData;*/

/** The color a can is set to. It is kept on the item, so everyone who sees the can knows it. */
public final class CanColor {
    /** What a new can sprays. */
    private static final PaintColor FIRST = PaintColor.RED;
    private static final String KEY = SprayArt.MOD_ID + ":color";
    /** The layer of the picture that shows the color. */
    private static final int LABEL = 1;

    private CanColor() {
    }

    public static PaintColor of(ItemStack can) {
        //? if >=1.21 {
        CompoundTag data = can.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        //?} else
        /*CompoundTag data = can.hasTag() ? can.getTag() : new CompoundTag();*/
        //? if >=1.21.5 {
        /*return PaintColor.of(data.getString(KEY).orElse(""), FIRST);
        *///?} else
        return PaintColor.of(data.getString(KEY), FIRST);
    }

    public static void set(ItemStack can, PaintColor color) {
        //? if >=1.21 {
        CustomData.update(DataComponents.CUSTOM_DATA, can, data -> data.putString(KEY, color.id()));
        //?} else
        /*can.getOrCreateTag().putString(KEY, color.id());*/
        // For the label, which the item's own files color from here on these versions.
        //? if >=1.21.4 {
        /*can.set(DataComponents.CUSTOM_MODEL_DATA,
            new CustomModelData(List.of(), List.of(), List.of(), List.of(color.rgb())));
        *///?}
    }

    /** The color of a layer of the item's picture, which code gives it before 1.21.4. */
    public static int tint(ItemStack can, int layer) {
        return 0xFF000000 | (layer == LABEL ? of(can).rgb() : 0xFFFFFF);
    }
}
