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
    /** Who never says that they let go did so after this time without another use, in nanoseconds. */
    private static final long LET_GO = 10_000_000_000L;
    /** For so long after they let go, another click still belongs to the one before. */
    private static final long DOUBLE_CLICK = 500_000_000;
    /** Until when those who wiped don't place it, unless they use it again before. */
    private static final Map<Holder, Long> HOLDERS = new ConcurrentHashMap<>();
    /** Whether this client's player used one since the key was up. Their server may know of paint that they don't. */
    private static boolean used;
    //? if >=1.21 {
    private static final SoundEvent SOUND = SoundEvents.SPONGE_ABSORB;
    //?} else
    /*private static final SoundEvent SOUND = SoundEvents.WET_GRASS_HIT;*/

    /** A player, on one of the two sides, which may run in one process. */
    private record Holder(UUID player, boolean onClient) {
        static Holder of(Player player) {
            return new Holder(player.getUUID(), player.level().isClientSide());
        }
    }

    private Sponge() {
    }

    /** Whether a sponge isn't placed, as it wipes or just did. Both sides ask, and the server wipes. */
    public static boolean wipes(UseOnContext use) {
        Player player = use.getPlayer();
        if (player == null || player.isSecondaryUseActive() || !use.getItemInHand().is(Items.WET_SPONGE)) {
            return false;
        }
        if (player.level().isClientSide()) {
            used = true;
        }
        Aim aim = Aim.of(player, new BlockHitResult(use.getClickLocation(), use.getClickedFace(), use.getClickedPos(),
            use.isInside())).orElse(null);
        boolean kept = aim != null && isPainted(player, aim) && wipe(player, use.getItemInHand(), aim)
            || isHeld(player);
        if (kept) {
            HOLDERS.put(Holder.of(player), System.nanoTime() + LET_GO);
        }
        if (kept && player instanceof ServerPlayer cleaner) {
            // Their client may have placed it, if it saw no paint.
            cleaner.containerMenu.sendAllDataToRemote();
        }
        return kept;
    }

    /** The player let go of the key. */
    public static void letGo(Player player) {
        long soon = System.nanoTime() + DOUBLE_CLICK;
        HOLDERS.computeIfPresent(Holder.of(player), (holder, until) -> until - soon > 0 ? soon : until);
    }

    /** Whether the client's player used one, for it to tell the server once that the key is up. */
    public static boolean takeUsed() {
        boolean was = used;
        used = false;
        return was;
    }

    private static boolean isHeld(Player player) {
        long now = System.nanoTime();
        HOLDERS.values().removeIf(until -> now - until > 0);
        return HOLDERS.containsKey(Holder.of(player));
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
