package dev.sprayart.client;

import dev.sprayart.net.StainMessage;
import dev.sprayart.paint.Stain;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The paint on players as the server told of it. It wears off here as it does there. */
final class StainedPlayers {
    private static final Map<UUID, Stain> STAINS = new HashMap<>();

    private StainedPlayers() {
    }

    static void tell(StainMessage message) {
        if (message.stain().isGone()) {
            STAINS.remove(message.player());
        } else {
            STAINS.put(message.player(), message.stain());
        }
    }

    static void tick() {
        STAINS.replaceAll((player, stain) -> stain.worn());
        STAINS.values().removeIf(Stain::isGone);
    }

    static void clear() {
        STAINS.clear();
    }

    /** What is on a player, or null. */
    static Stain on(UUID player) {
        return STAINS.get(player);
    }
}
