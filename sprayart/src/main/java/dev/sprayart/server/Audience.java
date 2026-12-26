package dev.sprayart.server;

import dev.sprayart.mc.Platform;
import dev.sprayart.net.ServerMessage;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Who was told what is on a player: all in the same level. */
final class Audience {
    /** For how long they are told nothing new, in ticks, while it changes. */
    private static final int REST = 2;
    /** How often it looks who came into the level, in ticks. */
    private static final int LOOK_EVERY = 20;
    private ServerLevel level;
    /** Who knows of it as it was last told. */
    private final Set<UUID> knowing = new HashSet<>();
    /** Who ever heard of it, and is told when it is gone, also in another level. */
    private final Set<UUID> heard = new HashSet<>();
    private long told;
    private long looked;

    /**
     * Tells what is on a player to those who don't know it.
     *
     * @param isNews whether it is another than what was told last
     * @return whether everyone is told anew
     */
    boolean tell(ServerPlayer player, boolean isNews, Supplier<ServerMessage> message) {
        ServerLevel now = (ServerLevel) player.level();
        int tick = now.getServer().getTickCount();
        boolean anew = now != level || isNews && tick - told >= REST;
        if (anew) {
            level = now;
            told = tick;
            knowing.clear();
        }
        if (anew || tick - looked >= LOOK_EVERY) {
            looked = tick;
            look(message.get().encode());
        }
        return anew;
    }

    /** A player came into a level, and knows nothing of those who are there. */
    void arrived(ServerPlayer viewer) {
        knowing.remove(viewer.getUUID());
    }

    private void look(byte[] message) {
        Set<UUID> there = new HashSet<>();
        for (ServerPlayer viewer : level.players()) {
            there.add(viewer.getUUID());
            if (knowing.add(viewer.getUUID())) {
                Platform.get().sendPaint(viewer, message);
            }
        }
        knowing.retainAll(there);
        heard.addAll(there);
    }

    /** Tells all who ever heard of it that nothing is on the player any more. */
    void end(MinecraftServer server, ServerMessage gone) {
        byte[] message = gone.encode();
        heard.stream().map(server.getPlayerList()::getPlayer).filter(Objects::nonNull)
            .forEach(viewer -> Platform.get().sendPaint(viewer, message));
        heard.clear();
        knowing.clear();
        level = null;
    }
}
