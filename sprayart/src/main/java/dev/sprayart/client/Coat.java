package dev.sprayart.client;

import dev.sprayart.paint.Paint;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import net.minecraft.resources.ResourceLocation;

/**
 * Paint in one color on a player, laid over the skin.
 *
 * @param picture where it is, in white
 * @param glow the least light from blocks that it is seen in, as the game packs it, up to 0xF0
 */
record Coat(ResourceLocation picture, Paint paint, int glow) {
    /** All that puts paint on a player, from the lowest coat to the highest. */
    private static final List<Function<UUID, List<Coat>>> SOURCES =
        List.of(StainedHands::coats, StainedPlayers::coats);
    private static final int FROM_BLOCKS = 0xFFFF;

    /** Hands out each coat on a player with its place from the lowest, as each lies over the ones before. */
    static void each(UUID player, ObjIntConsumer<Coat> draw) {
        int place = 0;
        for (Function<UUID, List<Coat>> source : SOURCES) {
            for (Coat coat : source.apply(player)) {
                draw.accept(coat, place++);
            }
        }
    }

    /** The light to draw it in where the player stands in some. */
    int light(int around) {
        return around & ~FROM_BLOCKS | Math.max(around & FROM_BLOCKS, glow);
    }

    int argb() {
        return 0xFF000000 | paint.rgb();
    }
}
