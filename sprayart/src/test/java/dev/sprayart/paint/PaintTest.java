package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        for (String none : new String[] {"neon.gray", "neon", "neon.", "gold.ff8800", "neon.ff880", "neon.-f8800",
            "neon.ff88001", ""}) {
            assertEquals(RED, Paint.of(none, RED));
        }
    }

    @Test
    void aMixedPaintReadsBack() {
        for (Finish finish : Finish.values()) {
            for (int rgb : new int[] {0, 0x00000A, 0xFF8800, 0xFFFFFF}) {
                Paint paint = Paint.mixed(finish, rgb);
                assertTrue(Paint.exists(paint.index()));
                assertEquals(paint, Paint.of(paint.index()));
                assertEquals(finish, Paint.finish(paint.index()));
                assertEquals(paint, Paint.of(paint.id(), RED));
                assertEquals(rgb, paint.rgb());
            }
        }
        assertEquals("neon.00000a", Paint.mixed(Finish.NEON, 10).id());
        assertFalse(Paint.exists(Paint.mixed(Finish.NEON, 0xFFFFFF).index() + 1));
        assertFalse(Paint.exists(Paint.INDICES));
        assertThrows(IllegalArgumentException.class, () -> Paint.mixed(Finish.MATTE, 0x1000000));
    }

    /** A can asks by name for each part of its picture, in each frame. */
    @Test
    void aNameIsReadOnce() {
        for (int rgb = 1; rgb < 500; rgb++) {
            String id = Paint.mixed(Finish.NEON, rgb).id();
            assertEquals(rgb, Paint.of(id, RED).rgb());
            assertSame(Paint.of(id, RED), Paint.of(id, RED));
        }
        assertEquals(RED, Paint.of("neon.none", RED));
        assertEquals(Paint.mixed(Finish.NEON, 1), Paint.of("neon.none", Paint.mixed(Finish.NEON, 1)));
    }

    @Test
    void aMixThatIsAColorOfTheGameIsThatOne() {
        assertEquals(RED, Paint.mixed(Finish.MATTE, RED.rgb()));
        assertTrue(Paint.mixed(Finish.NEON, RED.rgb()).isMixed());
    }

    @Test
    void onlyGlitterHasSpecks() {
        Paint glitter = new Paint(Finish.GLITTER, PaintColor.RED);
        assertEquals(108, IntStream.range(0, Paint.DICE).filter(dice -> glitter.rgb(dice) != RED.rgb()).count());
        assertEquals(0xFFFFFF, glitter.rgb(0));
        assertEquals(0xD79692, glitter.rgb(50));
        assertEquals(0x731E19, glitter.rgb(100));
        assertEquals(RED.rgb(), glitter.rgb(255));
        assertEquals(1, IntStream.range(0, Paint.DICE).map(RED::rgb).distinct().count());
    }

    @Test
    void neonHasColorsOfItsOwnButNoGrays() {
        assertEquals(0xFF3A1A, new Paint(Finish.NEON, PaintColor.RED).rgb());
        assertEquals(RED.rgb(), new Paint(Finish.GLITTER, PaintColor.RED).rgb());
        assertThrows(IllegalArgumentException.class, () -> new Paint(Finish.NEON, PaintColor.GRAY));
        assertFalse(Paint.exists(2 * PaintColor.COUNT + PaintColor.LIGHT_GRAY.ordinal()));
    }
}
