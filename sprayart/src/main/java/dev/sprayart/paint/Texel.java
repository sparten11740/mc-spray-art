package dev.sprayart.paint;

/**
 * One texel of paint in a byte: the index of its paint and 1 to 5 levels of coverage. 0 is bare. The layout is saved in
 * worlds, so it never changes within a format version.
 */
public final class Texel {
    public static final byte BARE = 0;
    public static final int FULL = 5;
    private static final int DICE = 256;

    private Texel() {
    }

    /** @param paint the index of one, as everywhere here */
    public static byte of(int paint, int coverage) {
        if (!Paint.exists(paint) || coverage < 1 || coverage > FULL) {
            throw new IllegalArgumentException("No texel of paint " + paint + " at coverage " + coverage);
        }
        return (byte) (1 + paint * FULL + coverage - 1);
    }

    /** Whether a byte read from a save or a packet is a texel at all. */
    public static boolean valid(byte texel) {
        return texel == BARE || Paint.exists(paint(texel));
    }

    /** 0 for a bare texel. */
    public static int coverage(byte texel) {
        return texel == BARE ? 0 : ((texel & 0xFF) - 1) % FULL + 1;
    }

    /** Only of a painted texel. */
    public static int paint(byte texel) {
        return ((texel & 0xFF) - 1) / FULL;
    }

    public static boolean isNeon(byte texel) {
        return texel != BARE && Paint.of(paint(texel)).finish() == Finish.NEON;
    }

    /**
     * What a texel becomes under new paint. More of the same builds up. Other paint takes the texel over by chance, the
     * likelier the thicker it lands, so an edge is speckled and thin paint covers in the end. A texel never gets
     * thinner by it, as the wall would show through.
     *
     * @param dice from 0 to 255, by chance
     */
    public static byte sprayed(byte old, int paint, int coverage, int dice) {
        int before = coverage(old);
        if (before == 0) {
            return of(paint, coverage);
        }
        if (paint(old) == paint) {
            return of(paint, Math.min(FULL, before + coverage));
        }
        return dice * FULL < coverage * DICE ? of(paint, Math.max(before, coverage)) : old;
    }

    /** What a texel becomes under water, the thinner the more lands on it, and bare in the end. */
    static byte washed(byte old, int water) {
        int left = coverage(old) - water;
        return left <= 0 ? BARE : of(paint(old), left);
    }
}
