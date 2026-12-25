package dev.sprayart.client;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.CanColor;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.paint.PaintColor;
import dev.sprayart.paint.Spot;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What is seen and heard of those who spray nearby. Every client makes its own, as the game tells it who uses what, so
 * nothing more is sent.
 */
final class Sprays {
    /** Farther than this, in blocks, nobody makes out a droplet, nor hears a can. */
    private static final double FAR = 48;
    private static final SoundEvent RATTLE = sound("rattle");
    private static final SoundEvent PRESS = sound("press");
    private static final float RATTLE_VOLUME = 0.4f;
    private static final float PRESS_VOLUME = 0.3f;
    private final Map<Player, EntityBoundSoundInstance> rattles = new HashMap<>();
    /** The color of the can each player nearby holds, or nothing for a player without one. */
    private final Map<Player, Optional<PaintColor>> cans = new HashMap<>();
    private final Map<Player, Hiss> hisses = new HashMap<>();
    private final ClientPaint paint;

    Sprays(ClientPaint paint) {
        this.paint = paint;
    }

    /** Runs every client tick. */
    void tick(ClientLevel level) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        hisses.values().removeIf(hiss -> !sounds.isActive(hiss));
        rattles.values().removeIf(rattle -> !sounds.isActive(rattle));
        cans.keySet().removeIf(Player::isRemoved);
        Vec3 camera = PaintClient.camera();
        for (Player player : level.players()) {
            if (player.distanceToSqr(camera) >= FAR * FAR) {
                cans.remove(player);
                continue;
            }
            shake(sounds, player);
            if (isSpraying(player)) {
                Mist.spray(level, player, paint);
                hisses.computeIfAbsent(player, sprayer -> start(sounds, sprayer));
            }
        }
    }

    /** A can rattles as it is taken in hand, and as it gets another color. */
    private void shake(SoundManager sounds, Player player) {
        Optional<PaintColor> can = SprayTool.held(player).filter(SprayTool::isCan).map(CanColor::of);
        Optional<PaintColor> before = cans.put(player, can);
        // Who has only just come near has shaken theirs already.
        if (before != null && can.isPresent() && !can.equals(before)) {
            rattles.computeIfAbsent(player, shaker -> play(sounds, RATTLE, RATTLE_VOLUME, shaker));
        }
    }

    private static EntityBoundSoundInstance play(SoundManager sounds, SoundEvent sound, float volume, Player player) {
        float pitch = 0.95f + player.getRandom().nextFloat() * 0.1f;
        EntityBoundSoundInstance played = new EntityBoundSoundInstance(sound, SoundSource.PLAYERS, volume, pitch,
            player, player.getRandom().nextLong());
        sounds.play(played);
        return played;
    }

    /** Only clients play the mod's sounds and by their names, so they aren't registered. */
    static SoundEvent sound(String name) {
        //? if <1.21 {
        /*return SoundEvent.createVariableRangeEvent(new ResourceLocation(SprayArt.MOD_ID, name));
        *///?} else
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, name));
    }

    private static Hiss start(SoundManager sounds, Player player) {
        if (SprayTool.isCan(player.getUseItem())) {
            play(sounds, PRESS, PRESS_VOLUME, player);
        }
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
