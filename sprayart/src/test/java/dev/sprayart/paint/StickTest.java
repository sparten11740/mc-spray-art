package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The mouse's movements choose on the wheel as a stick does. */
class StickTest {
    private static final Dial DIAL = new Dial(16);

    @Test
    void pointsNowhereUntilItIsMoved() {
        Stick stick = new Stick(30);
        assertFalse(stick.points());
        stick.move(5, 0);
        assertFalse(stick.points(), "a slip of the hand chooses nothing");
        stick.move(10, 0);
        assertTrue(stick.points());
        assertEquals(4, stick.at(DIAL));
    }

    @Test
    void turnsRoundAfterALongWayWithAShortOne() {
        Stick stick = new Stick(30);
        stick.move(5000, 0);
        stick.move(-60, 0);
        assertEquals(12, stick.at(DIAL));
    }

    @Test
    void goesRoundWithTheMouse() {
        Stick stick = new Stick(30);
        stick.move(0, -30);
        for (int index = 1; index <= DIAL.size(); index++) {
            int now = index % DIAL.size();
            stick.move(30 * (DIAL.right(now) - DIAL.right(index - 1)), 30 * (DIAL.below(now) - DIAL.below(index - 1)));
            assertEquals(now, stick.at(DIAL));
        }
    }
}
