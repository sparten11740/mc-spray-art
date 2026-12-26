package dev.sprayart.server;

import dev.sprayart.net.StainMessage;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Stain;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** The paint on players. All in the same level as one of them are told of it. */
final class Stains {
    private final Map<UUID, Stained> stained = new HashMap<>();

    /** A player with paint on them. */
    private static final class Stained {
        private Stain stain;
        /** As the clients have it by now. */
        private Stain told;
        private final Audience audience = new Audience();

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

    void arrived(ServerPlayer viewer) {
        stained.values().forEach(on -> on.audience.arrived(viewer));
    }

    void tick(MinecraftServer server) {
        stained.entrySet().removeIf(each -> !tick(server, each.getKey(), each.getValue()));
    }

    /** Whether there is any left. One who left the server has none. */
    private static boolean tick(MinecraftServer server, UUID id, Stained on) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        boolean washed = player == null || player.isInWater() || player.isDeadOrDying();
        on.stain = washed ? on.stain.washed() : on.stain.worn();
        on.told = on.told.worn();
        if (!on.stain.isGone()) {
            if (on.audience.tell(player, on.stain.isNewsTo(on.told), () -> new StainMessage(id, on.stain))) {
                on.told = on.stain;
            }
            return true;
        }
        // Also where all that were told of it by now would have it worn off, as one who came later was told of more.
        on.audience.end(server, new StainMessage(id, on.stain));
        return false;
    }
}
