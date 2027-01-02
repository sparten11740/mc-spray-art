package dev.sprayart.platform.neoforge;

import dev.sprayart.SprayArt;
import dev.sprayart.compat.Compat;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Platform;
import dev.sprayart.platform.forgelike.ForgeRegistration;
import dev.sprayart.platform.neoforge.client.NeoForgeClient;
import java.util.Optional;
import java.util.function.Function;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;

/** NeoForge supplies the mod bus, the distribution and the mod's container to the constructor. */
@Mod(SprayArt.MOD_ID)
public final class NeoForgeEntrypoint {
    public NeoForgeEntrypoint(IEventBus modBus, Dist dist, ModContainer mod) {
        ForgeRegistration.init("NeoForge", modBus);
        PaintStorage.use(new NeoForgePaintStorage(modBus));
        Platform.use(new NeoForgePlatform(modBus));
        Function<String, Optional<String>> versions = id -> ModList.get().getModContainerById(id)
            .map(other -> other.getModInfo().getVersion().toString());
        Compat.init(versions);
        if (dist.isClient()) {
            ForgeRegistration.list(modBus);
            NeoForgeClient.init(modBus, mod);
            Compat.initClient(versions);
        }
    }
}
