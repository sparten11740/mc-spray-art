package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Hands get as colorful as what was sprayed, and clean again. */
final class HandsTest {
    private static final Paint RED = new Paint(Finish.MATTE, PaintColor.RED);
    private static final Paint BLUE = new Paint(Finish.MATTE, PaintColor.BLUE);

    private static Hands sprayed(Hands hands, Paint paint, int ticks) {
        Hands now = hands;
        for (int tick = 0; tick < ticks; tick++) {
            now = now.sprayed(paint, 0);
        }
        return now;
    }

    @Test
    void aBigPieceCoversThemInItsColors() {
        assertTrue(Hands.CLEAN.isClean(0));
        Hands few = sprayed(Hands.CLEAN, RED, 5);
        assertEquals(List.of(new Hands.Look(RED, 0)), few.looks(0));
        Hands both = sprayed(sprayed(few, BLUE, 600), RED, 595);
        assertEquals(List.of(new Hands.Smear(RED, 600), new Hands.Smear(BLUE, 600)), both.smears());
        assertEquals(List.of(new Hands.Look(RED, 7), new Hands.Look(BLUE, 4)), both.looks(0));
        assertEquals(List.of(new Hands.Look(BLUE, 2)), sprayed(few, BLUE, 300).looks(0));
        Hands blue = sprayed(both, BLUE, 599);
        assertEquals(List.of(new Hands.Smear(RED, 1), new Hands.Smear(BLUE, 1199)), blue.smears());
        assertEquals(List.of(new Hands.Smear(BLUE, Hands.FULL)), sprayed(blue, BLUE, 50).smears());
    }

    @Test
    void theColorWithTheLeastMakesRoom() {
        Hands hands = sprayed(Hands.CLEAN, RED, 1100);
        for (int color = 1; color <= Hands.MOST; color++) {
            hands = sprayed(hands, Paint.of(RED.index() + color), 2);
        }
        assertEquals(new Hands.Smear(RED, 1100), hands.smears().get(0));
        assertEquals(Hands.MOST, hands.smears().size());
    }

    @Test
    void ofColorsWithAsMuchTheOldestGoesFirst() {
        Hands hands = Hands.CLEAN;
        for (int color = 0; color <= Hands.MOST; color++) {
            hands = sprayed(hands, Paint.of(color), 2);
        }
        assertEquals(Hands.MOST, hands.smears().size());
        assertEquals(Paint.of(1), hands.smears().get(0).paint());
    }

    @Test
    void theyFadeSomeMinutesAfterTheLastSpray() {
        Hands hands = sprayed(Hands.CLEAN, RED, 1000);
        assertEquals(hands.looks(0), hands.looks(Hands.STAYS - 1200));
        assertTrue(hands.looks(Hands.STAYS - 300).get(0).step() < hands.looks(0).get(0).step());
        assertFalse(hands.isClean(Hands.STAYS - 10));
        assertTrue(hands.isClean(Hands.STAYS) && hands.looks(Hands.STAYS + 99).isEmpty());
        assertEquals(1, hands.sprayed(BLUE, Hands.STAYS + 99).smears().size());
    }

    @Test
    void waterTakesOfEachColor() {
        Hands hands = sprayed(sprayed(Hands.CLEAN, RED, 100), BLUE, 300);
        assertEquals(List.of(new Hands.Smear(RED, 50), new Hands.Smear(BLUE, 150)), hands.washed(200).smears());
        assertTrue(hands.washed(400).isClean(0));
    }

    @Test
    void onlyHandsAndWristsGetPaint() {
        int[] full = StainArt.hands(StainArt.STEPS - 1);
        for (int at = 0; at < full.length; at++) {
            int x = at % StainArt.SKIN;
            int y = at / StainArt.SKIN;
            assertTrue(full[at] == 0 || x >= 32 && y >= 16, "nothing but arms");
        }
        // The palm and the lowest row of the right arm.
        for (int x = 40; x < 56; x++) {
            assertNotEquals(0, full[31 * StainArt.SKIN + x]);
        }
        assertNotEquals(0, full[17 * StainArt.SKIN + 50]);
        assertEquals(0, full[17 * StainArt.SKIN + 45], "the shoulder");
        assertEquals(0, full[22 * StainArt.SKIN + 45], "above the wrist");
        int[] before = new int[full.length];
        for (int step = 0; step < StainArt.STEPS; step++) {
            int[] hands = StainArt.hands(step);
            for (int at = 0; at < hands.length; at++) {
                assertTrue(before[at] == 0 || before[at] == hands[at]);
            }
            before = hands;
        }
    }
}
