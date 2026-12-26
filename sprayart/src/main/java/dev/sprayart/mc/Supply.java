package dev.sprayart.mc;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What a tool uses up: a can its paint, and a washer its water. The tool itself is the same with any of them. */
interface Supply {
    /** For a tool that uses nothing up. */
    Supply NONE = new Supply() {
        @Override
        public boolean has(Player player, ItemStack tool) {
            return true;
        }

        @Override
        public boolean use(Player player, ItemStack tool) {
            return true;
        }

        @Override
        public float left(ItemStack tool) {
            return 0;
        }

        @Override
        public int color(ItemStack tool) {
            return 0;
        }

        @Override
        public Component missing() {
            return Component.empty();
        }
    };

    /** Whether some is left for a player, who always has some in Creative. */
    boolean has(Player player, ItemStack tool);

    /** Uses up a puff's worth. Whether there was one. */
    boolean use(Player player, ItemStack tool);

    /** How much is left of all that it holds, from 0 to 1, for the bar below the item. There is none at 0. */
    float left(ItemStack tool);

    /** The bar's color. */
    int color(ItemStack tool);

    /** Tells a player who has none left how to get more. */
    Component missing();

    /**
     * Fills the tool up from what its player looks at, as they press the key. Both sides ask it alike.
     *
     * @return whether there is something to fill it with, and so nothing comes out this time
     */
    default boolean refill(Player player, InteractionHand hand) {
        return false;
    }
}
