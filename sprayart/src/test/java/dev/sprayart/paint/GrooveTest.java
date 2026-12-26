package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The floor of a groove is darker next to its walls, the most below the upper one, and hides the snow. */
final class GrooveTest {
    private static final int GRAY = 0xFF808080;
    private static final byte RED = Texel.of(14, Texel.FULL);

    @Test
    void theEdgesAreShaded() {
        for (int pixel : new int[] {1, Canvas.PIXEL}) {
            Groove groove = new Groove(painted(8, 24), pixel);
            int middle = blue(groove.seen(16, 16, GRAY));
            int above = blue(groove.seen(16, 8, GRAY));
            int beside = blue(groove.seen(8, 16, GRAY));
            int below = blue(groove.seen(16, 23, GRAY));
            assertTrue(above < beside && beside < below && below < middle);
            assertEquals(beside, blue(groove.seen(23, 16, GRAY)));
            assertEquals(0, groove.seen(7, 16, 0), "the snow around it stays as it is");
        }
    }

    @Test
    void thinPaintIsOnTheSnow() {
        Canvas canvas = new Canvas();
        canvas.set(0, Canvas.cell(Texel.of(14, 1), Painters.UNKNOWN));
        Groove groove = new Groove(canvas, 1);
        assertEquals(0x28, groove.seen(0, 0, 0x33808080) >>> 24, 1);
        assertNull(groove.dent(null));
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

    static Canvas painted(int from, int to) {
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
