package dev.sprayart.server;

import dev.sprayart.mc.Platform;
import dev.sprayart.net.StainMessage;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Stain;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** The paint on players. All in the same level as one of them are told of it. */
final class Stains {
    /** How often it looks who came into the level, in ticks. */
    private static final int LOOK_EVERY = 20;
    private final Map<UUID, Stained> stained = new HashMap<>();

    /** A player with paint on them. */
    private static final class Stained {
        private Stain stain;
        /** As the clients have it by now. */
        private Stain told;
        private ServerLevel level;
        private final Set<UUID> viewers = new HashSet<>();
        private int ticks;

        Stained(Paint paint) {
            stain = Stain.none(paint);
            told = stain;
        }
    }

    /** One player sprays another for a tick. The other's view is only colored where they may be harmed. */
    void spray(ServerPlayer from, ServerPlayer to, Paint paint) {
        Stained on = stained.computeIfAbsent(to.getUUID(), id -> new Stained(paint));
        on.stain = on.stain.sprayed(paint, Harm.isAllowed(from, to));
    }

    /** Water takes it all off. */
    void wash(ServerPlayer player) {
        Stained on = stained.get(player.getUUID());
        if (on != null) {
            on.stain = on.stain.washed();
        }
    }

    /** The paint on a player, or null. */
    Stain on(ServerPlayer player) {
        Stained on = stained.get(player.getUUID());
        return on == null ? null : on.stain;
    }

    void tick(MinecraftServer server) {
        stained.entrySet().removeIf(each -> !tick(server.getPlayerList().getPlayer(each.getKey()), each.getValue()));
    }

    /** Whether there is any left. One who left the server has none. */
    private static boolean tick(ServerPlayer player, Stained on) {
        if (player == null) {
            return false;
        }
        on.stain = player.isInWater() || player.isDeadOrDying() ? on.stain.washed() : on.stain.worn();
        on.told = on.told.worn();
        ServerLevel level = (ServerLevel) player.level();
        if (level != on.level || on.stain.isNewsTo(on.told)) {
            // Everyone is told anew.
            on.level = level;
            on.told = on.stain;
            on.viewers.clear();
            on.ticks = 0;
        }
        if (on.ticks++ % LOOK_EVERY == 0) {
            byte[] message = new StainMessage(player.getUUID(), on.told).encode();
            level.players().stream().filter(viewer -> on.viewers.add(viewer.getUUID()))
                .forEach(viewer -> Platform.get().sendPaint(viewer, message));
        }
        return !on.stain.isGone();
    }
}
