package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The pictures of the wheel show their paint, and end before their edge. */
final class WheelArtTest {
    private static final int MIDDLE = WheelArt.SIDE / 2 * WheelArt.SIDE + WheelArt.SIDE / 2;

    @Test
    void blotsShowTheirPaint() {
        for (Paint paint : Palette.of(Finish.MATTE)) {
            assertEquals(0xFF000000 | paint.rgb(), WheelArt.blot(paint, 14, 1)[MIDDLE]);
        }
        for (Paint paint : Palette.of(Finish.NEON)) {
            int[] neon = WheelArt.blot(paint, 14, 1);
            assertEquals(0xFF000000 | paint.rgb(), neon[MIDDLE]);
            assertTrue(Arrays.stream(neon).anyMatch(argb -> argb >>> 24 > 0 && argb >>> 24 < 255), "it shines");
        }
        int[] glitter = WheelArt.blot(Palette.of(Finish.GLITTER).get(3), 14, 1);
        assertTrue(Arrays.stream(glitter).filter(argb -> argb >>> 24 == 255).distinct().count() > 3, "it sparkles");
    }

    @Test
    void blotsShrinkToARingAsPaintIsUsedUp() {
        for (Paint paint : List.of(Palette.of(Finish.MATTE).get(3), new Paint(Finish.MATTE, PaintColor.BLACK))) {
            long full = painted(WheelArt.left(paint, 14, 1, 1));
            long low = painted(WheelArt.left(paint, 14, 1.0 / Load.MOST, 1));
            assertEquals(full, painted(WheelArt.blot(paint, 14, 1)));
            assertTrue(0 < low && low < full / 3, low + " of " + full + " pixels");
            int[] empty = WheelArt.left(paint, 14, 0, 1);
            assertEquals(0, empty[MIDDLE]);
            assertTrue(painted(empty) > 0);
            assertClearEdge(empty);
        }
    }

    private static long painted(int[] pixels) {
        return Arrays.stream(pixels).filter(argb -> argb != 0).count();
    }

    @Test
    void nothingIsCutOff() {
        for (Finish finish : Finish.values()) {
            for (int index = 0; index < Palette.SIZE; index++) {
                assertClearEdge(WheelArt.blot(Palette.of(finish).get(index), 14, index));
            }
        }
        assertClearEdge(WheelArt.canShine());
        assertClearEdge(WheelArt.canSparkles());
    }

    /** A square of glitter is drawn as its color with these over it, and looks as glitter does. */
    @Test
    void specksMakeGlitterOfAColor() {
        Paint paint = new Paint(Finish.GLITTER, PaintColor.RED);
        for (int dice = 0; dice < Paint.DICE; dice++) {
            int speck = Paint.speck(dice);
            for (int shift = 0; shift < 24; shift += 8) {
                double share = (speck >>> 24) / 255.0;
                double seen = (paint.rgb() >> shift & 255) * (1 - share) + (speck >> shift & 255) * share;
                assertEquals(paint.rgb(dice) >> shift & 255, seen, 2);
            }
        }
        long dots = Arrays.stream(WheelArt.specks()).filter(pixel -> pixel != 0).count();
        assertTrue(dots > 16 && dots < 256);
    }

    private static void assertClearEdge(int[] pixels) {
        int side = WheelArt.SIDE;
        for (int at = 0; at < side; at++) {
            int seen = pixels[at] | pixels[at * side] | pixels[at * side + side - 1] | pixels[(side - 1) * side + at];
            assertEquals(0, seen >>> 24);
        }
    }
}
