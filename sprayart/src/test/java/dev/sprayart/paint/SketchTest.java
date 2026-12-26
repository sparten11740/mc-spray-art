package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sprayart.paint.Sketch.Answer;
import org.junit.jupiter.api.Test;

/** What a painter sees between their own spots and the server's answers. */
class SketchTest {
    private static final int LEFT = 60;
    private static final int RIGHT = 200;
    private final Sketch sketch = new Sketch();

    private static Spot spot(int across) {
        Spot[] spot = new Spot[1];
        Brush brush = new Brush(Spot.Tool.CAN, 40, 3, 5);
        brush.puff(new Brush.Point(Face.SOUTH, 0, across, -128), 0, (block, each) -> spot[0] = each);
        return spot[0];
    }

    /** How the server sends a canvas with these spots on it. */
    private static byte[] look(Spot... spots) {
        Canvas canvas = new Canvas();
        for (Spot spot : spots) {
            spot.paint(canvas);
        }
        return look(canvas);
    }

    private static byte[] look(Canvas canvas) {
        byte[] texels = new byte[Canvas.TEXELS];
        for (int at = 0; at < texels.length; at++) {
            texels[at] = canvas.get(at % Canvas.SIZE, at / Canvas.SIZE);
        }
        return Packing.pack(texels);
    }

    private void assertSeen(Spot... spots) {
        assertArrayEquals(look(spots), look(sketch.seen()));
    }

    @Test
    void aGuessIsSeenUntilTheServerAnswers() {
        assertTrue(sketch.isBare());
        assertTrue(sketch.guess(1, spot(LEFT)));
        assertSeen(spot(LEFT));
        assertFalse(sketch.isBare());
        sketch.tell(look(spot(LEFT)));
        assertEquals(Answer.PAINTED, sketch.answered(1));
        assertSeen(spot(LEFT));
        assertFalse(sketch.isGuessed());
        assertEquals(Answer.NONE, sketch.answered(2));
    }

    @Test
    void laterGuessesStayOnWhatTheServerTells() {
        sketch.guess(1, spot(LEFT));
        sketch.guess(2, spot(RIGHT));
        sketch.tell(look(spot(LEFT)));
        assertEquals(Answer.PAINTED, sketch.answered(1));
        assertTrue(sketch.isGuessed());
        assertSeen(spot(LEFT), spot(RIGHT));
    }

    @Test
    void whatTheServerRefusesGoes() {
        sketch.guess(1, spot(LEFT));
        assertEquals(Answer.REFUSED, sketch.answered(1));
        assertTrue(sketch.isBare());
        assertSeen();
    }

    @Test
    void aSpotThatDoesNothingIsNoGuess() {
        Spot spot = spot(LEFT);
        Canvas full = new Canvas();
        // The same spot again and again covers all it reaches.
        while (spot.paint(full)) {
            assertFalse(full.isBare());
        }
        sketch.tell(look(full));
        assertFalse(sketch.guess(1, spot));
        assertFalse(sketch.isGuessed());
    }
}
