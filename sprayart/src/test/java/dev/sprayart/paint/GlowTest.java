package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleBiFunction;
import org.junit.jupiter.api.Test;

/** The light that neon gives off. */
final class GlowTest {
    private static final Paint PINK = new Paint(Finish.NEON, PaintColor.PINK);
    private static final Paint GREEN = new Paint(Finish.NEON, PaintColor.GREEN);

    /** The glow of so many full texels of a paint, from the top left, on the south side of a block. */
    private static Glow glow(Paint paint, int texels, int x) {
        Canvas canvas = new Canvas();
        for (int at = 0; at < texels; at++) {
            canvas.set(at, Canvas.cell(Texel.of(paint.index(), Texel.FULL), Painters.UNKNOWN));
        }
        return Glow.of(canvas, new Face.Cell(x, 64, -5), Face.SOUTH, texel -> 0);
    }

    private static Glow.Cell cell(int x, int y, int z, Face face) {
        return Glow.Cell.of(new Face.Cell(x, y, z), face);
    }

    @Test
    void onlyNeonGlows() {
        assertNull(glow(PINK, 0, 0));
        assertNull(glow(new Paint(Finish.GLITTER, PaintColor.PINK), Canvas.TEXELS, 0));
    }

    @Test
    void theLightIsWhereTheNeonIsAndInItsColor() {
        Glow glow = glow(PINK, Canvas.TEXELS / 2, -3);
        assertEquals(0.5, glow.strength(), 1e-9);
        assertEquals(PINK.rgb(), glow.rgb());
        assertEquals(1, glow.brightness(), 1e-9);
        // In the middle of the upper half of the side.
        assertEquals(-2.5, glow.x(), 1e-9);
        assertEquals(64.75, glow.y(), 1e-9);
        assertEquals(-4, glow.z(), 1e-9);
    }

    @Test
    void togetherTheyShineFromBetweenThem() {
        Glow glow = new Glow();
        glow.add(glow(PINK, Canvas.TEXELS, 0));
        glow.add(glow(GREEN, Canvas.TEXELS, 1));
        assertEquals(2, glow.strength(), 1e-9);
        assertEquals(1, glow.x(), 1e-9);
        // Pink is FF5CB4 and green 1AFF5C, so together they are paler and less than fully bright.
        assertEquals(0xCEFFC8, glow.rgb());
        assertEquals((0x5C + 0xFF) / 2.0 / 0xFF, glow.brightness(), 1e-9);
    }

    @Test
    void twoByTwoBlocksOfAPlaneShineTogether() {
        assertEquals(cell(0, 0, 2, Face.SOUTH), cell(1, 1, 2, Face.SOUTH));
        assertNotEquals(cell(1, 0, 2, Face.SOUTH), cell(2, 0, 2, Face.SOUTH));
        assertNotEquals(cell(0, 0, 2, Face.SOUTH), cell(0, 0, 3, Face.SOUTH), "Another plane");
        assertNotEquals(cell(0, 0, 2, Face.SOUTH), cell(0, 0, 2, Face.NORTH), "The other side");
        assertEquals(cell(-2, 7, -1, Face.UP), cell(-1, 7, -2, Face.UP));
        assertNotEquals(cell(-1, 7, -1, Face.UP), cell(0, 7, -1, Face.UP));
    }

    @Test
    void theNearestShineAndTheFarthestOfThemDimly() {
        Map<Integer, Glow> glows = new HashMap<>();
        for (int x = 0; x < 8; x++) {
            glows.put(x, glow(PINK, Canvas.TEXELS, x));
        }
        // All in a line with the point, half a block and more away.
        ToDoubleBiFunction<Integer, Glow> away = (key, glow) -> glow.distance(0, glows.get(0).y(), -4);
        Map<Integer, Glow> all = Glow.nearest(glows, 8, 100, away);
        assertEquals(8, all.size());
        assertEquals(1, all.get(7).strength(), 1e-9);
        assertEquals(PINK.rgb(), all.get(7).rgb());
        Map<Integer, Glow> six = Glow.nearest(glows, 6, 100, away);
        assertEquals(Set.of(0, 1, 2, 3, 4, 5), six.keySet());
        assertEquals(1, six.get(4).strength(), 1e-9);
        // It is 5.5 blocks away, and the first that doesn't shine 6.5.
        assertEquals((1 - 5.5 / 6.5) / 0.25, six.get(5).strength(), 1e-9);
        assertEquals(5.5, six.get(5).x(), 1e-9);
        assertEquals(Set.of(0, 1), Glow.nearest(glows, 8, 2, away).keySet());
    }
}
