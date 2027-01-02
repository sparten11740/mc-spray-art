package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Paint is where it was on a block that is turned. */
final class TurnTest {
    private static final Turn QUARTER = new Turn(1);
    private static final int LAST = Canvas.SIZE - 1;
    private static final int TEXEL = Texel.of(3, Texel.FULL);

    private static Canvas canvas(int x, int y) {
        Canvas canvas = new Canvas();
        canvas.set(y * Canvas.SIZE + x, Canvas.cell(TEXEL, Painters.number(new UUID(1, 2))));
        return canvas;
    }

    @Test
    void northGoesToWhereItIsTurned() {
        assertEquals(new Turn(0), Turn.northTo(0, -1));
        assertEquals(QUARTER, Turn.northTo(1, 0));
        assertEquals(new Turn(2), Turn.northTo(0, 1));
        assertEquals(new Turn(3), Turn.northTo(-1, 0));
    }

    @Test
    void facesGoAroundAndFloorsStay() {
        assertEquals(Face.EAST, QUARTER.face(Face.NORTH));
        assertEquals(Face.NORTH, QUARTER.face(Face.WEST));
        assertEquals(Face.EAST, new Turn(3).face(Face.SOUTH));
        assertEquals(Face.UP, QUARTER.face(Face.UP));
        assertEquals(Face.DOWN, QUARTER.face(Face.DOWN));
    }

    @Test
    void onlyFloorsAndCeilingsLookTurned() {
        assertTrue(QUARTER.turns(Face.UP));
        assertTrue(QUARTER.turns(Face.DOWN));
        assertFalse(QUARTER.turns(Face.NORTH));
        assertFalse(new Turn(0).turns(Face.UP));
    }

    /** North is at the top of a floor, and south at the top of a ceiling. */
    @Test
    void theNorthwestOfAFloorGoesToTheNortheast() {
        Canvas floor = QUARTER.canvas(Face.UP, canvas(0, 0));
        assertEquals(TEXEL, floor.get(LAST, 0));
        assertEquals(new UUID(1, 2), floor.painter(LAST, 0));
        assertEquals(TEXEL, QUARTER.canvas(Face.DOWN, canvas(0, LAST)).get(LAST, LAST));
    }

    @Test
    void fourQuartersAreNoTurn() {
        for (Face face : new Face[] {Face.UP, Face.DOWN}) {
            Canvas before = canvas(5, 20);
            Canvas after = before;
            for (int quarter = 0; quarter < 4; quarter++) {
                after = QUARTER.canvas(face, after);
            }
            assertArrayEquals(before.cells(), after.cells());
            assertArrayEquals(new Turn(3).canvas(face, before).cells(),
                QUARTER.canvas(face, new Turn(2).canvas(face, before)).cells());
        }
    }

    @Test
    void paintMovesToAnotherChunk() {
        ChunkPaint from = new ChunkPaint();
        ChunkPaint to = new ChunkPaint();
        int key = ChunkPaint.key(1, 64, 2, Face.UP.ordinal());
        int toKey = ChunkPaint.key(9, 70, 9, Face.UP.ordinal());
        UUID painter = new UUID(1, 2);
        assertTrue(from.paint(key, new Spot(64, 64, 32, 3, Texel.FULL, 0), new Patch(painter, new Track())));
        long[] turned = QUARTER.canvas(Face.UP, from.get(key)).cells();
        assertTrue(from.move(key, to, toKey, QUARTER));
        assertTrue(from.isEmpty());
        assertNull(from.get(key));
        assertArrayEquals(turned, to.get(toKey).cells());
        assertFalse(from.move(key, to, toKey, QUARTER));
        assertArrayEquals(turned, ChunkPaint.load(to.save()).get(toKey).cells());
    }
}
