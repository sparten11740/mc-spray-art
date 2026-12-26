package dev.sprayart.mc;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.world.item.Item;

/** All of the mod's items, in the order in which the creative inventory lists them. */
public final class Catalog {
    private Catalog() {
    }

    /** Once they are registered. */
    public static List<Item> items() {
        return Stream.concat(PaintItem.ALL.stream().map(PaintItem::item), Stream.of(MixingBench.item())).toList();
    }
}
