package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What a can holds, takes and uses up. */
class LoadTest {
    private static final Load EMPTY = Load.of(new int[0]);
    private static final Paint RED = new Paint(Finish.MATTE, PaintColor.RED);
    private static final Paint ORANGE = Paint.mixed(Finish.NEON, 0xFF8800);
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
        tooMuch[1] = Load.MOST + 1;
        int[] tooLittle = EMPTY.saved();
        tooLittle[1] = -1;
        int[] twice = EMPTY.saved();
        twice[2] = twice[0];
        int[] wrongKind = EMPTY.saved();
        wrongKind[0] = new Paint(Finish.NEON, PaintColor.CYAN).index();
        int[] noPaint = EMPTY.saved();
        noPaint[0] = -1;
        Stream.of(tooMuch, tooLittle, twice, wrongKind, noPaint, new int[48 + 1], new int[24])
            .forEach(saved -> assertEquals(EMPTY, Load.of(saved)));
    }

    /** Players have cans that were filled before there were mixed colors. */
    @Test
    void aCanOfOldStillHasItsPaint() {
        Load load = filled(filled(EMPTY, MAGENTA, 2), RED, 1).used(RED);
        int[] now = load.saved();
        int[] old = IntStream.range(0, now.length / 2).map(at -> now[2 * at] << 16 | now[2 * at + 1]).toArray();
        assertEquals(load, Load.of(old));
    }

    @Test
    void aMixTakesThePlaceItIsGiven() {
        Load mixed = EMPTY.mixed(2, ORANGE, 3 * Load.DYE).orElseThrow();
        assertEquals(2, mixed.paints(Finish.NEON).indexOf(ORANGE));
        assertEquals(3 * Load.DYE, mixed.left(ORANGE));
        assertEquals(mixed, Load.of(mixed.saved()));
        // More of the same adds up, and moves with it to another place.
        Load more = mixed.mixed(5, ORANGE, 3 * Load.DYE).orElseThrow();
        assertEquals(5, more.paints(Finish.NEON).indexOf(ORANGE));
        assertEquals(6 * Load.DYE, more.left(ORANGE));
        assertEquals(Optional.empty(), more.mixed(5, ORANGE, 3 * Load.DYE));
    }

    /** Its six digits would be gone with it. */
    @Test
    void anEmptyMixIsTheLastToMakeRoom() {
        Paint mix = Paint.mixed(Finish.MATTE, MAGENTA.rgb() + 1);
        Load load = EMPTY.mixed(0, mix, 0).orElseThrow();
        for (int at = 1; at < Palette.SIZE; at++) {
            load = filled(load, Paint.mixed(Finish.MATTE, MAGENTA.rgb() + 1 + at), 1);
            assertEquals(0, load.paints(Finish.MATTE).indexOf(mix));
        }
        assertEquals(0, filled(load, MAGENTA, 1).paints(Finish.MATTE).indexOf(MAGENTA));
    }

    @Test
    void aMixPoursOutWhatHasNowhereToGo() {
        Paint mix = Paint.mixed(Finish.MATTE, 0x123456);
        Load one = filled(EMPTY, RED, 1).mixed(EMPTY.paints(Finish.MATTE).indexOf(RED), mix, 1).orElseThrow();
        assertEquals(Load.DYE, one.left(RED));

        Load full = EMPTY;
        for (Paint paint : EMPTY.paints(Finish.MATTE)) {
            full = filled(full, paint, 1);
        }
        Paint first = full.paints(Finish.MATTE).get(0);
        Load poured = full.mixed(0, mix, 1).orElseThrow();
        assertEquals(0, poured.left(first));
        assertEquals(1, poured.left(mix));
        assertEquals(poured, Load.of(poured.saved()));
    }
}
