package dev.sprayart.platform.fabric;

import dev.sprayart.mc.BytesPayload;
import dev.sprayart.mc.Platform;
import dev.sprayart.server.Graffiti;
import dev.sprayart.server.PaintCommands;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
//? if >=1.21 {
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//?} else
/*import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;*/
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
//? if <1.21
/*import net.minecraft.network.FriendlyByteBuf;*/
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;

/** What the server's half needs of Fabric. */
final class FabricPlatform implements Platform {
    FabricPlatform() {
        ServerTickEvents.END_SERVER_TICK.register(server -> Graffiti.of(server).tick());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> Graffiti.of(server).stop());
        //? if >=26.1 {
        /*ServerChunkEvents.CHUNK_LOAD.register((level, chunk, made) ->
            Graffiti.of(level.getServer()).loaded(level, chunk));
        *///?} else
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> Graffiti.of(level.getServer()).loaded(level, chunk));
        CommandRegistrationCallback.EVENT.register((dispatcher, access, kind) -> PaintCommands.register(dispatcher));
        listen();
    }

    //? if >=1.21 {
    private static void listen() {
        //? if >=26.1 {
        /*PayloadTypeRegistry.clientboundPlay().register(BytesPayload.Paint.TYPE, BytesPayload.Paint.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BytesPayload.Tool.TYPE, BytesPayload.Tool.CODEC);
        *///?} else {
        PayloadTypeRegistry.playS2C().register(BytesPayload.Paint.TYPE, BytesPayload.Paint.CODEC);
        PayloadTypeRegistry.playC2S().register(BytesPayload.Tool.TYPE, BytesPayload.Tool.CODEC);
        //?}
        ServerPlayNetworking.registerGlobalReceiver(BytesPayload.Tool.TYPE, (payload, context) ->
            Graffiti.of(context.player().level().getServer()).heard(context.player(), payload.bytes()));
    }

    @Override
    public void sendPaint(ServerPlayer player, byte[] message) {
        if (ServerPlayNetworking.canSend(player, BytesPayload.Paint.TYPE)) {
            ServerPlayNetworking.send(player, new BytesPayload.Paint(message));
        }
    }
    //?} else {
    /*// Fabric calls this on the network's thread and takes the buffer back afterwards.
    private static void listen() {
        ServerPlayNetworking.registerGlobalReceiver(BytesPayload.TOOL, (server, player, handler, buffer, reply) -> {
            byte[] message = buffer.readByteArray(BytesPayload.MOST_TO_SERVER);
            server.execute(() -> Graffiti.of(server).heard(player, message));
        });
    }

    @Override
    public void sendPaint(ServerPlayer player, byte[] message) {
        if (ServerPlayNetworking.canSend(player, BytesPayload.PAINT)) {
            FriendlyByteBuf buffer = PacketByteBufs.create();
            ServerPlayNetworking.send(player, BytesPayload.PAINT, buffer.writeByteArray(message));
        }
    }
    *///?}

    @Override
    public boolean mayUse(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        return UseBlockCallback.EVENT.invoker().interact(player, player.level(), hand, hit) == InteractionResult.PASS;
    }
}
