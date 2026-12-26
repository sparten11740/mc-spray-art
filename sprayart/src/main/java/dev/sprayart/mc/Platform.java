package dev.sprayart.mc;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;

/** What the server's half asks of the loader, beside its storage. */
public interface Platform {
    /** Sends a client the bytes of a {@link dev.sprayart.net.ServerMessage}, unless it hasn't got the mod. */
    void sendPaint(ServerPlayer player, byte[] message);

    /**
     * Whether the mods that protect land let a player use what is in the hand on a block. It asks as the loader does
     * when a player uses an item on a block, and never by pretending to break one, which other mods take for real.
     */
    boolean mayUse(ServerPlayer player, InteractionHand hand, BlockHitResult hit);

    /** The one of this loader, set once as the mod starts. */
    static Platform get() {
        return Objects.requireNonNull(Current.platform, "platform");
    }

    static void use(Platform loaders) {
        Current.platform = loaders;
    }

    /** Holds it, as an interface has no field that changes. */
    final class Current {
        private static Platform platform;

        private Current() {
        }
    }
}
