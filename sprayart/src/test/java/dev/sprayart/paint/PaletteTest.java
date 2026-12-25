package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The wheel of each kind has eight different paints of it. */
final class PaletteTest {
    @Test
    void eachKindFillsItsWheel() {
        for (Finish finish : Finish.values()) {
            List<Paint> paints = Palette.of(finish);
            assertEquals(Palette.SIZE, paints.stream().distinct().count());
            assertTrue(paints.stream().allMatch(paint -> paint.finish() == finish));
        }
    }
}
