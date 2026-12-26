package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Paint lies on the parts of a block's model as if sprayed from straight ahead. */
final class PieceTest {
    private static final double NEAR = 1e-9;
    private static final double[] WHOLE = {0, 0, 0, 1, 1, 1, 1, 0};
    private static final Pattern SOLID = new Pattern(1, new int[] {-1});

    @Test
    void aWholeFaceHasTheWholeCanvas() {
        for (Face face : Face.values()) {
            List<Piece> pieces = Piece.of(face, square(face, 0, 1, 0, 1, 0), WHOLE, SOLID, true);
            assertEquals(1, pieces.size());
            Piece piece = pieces.get(0);
            assertCorners(piece, 0, 0, 0, 1, 1, 1, 1, 0);
            assertEquals(0, piece.within(), NEAR);
            assertFalse(piece.isSlanted());
            assertTrue(Relief.of(pieces).isCube(false));
        }
    }

    @Test
    void partsThatFaceAnotherWayHaveNone() {
        for (Face face : Face.values()) {
            for (Face other : Face.values()) {
                int pieces = Piece.of(face, square(other, 0, 1, 0, 1, 0), WHOLE, SOLID, true).size();
                assertEquals(face == other ? 1 : 0, pieces, face + " " + other);
            }
        }
    }

    @Test
    void aStepHasItsPartOfTheCanvas() {
        List<Piece> pieces = Piece.of(Face.NORTH, square(Face.NORTH, 0, 1, 0, 0.5, 0.5), WHOLE, SOLID, true);
        assertCorners(pieces.get(0), 0, 0, 0, 0.5, 1, 0.5, 1, 0);
        assertEquals(0.5, pieces.get(0).within(), NEAR);
        Relief relief = Relief.of(pieces);
        assertEquals(0.5, relief.depth(texel(16, 8)), NEAR);
        assertTrue(Double.isNaN(relief.depth(texel(16, 24))));
        assertFalse(relief.isCube(true));
    }

    @Test
    void aLeafAcrossTheBlockHasPaintFromTwoSides() {
        double[] leaf = {1, 1, 0, 1, 0, 0, 0, 0, 1, 0, 1, 1};
        List<Face> painted = Arrays.stream(Face.values())
            .filter(face -> !Piece.of(face, leaf, WHOLE, SOLID, true).isEmpty()).toList();
        assertEquals(2, painted.size(), painted::toString);
        for (Face face : painted) {
            Piece piece = Piece.of(face, leaf, WHOLE, SOLID, true).get(0);
            assertTrue(piece.isSlanted());
            assertEquals(1, piece.within(), NEAR);
            Relief relief = Relief.of(List.of(piece));
            double depth = relief.depth(texel(16, 16));
            assertEquals(0.5, depth, 1.0 / Canvas.SIZE);
            assertEquals(depth - 2.0 / Canvas.SIZE, relief.nearest(texel(16, 16), 2), 1e-6);
        }
    }

    @Test
    void whatHangsOverGoesOnAsInAMirror() {
        // From 0.625 to 1.25 blocks up, as a snowman's head is.
        double[] head = square(Face.NORTH, 0.25, 0.75, -0.25, 0.375, 0.2);
        List<Piece> pieces = Piece.of(Face.NORTH, head, WHOLE, SOLID, true);
        assertEquals(2, pieces.size());
        assertCorners(pieces.get(0), 0.25, 0.25, 0.25, 0, 0.75, 0, 0.75, 0.25);
        assertCorners(pieces.get(1), 0.25, 0, 0.25, 0.375, 0.75, 0.375, 0.75, 0);
        assertEquals(1.25, pieces.get(0).at(0, 1), NEAR);
        assertEquals(1, pieces.get(0).at(1, 1), NEAR);
        assertEquals(1, pieces.get(1).at(0, 1), NEAR);
        assertEquals(0.625, pieces.get(1).at(1, 1), NEAR);
    }

    @Test
    void whatIsFarOffOrTurnedIsOnTheCanvasToo() {
        for (Piece piece : Piece.of(Face.UP, square(Face.UP, -1.6, 2.4, 1.2, 1.7, 0), WHOLE, SOLID, true)) {
            assertOnCanvas(piece);
        }
        double[] turned = {0.5, -0.3, 0, -0.3, 0.5, 0, 0.5, 1.3, 0, 1.3, 0.5, 0};
        List<Piece> pieces = Piece.of(Face.NORTH, turned, WHOLE, SOLID, true).isEmpty()
            ? Piece.of(Face.SOUTH, turned, WHOLE, SOLID, true) : Piece.of(Face.NORTH, turned, WHOLE, SOLID, true);
        assertEquals(1, pieces.size());
        assertOnCanvas(pieces.get(0));
    }

    @Test
    void paintKeepsOutOfHoles() {
        // On the left a hole over a dark leaf, and on the right a bright leaf over a hole.
        Pattern leaves = new Pattern(2, new int[] {0, 0xFFC0C0C0, 0xFF606060, 0});
        assertTrue(leaves.hasHoles());
        Effect holes = holes(Piece.of(Face.EAST, square(Face.EAST, 0, 1, 0, 1, 0), WHOLE, leaves, true));
        int far = Canvas.SIZE - 1;
        assertEquals(0, holes.seen(0, 0, -1));
        assertEquals(-1, holes.seen(far, 0, -1));
        int dark = holes.seen(0, far, -1);
        assertEquals(0xFF, dark >>> 24);
        assertEquals(185, dark & 255, 2);
        assertEquals(0, holes.seen(far, far, -1));
        Effect half = holes(Piece.of(Face.EAST, square(Face.EAST, 0, 1, 0.5, 1, 0), WHOLE, leaves, true));
        assertEquals(0, half.seen(far, 0, -1), "nothing of the block is there");
        assertEquals(-1, half.seen(far, Canvas.SIZE / 2, -1));
    }

    @Test
    void theFrontDecidesWhereThereIsPaint() {
        Pattern leftOnly = new Pattern(2, new int[] {-1, 0});
        List<Piece> pieces = new ArrayList<>(
            Piece.of(Face.WEST, square(Face.WEST, 0, 1, 0, 1, 0.5), WHOLE, SOLID, true));
        pieces.addAll(Piece.of(Face.WEST, square(Face.WEST, 0, 1, 0, 1, 0.2), WHOLE, leftOnly, true));
        Relief relief = Relief.of(pieces);
        assertEquals(255, relief.shade(texel(3, 9)));
        assertEquals(0, relief.shade(texel(30, 9)), "the hole of the one before");
        assertEquals(0.2, relief.depth(texel(30, 9)), 1e-6);
        assertEquals(0.5, relief.within(), NEAR);
        assertTrue(relief.hasHoles());
    }

    @Test
    void whatIsOnTheSamePlaceIsDrawnOnce() {
        List<Piece> pieces = new ArrayList<>(
            Piece.of(Face.SOUTH, square(Face.SOUTH, 0, 1, 0, 1, 0), WHOLE, new Pattern(1, new int[] {0}), true));
        pieces.addAll(Piece.of(Face.SOUTH, square(Face.SOUTH, 0, 1, 0, 1, 0), WHOLE, SOLID, true));
        Relief relief = Relief.of(pieces);
        assertEquals(1, relief.pieces().size());
        assertEquals(255, relief.shade(texel(5, 5)));
    }

    @Test
    void whatHangsOverALittleIsNotCut() {
        double[] wide = square(Face.UP, -0.0006, 1.0006, -0.0006, 1.0006, 0);
        List<Piece> pieces = Piece.of(Face.UP, wide, WHOLE, SOLID, true);
        assertEquals(1, pieces.size());
        assertCorners(pieces.get(0), 0, 0, 0, 1, 1, 1, 1, 0);
    }

    /** A bevel faces three sides as much as each other. */
    @Test
    void everyPartHasPaintFromSomewhere() {
        double[] bevel = {0, 1, 0, 0, 0, 1, 0.5, 0, 0.5, 0.5, 1, -0.5};
        long painted = Arrays.stream(Face.values())
            .filter(face -> !Piece.of(face, bevel, WHOLE, SOLID, true).isEmpty()).count();
        assertEquals(3, painted);
    }

    @Test
    void mistakesInAModelDoNoHarm() {
        for (double wrong : new double[] {Double.NaN, Double.POSITIVE_INFINITY, 1e16, 4096}) {
            double[] corners = square(Face.UP, 0, 1, 0, 1, 0);
            corners[3] = wrong;
            assertTrue(Piece.of(Face.UP, corners, WHOLE, SOLID, true).isEmpty());
        }
        assertTrue(Piece.of(Face.UP, new double[12], WHOLE, SOLID, true).isEmpty());
        List<Piece> many = new ArrayList<>();
        for (int at = 0; at < 200; at++) {
            many.addAll(Piece.of(Face.UP, square(Face.UP, 0, 1, 0, 0.001 * (at + 1), 0.004 * at), WHOLE, SOLID, true));
        }
        Relief relief = Relief.of(many);
        assertEquals(Relief.MOST, relief.pieces().size());
        assertEquals(0.796, relief.within(), NEAR, "the largest are drawn");
    }

    private static int texel(int x, int y) {
        return y * Canvas.SIZE + x;
    }

    private static Effect holes(List<Piece> pieces) {
        return new Holes(Relief.of(pieces), Effect.NONE);
    }

    /** A square on a face, given by its place on the canvas, with its corners against the clock from the upper left. */
    /** It is hidden behind the cube but for what is above it. */
    @Test
    void aCubeWithAHeadIsNotOnlyACube() {
        List<Piece> pieces = new ArrayList<>(
            Piece.of(Face.NORTH, square(Face.NORTH, 0, 1, 0, 1, 0), WHOLE, SOLID, true));
        pieces.addAll(Piece.of(Face.NORTH, square(Face.NORTH, 0.2, 0.8, 0.2, 0.8, 0.2), WHOLE, SOLID, true));
        assertTrue(Relief.of(pieces).isCube(false));
        pieces.addAll(Piece.of(Face.NORTH, square(Face.NORTH, 0.2, 0.8, -0.25, 0.8, 0.2), WHOLE, SOLID, true));
        assertFalse(Relief.of(pieces).isCube(false));
        // A bow that is hardly before it.
        assertFalse(Relief.of(List.of(pieces.get(0),
            Piece.of(Face.NORTH, square(Face.NORTH, 0, 1, 0, 1, -0.0002), WHOLE, SOLID, true).get(0))).isCube(false));
    }

    /** A trim that leans out of the cube with one edge and goes into it with the other. */
    @Test
    void aCubeWithALeaningTrimIsNotOnlyACube() {
        double[] trim = square(Face.NORTH, 0.2, 0.8, 0.2, 0.8, 0.05);
        assertTrue(Relief.of(List.of(whole(), Piece.of(Face.NORTH, trim, WHOLE, SOLID, true).get(0))).isCube(false));
        // The z of two corners side by side.
        trim[2] = -0.08;
        trim[5] = -0.08;
        assertFalse(Relief.of(List.of(whole(), Piece.of(Face.NORTH, trim, WHOLE, SOLID, true).get(0))).isCube(false));
    }

    private static Piece whole() {
        return Piece.of(Face.NORTH, square(Face.NORTH, 0, 1, 0, 1, 0), WHOLE, SOLID, true).get(0);
    }

    @Test
    void aTextureWithNothingOnItIsAHole() {
        Pattern nothing = new Pattern(1, new int[] {0});
        assertTrue(nothing.hasHoles());
        assertEquals(0, nothing.shade(0.5, 0.5));
    }

    private static double[] square(Face face, double left, double right, double top, double bottom, double within) {
        double[] across = {left, left, right, right};
        double[] down = {top, bottom, bottom, top};
        double[] corners = new double[12];
        for (int at = 0; at < corners.length; at++) {
            int axis = at % 3;
            boolean normal = Math.abs(face.point(axis, 0, 0) - face.point(axis, 1, 1)) < NEAR;
            double on = face.point(axis, across[at / 3], down[at / 3]);
            corners[at] = !normal ? on : on > 0 ? 1 - within : within;
        }
        return corners;
    }

    private static void assertCorners(Piece piece, double... acrossAndDown) {
        for (int corner = 0; corner < Piece.CORNERS; corner++) {
            assertEquals(acrossAndDown[corner * 2], piece.across(corner), NEAR, "across " + corner);
            assertEquals(acrossAndDown[corner * 2 + 1], piece.down(corner), NEAR, "down " + corner);
        }
    }

    private static void assertOnCanvas(Piece piece) {
        for (int corner = 0; corner < Piece.CORNERS; corner++) {
            assertTrue(Math.min(piece.across(corner), piece.down(corner)) >= 0);
            assertTrue(Math.max(piece.across(corner), piece.down(corner)) <= 1);
        }
    }
}
