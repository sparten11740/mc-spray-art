package dev.sprayart.platform.fabric;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Platform;
import dev.sprayart.mc.PaintItem;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** Fabric registers the items immediately. */
public final class FabricEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        SprayArt.init("Fabric");
        PaintStorage.use(new FabricPaintStorage());
        Platform.use(new FabricPlatform());
        PaintItem.ALL.forEach(item -> Registry.register(BuiltInRegistries.ITEM, item.id(), item.create()));
    }
}
