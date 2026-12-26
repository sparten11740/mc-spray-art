package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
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
        assertTrue(Glint.fits(2, 29, 1));
        assertFalse(Glint.fits(1, 10, 1));
        assertFalse(Glint.fits(10, 30, 1));
        assertTrue(Glint.fits(4, 26, 2));
        assertFalse(Glint.fits(2, 10, 2));
        assertFalse(Glint.fits(10, 28, 2));
    }

    @Test
    void theStarsAreADotACrossAndALargerOne() {
        StringBuilder row = new StringBuilder();
        for (int y = 0; y < Glint.SIDE; y++) {
            for (int x = 0; x < 4 * Glint.SIDE; x++) {
                row.append(Glint.isLit(x, y) ? '#' : '.');
            }
            row.append('\n');
        }
        assertEquals("""
            ............#.......
            .......#....#.......
            ..#...###.#####.....
            .......#....#.......
            ............#.......
            """, row.toString());
    }

    @Test
    void aStarGrowsAndShrinksAndIsGoneMostOfTheTime() {
        List<Integer> seen = IntStream.range(0, 1000).map(at -> Glint.star(5, at / 1000.0)).boxed().toList();
        assertEquals(190, seen.stream().filter(star -> star >= 0).count(), 2);
        assertEquals(60, seen.stream().filter(star -> star == 2).count(), 2);
        List<Integer> changes = IntStream.range(1, 1000).filter(at -> !seen.get(at).equals(seen.get(at - 1)))
            .mapToObj(seen::get).toList();
        assertEquals(List.of(0, 1, 2, 1, 0, -1), changes);
    }

    @Test
    void theyDoNotFlashTogether() {
        long lit = IntStream.range(0, 1000).filter(speck -> Glint.star(speck, 7.3) >= 0).count();
        assertTrue(lit > 120 && lit < 260, lit + " of 1000");
    }
}
