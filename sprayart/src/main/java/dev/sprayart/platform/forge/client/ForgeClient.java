package dev.sprayart.platform.forge.client;

import dev.sprayart.client.PaintClient;
import dev.sprayart.client.SettingsScreen;
import dev.sprayart.client.StainLook;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.PaintItem;
import dev.sprayart.platform.forge.ForgePlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** What Forge sets up on a client alone. */
public final class ForgeClient {
    private ForgeClient() {
    }

    private static void send(byte[] message) {
        ClientPacketListener server = Minecraft.getInstance().getConnection();
        if (server != null) {
            ForgePlatform.sendTool(server.getConnection(), message);
        }
    }

    public static void init(IEventBus modBus) {
        PaintClient client = new PaintClient(ForgeClient::send);
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenFactory.class,
            () -> new ConfigScreenFactory((game, from) -> new SettingsScreen(from)));
        modBus.addListener((RegisterKeyMappingsEvent event) -> client.keys().forEach(event::register));
        modBus.addListener((RegisterColorHandlersEvent.Item event) ->
            event.register(CanPaint::tint, PaintItem.SPRAY_CAN.item()));
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(PaintClient::showUse));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> tick(client, event));
        MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> draw(client, event));
        MinecraftForge.EVENT_BUS.addListener((RenderGuiEvent.Pre event) -> StainLook.drawView(event.getGuiGraphics()));
    }

    private static void tick(PaintClient client, TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            client.beforeTick();
        } else {
            client.tick();
        }
    }

    private static void draw(PaintClient client, RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            client.drawNow(event.getPoseStack(), event.getCamera().getPosition());
        }
    }
}
