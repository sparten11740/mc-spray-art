package dev.sprayart.server;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Who came into a level. Their client has dropped all it knew of the one before by itself, and of those in it. */
final class Arrivals {
    /** Where each player was a tick ago. */
    private final Map<UUID, Stay> stays = new HashMap<>();

    /** One who joins anew while they are still there takes their own place within a tick, by another connection. */
    private record Stay(Level level, Object connection) {
    }

    /** Those since the last tick, also from outside the server. */
    List<ServerPlayer> tick(MinecraftServer server) {
        stays.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        return server.getPlayerList().getPlayers().stream().filter(this::isNew).toList();
    }

    private boolean isNew(ServerPlayer player) {
        Stay stay = new Stay(player.level(), player.connection);
        return !stay.equals(stays.put(player.getUUID(), stay));
    }
}
