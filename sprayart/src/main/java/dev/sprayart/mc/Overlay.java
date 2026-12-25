package dev.sprayart.mc;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** The line above the hotbar. */
public final class Overlay {
    private Overlay() {
    }

    /** Shows a player a message there, in place of the last one. */
    public static void show(Player player, Component message) {
        //? if >=26.1 {
        /*player.sendOverlayMessage(message);
        *///?} else
        player.displayClientMessage(message, true);
    }
}
