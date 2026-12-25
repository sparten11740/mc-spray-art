package dev.sprayart.platform.neoforge;

import dev.sprayart.SprayArt;
import dev.sprayart.compat.Compat;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Platform;
import dev.sprayart.platform.forgelike.ForgeRegistration;
import dev.sprayart.platform.neoforge.client.NeoForgeClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;

/** NeoForge supplies the mod bus and distribution to the constructor. */
@Mod(SprayArt.MOD_ID)
public final class NeoForgeEntrypoint {
    public NeoForgeEntrypoint(IEventBus modBus, Dist dist) {
        ForgeRegistration.init("NeoForge", modBus);
        PaintStorage.use(new NeoForgePaintStorage(modBus));
        Platform.use(new NeoForgePlatform(modBus));
        if (dist.isClient()) {
            ForgeRegistration.list(modBus);
            NeoForgeClient.init(modBus);
            Compat.initClient(id -> ModList.get().getModContainerById(id)
                .map(mod -> mod.getModInfo().getVersion().toString()));
        }
    }
}
