package dev.sprayart.platform.forgelike;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.SprayCan;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
//? if neoforge {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
//?} else {
/*import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
*///?}

/** Both Forge loaders defer the item until the registry event. */
public final class ForgeRegistration {
    private ForgeRegistration() {
    }

    public static void init(String loader, IEventBus bus) {
        SprayArt.init(loader);
        DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, SprayArt.MOD_ID);
        items.register(SprayCan.PATH, SprayCan::create);
        items.register(bus);
    }

    /** Lists the can in the creative inventory. Called on a client only. */
    public static void list(IEventBus bus) {
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(SprayCan.item());
            }
        });
    }
}
