package dev.sprayart.platform.fabric.client;

import dev.sprayart.client.PaintClient;
import dev.sprayart.mc.BytesPayload;
import dev.sprayart.mc.ClientLink;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//? if >=26.1 {
/*import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
*///?} else
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//? if >=26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;
*///?} else if >=1.21.11 {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
*///?} else {
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.PaintItem;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
//?}
//? if <1.21 {
/*import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
*///?}

/** Has Fabric run the client's half. */
final class FabricClient {
    private FabricClient() {
    }

    static void init() {
        PaintClient client = new PaintClient(FabricClient::send);
        //? if >=26.1 {
        /*client.keys().forEach(KeyMappingHelper::registerKeyMapping);
        *///?} else
        client.keys().forEach(KeyBindingHelper::registerKeyBinding);
        ClientTickEvents.START_CLIENT_TICK.register(game -> client.beforeTick());
        ClientTickEvents.END_CLIENT_TICK.register(game -> client.tick());
        receive();
        //? if >=26.1 {
        /*LevelRenderEvents.COLLECT_SUBMITS.register(context -> draw(client, context.submitNodeCollector(),
            context.poseStack(), context.levelState().cameraRenderState.pos));
        *///?} else if >=1.21.11 {
        /*WorldRenderEvents.AFTER_ENTITIES.register(context ->
            client.drawNow(context.matrices(), context.worldState().cameraRenderState.pos));
        *///?} else {
        ColorProviderRegistry.ITEM.register(CanPaint::tint, PaintItem.SPRAY_CAN.item());
        PaintClient.showUse();
        WorldRenderEvents.AFTER_ENTITIES.register(context ->
            client.drawNow(context.matrixStack(), context.camera().getPosition()));
        //?}
    }

    //? if >=26.1 {
    /*private static void draw(PaintClient client, SubmitNodeCollector submits, PoseStack poses, Vec3 camera) {
        if (client.prepare(camera)) {
            submits.submitCustomGeometry(poses, PaintClient.type(), (pose, out) -> client.draw(pose, out, camera));
        }
    }
    *///?}

    //? if >=1.21 {
    private static void send(byte[] message) {
        if (ClientPlayNetworking.canSend(BytesPayload.Tool.TYPE)) {
            ClientPlayNetworking.send(new BytesPayload.Tool(message));
        }
    }

    private static void receive() {
        ClientPlayNetworking.registerGlobalReceiver(BytesPayload.Paint.TYPE,
            (payload, context) -> ClientLink.received(payload.bytes()));
    }
    //?} else {
    /*private static void send(byte[] message) {
        if (ClientPlayNetworking.canSend(BytesPayload.TOOL)) {
            FriendlyByteBuf buffer = PacketByteBufs.create();
            ClientPlayNetworking.send(BytesPayload.TOOL, buffer.writeByteArray(message));
        }
    }

    // Fabric calls this on the network's thread and takes the buffer back afterwards.
    private static void receive() {
        ClientPlayNetworking.registerGlobalReceiver(BytesPayload.PAINT, (game, connection, buffer, reply) -> {
            byte[] message = buffer.readByteArray(BytesPayload.MOST_TO_CLIENT);
            game.execute(() -> ClientLink.received(message));
        });
    }
    *///?}
}
