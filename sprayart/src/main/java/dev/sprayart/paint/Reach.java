package dev.sprayart.paint;

import java.util.Arrays;

/**
 * How far paint is shown where there is more of it than there are tiles for: as far as all that is nearer has some. It
 * goes by distance and not by where one looks, so that turning around changes nothing.
 */
public final class Reach {
    /** Paint that is shown stays for so many blocks more, or it would flicker as one moves to and fro. */
    public static final int MARGIN = 4;
    private final int most;
    /** How many tiles are wanted, by whole blocks from the camera. */
    private final int[] wanted;
    private int far;

    /**
     * @param most the tiles there are
     * @param farthest where paint is no longer shown even if there are enough, in blocks
     */
    public Reach(int most, int farthest) {
        this.most = most;
        wanted = new int[farthest + MARGIN];
        far = farthest;
    }

    /** Counts what is wanted at a distance. Farther away than any is shown, it does not matter. */
    public void want(double away, int tiles) {
        if (away < wanted.length) {
            wanted[(int) away] += tiles;
        }
    }

    /** Takes in all that was wanted, and starts over. */
    public void settle() {
        int all = 0;
        int enough = 0;
        while (enough < wanted.length && all + wanted[enough] <= most) {
            all += wanted[enough];
            enough++;
        }
        far = Math.max(0, enough - MARGIN);
        Arrays.fill(wanted, 0);
    }

    /** Whether paint that has no tile may take one. */
    public boolean takes(double away) {
        return away < far;
    }

    /** Whether paint that has a tile keeps it. */
    public boolean keeps(double away) {
        return away < far + MARGIN;
    }
}
