package dev.sprayart.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sprayart.net.ToolMessage.Kind;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.PaintColor;
import org.junit.jupiter.api.Test;

/** What a client may ask, and what a broken or forged message does. */
final class ToolMessageTest {
    private static final int NEON_LIME = new Paint(Finish.NEON, PaintColor.LIME).index();

    @Test
    void everyMessageReadsBack() {
        for (ToolMessage message : new ToolMessage[] {new ToolMessage(Kind.UNDO, 0), new ToolMessage(Kind.PAINT, 0),
            new ToolMessage(Kind.PAINT, NEON_LIME), new ToolMessage(Kind.WIDTH, 4),
            new ToolMessage(Kind.TICK, DoneMessage.TICKS - 1), new ToolMessage(Kind.LET_GO, 0),
            ToolMessage.place(7, Paint.of(NEON_LIME))}) {
            assertEquals(message, ToolMessage.decode(message.encode()));
        }
        ToolMessage placed = ToolMessage.place(7, Paint.of(NEON_LIME));
        assertEquals(7, placed.place());
        assertEquals(Paint.of(NEON_LIME), placed.paint());
    }

    @Test
    void whatIsNoMessageIsRefused() {
        int neonGray = NEON_LIME - PaintColor.LIME.ordinal() + PaintColor.GRAY.ordinal();
        int paint = Kind.PAINT.ordinal();
        int place = Kind.PLACE.ordinal();
        int none = Kind.values().length;
        for (int[] bytes : new int[][] {{}, {0}, {0, 0}, {0, 0, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {none, 0, 0},
            {paint, -1, -1}, {paint, 0, 48}, {paint, 0, neonGray}, {Kind.TICK.ordinal(), 128, 0}, {place, 0, neonGray},
            {place, 8 * 48 >> 8, 8 * 48 & 255}}) {
            byte[] message = new byte[bytes.length];
            for (int at = 0; at < bytes.length; at++) {
                message[at] = (byte) bytes[at];
            }
            assertThrows(IllegalArgumentException.class, () -> ToolMessage.decode(message));
        }
    }
}
