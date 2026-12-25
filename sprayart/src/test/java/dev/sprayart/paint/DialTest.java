package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** What is drawn at a place is what pointing there chooses. */
class DialTest {
    private static final Dial DIAL = new Dial(16);

    @Test
    void startsAtTheTopAndGoesClockwise() {
        assertEquals(0, DIAL.at(0, -5));
        assertEquals(4, DIAL.at(5, 0));
        assertEquals(8, DIAL.at(0, 5));
        assertEquals(12, DIAL.at(-5, 0));
        assertEquals(0, DIAL.at(-0.5, -5), "a little left of the top is still the first");
    }

    @Test
    void findsEachWhereItIsDrawn() {
        for (int index = 0; index < DIAL.size(); index++) {
            assertEquals(index, DIAL.at(40 * DIAL.right(index), 40 * DIAL.below(index)));
        }
    }
}
