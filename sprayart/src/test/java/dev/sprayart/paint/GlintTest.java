package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Which specks of glitter flash, and when. */
final class GlintTest {
    @Test
    void aFewSpecksAreChosenFromAllOverTheCanvas() {
        int[] specks = IntStream.range(0, 100).toArray();
        assertArrayEquals(new int[] {12, 37, 62, 87}, Glint.chosen(specks, 100));
        assertArrayEquals(new int[] {0, 1, 2}, Glint.chosen(specks, 3));
        assertEquals(0, Glint.chosen(specks, 0).length);
    }

    @Test
    void aStarStaysOnItsCanvas() {
        assertTrue(Glint.fits(2, 29));
        assertFalse(Glint.fits(1, 10));
        assertFalse(Glint.fits(10, 30));
    }

    @Test
    void aStarHasFourArms() {
        int[] star = Glint.star();
        assertEquals(0xFFFFFFFF, star[12]);
        assertEquals(star[11], star[7]);
        assertEquals(0, star[0] >>> 24);
        assertEquals(9, IntStream.of(star).filter(pixel -> pixel >>> 24 != 0).count());
    }

    /** A few at a time flash and each of them does in the end, or it would shimmer all over, or not at all. */
    @Test
    void fewFlashAtOnce() {
        long bright = IntStream.range(0, 1000).filter(speck -> Glint.shine(speck, 7, 3) > 0.3).count();
        assertTrue(bright > 80 && bright < 200, bright + " of 1000");
        double most = IntStream.range(0, 400).mapToDouble(tick -> Glint.shine(5, tick / 100.0, 0)).max().orElseThrow();
        assertEquals(1, most, 0.01);
    }
}
