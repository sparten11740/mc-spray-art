package dev.sprayart.client;

import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.Stroke;
import dev.sprayart.net.DoneMessage;
import dev.sprayart.net.ToolMessage;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Spot;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
    private final ClientPaint paint;
    private final PaintAtlas atlas;
    private final Consumer<ToolMessage> toServer;
    private final Stroke stroke = new Stroke();
    private int now;
    /** What the player's hand had left to do a tick ago, which goes up as they press the key again. */
    private int left;
    /** The paint that the stroke began with, or null for a tool without any. With another the server ends it. */
    private Paint begun;
    /** Whether the server doesn't let the player paint where they aimed last, for a reason of its own. */
    private boolean denied;
    /** The tick that the stroke began in. */
    private int first;
    /** The ticks that the server has yet to answer, the oldest first. */
    private final Deque<Integer> waiting = new ArrayDeque<>();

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
            denied = false;
            first = now;
            begun = paint(held);
        }
        left = player.getUseItemRemainingTicks();
        toServer.accept(new ToolMessage(ToolMessage.Kind.TICK, now % DoneMessage.TICKS));
        if (waiting.size() == DoneMessage.TICKS) {
            // A server that stood still answers only the last of many, so an old one may get no answer at all.
            waiting.remove();
        }
        waiting.add(now);
        boolean goesOn = Objects.equals(begun, paint(held)) && tool.hasSupply(player, held);
        boolean guesses = goesOn && waiting.size() <= SLOW && !denied;
        // The line goes on without guesses too, or the next one would start where the last one was.
        stroke.go(player, tool, now % DoneMessage.TICKS, tool.jet(player).free(tool.reach()),
            guesses ? (pos, side, spot) -> guess(player, pos, side, spot) : (pos, side, spot) -> { });
    }

    private void guess(LocalPlayer player, BlockPos pos, Direction side, Spot spot) {
        if (Stroke.isAllowed(player, player.getUseItem(), pos, side)) {
            paint.guess(pos, side, spot, now, atlas);
        }
    }

    private static Paint paint(ItemStack tool) {
        return SprayTool.isCan(tool) ? CanPaint.of(tool) : null;
    }

    /** The player is in another level, or on another server. */
    void clear() {
        waiting.clear();
        denied = false;
    }

    /**
     * The server is done with a tick, and has sent what came of it. It answers in order, and where two of them came at
     * once only the later one. So the oldest of that number is meant, however long it took.
     */
    void done(DoneMessage done) {
        if (waiting.stream().noneMatch(done::isFor)) {
            return;
        }
        int tick = waiting.remove();
        while (!done.isFor(tick)) {
            tick = waiting.remove();
        }
        paint.answered(tick, atlas);
        denied = done.denied() && tick >= first;
    }
}
