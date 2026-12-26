package dev.sprayart.platform.fabric;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Platform;
import dev.sprayart.mc.LoadCanRecipe;
import dev.sprayart.mc.MixingBench;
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
        Registry.register(BuiltInRegistries.BLOCK, PaintItem.id(MixingBench.PATH), MixingBench.create());
        Registry.register(BuiltInRegistries.ITEM, PaintItem.id(MixingBench.PATH), MixingBench.createItem());
        PaintItem.ALL.forEach(item -> Registry.register(BuiltInRegistries.ITEM, item.id(), item.create()));
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, PaintItem.id(LoadCanRecipe.PATH),
            LoadCanRecipe.SERIALIZER);
    }
}
