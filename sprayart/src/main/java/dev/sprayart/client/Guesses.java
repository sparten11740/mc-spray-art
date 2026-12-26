package dev.sprayart.client;

import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.Jet;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.Stroke;
import dev.sprayart.net.DoneMessage;
import dev.sprayart.net.ToolMessage;
import dev.sprayart.paint.Sketch;
import dev.sprayart.paint.Spot;
import java.util.function.Consumer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Shows what the player sprays, erases and washes at once, as the server will tell a moment later. The server alone
 * decides. The client numbers its ticks, and once the server is done with one, its guesses for it go, right or wrong.
 */
final class Guesses {
    /** Guesses older than this, in ticks, go without an answer. It is less than the numbers there are. */
    private static final int LONGEST = 100;
    /** After so many answers without any paint the server does not let the player paint, for a reason of its own. */
    private static final int REFUSALS = 3;
    private final ClientPaint paint;
    private final PaintAtlas atlas;
    private final Consumer<ToolMessage> toServer;
    private final Stroke stroke = new Stroke();
    private int now;
    /** What the player's hand had left to do a tick ago, which goes up as they press the key again. */
    private int left;
    private int refusals;

    Guesses(ClientPaint paint, PaintAtlas atlas, Consumer<ToolMessage> toServer) {
        this.paint = paint;
        this.atlas = atlas;
        this.toServer = toServer;
    }

    /** Runs at the end of a client's tick, when the server was sent how the player stands and looks. */
    void tick(LocalPlayer player) {
        now++;
        paint.answered(now - LONGEST, atlas);
        ItemStack held = player == null ? ItemStack.EMPTY : player.getUseItem();
        if (!(held.getItem() instanceof SprayTool tool)) {
            left = 0;
            return;
        }
        if (player.getUseItemRemainingTicks() > left) {
            stroke.begin();
            refusals = 0;
        }
        left = player.getUseItemRemainingTicks();
        toServer.accept(new ToolMessage(ToolMessage.Kind.TICK, now % DoneMessage.TICKS));
        if (refusals < REFUSALS && (tool.tool() != Spot.Tool.CAN || CanLoad.hasPaint(player, held))) {
            double reach = tool.tool() == Spot.Tool.WATER ? Jet.of(player, tool.reach()).free(tool.reach())
                : tool.reach();
            stroke.go(player, tool, reach, (pos, side, spot) -> paint.guess(pos, side, spot, now, atlas));
        }
    }

    /** The server is done with a tick, and has sent what came of it. */
    void done(int tick) {
        Sketch.Answer answer = paint.answered(now - Math.floorMod(now - tick, DoneMessage.TICKS), atlas);
        if (answer != Sketch.Answer.NONE) {
            refusals = answer == Sketch.Answer.REFUSED ? refusals + 1 : 0;
        }
    }
}
