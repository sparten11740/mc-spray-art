package dev.sprayart.paint;

/** Draws the speckles of paint on a player and around their view, in white, to be colored as they are shown. */
public final class StainArt {
    /** As the game's skins are, in pixels. */
    public static final int SKIN = 64;
    /** The side of the picture for the edge of the view, which is stretched over it. */
    public static final int VIEW = 128;
    /** A stain is shown in so many steps. */
    public static final int STEPS = 8;
    /** How much of a skin the most paint covers. Some of the player is always seen. */
    private static final double MOST = 0.9;
    /** From the middle of the view, which is clear, to where speckles begin, and to where they cover all. */
    private static final double CLEAR = 0.62;
    private static final double FULL = 1.25;
    /** Speckles hang together in blobs of so many pixels. */
    private static final int BLOB = 3;
    private static final int DARKEST = 205;

    private StainArt() {
    }

    /** Which step shows a stain that is not gone. */
    public static int step(Stain stain) {
        return Math.min(STEPS - 1, (int) (stain.share() * STEPS));
    }

    /** The paint on a skin, as alpha, red, green and blue in rows. Each step has all that the one before has. */
    public static int[] skin(int step) {
        double share = MOST * (step + 1) / STEPS;
        int[] pixels = new int[SKIN * SKIN];
        for (int at = 0; at < pixels.length; at++) {
            pixels[at] = pixel(at % SKIN, at / SKIN, share);
        }
        return pixels;
    }

    /** The paint around the view, in rows. */
    public static int[] view() {
        int[] pixels = new int[VIEW * VIEW];
        for (int at = 0; at < pixels.length; at++) {
            double right = (at % VIEW + 0.5) * 2 / VIEW - 1;
            double down = (at / VIEW + 0.5) * 2 / VIEW - 1;
            pixels[at] = pixel(at % VIEW, at / VIEW, (Math.hypot(right, down) - CLEAR) / (FULL - CLEAR));
        }
        return pixels;
    }

    /** A pixel with paint where its place is among the share that has some, or none. */
    private static int pixel(int x, int y, double share) {
        double rank = (noise(x / BLOB, y / BLOB, 1) + noise((x + 1) / BLOB, (y + 2) / BLOB, 2) + noise(x, y, 3)) / 3;
        // The mean of three is mostly near the middle, and this spreads it evenly enough.
        double even = Math.max(0, Math.min(1, (rank - 0.5) * 1.6 + 0.5));
        int bright = DARKEST + (int) (noise(x, y, 4) * (255 - DARKEST));
        return even < share ? 0xFF000000 | bright << 16 | bright << 8 | bright : 0;
    }

    /** From 0 to 1, always the same for a place. */
    private static double noise(int x, int y, int kind) {
        int mixed = (x * 0x1F1F1F1F ^ y * 0x5F356495) + kind * 0x9E3779B9;
        mixed = (mixed ^ mixed >>> 15) * 0x2C1B3C6D;
        mixed = (mixed ^ mixed >>> 12) * 0x297A2D39;
        return ((mixed ^ mixed >>> 15) >>> 8) / (double) (1 << 24);
    }
}
