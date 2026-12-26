package dev.sprayart.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    private static final Paint MIXED = Paint.mixed(Finish.NEON, 0xFFFFFE);

    @Test
    void everyMessageReadsBack() {
        for (ToolMessage message : new ToolMessage[] {new ToolMessage(Kind.UNDO, 0), new ToolMessage(Kind.PAINT, 0),
            new ToolMessage(Kind.PAINT, NEON_LIME), new ToolMessage(Kind.WIDTH, 4),
            new ToolMessage(Kind.TICK, DoneMessage.TICKS - 1), new ToolMessage(Kind.LET_GO, 0),
            ToolMessage.place(7, Paint.of(NEON_LIME)), ToolMessage.place(7, MIXED),
            new ToolMessage(Kind.PAINT, MIXED.index()), ToolMessage.mix(7, MIXED)}) {
            assertEquals(message, ToolMessage.decode(message.encode()));
        }
        ToolMessage placed = ToolMessage.place(7, Paint.of(NEON_LIME));
        assertEquals(7, placed.place());
        assertEquals(Paint.of(NEON_LIME), placed.paint());
        assertEquals(7, ToolMessage.place(7, MIXED).place());
        assertEquals(MIXED, ToolMessage.place(7, MIXED).paint());
    }

    /** Only a forged message has it, and a can couldn't find that paint again. */
    @Test
    void aColorOfTheGameIsNeverMixed() {
        Paint lime = Paint.of(NEON_LIME);
        int forged = MIXED.index() - MIXED.rgb() + lime.rgb();
        assertTrue(Paint.of(forged).isMixed());
        assertEquals(lime, new ToolMessage(Kind.MIX, 2 * Paint.INDICES + forged).paint());
    }

    @Test
    void whatIsNoMessageIsRefused() {
        int neonGray = NEON_LIME - PaintColor.LIME.ordinal() + PaintColor.GRAY.ordinal();
        int paint = Kind.PAINT.ordinal();
        int place = Kind.PLACE.ordinal();
        int none = Kind.values().length;
        for (int[] bytes : new int[][] {{}, {0}, {0, 0}, {0, 0, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {none, 0, 0},
            {paint, 0, 0}, {paint, -1, -1, -1, -1}, {paint, 0, 0, 0, 48}, {paint, 0, 0, 0, neonGray},
            {paint, 7, 0, 0, 0}, {Kind.TICK.ordinal(), 128, 0}, {Kind.TICK.ordinal(), 0, 0, 0, 0},
            {place, 0, 0, 0, neonGray}, {place, 64, 0, 0, 0}, {place, -1, 0, 0, 0}}) {
            byte[] message = new byte[bytes.length];
            for (int at = 0; at < bytes.length; at++) {
                message[at] = (byte) bytes[at];
            }
            assertThrows(IllegalArgumentException.class, () -> ToolMessage.decode(message));
        }
    }
}
