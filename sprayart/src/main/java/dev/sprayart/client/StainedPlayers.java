package dev.sprayart.client;

import dev.sprayart.net.StainMessage;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Stain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The paint on players as the server told of it. It wears off here as it does there. */
final class StainedPlayers {
    /** The most light there is from blocks. */
    private static final int BRIGHT = 0xF0;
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

    /** Neon glows on a player too. */
    static List<Coat> coats(UUID player) {
        Stain stain = STAINS.get(player);
        return stain == null ? List.of() : List.of(new Coat(StainLook.skin(stain), stain.paint(),
            stain.paint().finish() == Finish.NEON ? BRIGHT : 0));
    }

    /** What is on a player, or null. */
    static Stain on(UUID player) {
        return STAINS.get(player);
    }
}
