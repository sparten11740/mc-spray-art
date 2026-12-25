package dev.sprayart.paint;

import java.util.Arrays;

/** The specks of glitter that flash up now and then, as time goes by and as the one who looks moves. */
public final class Glint {
    /** The texels across a glint at its brightest, a small star. */
    public static final int SIDE = 5;
    /** How many of a canvas's specks ever flash. */
    static final int MOST = 4;
    private static final int[] NONE = {};
    /** From the middle of the star, how bright its arms are, from 0 to 255. */
    private static final int[] ARMS = {255, 190, 80};
    /** How fast glints come and go, in radians a second, and for each block the camera moves. */
    private static final double TIME = 1.6;
    private static final double MOVE = 2.5;
    /** The higher, the shorter a flash. */
    private static final int SHARPNESS = 12;

    private Glint() {
    }

    /** The star's pixels, white and more or less see-through. */
    public static int[] star() {
        int[] pixels = new int[SIDE * SIDE];
        int middle = SIDE / 2;
        for (int at = 0; at < pixels.length; at++) {
            int across = Math.abs(at % SIDE - middle);
            int down = Math.abs(at / SIDE - middle);
            pixels[at] = (across == 0 || down == 0 ? ARMS[across + down] : 0) << 24 | 0xFFFFFF;
        }
        return pixels;
    }

    /** Whether a star around a texel is on its canvas as a whole. */
    public static boolean fits(int x, int y) {
        int middle = SIDE / 2;
        return Math.min(x, y) >= middle && Math.max(x, y) < Canvas.SIZE - middle;
    }

    /** Those of a canvas's white specks that flash, spread over all of them. */
    public static int[] chosen(int[] specks, int count) {
        if (count <= MOST) {
            return count == 0 ? NONE : Arrays.copyOf(specks, count);
        }
        int[] chosen = new int[MOST];
        for (int at = 0; at < MOST; at++) {
            chosen[at] = specks[(2 * at + 1) * count / (2 * MOST)];
        }
        return chosen;
    }

    /**
     * How bright a glint is now, from 0 to 1, and it is dark most of the time.
     *
     * @param speck a number of its own, so that no two flash together
     * @param moved how far the camera is along any line, in blocks
     */
    public static double shine(int speck, double seconds, double moved) {
        double own = (speck * 0x9E3779B9 >>> 8) * (2 * Math.PI / (1 << 24));
        double wave = Math.sin(own + seconds * TIME + moved * MOVE);
        return wave <= 0 ? 0 : Math.pow(wave, SHARPNESS);
    }
}
