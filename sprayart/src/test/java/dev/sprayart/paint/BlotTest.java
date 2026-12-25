package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The blots of the wheel look sprayed, and the same every time. */
class BlotTest {
    @Test
    void coversItsMiddleAndStaysNearIt() {
        for (int radius = 1; radius <= 40; radius++) {
            Blot blot = Blot.of(radius, radius);
            assertTrue(blot.runs().stream().anyMatch(run -> run.left() <= 0 && run.right() > 0 && run.top() == 0));
            int far = 2 * radius + 3;
            assertTrue(blot.runs().stream().allMatch(run -> run.left() < run.right() && run.top() < run.bottom()
                && run.left() >= -far && run.right() <= far && run.top() >= -far && run.bottom() <= far));
        }
    }

    @Test
    void isTheSameForASeed() {
        assertEquals(Blot.of(9, 3), Blot.of(9, 3));
    }
}
