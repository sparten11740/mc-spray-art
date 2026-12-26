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
    /** The owner's number. */
    private final int own;
    private final Track track;
    private final BitSet touched = new BitSet();
    private boolean onOthers;
    /** By texel, the cell without this stroke and those above. */
    private long[] before;
    /** By texel, the strokes right below and above that can be undone too. Null while there are none, as is common. */
    private Patch[] below;
    private Patch[] above;
    /** By texel, the coverage that water took, or 0 where the stroke hides what was there. Null while it took none. */
    private byte[] taken;

    Patch(UUID owner, Track track) {
        this.owner = owner;
        own = Painters.number(owner);
        this.track = track;
    }

    /** Whether any of what the stroke changed was painted by another player, as far as is known. */
    public boolean isOnOthers() {
        return onOthers;
    }

    /** Notes how the stroke changed a cell. */
    void note(int at, long old, long now, boolean water) {
        if (before == null) {
            before = new long[Canvas.TEXELS];
        }
        if (track.top[at] != this) {
            before[at] = touched.get(at) ? lift(at, old) : old;
            onOthers |= Canvas.painter(before[at]) != Painters.UNKNOWN && Canvas.painter(before[at]) != own;
            touched.set(at);
            setAbove(at, null);
            setBelow(at, track.top[at]);
            link(track.top[at], at, this);
            track.top[at] = this;
        }
        setTaken(at, water && now != 0 ? taken(before[at], now) : 0);
    }

    private static int taken(long from, long to) {
        return Texel.coverage(Canvas.texel(from)) - Texel.coverage(Canvas.texel(to));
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

    private long takeOut(int at, long shown) {
        if (above(at) != null) {
            return lift(at, shown);
        }
        track.top[at] = below(at);
        link(below(at), at, null);
        return before[at];
    }

    /**
     * Takes the stroke out of a texel from below others.
     *
     * @param shown the cell as it is
     * @return the cell without the stroke, which differs only where all above it is water
     */
    private long lift(int at, long shown) {
        Patch next = above(at);
        next.setBelow(at, below(at));
        link(below(at), at, next);
        long cell = before[at];
        while (next != null) {
            next.before[at] = cell;
            if (!next.isWater(at)) {
                return shown;
            }
            cell = Canvas.cell(Texel.washed(Canvas.texel(cell), next.taken[at]), Canvas.painter(cell));
            next = next.above(at);
        }
        return cell;
    }

    private static void link(Patch patch, int at, Patch above) {
        if (patch != null) {
            patch.setAbove(at, above);
        }
    }

    /** Makes what is left of the stroke last, as it can't be undone any more. */
    void settle() {
        for (int at = touched.nextSetBit(0); at >= 0; at = touched.nextSetBit(at + 1)) {
            if (isWater(at)) {
                soak(at);
            } else {
                replace(at, null);
                bury(below(at), at);
            }
        }
        touched.clear();
    }

    /** Leaves what water took to the stroke below, to be undone with it. */
    private void soak(int at) {
        Patch under = below(at);
        if (under != null && under.isWater(at)) {
            under.taken[at] = (byte) Math.min(Texel.FULL, under.taken[at] + taken[at]);
        }
        replace(at, under);
        link(under, at, above(at));
    }

    private void replace(int at, Patch with) {
        if (above(at) == null) {
            track.top[at] = with;
        } else {
            above(at).setBelow(at, with);
        }
    }

    /** Lets every stroke from this one down forget a texel, as it is under what can't be undone. */
    private static void bury(Patch highest, int at) {
        for (Patch patch = highest; patch != null; patch = patch.below(at)) {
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
        return taken != null && taken[at] > 0;
    }

    private Patch below(int at) {
        return below == null ? null : below[at];
    }

    private Patch above(int at) {
        return above == null ? null : above[at];
    }

    private void setBelow(int at, Patch patch) {
        below = with(below, at, patch);
    }

    private void setAbove(int at, Patch patch) {
        above = with(above, at, patch);
    }

    private static Patch[] with(Patch[] patches, int at, Patch patch) {
        if (patches == null && patch == null) {
            return null;
        }
        Patch[] now = patches == null ? new Patch[Canvas.TEXELS] : patches;
        now[at] = patch;
        return now;
    }

    private void setTaken(int at, int coverage) {
        if (taken == null && coverage > 0) {
            taken = new byte[Canvas.TEXELS];
        }
        if (taken != null) {
            taken[at] = (byte) coverage;
        }
    }
}
