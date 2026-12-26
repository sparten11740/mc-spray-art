package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What a can holds, takes and uses up. */
class LoadTest {
    private static final Load EMPTY = Load.of(new int[0]);
    private static final Paint RED = new Paint(Finish.MATTE, PaintColor.RED);
    private static final Paint MAGENTA = new Paint(Finish.MATTE, PaintColor.MAGENTA);

    private static Load filled(Load load, Paint paint, int dyes) {
        Load filled = load;
        for (int dye = 0; dye < dyes; dye++) {
            filled = filled.filled(paint).orElseThrow();
        }
        return filled;
    }

    @Test
    void aNewCanShowsTheWheelsColorsAndHasNoneOfThem() {
        for (Finish finish : Finish.values()) {
            assertEquals(Palette.of(finish), EMPTY.paints(finish));
            assertTrue(EMPTY.paints(finish).stream().allMatch(paint -> EMPTY.left(paint) == 0));
        }
    }

    @Test
    void aDyeLastsForItsPuffs() {
        Load load = filled(EMPTY, RED, 1);
        for (int puff = 0; puff < Load.DYE; puff++) {
            load = load.used(RED);
        }
        assertEquals(EMPTY, load);
        Load empty = load;
        assertThrows(IllegalArgumentException.class, () -> empty.used(RED));
    }

    @Test
    void aPlaceTakesEightDyesAndNoPartOfAnother() {
        Load full = filled(EMPTY, RED, 8);
        assertEquals(Load.MOST, full.left(RED));
        assertEquals(Optional.empty(), full.used(RED).filled(RED));
        // Glitter of that color has a place of its own.
        assertTrue(full.filled(new Paint(Finish.GLITTER, PaintColor.RED)).isPresent());
    }

    @Test
    void anotherColorTakesTheEmptyPlaceMostLikeIt() {
        int pink = Palette.of(Finish.MATTE).indexOf(new Paint(Finish.MATTE, PaintColor.PINK));
        assertEquals(pink, filled(EMPTY, MAGENTA, 1).paints(Finish.MATTE).indexOf(MAGENTA));
    }

    @Test
    void aColorWithPaintLeftKeepsItsPlace() {
        Load load = EMPTY;
        for (Paint paint : Palette.of(Finish.MATTE)) {
            load = filled(load, paint, 1);
        }
        assertEquals(Palette.of(Finish.MATTE), load.paints(Finish.MATTE));
        assertEquals(Optional.empty(), load.filled(MAGENTA));
    }

    @Test
    void aPaintTakesThePlaceItIsGiven() {
        Load placed = filled(EMPTY, RED, 1).placed(0, MAGENTA);
        assertEquals(0, placed.paints(Finish.MATTE).indexOf(MAGENTA));
        int red = placed.paints(Finish.MATTE).indexOf(RED);
        Load swapped = placed.placed(0, RED);
        assertEquals(0, swapped.paints(Finish.MATTE).indexOf(RED));
        assertEquals(red, swapped.paints(Finish.MATTE).indexOf(MAGENTA));
        assertEquals(Load.DYE, swapped.left(RED));
        assertEquals(swapped, Load.of(swapped.saved()));
        assertEquals(swapped, swapped.placed(0, RED));
    }

    @Test
    void whatIsLeftOfAPaintIsNotLostToAnother() {
        Load red = filled(EMPTY, RED, 1);
        Load placed = red.placed(red.paints(Finish.MATTE).indexOf(RED), MAGENTA);
        assertEquals(Load.DYE, placed.left(RED));
        assertEquals(red.paints(Finish.MATTE).indexOf(RED), placed.paints(Finish.MATTE).indexOf(MAGENTA));
        assertEquals(placed, Load.of(placed.saved()));

        Load full = EMPTY;
        for (Paint paint : EMPTY.paints(Finish.MATTE)) {
            full = filled(full, paint, 1);
        }
        assertEquals(full, full.placed(0, MAGENTA));
    }

    @Test
    void whatIsSavedComesBack() {
        Load load = filled(filled(EMPTY, MAGENTA, 2), RED, 1).used(RED);
        assertEquals(load, Load.of(load.saved()));
    }

    @Test
    void whatNoCanMayHoldIsAnEmptyOne() {
        int[] tooMuch = EMPTY.saved();
        tooMuch[0] += Load.MOST + 1;
        int[] twice = EMPTY.saved();
        twice[1] = twice[0];
        int[] wrongKind = EMPTY.saved();
        wrongKind[0] = new Paint(Finish.NEON, PaintColor.CYAN).index() << 16;
        int[] noPaint = EMPTY.saved();
        noPaint[0] = -1;
        Stream.of(tooMuch, twice, wrongKind, noPaint).forEach(saved -> assertEquals(EMPTY, Load.of(saved)));
    }
}
