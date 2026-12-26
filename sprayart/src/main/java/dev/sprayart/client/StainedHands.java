package dev.sprayart.client;

import dev.sprayart.net.HandsMessage;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Hands;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The paint on players' hands as the server told of it last. */
final class StainedHands {
    /** As bright as neon is on hands, of the 0xF0 that there is from blocks. */
    private static final int FAINT = 0x80;
    private static final Map<UUID, List<Coat>> HANDS = new HashMap<>();

    private StainedHands() {
    }

    static void tell(HandsMessage message) {
        if (message.looks().isEmpty()) {
            HANDS.remove(message.player());
        } else {
            HANDS.put(message.player(), message.looks().stream().map(StainedHands::coat).toList());
        }
    }

    private static Coat coat(Hands.Look look) {
        return new Coat(StainLook.hands(look.step()), look.paint(), look.paint().finish() == Finish.NEON ? FAINT : 0);
    }

    static void clear() {
        HANDS.clear();
    }

    static List<Coat> coats(UUID player) {
        return HANDS.getOrDefault(player, List.of());
    }
}
