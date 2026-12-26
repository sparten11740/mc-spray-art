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
    private ServerLevel level;
    /** Who knows of it as it was last told, or did and left the level. */
    private final Set<UUID> knowing = new HashSet<>();
    /** Who ever heard of it, and is told when it is gone, also in another level. */
    private final Set<UUID> heard = new HashSet<>();
    private long told;
    /** Whether someone came into a level since they were told. */
    private boolean arrived;

    /**
     * Tells what is on a player to those who don't know it.
     *
     * @param isNews whether it is another than what was told last
     * @return whether everyone is told anew
     */
    boolean tell(ServerPlayer player, boolean isNews, Supplier<ServerMessage> message) {
        ServerLevel now = (ServerLevel) player.level();
        int tick = now.getServer().getTickCount();
        // One who came is not told what the others don't know yet, or nothing would set them right.
        boolean anew = now != level || isNews && (arrived || tick - told >= REST);
        if (anew) {
            level = now;
            told = tick;
            knowing.clear();
        }
        if (anew || arrived) {
            arrived = false;
            look(message.get().encode());
        }
        return anew;
    }

    /** A player came into a level, and knows nothing of those who are there. */
    void arrived(ServerPlayer viewer) {
        knowing.remove(viewer.getUUID());
        arrived = true;
    }

    /** Also at those who wait to come back to life, whom the level no longer counts. */
    private void look(byte[] message) {
        for (ServerPlayer viewer : level.getServer().getPlayerList().getPlayers()) {
            if (viewer.level() == level && knowing.add(viewer.getUUID())) {
                heard.add(viewer.getUUID());
                Platform.get().sendPaint(viewer, message);
            }
        }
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
