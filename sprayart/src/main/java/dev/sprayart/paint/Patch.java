package dev.sprayart.paint;

import java.util.BitSet;
import java.util.UUID;

/**
 * What one player's stroke did to one canvas, to be undone. For each texel it changed, it knows what was below. Paint,
 * the eraser and water that leaves the wall bare hide that. Other water thins it, and does so anew where what is below
 * it changes.
 */
public final class Patch {
    private final UUID owner;
    private final Track track;
    private final BitSet touched = new BitSet();
    /** By texel, the cell without this stroke and those above. */
    private int[] before;
    /** By texel, the strokes right below and above that can be undone too, or null. */
    private Patch[] below;
    private Patch[] above;
    /** By texel, the coverage that water took, or 0 where the stroke hides what was there. */
    private byte[] taken;

    Patch(UUID owner, Track track) {
        this.owner = owner;
        this.track = track;
    }

    /** Notes how the stroke changed a cell. */
    void note(int at, int old, int now, boolean water) {
        if (before == null) {
            before = new int[Canvas.TEXELS];
            below = new Patch[Canvas.TEXELS];
            above = new Patch[Canvas.TEXELS];
            taken = new byte[Canvas.TEXELS];
        }
        if (track.top[at] != this) {
            before[at] = touched.get(at) ? lift(at, old) : old;
            touched.set(at);
            above[at] = null;
            below[at] = track.top[at];
            link(below[at], at, this);
            track.top[at] = this;
        }
        taken[at] = water && now != 0 ? taken(before[at], now) : 0;
    }

    private static byte taken(int from, int to) {
        return (byte) (Texel.coverage(Canvas.texel(from)) - Texel.coverage(Canvas.texel(to)));
    }

    /** Takes the stroke out of the canvas. Whether that changed it. */
    boolean undo(Canvas canvas) {
        boolean changed = false;
        for (int at = touched.nextSetBit(0); at >= 0; at = touched.nextSetBit(at + 1)) {
            changed |= canvas.set(at, takeOut(at, canvas.cell(at)));
        }
        touched.clear();
        return changed;
    }

    private int takeOut(int at, int shown) {
        if (above[at] != null) {
            return lift(at, shown);
        }
        track.top[at] = below[at];
        link(below[at], at, null);
        return before[at];
    }

    /**
     * Takes the stroke out of a texel from below others.
     *
     * @param shown the cell as it is
     * @return the cell without the stroke, which differs only where all above it is water
     */
    private int lift(int at, int shown) {
        Patch next = above[at];
        next.below[at] = below[at];
        link(below[at], at, next);
        int cell = before[at];
        while (next != null) {
            next.before[at] = cell;
            if (!next.isWater(at)) {
                return shown;
            }
            cell = Canvas.cell(Texel.washed(Canvas.texel(cell), next.taken[at]), Canvas.painter(cell));
            next = next.above[at];
        }
        return cell;
    }

    private static void link(Patch patch, int at, Patch above) {
        if (patch != null) {
            patch.above[at] = above;
        }
    }

    /** Makes what is left of the stroke last, as it can't be undone any more. */
    void settle() {
        for (int at = touched.nextSetBit(0); at >= 0; at = touched.nextSetBit(at + 1)) {
            if (isWater(at)) {
                soak(at);
            } else {
                replace(at, null);
                bury(below[at], at);
            }
        }
        touched.clear();
    }

    /** Leaves what water took to the stroke below, to be undone with it. */
    private void soak(int at) {
        if (below[at] != null && below[at].isWater(at)) {
            below[at].taken[at] = (byte) Math.min(Texel.FULL, below[at].taken[at] + taken[at]);
        }
        replace(at, below[at]);
        link(below[at], at, above[at]);
    }

    private void replace(int at, Patch with) {
        if (above[at] == null) {
            track.top[at] = with;
        } else {
            above[at].below[at] = with;
        }
    }

    /** Lets every stroke from this one down forget a texel, as it is under what can't be undone. */
    private static void bury(Patch highest, int at) {
        for (Patch patch = highest; patch != null; patch = patch.below[at]) {
            patch.touched.clear(at);
        }
    }

    /** Whether the stroke changed nothing here. */
    boolean isEmpty() {
        return touched.isEmpty();
    }

    UUID owner() {
        return owner;
    }

    Track track() {
        return track;
    }

    private boolean isWater(int at) {
        return taken[at] > 0;
    }
}
