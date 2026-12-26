package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The pixelated look of a canvas has one paint to a pixel, or none. */
final class CanvasTest {
    private static final byte THIN_RED = Texel.of(14, 2);
    private static final byte RED = Texel.of(14, Texel.FULL);
    private static final byte BLUE = Texel.of(11, Texel.FULL);

    @Test
    void aPixelHasThePaintThereIsMostOf() {
        assertEquals(RED, pixel(RED, RED, RED, BLUE));
        assertEquals(BLUE, pixel(THIN_RED, THIN_RED, BLUE, Texel.BARE));
        assertEquals(RED, pixel(THIN_RED, THIN_RED, THIN_RED, THIN_RED));
    }

    @Test
    void aPixelWithLittlePaintIsBare() {
        assertEquals(Texel.BARE, pixel(RED, Texel.BARE, Texel.BARE, Texel.BARE));
        assertEquals(Texel.BARE, pixel(THIN_RED, THIN_RED, THIN_RED, Texel.BARE));
        assertEquals(RED, pixel(RED, Texel.BARE, Texel.BARE, RED));
        assertTrue(new Canvas().pixelated().isBare());
    }

    /** What the pixel at the lower right becomes with these texels, the same on all four and none beside it. */
    private static byte pixel(byte... texels) {
        Canvas canvas = new Canvas();
        int corner = (Canvas.SIZE - Canvas.PIXEL) * (Canvas.SIZE + 1);
        for (int at = 0; at < texels.length; at++) {
            canvas.set(corner + at / Canvas.PIXEL * Canvas.SIZE + at % Canvas.PIXEL,
                Canvas.cell(texels[at], Painters.UNKNOWN));
        }
        Canvas pixels = canvas.pixelated();
        byte shown = pixels.get(Canvas.SIZE - 1, Canvas.SIZE - 1);
        for (int at = 0; at < Canvas.SIZE * Canvas.SIZE; at++) {
            int x = at % Canvas.SIZE;
            int y = at / Canvas.SIZE;
            boolean within = Math.min(x, y) >= Canvas.SIZE - Canvas.PIXEL;
            assertEquals(within ? shown : Texel.BARE, pixels.get(x, y));
        }
        return shown;
    }
}
