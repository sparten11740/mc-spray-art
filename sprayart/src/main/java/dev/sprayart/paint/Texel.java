package dev.sprayart.paint;

/** One texel of paint in a number: the index of its paint and 1 to 5 levels of coverage. 0 is bare. */
public final class Texel {
    public static final int BARE = 0;
    public static final int FULL = 5;
    private static final int COVERAGE_BITS = 3;
    private static final int COVERAGE = (1 << COVERAGE_BITS) - 1;
    private static final int DICE = 256;

    private Texel() {
    }

    /** @param paint the index of one, as everywhere here */
    public static int of(int paint, int coverage) {
        if (!Paint.exists(paint) || coverage < 1 || coverage > FULL) {
            throw new IllegalArgumentException("No texel of paint " + paint + " at coverage " + coverage);
        }
        return paint << COVERAGE_BITS | coverage;
    }

    /** 0 for a bare texel. */
    public static int coverage(int texel) {
        return texel & COVERAGE;
    }

    /** Only of a painted texel. */
    public static int paint(int texel) {
        return texel >> COVERAGE_BITS;
    }

    public static boolean isNeon(int texel) {
        return texel != BARE && Paint.finish(paint(texel)) == Finish.NEON;
    }

    /**
     * What a texel becomes under new paint. More of the same builds up. Other paint takes the texel over by chance, the
     * likelier the thicker it lands, so an edge is speckled and thin paint covers in the end. A texel never gets
     * thinner by it, as the wall would show through.
     *
     * @param dice from 0 to 255, by chance
     */
    public static int sprayed(int old, int paint, int coverage, int dice) {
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
    static int washed(int old, int water) {
        int left = coverage(old) - water;
        return left <= 0 ? BARE : of(paint(old), left);
    }
}
