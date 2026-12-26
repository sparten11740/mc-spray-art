package dev.sprayart.paint;

import java.util.Arrays;

/** The specks of glitter that flash up as small stars now and then, as time goes by and as the one who looks moves. */
public final class Glint {
    /** The texels across a star at its largest. It is a dot first, then grows arms and loses them again. */
    public static final int SIDE = 5;
    private static final int SIZES = 3;
    /** How many of a canvas's specks ever flash. */
    static final int MOST = 4;
    private static final int[] NONE = {};
    /** How often glints come round, in a second, and for each block the camera moves. */
    private static final double TIME = 0.25;
    private static final double MOVE = 0.4;
    /** For how much of a turn a star has some size at least, from the largest on. */
    private static final double[] LASTS = {0.06, 0.12, 0.19};

    private Glint() {
    }

    /** Whether a pixel is white where the stars of all sizes are in a row, the smallest first. */
    public static boolean isLit(int x, int y) {
        int arm = x / SIDE;
        int across = Math.abs(x % SIDE - SIDE / 2);
        int down = Math.abs(y - SIDE / 2);
        return arm < SIZES && (across == 0 || down == 0) && across + down <= arm;
    }

    /**
     * Whether a star around a pixel is on its canvas as a whole.
     *
     * @param pixel the texels across one, x and y being its first
     */
    public static boolean fits(int x, int y, int pixel) {
        int arm = SIDE / 2 * pixel;
        return Math.min(x, y) >= arm && Math.max(x, y) + pixel + arm <= Canvas.SIZE;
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
     * How far round all glints are, in turns.
     *
     * @param moved how far the camera is along any line, in blocks
     */
    public static double turns(double seconds, double moved) {
        return seconds * TIME + moved * MOVE;
    }

    /**
     * The place of its star among those in a row, or -1 for most of a turn, while there is none.
     *
     * @param speck a number of its own, so that no two flash together
     */
    public static int star(int speck, double turns) {
        double turn = turns + (speck * 0x9E3779B9 >>> 8) / (double) (1 << 24);
        double fromMiddle = 2 * Math.abs(turn - Math.floor(turn) - 0.5);
        for (int size = 0; size < SIZES; size++) {
            if (fromMiddle < LASTS[size]) {
                return SIZES - 1 - size;
            }
        }
        return -1;
    }
}
