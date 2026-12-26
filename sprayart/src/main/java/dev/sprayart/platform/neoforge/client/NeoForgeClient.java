package dev.sprayart.platform.neoforge.client;

import dev.sprayart.client.PaintClient;
import dev.sprayart.client.SettingsScreen;
import dev.sprayart.mc.BytesPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
//? if >=26.1 {
/*import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
*///?} else
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
//? if >=1.21.11 {
/*import net.neoforged.neoforge.client.network.ClientPacketDistributor;
*///?} else {
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.PaintItem;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
//?}

/** What NeoForge sets up on a client alone. */
public final class NeoForgeClient {
    private NeoForgeClient() {
    }

    public static void init(IEventBus modBus, ModContainer mod) {
        IConfigScreenFactory settings = (container, from) -> new SettingsScreen(from);
        mod.registerExtensionPoint(IConfigScreenFactory.class, settings);
        PaintClient client = new PaintClient(NeoForgeClient::send);
        modBus.addListener((RegisterKeyMappingsEvent event) -> client.keys().forEach(event::register));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> client.beforeTick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> client.tick());
        //? if >=26.1 {
        /*NeoForge.EVENT_BUS.addListener((SubmitCustomGeometryEvent event) -> draw(client, event));
        *///?} else if >=1.21.11 {
        /*NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterEntities event) ->
            client.drawNow(event.getPoseStack(), event.getLevelRenderState().cameraRenderState.pos));
        *///?} else {
        modBus.addListener((RegisterColorHandlersEvent.Item event) ->
            event.register(CanPaint::tint, PaintItem.SPRAY_CAN.item()));
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(PaintClient::showUse));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> draw(client, event));
        //?}
    }

    /** To a server without the mod nothing is sent, as NeoForge would stop the game for it. */
    private static void send(byte[] message) {
        ClientPacketListener server = Minecraft.getInstance().getConnection();
        if (server == null || !server.hasChannel(BytesPayload.Tool.TYPE)) {
            return;
        }
        //? if >=1.21.11 {
        /*ClientPacketDistributor.sendToServer(new BytesPayload.Tool(message));
        *///?} else
        PacketDistributor.sendToServer(new BytesPayload.Tool(message));
    }

    //? if >=26.1 {
    /*private static void draw(PaintClient client, SubmitCustomGeometryEvent event) {
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        if (client.prepare(camera)) {
            event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), PaintClient.type(),
                (pose, out) -> client.draw(pose, out, camera));
        }
    }
    *///?} else if <1.21.11 {
    private static void draw(PaintClient client, RenderLevelStageEvent event) {
        // Right after the solid blocks, the game has yet to turn the view to the camera.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            client.drawNow(event.getPoseStack(), event.getCamera().getPosition());
        }
    }
    //?}
}
