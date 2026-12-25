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

    @Test
    void everyTexelReadsBack() {
        Set<Byte> seen = new HashSet<>(Set.of(Texel.BARE));
        for (int kind = 0; kind < Texel.COLORS * 2 * Texel.FULL; kind++) {
            int color = kind / 14;
            boolean fluorescent = kind / 7 % 2 == 1;
            int coverage = kind % 7 + 1;
            byte texel = Texel.of(color, fluorescent, coverage);
            assertTrue(seen.add(texel) && Texel.valid(texel));
            assertEquals(color, Texel.color(texel));
            assertEquals(fluorescent, Texel.fluorescent(texel));
            assertEquals(coverage, Texel.coverage(texel));
        }
        assertFalse(Texel.valid((byte) 225));
    }

    @Test
    void paintBuildsUpAndOtherPaintTakesOverByChance() {
        byte solid = Texel.of(RED, false, 7);
        assertEquals(Texel.of(RED, false, 5), Texel.sprayed(Texel.of(RED, false, 3), RED, false, 2, 255));
        assertEquals(solid, Texel.sprayed(solid, RED, false, 4, 0));
        assertEquals(solid, Texel.sprayed(solid, 0, false, 1, 255));
        assertEquals(Texel.of(0, false, 7), Texel.sprayed(solid, 0, false, 1, 0));
        assertEquals(Texel.of(0, false, 7), Texel.sprayed(solid, 0, false, 7, 255));
        assertEquals(solid, Texel.sprayed(solid, RED, true, 1, 255));
    }

    @Test
    void otherPaintNeverThinsAWallAndCoversItInTheEnd() {
        for (int strength : new int[] {1, 3, 6}) {
            Canvas wall = wall(Texel.of(11, false, 7));
            for (int puff = 0; puff < 100; puff++) {
                new Spot(128, 128, 100, RED, false, strength, puff).paint(wall, patch());
            }
            for (int at = 0; at < 1024; at++) {
                assertEquals(7, Texel.coverage(wall.get(at % 32, at / 32)));
            }
            assertEquals(RED, Texel.color(wall.get(16, 16)), "strength " + strength);
        }
    }

    @Test
    void aSpotIsDenseInTheMiddleAndEndsAtItsRadius() {
        Canvas canvas = new Canvas();
        assertTrue(canvas.isBare());
        assertTrue(new Spot(128, 128, 64, RED, false, 7, 1).paint(canvas, patch()));
        assertTrue(Texel.coverage(canvas.get(16, 16)) >= 6);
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
        new Spot(128, 128, 60, RED, false, 5, 9).paint(whole, patch());
        Canvas left = new Canvas();
        Canvas right = new Canvas();
        Spot onEdge = new Spot(256, 128, 60, RED, false, 5, 9);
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
        assertTrue(new Spot(250, 9, 60, RED, true, 7, 1).seenFrom(1, 0).fluorescent());
        assertFalse(new Spot(-50, -50, 60, RED, false, 5, 9).touches());
        assertTrue(new Spot(-40, -40, 60, RED, false, 5, 9).touches());
    }

    @Test
    void aSpotOutOfBoundsIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 0, 129, RED, false, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Spot(Integer.MIN_VALUE, 0, 1, RED, false, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 100_000, 1, RED, false, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 0, 1, 16, false, 1, 0));
    }

    @Test
    void waterThinsPaintAndTheEraserCutsCleanly() {
        Canvas wall = wall(Texel.of(RED, true, 7));
        Spot.cleaning(Spot.Tool.WATER, 128, 128, 100, 2, 3).paint(wall, patch());
        int coverage = Texel.coverage(wall.get(16, 16));
        assertTrue(coverage == 5 || coverage == 6);
        assertTrue(Texel.fluorescent(wall.get(16, 16)));
        for (int puff = 0; puff < 20; puff++) {
            Spot.cleaning(Spot.Tool.WATER, 128, 128, 100, 2, puff).paint(wall, patch());
        }
        assertEquals(Texel.BARE, wall.get(16, 16));
        Spot.cleaning(Spot.Tool.ERASER, 0, 0, 20, 1, 0).paint(wall, patch());
        assertEquals(Texel.BARE, wall.get(0, 0));
        assertEquals(Texel.of(RED, true, 7), wall.get(3, 0));
    }

    private static Canvas wall(byte texel) {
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
