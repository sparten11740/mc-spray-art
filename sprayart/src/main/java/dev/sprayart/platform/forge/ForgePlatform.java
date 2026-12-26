package dev.sprayart.platform.forge;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.BytesPayload;
import dev.sprayart.mc.ClientLink;
import dev.sprayart.mc.Platform;
import dev.sprayart.server.Graffiti;
import dev.sprayart.server.PaintCommands;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** What the server's half needs of Forge, and its one channel. */
public final class ForgePlatform implements Platform {
    /** Changes with the messages. A client and a server of different ones don't talk, and either may lack the mod. */
    private static final String PROTOCOL = "4";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(SprayArt.MOD_ID, "main"), () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL),
        NetworkRegistry.acceptMissingOr(PROTOCOL));

    /** From the server. */
    private record Paint(byte[] bytes) {
    }

    /** From a client. */
    private record Tool(byte[] bytes) {
    }

    ForgePlatform() {
        CHANNEL.messageBuilder(Paint.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((message, buffer) -> buffer.writeByteArray(message.bytes))
            .decoder(buffer -> new Paint(buffer.readByteArray(BytesPayload.MOST_TO_CLIENT)))
            .consumerMainThread((message, context) -> ClientLink.received(message.bytes)).add();
        CHANNEL.messageBuilder(Tool.class, 1, NetworkDirection.PLAY_TO_SERVER)
            .encoder((message, buffer) -> buffer.writeByteArray(message.bytes))
            .decoder(buffer -> new Tool(buffer.readByteArray(BytesPayload.MOST_TO_SERVER)))
            .consumerMainThread((message, context) -> heard(context.get().getSender(), message.bytes)).add();
        MinecraftForge.EVENT_BUS.addListener(ForgePlatform::tick);
        MinecraftForge.EVENT_BUS.addListener(ForgePlatform::stopping);
        MinecraftForge.EVENT_BUS.addListener(ForgePlatform::loaded);
        MinecraftForge.EVENT_BUS.addListener(ForgePlatform::commands);
    }

    private static void heard(ServerPlayer player, byte[] message) {
        if (player != null) {
            Graffiti.of(player.server).heard(player, message);
        }
    }

    private static void commands(RegisterCommandsEvent event) {
        PaintCommands.register(event.getDispatcher());
    }

    private static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Graffiti.of(event.getServer()).tick();
        }
    }

    private static void stopping(ServerStoppingEvent event) {
        Graffiti.of(event.getServer()).stop();
    }

    private static void loaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            Graffiti.of(level.getServer()).loaded(level, chunk);
        }
    }

    /** From this client to the server, if that has the mod. */
    public static void sendTool(Connection server, byte[] message) {
        if (CHANNEL.isRemotePresent(server)) {
            CHANNEL.sendToServer(new Tool(message));
        }
    }

    @Override
    public void sendPaint(ServerPlayer player, byte[] message) {
        if (CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Paint(message));
        }
    }

    @Override
    public boolean mayUse(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        PlayerInteractEvent.RightClickBlock asked = ForgeHooks.onRightClickBlock(player, hand, hit.getBlockPos(), hit);
        return !asked.isCanceled() && asked.getUseItem() != Event.Result.DENY;
    }
}
