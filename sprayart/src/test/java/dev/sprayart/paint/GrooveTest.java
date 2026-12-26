package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Paint on snow is dark along its upper left edge and light along its lower right. */
final class GrooveTest {
    private static final int GRAY = 0xFF808080;
    private static final byte RED = Texel.of(14, Texel.FULL);

    @Test
    void theEdgesAreShaded() {
        for (int pixel : new int[] {1, Canvas.PIXEL}) {
            Groove groove = new Groove(painted(8, 24), pixel);
            int middle = blue(groove.seen(16, 16, GRAY));
            assertTrue(blue(groove.seen(8, 16, GRAY)) < middle);
            assertTrue(blue(groove.seen(16, 8, GRAY)) < middle);
            assertTrue(blue(groove.seen(23, 16, GRAY)) > middle);
            assertTrue(blue(groove.seen(16, 23, GRAY)) > middle);
            assertTrue(groove.seen(7, 16, 0) >>> 24 > 0, "the snow has a rim");
            assertEquals(0, groove.seen(24, 16, 0));
            assertEquals(0, groove.seen(2, 2, 0));
        }
    }

    @Test
    void noEdgeIsWhereTheNextCanvasBegins() {
        Groove groove = new Groove(painted(0, Canvas.SIZE), 1);
        int middle = groove.seen(16, 16, GRAY);
        assertEquals(middle, groove.seen(0, 0, GRAY));
        assertEquals(middle, groove.seen(Canvas.SIZE - 1, Canvas.SIZE - 1, GRAY));
        assertEquals(0xFF, middle >>> 24);
    }

    private static int blue(int argb) {
        return argb & 255;
    }

    private static Canvas painted(int from, int to) {
        Canvas canvas = new Canvas();
        for (int at = 0; at < Canvas.TEXELS; at++) {
            int x = at % Canvas.SIZE;
            int y = at / Canvas.SIZE;
            if (Math.min(x, y) >= from && Math.max(x, y) < to) {
                canvas.set(at, Canvas.cell(RED, Painters.UNKNOWN));
            }
        }
        return canvas;
    }
}
