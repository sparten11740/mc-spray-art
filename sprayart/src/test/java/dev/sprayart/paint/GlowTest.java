package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The light that neon gives off. */
final class GlowTest {
    private static final Paint PINK = new Paint(Finish.NEON, PaintColor.PINK);
    private static final Paint GREEN = new Paint(Finish.NEON, PaintColor.GREEN);

    private static Glow.Place place(int x) {
        return new Glow.Place(new Face.Cell(x, 64, -5), Face.SOUTH);
    }

    /** A canvas with so many full texels of a paint, from the top left. */
    private static Canvas canvas(Paint paint, int texels) {
        Canvas canvas = new Canvas();
        for (int at = 0; at < texels; at++) {
            canvas.set(at, Canvas.cell(Texel.of(paint.index(), Texel.FULL), Painters.UNKNOWN));
        }
        return canvas;
    }

    @Test
    void onlyNeonGlows() {
        assertNull(Glow.of(new Canvas(), place(0)));
        assertNull(Glow.of(canvas(new Paint(Finish.GLITTER, PaintColor.PINK), Canvas.TEXELS), place(0)));
    }

    @Test
    void theLightIsWhereTheNeonIsAndInItsColor() {
        Glow glow = Glow.of(canvas(PINK, Canvas.TEXELS / 2), place(-3));
        assertEquals(0.5, glow.strength(), 1e-9);
        assertEquals(PINK.rgb(), glow.rgb());
        assertEquals(1, glow.brightness(), 1e-9);
        // The upper half of the south side.
        assertEquals(-2.5, glow.x() / glow.strength(), 1e-9);
        assertEquals(64.75, glow.y() / glow.strength(), 1e-9);
        assertEquals(-4, glow.z() / glow.strength(), 1e-9);
    }

    @Test
    void closeOnesJoinWhereThereAreTooMany() {
        Map<Glow.Place, Glow> glows = new HashMap<>();
        for (int x = 0; x < 8; x++) {
            glows.put(place(x), Glow.of(canvas(x % 2 == 0 ? PINK : GREEN, Canvas.TEXELS), place(x)));
        }
        assertEquals(8, Glow.joined(glows, 8).size());
        Map<Glow.Cell, Glow> joined = Glow.joined(glows, 7);
        assertEquals(4, joined.size());
        Glow first = joined.get(new Glow.Cell(Face.SOUTH, 2, 0, 32, -3));
        assertEquals(2, first.strength(), 1e-9);
        assertEquals(1, first.x() / first.strength(), 1e-9);
        // Pink is FF5CB4 and green 1AFF5C, so together they are paler and less than fully bright.
        assertEquals(0xCEFFC8, first.rgb());
        assertEquals((0x5C + 0xFF) / 2.0 / 0xFF, first.brightness(), 1e-9);
    }

    @Test
    void thereAreNeverMoreThanAskedFor() {
        Map<Glow.Place, Glow> glows = new HashMap<>();
        for (Face face : Face.values()) {
            for (int at = 0; at < 512; at++) {
                Glow.Place place = new Glow.Place(new Face.Cell(at % 8 * 16 - 64, at / 8 % 8 * 16 - 64,
                    at / 64 * 16 - 64), face);
                glows.put(place, new Glow(1, 1, 1, 1, 0, 0, 0));
            }
        }
        assertTrue(Glow.joined(glows, 64).size() <= 64);
    }
}
