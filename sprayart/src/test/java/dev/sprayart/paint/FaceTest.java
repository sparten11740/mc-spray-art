package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sprayart.paint.Face.Cell;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Where paint lands in the world. Players' murals would turn or mirror if any of this changed. */
final class FaceTest {
    /** The faces are in the game's order, as keys hold them by their index. */
    @Test
    void theOrderIsTheGames() {
        net.minecraft.core.Direction[] directions = net.minecraft.core.Direction.values();
        for (Face face : Face.values()) {
            assertEquals(directions[face.ordinal()].name(), face.name());
            assertEquals(face.ordinal(), directions[face.ordinal()].get3DDataValue());
        }
    }

    /** In the block at 0 0 0, the point a quarter from the left and an eighth from the top of each face. */
    @Test
    void everyFaceReadsLeftToRightAndTopToBottom() {
        assertPoint(Face.SOUTH, 0.25, 0.875, 1);
        assertPoint(Face.NORTH, 0.75, 0.875, 0);
        assertPoint(Face.WEST, 0, 0.875, 0.25);
        assertPoint(Face.EAST, 1, 0.875, 0.75);
        assertPoint(Face.UP, 0.25, 1, 0.125);
        assertPoint(Face.DOWN, 0.25, 0, 0.875);
    }

    private static void assertPoint(Face face, double x, double y, double z) {
        assertEquals(64, Math.floorMod(face.across(x, y, z), 256L), face + " across");
        assertEquals(32, Math.floorMod(face.down(x, y, z), 256L), face + " down");
    }

    @Test
    void everyPointLeadsBackToItsBlock() {
        for (Face face : Face.values()) {
            for (Cell block : new Cell[] {new Cell(0, 0, 0), new Cell(-1, -64, -1), new Cell(29_999_983, 319, -7)}) {
                long across = face.across(block.x() + 0.4, block.y() + 0.4, block.z() + 0.4);
                long down = face.down(block.x() + 0.4, block.y() + 0.4, block.z() + 0.4);
                assertEquals(block, face.block(face.depth(block), Math.floorDiv(across, 256L),
                    Math.floorDiv(down, 256L)), face.name());
            }
        }
    }

    /** The corners a renderer draws must be where the points above are. */
    @Test
    void theCornersMatchThePoints() {
        for (Face face : Face.values()) {
            double[] corner = new double[3];
            for (int axis = 0; axis < 3; axis++) {
                double left = face.corner(axis, false, false);
                corner[axis] = left + (face.corner(axis, true, false) - left) * 0.25
                    + (face.corner(axis, false, true) - left) * 0.125;
            }
            assertPoint(face, corner[0], corner[1], corner[2]);
        }
    }

    @Test
    void aPuffOnACornerReachesFourBlocks() {
        Map<Cell, Spot> reached = new HashMap<>();
        Brush brush = new Brush(Spot.Tool.CAN, 100, 3, false, 7);
        brush.puff(new Brush.Point(Face.SOUTH, 9, 256 * 4 + 2, 256 * -70 + 2), 1, reached::put);
        assertEquals(java.util.Set.of(new Cell(3, 69, 9), new Cell(4, 69, 9), new Cell(3, 70, 9), new Cell(4, 70, 9)),
            reached.keySet());
        assertEquals(258, reached.get(new Cell(3, 69, 9)).u());
        assertEquals(2, reached.get(new Cell(4, 69, 9)).u());
    }

    @Test
    void aLineHasNoGapsUntilItIsTooLong() {
        Brush brush = new Brush(Spot.Tool.CAN, 30, 3, false, 7);
        Brush.Point from = new Brush.Point(Face.UP, 0, 10, 128);
        assertEquals(1, brush.line(from, from, 16, 1, (block, spot) -> { }));
        Canvas canvas = new Canvas();
        Patch patch = new Patch(new java.util.UUID(0, 0), new Track());
        brush.line(from, new Brush.Point(Face.UP, 0, 160, 128), 16, 1, (block, spot) -> spot.paint(canvas, patch));
        for (int x = 3; x < 20; x++) {
            assertTrue(Texel.coverage(canvas.get(x, 16)) > 0, "a gap at " + x);
        }
        assertEquals(16, brush.line(from, new Brush.Point(Face.UP, 0, 5000, 128), 16, 1, (block, spot) -> { }));
    }
}
