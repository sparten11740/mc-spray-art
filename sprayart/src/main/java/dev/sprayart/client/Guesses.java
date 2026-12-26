package dev.sprayart.client;

import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.Stroke;
import dev.sprayart.net.DoneMessage;
import dev.sprayart.net.ToolMessage;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Sketch;
import java.util.Objects;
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
    /** Nor are there more once an answer takes longer than this, as each would have all of them painted again. */
    private static final int SLOW = 40;
    /** After so many answers without any paint the server does not let the player paint, for a reason of its own. */
    private static final int REFUSALS = 3;
    private final ClientPaint paint;
    private final PaintAtlas atlas;
    private final Consumer<ToolMessage> toServer;
    private final Stroke stroke = new Stroke();
    private int now;
    /** What the player's hand had left to do a tick ago, which goes up as they press the key again. */
    private int left;
    /** The paint that the stroke began with, or null for a tool without any. With another the server ends it. */
    private Paint begun;
    private int refusals;
    /** How many ticks the server has yet to answer. */
    private int waiting;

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
            begun = paint(held);
        }
        left = player.getUseItemRemainingTicks();
        toServer.accept(new ToolMessage(ToolMessage.Kind.TICK, now % DoneMessage.TICKS));
        waiting++;
        boolean goesOn = Objects.equals(begun, paint(held)) && (begun == null || CanLoad.hasPaint(player, held));
        if (goesOn && waiting <= SLOW && refusals < REFUSALS) {
            stroke.go(player, tool, now % DoneMessage.TICKS, tool.jet(player).free(tool.reach()),
                (pos, side, spot) -> paint.guess(pos, side, spot, now, atlas));
        }
    }

    private static Paint paint(ItemStack tool) {
        return SprayTool.isCan(tool) ? CanPaint.of(tool) : null;
    }

    /** The player is in another level, or on another server. */
    void clear() {
        waiting = 0;
    }

    /** The server is done with a tick, and has sent what came of it. */
    void done(int tick) {
        waiting = Math.floorMod(now - tick, DoneMessage.TICKS);
        Sketch.Answer answer = paint.answered(now - waiting, atlas);
        if (answer != Sketch.Answer.NONE) {
            refusals = answer == Sketch.Answer.REFUSED ? refusals + 1 : 0;
        }
    }
}
