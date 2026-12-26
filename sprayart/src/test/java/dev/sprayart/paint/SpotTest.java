package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What a texel holds and how a spot lands on a canvas. */
final class SpotTest {
    private static final int RED = 14;
    private static final int NEON_RED = 46;

    @Test
    void everyTexelReadsBack() {
        Set<Integer> texels = new HashSet<>(Set.of(Texel.BARE));
        for (int paint = 0; paint < Paint.COUNT; paint++) {
            for (int coverage = 1; Paint.exists(paint) && coverage <= Texel.FULL; coverage++) {
                int texel = Texel.of(paint, coverage);
                assertTrue(texels.add(texel));
                assertEquals(paint, Texel.paint(texel));
                assertEquals(coverage, Texel.coverage(texel));
            }
        }
        int mixed = Paint.mixed(Finish.NEON, 0xFFFFFE).index();
        assertEquals(mixed, Texel.paint(Texel.of(mixed, 5)));
        assertEquals(5, Texel.coverage(Texel.of(mixed, 5)));
    }

    @Test
    void paintBuildsUpAndOtherPaintTakesOverByChance() {
        int solid = Texel.of(RED, 5);
        assertEquals(Texel.of(RED, 4), Texel.sprayed(Texel.of(RED, 2), RED, 2, 255));
        assertEquals(solid, Texel.sprayed(solid, RED, 4, 0));
        assertEquals(solid, Texel.sprayed(solid, 0, 1, 255));
        assertEquals(Texel.of(0, 5), Texel.sprayed(solid, 0, 1, 0));
        assertEquals(Texel.of(0, 5), Texel.sprayed(solid, 0, 5, 255));
        assertEquals(solid, Texel.sprayed(solid, NEON_RED, 1, 255));
    }

    @Test
    void otherPaintNeverThinsAWallAndCoversItInTheEnd() {
        for (int strength : new int[] {1, 3, 5}) {
            Canvas wall = wall(Texel.of(11, 5));
            for (int puff = 0; puff < 100; puff++) {
                new Spot(128, 128, 100, RED, strength, puff).paint(wall, patch());
            }
            for (int at = 0; at < 1024; at++) {
                assertEquals(5, Texel.coverage(wall.get(at % 32, at / 32)));
            }
            assertEquals(RED, Texel.paint(wall.get(16, 16)), "strength " + strength);
        }
    }

    @Test
    void aSpotIsDenseInTheMiddleAndEndsAtItsRadius() {
        Canvas canvas = new Canvas();
        assertTrue(canvas.isBare());
        assertTrue(new Spot(128, 128, 64, RED, 5, 1).paint(canvas, patch()));
        assertTrue(Texel.coverage(canvas.get(16, 16)) >= 4);
        for (int at = 0; at < 1024; at++) {
            int dx = at % 32 * 8 + 4 - 128;
            int dy = at / 32 * 8 + 4 - 128;
            assertTrue(dx * dx + dy * dy < 64 * 64 || canvas.get(at % 32, at / 32) == Texel.BARE);
        }
        assertFalse(canvas.isBare());
    }

    /** A spot over an edge must look the same on both sides as it would on one canvas. */
    @Test
    void aSpotContinuesOnItsNeighbor() {
        Canvas whole = new Canvas();
        new Spot(128, 128, 60, RED, 5, 9).paint(whole, patch());
        Canvas left = new Canvas();
        Canvas right = new Canvas();
        Spot onEdge = new Spot(256, 128, 60, RED, 5, 9);
        onEdge.paint(left, patch());
        onEdge.seenFrom(1, 0).paint(right, patch());
        for (int at = 0; at < 32 * 16; at++) {
            int x = at % 16;
            int y = at / 16;
            assertEquals(whole.get(x, y), left.get(x + 16, y));
            assertEquals(whole.get(x + 16, y), right.get(x, y));
        }
        assertTrue(onEdge.touches() && onEdge.seenFrom(1, 0).touches());
        assertFalse(onEdge.seenFrom(-1, 0).touches());
        Spot low = Spot.cleaning(Spot.Tool.WATER, 128, 250, 60, 2, 1);
        assertTrue(low.seenFrom(0, 1).touches() && !low.seenFrom(0, -1).touches());
        assertEquals(Spot.Tool.WATER, low.seenFrom(0, 1).tool());
        assertEquals(NEON_RED, new Spot(250, 9, 60, NEON_RED, 5, 1).seenFrom(1, 0).paint());
        assertFalse(new Spot(-50, -50, 60, RED, 5, 9).touches());
        assertTrue(new Spot(-40, -40, 60, RED, 5, 9).touches());
    }

    @Test
    void aSpotOutOfBoundsIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 0, Spot.MAX_RADIUS + 1, RED, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Spot(Integer.MIN_VALUE, 0, 1, RED, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 100_000, 1, RED, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 0, 1, 39, 1, 0));
    }

    @Test
    void waterThinsPaintAndTheEraserCutsCleanly() {
        Canvas wall = wall(Texel.of(NEON_RED, 5));
        Spot.cleaning(Spot.Tool.WATER, 128, 128, 100, 2, 3).paint(wall, patch());
        int coverage = Texel.coverage(wall.get(16, 16));
        assertTrue(coverage == 3 || coverage == 4);
        assertEquals(NEON_RED, Texel.paint(wall.get(16, 16)));
        for (int puff = 0; puff < 20; puff++) {
            Spot.cleaning(Spot.Tool.WATER, 128, 128, 100, 2, puff).paint(wall, patch());
        }
        assertEquals(Texel.BARE, wall.get(16, 16));
        Spot.cleaning(Spot.Tool.ERASER, 0, 0, 20, 1, 0).paint(wall, patch());
        assertEquals(Texel.BARE, wall.get(0, 0));
        assertEquals(Texel.of(NEON_RED, 5), wall.get(3, 0));
    }

    /** A mod may have its plants any distance from their place. */
    @Test
    void aSpotMovedFarAwayTouchesNothing() {
        Spot spot = new Spot(447, 128, Spot.MAX_RADIUS, NEON_RED, 5, 1);
        assertFalse(spot.moved(77, 0).touches());
        assertFalse(spot.moved(0, -5000).touches());
    }

    private static Canvas wall(int texel) {
        Canvas wall = new Canvas();
        for (int at = 0; at < 1024; at++) {
            wall.set(at, Canvas.cell(texel, Painters.UNKNOWN));
        }
        return wall;
    }

    private static Patch patch() {
        return new Patch(new UUID(0, 0), new Track());
    }
}
