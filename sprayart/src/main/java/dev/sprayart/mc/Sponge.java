package dev.sprayart.mc;

import dev.sprayart.server.Graffiti;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;

/** A wet sponge wipes all paint off the side of a block that it is used on. Who sneaks places it as ever. */
public final class Sponge {
    /** In blocks. */
    private static final double REACH = 5;
    //? if >=1.21 {
    private static final SoundEvent SOUND = SoundEvents.SPONGE_ABSORB;
    //?} else
    /*private static final SoundEvent SOUND = SoundEvents.WET_GRASS_HIT;*/

    private Sponge() {
    }

    /** Whether there is paint for a sponge, so that it is not placed. Both sides ask, and the server wipes. */
    public static boolean wipes(UseOnContext use) {
        Player player = use.getPlayer();
        if (player == null || player.isSecondaryUseActive() || !use.getItemInHand().is(Items.WET_SPONGE)) {
            return false;
        }
        boolean painted = Aim.of(player, REACH).filter(aim -> player instanceof ServerPlayer cleaner
            ? Graffiti.of(cleaner.level().getServer()).wipe(cleaner, aim) : ClientLink.isPainted(aim)).isPresent();
        if (painted) {
            player.level().playSound(player, player.getX(), player.getY(), player.getZ(), SOUND, SoundSource.PLAYERS,
                1, 1);
        }
        return painted;
    }
}
