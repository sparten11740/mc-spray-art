package dev.sprayart.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
            new ToolMessage(Kind.TICK, DoneMessage.TICKS - 1)}) {
            assertEquals(message, ToolMessage.decode(message.encode()));
        }
    }

    @Test
    void anAnswerIsToldFromPaint() {
        byte[] done = new DoneMessage(DoneMessage.TICKS - 1).encode();
        assertTrue(DoneMessage.is(done));
        assertEquals(DoneMessage.TICKS - 1, DoneMessage.decode(done).tick());
        assertFalse(DoneMessage.is(PaintMessage.forget(0, 0).encode()));
        assertFalse(DoneMessage.is(new byte[] {-1}));
    }

    @Test
    void whatIsNoMessageIsRefused() {
        int neonGray = NEON_LIME - PaintColor.LIME.ordinal() + PaintColor.GRAY.ordinal();
        int paint = Kind.PAINT.ordinal();
        for (int[] bytes : new int[][] {{}, {0}, {0, 0, 0}, {0, 1}, {-1, 0}, {4, 0}, {paint, -1}, {paint, 48},
            {paint, neonGray}, {Kind.WIDTH.ordinal(), -1}, {Kind.TICK.ordinal(), -1}}) {
            byte[] message = new byte[bytes.length];
            for (int at = 0; at < bytes.length; at++) {
                message[at] = (byte) bytes[at];
            }
            assertThrows(IllegalArgumentException.class, () -> ToolMessage.decode(message));
        }
    }
}
