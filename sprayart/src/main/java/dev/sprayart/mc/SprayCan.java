package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import dev.sprayart.paint.Spot;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
//? if >=1.21.4 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}

/** The spray can's item. */
public final class SprayCan {
    public static final String PATH = "spray_can";
    private static Item item;

    private SprayCan() {
    }

    public static ResourceLocation id() {
        //? if <1.21 {
        /*return new ResourceLocation(SprayArt.MOD_ID, PATH);
        *///?} else
        return ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, PATH);
    }

    /** Creates the item, once, when the loader registers it. */
    public static Item create() {
        Item.Properties properties = new Item.Properties().stacksTo(1);
        //? if >=1.21.4
        /*properties.setId(ResourceKey.create(Registries.ITEM, id()));*/
        item = new SprayTool(properties, Spot.Tool.CAN);
        return item;
    }

    public static Item item() {
        return Objects.requireNonNull(item, PATH);
    }
}
