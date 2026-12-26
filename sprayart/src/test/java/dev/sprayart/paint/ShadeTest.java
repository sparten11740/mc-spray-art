package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Mixing a color by its hue, strength and light loses none of it. */
final class ShadeTest {
    private static final Shade RED = new Shade(0, 1, 1);

    @Test
    void everyColorComesBack() {
        for (int rgb = 0; rgb <= 0xFFFFFF; rgb += 1237) {
            assertEquals(rgb, Shade.of(rgb, RED).rgb());
        }
        assertEquals(0xFFFFFF, Shade.of(0xFFFFFF, RED).rgb());
    }

    @Test
    void theHueGoesAroundTheRainbow() {
        int[] rainbow = {0xFF0000, 0xFFFF00, 0x00FF00, 0x00FFFF, 0x0000FF, 0xFF00FF, 0xFF0000};
        for (int sixth = 0; sixth < rainbow.length; sixth++) {
            assertEquals(rainbow[sixth], new Shade((double) sixth / Shade.SIXTHS, 1, 1).rgb());
        }
        assertEquals(0x804040, new Shade(0, 0.5, 0.5).rgb());
        assertEquals(0xFF0000, new Shade(-3, 7, 1).rgb());
    }

    /** Dragged to gray or black and back, the color is what it was. */
    @Test
    void grayAndBlackKeepTheHue() {
        Shade teal = Shade.of(0x20A0A0, RED);
        assertEquals(teal.hue(), Shade.of(0x808080, teal).hue());
        assertEquals(teal.strength(), Shade.of(0, teal).strength());
        assertEquals(teal.hue(), Shade.of(0, teal).hue());
    }

    /** Each frame of a drag reads its color back, down to near black and up again. */
    @Test
    void aDragKeepsTheHue() {
        Shade purple = new Shade(0.77, 1, 1);
        Shade now = purple;
        for (int step = -60; step <= 60; step++) {
            Shade dragged = new Shade(now.hue(), 1, 0.03 + 0.97 * Math.abs(step) / 60);
            now = Shade.of(dragged.rgb(), dragged);
        }
        assertEquals(purple, now);
    }
}
