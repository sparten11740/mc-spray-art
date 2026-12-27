package dev.sprayart.paint;

import java.util.Arrays;

/**
 * How far paint is shown where there is more of it than there are tiles for: as far as all that is nearer has some. It
 * goes by distance and not by where one looks, so that turning around changes nothing.
 */
public final class Reach {
    /** It tells so many distances apart in a block, as from high above many blocks are about as far away. */
    private static final int PARTS = 4;
    /** How much of the tiles paint without one may take. It keeps it a little farther, against flicker at the edge. */
    private static final double TAKEN = 0.8;
    private final int most;
    /** How many tiles are wanted, by parts of blocks from the camera. */
    private final int[] wanted;
    private double takes;
    private double keeps;

    /**
     * @param most the tiles there are
     * @param farthest where paint is no longer shown even if there are enough, in blocks
     */
    public Reach(int most, int farthest) {
        this.most = most;
        wanted = new int[farthest * PARTS];
        settle();
    }

    /** Counts what is wanted at a distance. Farther away than any is shown, it does not matter. */
    public void want(double away, int tiles) {
        int part = (int) (away * PARTS);
        if (part < wanted.length) {
            wanted[part] += tiles;
        }
    }

    /** Takes in all that was wanted, and starts over. */
    public void settle() {
        takes = within((int) (most * TAKEN));
        keeps = within(most);
        Arrays.fill(wanted, 0);
    }

    /** How far so many tiles go, in blocks. */
    private double within(int tiles) {
        int part = 0;
        for (int left = tiles; part < wanted.length && wanted[part] <= left; part++) {
            left -= wanted[part];
        }
        return (double) part / PARTS;
    }

    /** Whether paint that has no tile may take one. */
    public boolean takes(double away) {
        return away < takes;
    }

    /** Whether paint that has a tile keeps it. */
    public boolean keeps(double away) {
        return away < keeps;
    }
}
