package dev.sprayart.platform.neoforge;

import dev.sprayart.mc.BytesPayload;
import dev.sprayart.mc.ClientLink;
import dev.sprayart.mc.Platform;
import dev.sprayart.server.Graffiti;
import dev.sprayart.server.PaintCommands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.21.11
/*import net.minecraft.util.TriState;*/
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
//? if <1.21.11
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** What the server's half needs of NeoForge. */
final class NeoForgePlatform implements Platform {
    /** Changes with the messages. A client and a server of different ones don't talk. */
    private static final String PROTOCOL = "3";

    NeoForgePlatform(IEventBus modBus) {
        modBus.addListener(NeoForgePlatform::registerPayloads);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> Graffiti.of(event.getServer()).tick());
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> Graffiti.of(event.getServer()).stop());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> PaintCommands.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
                Graffiti.of(level.getServer()).loaded(level, chunk);
            }
        });
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(PROTOCOL).optional()
            .playToClient(BytesPayload.Paint.TYPE, BytesPayload.Paint.CODEC,
                (payload, context) -> ClientLink.received(payload.bytes()))
            .playToServer(BytesPayload.Tool.TYPE, BytesPayload.Tool.CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player) {
                    Graffiti.of(player.level().getServer()).heard(player, payload.bytes());
                }
            });
    }

    @Override
    public void sendPaint(ServerPlayer player, byte[] message) {
        if (player.connection.hasChannel(BytesPayload.Paint.TYPE)) {
            PacketDistributor.sendToPlayer(player, new BytesPayload.Paint(message));
        }
    }

    @Override
    public boolean mayUse(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        PlayerInteractEvent.RightClickBlock asked =
            CommonHooks.onRightClickBlock(player, hand, hit.getBlockPos(), hit);
        return !asked.isCanceled() && asked.getUseItem() != TriState.FALSE;
    }
}
