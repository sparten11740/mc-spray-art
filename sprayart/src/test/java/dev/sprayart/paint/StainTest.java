package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Paint on a player builds up, wears off, and is told no more often than needed. */
final class StainTest {
    private static final Paint RED = Paint.of(1);
    private static final Paint BLUE = Paint.of(2);

    private static Stain sprayed(Paint paint, int ticks) {
        Stain stain = Stain.none(paint);
        for (int tick = 0; tick < ticks; tick++) {
            stain = stain.sprayed(paint, false);
        }
        return stain;
    }

    @Test
    void aSecondOfPaintLastsTheLongest() {
        assertTrue(Stain.none(RED).isGone());
        assertEquals(1, sprayed(RED, 20).share());
        assertEquals(sprayed(RED, 20), sprayed(RED, 100));
        Stain stain = sprayed(RED, 20);
        for (int tick = 1; tick < Stain.LONGEST; tick++) {
            stain = stain.worn();
            assertFalse(stain.isGone());
        }
        assertTrue(stain.worn().isGone());
        assertTrue(stain.worn().worn().isGone());
        assertTrue(sprayed(RED, 20).washed().isGone());
    }

    /** So that nobody harmless can keep there what an enemy put there. */
    @Test
    void theEdgeWearsOffByItself() {
        Stain stain = sprayed(RED, 10).sprayed(BLUE, true);
        assertEquals(BLUE, stain.paint());
        assertEquals(stain.share() / 11, stain.edgeShare(), 1e-9);
        while (stain.edge() > 0) {
            int before = stain.edge();
            stain = stain.sprayed(RED, false).worn();
            assertEquals(before - 1, stain.edge());
        }
        assertFalse(stain.isGone());
        assertEquals(0, stain.sprayed(RED, true).washed().edge());
    }

    @Test
    void clientsAreToldOfWhatTheyCannotKnow() {
        Stain stain = sprayed(RED, 5);
        assertFalse(stain.isNewsTo(stain));
        assertFalse(stain.sprayed(RED, false).isNewsTo(stain));
        assertTrue(stain.sprayed(RED, false).sprayed(RED, false).isNewsTo(stain));
        assertTrue(stain.sprayed(BLUE, false).isNewsTo(stain));
        assertTrue(stain.sprayed(RED, true).isNewsTo(stain));
        assertTrue(stain.washed().isNewsTo(stain));
        assertTrue(stain.isNewsTo(Stain.none(RED)));
    }

    @Test
    void eachStepHasAllThatTheOneBeforeHas() {
        int[] before = new int[StainArt.SKIN * StainArt.SKIN];
        for (int step = 0; step < StainArt.STEPS; step++) {
            int[] skin = StainArt.skin(step);
            for (int at = 0; at < skin.length; at++) {
                assertTrue(before[at] == 0 || before[at] == skin[at]);
            }
            double share = (double) Arrays.stream(skin).filter(pixel -> pixel != 0).count() / skin.length;
            assertEquals((step + 1.0) / StainArt.STEPS * 0.9, share, 0.12, "step " + step);
            before = skin;
        }
        assertEquals(0, StainArt.step(Stain.none(RED).sprayed(RED, false)));
        assertEquals(StainArt.STEPS - 1, StainArt.step(sprayed(RED, 20)));
    }

    @Test
    void theMiddleOfTheViewStaysClear() {
        int[] view = StainArt.view();
        for (int at = 0; at < view.length; at++) {
            double fromMiddle = Math.hypot(at % StainArt.VIEW - 63.5, at / StainArt.VIEW - 63.5) / 64;
            assertTrue(fromMiddle > 0.6 || view[at] == 0);
        }
        assertNotEquals(0, Arrays.stream(view, 0, 8).filter(pixel -> pixel != 0).count());
    }
}
