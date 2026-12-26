package dev.sprayart.server;

import dev.sprayart.mc.Platform;
import dev.sprayart.net.StainMessage;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Stain;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** The paint on players. All in the same level as one of them are told of it. */
final class Stains {
    /** For how long the viewers are told nothing new, in ticks, while the paint on a player changes. */
    private static final int REST = 2;
    /** How often it looks who came into the level, in ticks. */
    private static final int LOOK_EVERY = 20;
    private final Map<UUID, Stained> stained = new HashMap<>();

    /** A player with paint on them. */
    private static final class Stained {
        private Stain stain;
        /** As the clients have it by now. */
        private Stain told;
        private ServerLevel level;
        /** Who knows of it as it was last told. */
        private final Set<UUID> viewers = new HashSet<>();
        /** Who ever heard of it, and is told when it is gone, also in another level. */
        private final Set<UUID> heard = new HashSet<>();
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
        stained.entrySet().removeIf(each -> !tick(server, each.getKey(), each.getValue()));
    }

    /** Whether there is any left. One who left the server has none. */
    private static boolean tick(MinecraftServer server, UUID id, Stained on) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        boolean washed = player == null || player.isInWater() || player.isDeadOrDying();
        on.stain = washed ? on.stain.washed() : on.stain.worn();
        on.told = on.told.worn();
        if (on.stain.isGone()) {
            // Paint that water took at once was never seen.
            if (!on.told.isGone()) {
                on.heard.stream().map(server.getPlayerList()::getPlayer).filter(Objects::nonNull)
                    .forEach(viewer -> tell(viewer, id, on.stain));
            }
            return false;
        }
        ServerLevel level = (ServerLevel) player.level();
        if (level != on.level || on.ticks >= REST && on.stain.isNewsTo(on.told)) {
            // Everyone is told anew.
            on.level = level;
            on.told = on.stain;
            on.viewers.clear();
            on.ticks = 0;
        }
        if (on.ticks++ % LOOK_EVERY == 0) {
            look(id, on);
        }
        return true;
    }

    /** Tells those who don't know of it yet. Who comes back to the level has forgotten. */
    private static void look(UUID id, Stained on) {
        Set<UUID> there = new HashSet<>();
        for (ServerPlayer viewer : on.level.players()) {
            there.add(viewer.getUUID());
            if (on.viewers.add(viewer.getUUID())) {
                tell(viewer, id, on.told);
            }
        }
        on.viewers.retainAll(there);
        on.heard.addAll(there);
    }

    private static void tell(ServerPlayer viewer, UUID player, Stain stain) {
        Platform.get().sendPaint(viewer, new StainMessage(player, stain).encode());
    }
}
