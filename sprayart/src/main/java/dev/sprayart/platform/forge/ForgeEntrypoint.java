package dev.sprayart.platform.forge;

import dev.sprayart.SprayArt;
import dev.sprayart.compat.Compat;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Platform;
import dev.sprayart.platform.forge.client.ForgeClient;
import dev.sprayart.platform.forgelike.ForgeRegistration;
import java.util.Optional;
import java.util.function.Function;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** The no-argument constructor also runs on NeoForge 47.1. */
@Mod(SprayArt.MOD_ID)
public final class ForgeEntrypoint {
    public ForgeEntrypoint() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ForgeRegistration.init("Forge", modBus);
        PaintStorage.use(new ForgePaintStorage(modBus));
        Platform.use(new ForgePlatform());
        Function<String, Optional<String>> versions = id -> ModList.get().getModContainerById(id)
            .map(mod -> mod.getModInfo().getVersion().toString());
        Compat.init(versions);
        if (FMLEnvironment.dist.isClient()) {
            ForgeRegistration.list(modBus);
            ForgeClient.init(modBus);
            Compat.initClient(versions);
        }
    }
}
