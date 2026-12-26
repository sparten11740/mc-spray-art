package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import dev.sprayart.paint.Spot;
import dev.sprayart.server.PaintFlow;
import dev.sprayart.server.Water;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
//? if >=1.21.4 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}

/** The mod's items, in the order in which the creative inventory lists them. */
public enum PaintItem {
    SPRAY_CAN(new SprayTool.Nozzle(Spot.Tool.CAN, 4.5, 18, 64, 5, 3), new PaintFlow(), new CanLoad()),
    ERASER(new SprayTool.Nozzle(Spot.Tool.ERASER, 4.5, 22, 22, 5, 5), Flow.NOTHING, Supply.NONE),
    PRESSURE_WASHER(new SprayTool.Nozzle(Spot.Tool.WATER, 8, 56, 112, 2, 1), new Water(), new Tank());

    public static final List<PaintItem> ALL = List.of(values());
    private final SprayTool.Nozzle nozzle;
    private final Flow flow;
    private final Supply supply;
    private Item item;

    PaintItem(SprayTool.Nozzle nozzle, Flow flow, Supply supply) {
        this.nozzle = nozzle;
        this.flow = flow;
        this.supply = supply;
    }

    /** Its name within the mod. */
    public String path() {
        return name().toLowerCase(Locale.ROOT);
    }

    public ResourceLocation id() {
        return id(path());
    }

    /** What a name within the mod is outside of it. */
    public static ResourceLocation id(String path) {
        //? if <1.21 {
        /*return new ResourceLocation(SprayArt.MOD_ID, path);
        *///?} else
        return ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, path);
    }

    /** Creates the item, once, when the loader registers it. */
    public Item create() {
        Item.Properties properties = new Item.Properties().stacksTo(1);
        //? if >=1.21.4
        /*properties.setId(ResourceKey.create(Registries.ITEM, id()));*/
        item = new SprayTool(properties, nozzle, flow, supply);
        return item;
    }

    public Item item() {
        return Objects.requireNonNull(item, this::path);
    }
}
