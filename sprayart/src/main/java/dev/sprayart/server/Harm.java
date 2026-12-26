package dev.sprayart.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Whether a player may do something bad to another. */
final class Harm {
    private Harm() {
    }

    /** By the rules of the world and of their teams, as the game asks. One in Creative can't be harmed. */
    static boolean isAllowed(ServerPlayer from, Player to) {
        return !to.getAbilities().invulnerable && !to.isInvulnerable() && to.canHarmPlayer(from);
    }
}
