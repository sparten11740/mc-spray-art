package dev.sprayart.client;

import dev.sprayart.mc.SprayTool;
import dev.sprayart.paint.Spot;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What is seen and heard of those who spray nearby. Every client makes its own, as the game tells it who uses what, so
 * nothing more is sent.
 */
final class Sprays {
    /** Farther than this, in blocks, nobody makes out a droplet, nor hears a can. */
    private static final double FAR = 48;
    private final Map<Player, Hiss> hisses = new HashMap<>();
    private final ClientPaint paint;

    Sprays(ClientPaint paint) {
        this.paint = paint;
    }

    /** Runs every client tick. */
    void tick(ClientLevel level) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        hisses.values().removeIf(hiss -> !sounds.isActive(hiss));
        Vec3 camera = PaintClient.camera();
        for (Player player : level.players()) {
            if (isSpraying(player) && player.distanceToSqr(camera) < FAR * FAR) {
                Mist.spray(level, player, paint);
                hisses.computeIfAbsent(player, sprayer -> start(sounds, sprayer));
            }
        }
    }

    private static Hiss start(SoundManager sounds, Player player) {
        Hiss hiss = new Hiss(player);
        sounds.play(hiss);
        return hiss;
    }

    /** Whether paint or water comes out of what the player uses. */
    static boolean isSpraying(Player player) {
        return !player.isRemoved() && player.isUsingItem() && player.getUseItem().getItem() instanceof SprayTool tool
            && tool.tool() != Spot.Tool.ERASER;
    }
}
