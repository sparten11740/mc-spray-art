package dev.sprayart.paint;

/**
 * One texel of paint in a byte: one of 16 colors, normal or fluorescent, at 1 to 7 levels of coverage. 0 is bare. The
 * layout is saved in worlds, so it never changes within a format version.
 */
public final class Texel {
    public static final byte BARE = 0;
    public static final int COLORS = 16;
    public static final int FULL = 7;
    private static final int KINDS = 2;
    private static final int DICE = 256;
    private static final int VALUES = 1 + COLORS * KINDS * FULL;

    private Texel() {
    }

    public static byte of(int color, boolean fluorescent, int coverage) {
        if (color < 0 || color >= COLORS || coverage < 1 || coverage > FULL) {
            throw new IllegalArgumentException("No texel of color " + color + " at coverage " + coverage);
        }
        return (byte) (1 + (color * KINDS + (fluorescent ? 1 : 0)) * FULL + coverage - 1);
    }

    /** Whether a byte read from a save or a packet is a texel at all. */
    public static boolean valid(byte texel) {
        return (texel & 0xFF) < VALUES;
    }

    /** 0 for a bare texel. */
    public static int coverage(byte texel) {
        return texel == BARE ? 0 : ((texel & 0xFF) - 1) % FULL + 1;
    }

    /** Only of a painted texel. */
    public static int color(byte texel) {
        return ((texel & 0xFF) - 1) / FULL / KINDS;
    }

    public static boolean fluorescent(byte texel) {
        return texel != BARE && ((texel & 0xFF) - 1) / FULL % KINDS == 1;
    }

    /**
     * What a texel becomes under new paint. More of the same builds up. Other paint takes the texel over by chance, the
     * likelier the thicker it lands, so an edge is speckled and thin paint covers in the end. A texel never gets
     * thinner by it, as the wall would show through.
     *
     * @param dice from 0 to 255, by chance
     */
    public static byte sprayed(byte old, int color, boolean fluorescent, int coverage, int dice) {
        int before = coverage(old);
        if (before == 0) {
            return of(color, fluorescent, coverage);
        }
        if (color(old) == color && fluorescent(old) == fluorescent) {
            return of(color, fluorescent, Math.min(FULL, before + coverage));
        }
        return dice * FULL < coverage * DICE ? of(color, fluorescent, Math.max(before, coverage)) : old;
    }

    /** What a texel becomes under water, the thinner the more lands on it, and bare in the end. */
    static byte washed(byte old, int water) {
        int left = coverage(old) - water;
        return left <= 0 ? BARE : of(color(old), fluorescent(old), left);
    }

    /** The coverage that water took between two looks, or 0 where it can't have been water alone. */
    static byte taken(byte before, byte now) {
        boolean same = now == BARE || color(before) == color(now) && fluorescent(before) == fluorescent(now);
        return (byte) (same ? Math.max(0, coverage(before) - coverage(now)) : 0);
    }
}
