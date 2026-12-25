package dev.sprayart.platform.forgelike;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.LoadCanRecipe;
import dev.sprayart.mc.PaintItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
//? if neoforge {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
//?} else {
/*import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
*///?}

/** Both Forge loaders defer the items until the registry event. */
public final class ForgeRegistration {
    private ForgeRegistration() {
    }

    public static void init(String loader, IEventBus bus) {
        SprayArt.init(loader);
        DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, SprayArt.MOD_ID);
        PaintItem.ALL.forEach(item -> items.register(item.path(), item::create));
        items.register(bus);
        DeferredRegister<RecipeSerializer<?>> recipes =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, SprayArt.MOD_ID);
        recipes.register(LoadCanRecipe.PATH, () -> LoadCanRecipe.SERIALIZER);
        recipes.register(bus);
    }

    /** Lists the items in the creative inventory. Called on a client only. */
    public static void list(IEventBus bus) {
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                PaintItem.ALL.forEach(item -> event.accept(item.item()));
            }
        });
    }
}
