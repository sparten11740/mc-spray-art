package dev.sprayart.client;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.SprayTool;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** The sound of a can or a washer for as long as its player sprays. It fades in and out, as a hard cut would click. */
final class Hiss extends AbstractTickableSoundInstance {
    private static final float LOUDEST = 0.35f;
    /** A washer roars deeper than a can hisses. */
    private static final float WASHER_PITCH = 0.6f;
    /** How much of the way to where it is going the volume goes in a tick. */
    private static final float FADE = 0.5f;
    private static final float SILENT = 0.01f;
    /** Only clients play it and by its name, so it isn't registered. */
    private static final SoundEvent SOUND = SoundEvent.createVariableRangeEvent(id());
    private final Player player;

    Hiss(Player player) {
        super(SOUND, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        looping = true;
        volume = LOUDEST * FADE;
        pitch = SprayTool.isCan(player.getUseItem()) ? 1 : WASHER_PITCH;
        follow();
    }

    private static ResourceLocation id() {
        //? if <1.21 {
        /*return new ResourceLocation(SprayArt.MOD_ID, "spray");
        *///?} else
        return ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, "spray");
    }

    @Override
    public void tick() {
        float aim = Sprays.isSpraying(player) ? LOUDEST : 0;
        volume += (aim - volume) * FADE;
        if (volume < SILENT) {
            stop();
        }
        follow();
    }

    private void follow() {
        x = player.getX();
        y = player.getEyeY();
        z = player.getZ();
    }
}
