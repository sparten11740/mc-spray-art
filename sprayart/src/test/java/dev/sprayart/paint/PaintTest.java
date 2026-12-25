package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The paints there are, and how saves and packets name them. */
final class PaintTest {
    private static final Paint RED = new Paint(Finish.MATTE, PaintColor.RED);

    @Test
    void everyPaintReadsBack() {
        for (int index = 0; index < Paint.COUNT; index++) {
            if (Paint.exists(index)) {
                Paint paint = Paint.of(index);
                assertEquals(index, paint.index());
                assertEquals(paint, Paint.of(paint.id(), RED));
            }
        }
        assertEquals(46, IntStream.range(-9, 99).filter(Paint::exists).count());
        assertEquals(RED, Paint.of("neon.gray", RED));
    }

    @Test
    void neonHasColorsOfItsOwnButNoGrays() {
        assertEquals(0xFF3A1A, new Paint(Finish.NEON, PaintColor.RED).rgb());
        assertEquals(RED.rgb(), new Paint(Finish.GLITTER, PaintColor.RED).rgb());
        assertThrows(IllegalArgumentException.class, () -> new Paint(Finish.NEON, PaintColor.GRAY));
        assertFalse(Paint.exists(2 * PaintColor.COUNT + PaintColor.LIGHT_GRAY.ordinal()));
    }
}
