package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.PaintColor;
//? if >=1.21.4
/*import java.util.List;*/
import java.util.Locale;
//? if >=1.21.4
/*import net.minecraft.core.component.DataComponents;*/
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.4
/*import net.minecraft.world.item.component.CustomModelData;*/

/** The paint a can is set to, and those it was, to go back to. */
public final class CanPaint {
    private static final String KEY = SprayArt.MOD_ID + ":paint";
    private static final String BEFORE = SprayArt.MOD_ID + ":paint_before";
    /** What it was last set to of a kind, whose name follows. */
    private static final String LAST = SprayArt.MOD_ID + ":last_";
    /** What a tap swaps a new can to. */
    private static final Paint SECOND = new Paint(Finish.MATTE, PaintColor.BLACK);
    /** The layer of the picture that shows the color. */
    private static final int LABEL = 1;

    private CanPaint() {
    }

    public static Paint of(ItemStack can) {
        return read(can, KEY, first(Finish.MATTE));
    }

    /** The one before the one it is set to. */
    public static Paint before(ItemStack can) {
        return read(can, BEFORE, SECOND);
    }

    /** The last one of a kind. */
    public static Paint last(ItemStack can, Finish finish) {
        Paint now = of(can);
        return now.finish() == finish ? now : read(can, last(finish), first(finish));
    }

    /** What a new can has of each kind, plain red in it. */
    private static Paint first(Finish finish) {
        return new Paint(finish, switch (finish) {
            case MATTE -> PaintColor.RED;
            case GLITTER -> PaintColor.LIGHT_BLUE;
            case NEON -> PaintColor.PINK;
        });
    }

    private static String last(Finish finish) {
        return LAST + finish.name().toLowerCase(Locale.ROOT);
    }

    private static Paint read(ItemStack can, String key, Paint otherwise) {
        //? if >=1.21.5 {
        /*String id = ToolData.read(can).getStringOr(key, "");
        *///?} else
        String id = ToolData.read(can).getString(key);
        return Paint.of(id, otherwise);
    }

    public static void set(ItemStack can, Paint paint) {
        Paint before = of(can);
        if (paint.equals(before)) {
            return;
        }
        ToolData.change(can, data -> write(data, paint, before));
        // For the label, which the item's own files color from here on these versions.
        //? if >=1.21.4 {
        /*can.set(DataComponents.CUSTOM_MODEL_DATA,
            new CustomModelData(List.of(), List.of(), List.of(), List.of(paint.rgb())));
        *///?}
    }

    private static void write(CompoundTag data, Paint paint, Paint before) {
        data.putString(KEY, paint.id());
        data.putString(BEFORE, before.id());
        data.putString(last(before.finish()), before.id());
    }

    /** The color of a layer of the item's picture, which code gives it before 1.21.4. */
    public static int tint(ItemStack can, int layer) {
        return 0xFF000000 | (layer == LABEL ? of(can).rgb() : 0xFFFFFF);
    }
}
