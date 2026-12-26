package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sprayart.paint.Dent.Eye;
import dev.sprayart.paint.Dent.Window;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** An eye sees the floor of a groove moved toward it, and the wall across from it, but not the one next to it. */
final class DentTest {
    private static final double TEXEL = 1.0 / Canvas.SIZE;
    private static final double[] WHOLE = {0, 0, 0, 1, 1, 1, 1, 0};
    private static final int GRAY = 0xFF808080;
    /** A square from the 8th texel up to the 24th, both ways. */
    private final Dent dent = dent(GrooveTest.painted(8, 24), null);

    /** A window as it was, with where it is on the canvas and what of the floor is there. */
    private record Part(double left, double right, double area, double floorLeft, double floorRight, double floorBottom,
        double ownLeft, double ownRight, int nextAcross, int nextDown) {
        static Part of(Window of) {
            return new Part(of.across(0), of.across(1), (of.across(1) - of.across(0)) * (of.down(1) - of.down(0)),
                of.floorAcross(0, false), of.floorAcross(1, false), of.floorDown(1, false), of.floorAcross(0, true),
                of.floorAcross(1, true), of.nextAcross(), of.nextDown());
        }
    }

    @Test
    void fromStraightAheadTheFloorIsInItsPlace() {
        List<Part> parts = seen(dent, eye(dent, 0.5, 3, 0.5));
        assertEquals(1, parts.size());
        assertEquals(8 * TEXEL, parts.get(0).floorLeft, TEXEL);
        assertEquals(24 * TEXEL, parts.get(0).floorBottom, TEXEL);
    }

    @Test
    void fromTheSideTheFarWallIsSeen() {
        Eye west = eye(dent, -1, 2, 0.5);
        Part part = seen(dent, west).get(0);
        assertTrue(part.floorLeft > 8.9 * TEXEL, "the edge hides the floor next to it");
        assertTrue(part.floorRight > 25 * TEXEL, "past the floor there is the wall");
        assertNull(dent.moved(west, 16 * Canvas.SIZE + 8));
        double[] moved = dent.moved(west, 16 * Canvas.SIZE + 20);
        assertTrue(moved[0] < -TEXEL && Math.abs(moved[1]) < TEXEL, "what is deeper seems nearer");
        assertEquals(0, dent.moved(west, 0)[0], "what is on the wall stays there");
    }

    @Test
    void theFloorIsNotMovedPastItsWalls() {
        Dent whole = dent(GrooveTest.painted(0, Canvas.SIZE), null);
        for (double x = -20; x < 20; x += 0.37) {
            for (Part part : seen(whole, eye(whole, x, 1.05, x / 4))) {
                assertEquals(part.left, part.floorLeft + part.nextAcross, Dent.MOST + 1e-9);
                assertEquals(part.right, part.floorRight + part.nextAcross, Dent.MOST + 1e-9);
            }
        }
    }

    @Test
    void eachOpeningIsDrawnOnce() {
        Canvas canvas = GrooveTest.painted(8, 24);
        canvas.set(31 * Canvas.SIZE + 31, Canvas.cell(Texel.of(14, Texel.FULL), Painters.UNKNOWN));
        Dent two = dent(canvas, null);
        assertEquals(2, two.size());
        for (double x : new double[] {-20, -3, 0.5, 4}) {
            double area = seen(two, eye(two, x, 1.5, 0.2)).stream().mapToDouble(Part::area).sum();
            assertEquals(16 * 16 + 1, area / TEXEL / TEXEL, 1e-6);
        }
    }

    @Test
    void pastTheEdgeTheNextCanvasIsSeen() {
        Dent whole = dent(GrooveTest.painted(0, Canvas.SIZE), null);
        List<Part> parts = seen(whole, eye(whole, -2, 2, 0.5));
        Part next = parts.stream().filter(part -> part.nextAcross == 1).findFirst().orElseThrow();
        Part before = parts.stream().filter(part -> part.nextAcross == 0).findFirst().orElseThrow();
        assertEquals(1, before.floorRight, 1e-9);
        assertEquals(0, next.floorLeft, 1e-9);
        assertTrue(next.floorRight > TEXEL && next.floorRight < 5 * TEXEL);
        assertTrue(next.ownLeft == next.ownRight && next.ownLeft < 1, "its own floor goes on as at the edge");
        assertTrue(parts.stream().noneMatch(part -> part.nextAcross < 0));
    }

    @Test
    void anotherGrooveInTheNextCanvasIsNotSeen() {
        Dent whole = dent(GrooveTest.painted(0, Canvas.SIZE), null);
        List<Boolean> own = new ArrayList<>();
        List<Boolean> other = new ArrayList<>();
        whole.draw(eye(whole, -2, 2, 0.5), new Window(), window -> own.add(whole.isOpenIn(window)));
        whole.draw(eye(whole, -2, 2, 0.5), new Window(), window -> other.add(dent.isOpenIn(window)));
        assertFalse(own.contains(false));
        assertEquals(1, Collections.frequency(other, true), "it begins too far from the edges");
    }

    @Test
    void theNextCanvasIsOnTheSamePlane() {
        Face.Cell block = new Face.Cell(5, 6, 7);
        for (Face face : Face.values()) {
            Face.Cell next = face.beside(block, 1, -1);
            assertEquals(face.depth(block), face.depth(next));
            double x = next.x() + 0.5;
            double y = next.y() + 0.5;
            double z = next.z() + 0.5;
            assertEquals(Spot.BLOCK, face.across(x, y, z) - face.across(5.5, 6.5, 7.5));
            assertEquals(-Spot.BLOCK, face.down(x, y, z) - face.down(5.5, 6.5, 7.5));
        }
    }

    @Test
    void wallsHaveThePaintBesideThem() {
        Floor floor = new Groove(GrooveTest.painted(8, 24), 1).floor(dent);
        assertEquals(Texel.of(14, Texel.FULL), floor.paint().get(7, 16));
        assertEquals(Texel.of(14, Texel.FULL), floor.paint().get(29, 16));
        assertEquals(Texel.BARE, floor.paint().get(31, 16));
        assertEquals(0, floor.seen(31, 16, 0));
        int above = floor.seen(16, 7, GRAY) & 255;
        int beside = floor.seen(24, 16, GRAY) & 255;
        int below = floor.seen(16, 24, GRAY) & 255;
        int darkest = floor.seen(16, 8, GRAY) & 255;
        assertTrue(above < beside && beside < below && below < darkest, "each is darker than any of the floor");
        assertEquals(beside, floor.seen(29, 16, GRAY) & 255);
    }

    @Test
    void farOffAndFromBehindThereIsNone() {
        assertNull(eye(dent, 0.5, 0.9, 0.5));
        assertNull(eye(dent, 30, 2, 0.5));
        assertNotNull(eye(dent, 20, 2, 0.5));
        assertEquals(0, eye(dent, 24.4, 1.5, 0.5).share(), 1e-3);
        assertNull(eye(dent, 5, 2, 0.5).until(4));
        assertNull(eye(dent, 0.5, 2, 0.5).until(0));
    }

    @Test
    void onlyWhatIsFlatHasOpenings() {
        double[] layer = {0, 0.25, 0, 0, 0.25, 1, 1, 0.25, 1, 1, 0.25, 0};
        Dent low = dent(GrooveTest.painted(8, 24), relief(layer));
        assertEquals(0.75, low.plane(), 1e-9);
        assertNotNull(eye(low, 0.5, 0.5, 0.5));
        double[] half = {0, 1, 0, 0, 1, 1, 0.5, 1, 1, 0.5, 1, 0};
        Groove groove = new Groove(two(), 1);
        Dent left = groove.dent(relief(half));
        double right = seen(left, new Eye(0.5, 0.5, 0, 1)).stream().mapToDouble(Part::right).max().orElseThrow();
        assertEquals(0.5, right, 1e-9);
        assertEquals(Texel.of(14, Texel.FULL), groove.floor(left).paint().get(17, 16), "paint in the air is not seen");
        double[] slope = {0, 0.75, 0, 0, 1, 1, 1, 1, 1, 1, 0.75, 0};
        assertNull(dent(GrooveTest.painted(8, 24), relief(slope)));
    }

    /** Red on the left half and white on the right. */
    private static Canvas two() {
        Canvas canvas = GrooveTest.painted(0, Canvas.SIZE);
        for (int at = 0; at < Canvas.TEXELS; at++) {
            int paint = at % Canvas.SIZE < Canvas.SIZE / 2 ? 14 : 0;
            canvas.set(at, Canvas.cell(Texel.of(paint, Texel.FULL), Painters.UNKNOWN));
        }
        return canvas;
    }

    private static Relief relief(double[] corners) {
        return Relief.of(Piece.of(Face.UP, corners, WHOLE, new Pattern(1, new int[] {-1}), true));
    }

    private static Dent dent(Canvas paint, Relief relief) {
        return new Groove(paint, 1).dent(relief);
    }

    private static Eye eye(Dent dent, double x, double y, double z) {
        Eye eye = dent.eye(Face.UP, x, y, z);
        return eye == null ? null : eye.until(Dent.FAR);
    }

    private static List<Part> seen(Dent dent, Eye eye) {
        List<Part> parts = new ArrayList<>();
        dent.draw(eye, new Window(), window -> parts.add(Part.of(window)));
        return parts;
    }
}
