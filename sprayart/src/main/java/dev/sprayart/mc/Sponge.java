package dev.sprayart.mc;

import dev.sprayart.server.Graffiti;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A wet sponge wipes all paint off the side of a block that it is used on. It is placed as ever by those who sneak, and
 * on a bare wall, but not while the key that wiped is still held.
 */
public final class Sponge {
    /** The game uses an item again every 4 ticks while the key is held. After so many without, it was let go. */
    private static final int LET_GO = 10;
    /** When those who hold the key used it last, in the game time of their side. */
    private static final Map<Holder, Long> HOLDERS = new ConcurrentHashMap<>();
    //? if >=1.21 {
    private static final SoundEvent SOUND = SoundEvents.SPONGE_ABSORB;
    //?} else
    /*private static final SoundEvent SOUND = SoundEvents.WET_GRASS_HIT;*/

    /** A player, on one of the two sides, which may run in one process. */
    private record Holder(UUID player, boolean onClient) {
    }

    private Sponge() {
    }

    /** Whether a sponge isn't placed, as it wipes or just did. Both sides ask, and the server wipes. */
    public static boolean wipes(UseOnContext use) {
        Player player = use.getPlayer();
        if (player == null || player.isSecondaryUseActive() || !use.getItemInHand().is(Items.WET_SPONGE)) {
            return false;
        }
        Aim aim = Aim.of(player, new BlockHitResult(use.getClickLocation(), use.getClickedFace(), use.getClickedPos(),
            use.isInside())).orElse(null);
        boolean kept = aim != null && isPainted(player, aim) && wipe(player, use.getItemInHand(), aim)
            || isHeld(player);
        if (kept) {
            HOLDERS.put(holder(player), player.level().getGameTime());
        }
        if (kept && player instanceof ServerPlayer cleaner) {
            // Their client may have placed it, if it saw no paint.
            cleaner.containerMenu.sendAllDataToRemote();
        }
        return kept;
    }

    private static Holder holder(Player player) {
        return new Holder(player.getUUID(), player.level().isClientSide());
    }

    private static boolean isHeld(Player player) {
        long now = player.level().getGameTime();
        HOLDERS.values().removeIf(at -> Math.abs(now - at) > LET_GO);
        return HOLDERS.containsKey(holder(player));
    }

    private static boolean isPainted(Player player, Aim aim) {
        return player.level() instanceof ServerLevel level ? Graffiti.isPainted(level, aim) : ClientLink.isPainted(aim);
    }

    /** Always true, also where the player may not wipe: there the sponge is not placed on the paint either. */
    private static boolean wipe(Player player, ItemStack sponge, Aim aim) {
        if (!(player instanceof ServerPlayer cleaner)
            || Graffiti.of(cleaner.level().getServer()).wipe(cleaner, sponge, aim)) {
            player.level().playSound(player, player.getX(), player.getY(), player.getZ(), SOUND, SoundSource.PLAYERS,
                1, 1);
        }
        return true;
    }
}
