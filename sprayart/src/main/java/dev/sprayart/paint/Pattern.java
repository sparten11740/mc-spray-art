package dev.sprayart.paint;

import java.util.Arrays;

/** A block's texture, as far as paint on it goes: where it has holes, and how bright it is elsewhere. */
public final class Pattern {
    private static final int SOLID = 128;
    private final int width;
    /** From 1 to 255, which is the brightest there is on this texture, and 0 in a hole. */
    private final byte[] shades;
    private final boolean holes;

    /** @param argb its pixels in rows */
    public Pattern(int width, int[] argb) {
        this.width = width;
        shades = new byte[argb.length];
        int brightest = Arrays.stream(argb).map(Pattern::brightness).max().orElse(0);
        for (int at = 0; at < argb.length; at++) {
            // Rounded up, as only a hole has none.
            shades[at] = (byte) ((brightness(argb[at]) * 255 + brightest - 1) / Math.max(1, brightest));
        }
        holes = Arrays.stream(argb).anyMatch(pixel -> brightness(pixel) == 0);
    }

    /** From 1 to 256, and 0 in a hole. */
    private static int brightness(int argb) {
        return argb >>> 24 < SOLID ? 0
            : 1 + ((argb >> 16 & 255) * 3 + (argb >> 8 & 255) * 6 + (argb & 255)) / 10;
    }

    public boolean hasHoles() {
        return holes;
    }

    /** The shade at a place, from 0 at the left to 1, and from 0 at the top. */
    int shade(double across, double down) {
        int height = shades.length / width;
        return shades[pixel(down, height) * width + pixel(across, width)] & 255;
    }

    private static int pixel(double at, int pixels) {
        return Math.max(0, Math.min(pixels - 1, (int) Math.floor(at * pixels)));
    }
}
