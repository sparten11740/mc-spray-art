package dev.sprayart.mc;

import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.PaintColor;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Fills a can with a color that its player mixed, for the dyes that any color takes. In Creative it takes none. */
public final class Mixing {
    /** What it puts in, as much as three dyes give in a crafting grid. */
    public static final int PUFFS = 3 * Load.DYE;
    /** The tick in which each player was last heard to fill a can, as a forged client may fill many in one. */
    private static final Map<Player, Integer> HEARD = new WeakHashMap<>();

    /** What a mix takes one of. */
    public enum Part {
        RED(stack -> LoadCanRecipe.dye(stack) == PaintColor.RED),
        YELLOW(stack -> LoadCanRecipe.dye(stack) == PaintColor.YELLOW),
        BLUE(stack -> LoadCanRecipe.dye(stack) == PaintColor.BLUE),
        AMETHYST(stack -> LoadCanRecipe.finish(stack) == Finish.GLITTER),
        GLOW_INK(stack -> LoadCanRecipe.finish(stack) == Finish.NEON);

        private final Predicate<ItemStack> fits;

        Part(Predicate<ItemStack> fits) {
            this.fits = fits;
        }

        /** The first of a player's items that is one, or an empty stack. */
        private ItemStack of(Player player) {
            return IntStream.range(0, player.getInventory().getContainerSize())
                .mapToObj(player.getInventory()::getItem).filter(fits).findFirst().orElse(ItemStack.EMPTY);
        }

        public boolean isWith(Player player) {
            return !of(player).isEmpty();
        }
    }

    private Mixing() {
    }

    /** What a mix of a kind takes from a player. */
    public static List<Part> parts(Player player, Finish finish) {
        if (player.getAbilities().instabuild) {
            return List.of();
        }
        Stream<Part> own = switch (finish) {
            case MATTE -> Stream.of();
            case GLITTER -> Stream.of(Part.AMETHYST);
            case NEON -> Stream.of(Part.GLOW_INK);
        };
        return Stream.concat(Stream.of(Part.RED, Part.YELLOW, Part.BLUE), own).toList();
    }

    /** How much it puts into a player's can. In Creative a can sprays without any. */
    public static int puffs(Player player) {
        return player.getAbilities().instabuild ? 0 : PUFFS;
    }

    /** Fills a place of a can, for its price, and sets the can to that paint. Whether it did. */
    private static boolean fill(Player player, ItemStack can, int place, Paint paint) {
        List<ItemStack> price = parts(player, paint.finish()).stream().map(part -> part.of(player)).toList();
        if (price.stream().anyMatch(ItemStack::isEmpty) || !CanLoad.mix(can, place, paint, puffs(player))) {
            return false;
        }
        price.forEach(stack -> stack.shrink(1));
        CanPaint.set(can, paint);
        return true;
    }

    /** Fills the can in a player's hand, as their client asks, while they are at the bench that they used. */
    public static void ask(ServerPlayer player, int place, Paint paint) {
        ItemStack can = SprayTool.held(player).filter(SprayTool::isCan).orElse(null);
        if (can == null || !MixingBench.isInUse(player)) {
            return;
        }
        player.stopUsingItem();
        if (fill(player, can, place, paint) && !Objects.equals(HEARD.put(player, player.tickCount), player.tickCount)) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
        }
    }
}
