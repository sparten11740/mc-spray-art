package dev.sprayart.server;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Who came into a level. Their client has dropped all it knew of the one before by itself, and of those in it. */
final class Arrivals {
    /** Where each player was a tick ago. */
    private final Map<UUID, ServerLevel> levels = new HashMap<>();

    /** Those since the last tick, also from outside the server. */
    List<ServerPlayer> tick(MinecraftServer server) {
        levels.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        return server.getPlayerList().getPlayers().stream()
            .filter(player -> levels.put(player.getUUID(), (ServerLevel) player.level()) != player.level()).toList();
    }
}
