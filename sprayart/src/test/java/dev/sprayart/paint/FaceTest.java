package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sprayart.paint.Face.Cell;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
            assertPoint(face, face.point(0, 0.25, 0.125), face.point(1, 0.25, 0.125), face.point(2, 0.25, 0.125));
        }
    }

    /** Not even the widest spot is too far off a canvas that it may be on, wherever in a block it lands. */
    @Test
    void theWidestPuffFitsWhereverItLands() {
        Brush brush = new Brush(Spot.Tool.WATER, Spot.MAX_RADIUS, 0, 3);
        for (int at = 0; at < 256; at++) {
            Map<Cell, Spot> reached = new HashMap<>();
            brush.puff(new Brush.Point(Face.SOUTH, 9, 256 * 4 + at, 256 * -70 + 255 - at), 1, reached::put);
            assertTrue(reached.containsKey(new Cell(4, 69, 9)) && reached.size() <= 9);
        }
    }

    @Test
    void aPuffOnACornerReachesFourBlocks() {
        Map<Cell, Spot> reached = new HashMap<>();
        Brush brush = new Brush(Spot.Tool.CAN, 100, 3, 5);
        brush.puff(new Brush.Point(Face.SOUTH, 9, 256 * 4 + 2, 256 * -70 + 2), 1, reached::put);
        assertEquals(Set.of(new Cell(3, 69, 9), new Cell(4, 69, 9), new Cell(3, 70, 9), new Cell(4, 70, 9)),
            reached.keySet());
        assertEquals(258, reached.get(new Cell(3, 69, 9)).u());
        assertEquals(2, reached.get(new Cell(4, 69, 9)).u());
    }

    @Test
    void aLineHasNoGapsUntilItIsTooLong() {
        Brush brush = new Brush(Spot.Tool.CAN, 30, 3, 5);
        Brush.Point from = new Brush.Point(Face.UP, 0, 10, 128);
        assertEquals(1, puffs(brush, from, from));
        Canvas canvas = new Canvas();
        Patch patch = new Patch(new java.util.UUID(0, 0), new Track());
        brush.line(from, new Brush.Point(Face.UP, 0, 160, 128), 16, 1, (block, spot) -> spot.paint(canvas, patch));
        for (int x = 3; x < 20; x++) {
            assertTrue(Texel.coverage(canvas.get(x, 16)) > 0, "a gap at " + x);
        }
        assertEquals(16, puffs(brush, from, new Brush.Point(Face.UP, 0, 5000, 128)));
    }

    /** The server and the client may have counted other puffs before, and still have the same speckles. */
    @Test
    void aPointHasItsOwnSpeckles() {
        Brush brush = new Brush(Spot.Tool.CAN, 30, 3, 5);
        Brush.Point from = new Brush.Point(Face.UP, 0, 10, 128);
        Brush.Point to = new Brush.Point(Face.UP, 0, 160, 128);
        List<Integer> seeds = new ArrayList<>();
        brush.puff(to, 0, (block, spot) -> seeds.add(spot.seed()));
        brush.puff(to, 1, (block, spot) -> seeds.add(spot.seed()));
        brush.puff(from, 0, (block, spot) -> seeds.add(spot.seed()));
        assertEquals(3, Set.copyOf(seeds).size());
        List<Integer> line = new ArrayList<>();
        brush.line(from, to, 16, 0, (block, spot) -> line.add(spot.seed()));
        assertEquals(seeds.get(0), line.get(line.size() - 1));
    }

    private static int puffs(Brush brush, Brush.Point from, Brush.Point to) {
        Set<Integer> seeds = new HashSet<>();
        brush.line(from, to, 16, 0, (block, spot) -> seeds.add(spot.seed()));
        return seeds.size();
    }
}
