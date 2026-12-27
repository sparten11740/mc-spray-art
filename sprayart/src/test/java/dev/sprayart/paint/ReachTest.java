package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The nearest paint has the tiles, and there are always enough for all that may have one. */
final class ReachTest {
    private static final int FARTHEST = 128;
    private static final int MOST = 1000;

    /** So many tiles are wanted in each block of distance. */
    private static Reach with(int each) {
        Reach reach = new Reach(MOST, FARTHEST);
        IntStream.range(0, 200).forEach(away -> reach.want(away + 0.5, each));
        reach.settle();
        return reach;
    }

    private static long count(Reach reach, int each, boolean kept) {
        return IntStream.range(0, 200).filter(away -> kept ? reach.keeps(away + 0.5) : reach.takes(away + 0.5)).count()
            * each;
    }

    @Test
    void allIsShownWhereThereIsEnough() {
        Reach reach = with(5);
        assertTrue(reach.takes(FARTHEST - 0.1));
        assertFalse(reach.keeps(FARTHEST));
    }

    @Test
    void theNearestComesFirst() {
        Reach reach = with(20);
        assertTrue(reach.takes(40));
        assertFalse(reach.takes(41));
        assertTrue(reach.keeps(50));
        assertFalse(reach.keeps(51));
    }

    @Test
    void whatIsKeptNeverNeedsMoreThanThereIs() {
        for (int each = 1; each <= MOST; each++) {
            assertTrue(count(with(each), each, true) <= MOST, "with " + each);
            assertTrue(count(with(each), each, false) <= count(with(each), each, true), "with " + each);
        }
    }

    /** From there the blocks of a floor are nearly as far away as one another. */
    @Test
    void someIsShownFromHighAbove() {
        Reach reach = new Reach(MOST, FARTHEST);
        IntStream.range(0, 80 * 80).forEach(at -> reach.want(floor(at), 1));
        reach.settle();
        long taken = IntStream.range(0, 80 * 80).filter(at -> reach.takes(floor(at))).count();
        assertTrue(taken > MOST / 2, "only " + taken);
    }

    /** How far a block of a floor of 80 by 80 is from 100 blocks above its middle. */
    private static double floor(int at) {
        return Math.hypot(100, Math.hypot(at % 80 - 39.5, at / 80 - 39.5));
    }

    @Test
    void itGoesAsFarAsBeforeOnceThereIsLess() {
        Reach reach = with(20);
        reach.settle();
        assertEquals(FARTHEST, count(reach, 1, false));
    }

    @Test
    void whatIsFartherThanAnyIsShownDoesNotCount() {
        Reach reach = new Reach(MOST, FARTHEST);
        reach.want(FARTHEST, MOST + 1);
        reach.settle();
        assertTrue(reach.takes(FARTHEST - 1));
    }
}
