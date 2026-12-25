package dev.sprayart.paint;

import java.util.BitSet;
import java.util.UUID;

/**
 * What one player's stroke did to one canvas, to be undone. For each texel it changed, it knows what was below. Paint
 * and the eraser hide that. Water thins it, and does so anew where what is below it changes.
 */
public final class Patch {
    private final UUID owner;
    private final Track track;
    private final BitSet touched = new BitSet();
    private byte[] before = {};
    private Track.Mark[] below = {};
    /** By texel, the stroke right above that can be undone too, or null on top. */
    private Patch[] above = {};
    /** By texel, the coverage that water took, or 0 where the stroke hides what was there. */
    private byte[] taken = {};

    /** The age of the track that it notes for. */
    private int age;

    Patch(UUID owner, Track track) {
        this.owner = owner;
        this.track = track;
    }

    /** Notes whose paint was there as the stroke came to the canvas, or null for nobody's. */
    void begin(UUID first, UUID last) {
        track.begin(first, last);
    }

    /** Notes how the stroke changes a texel. */
    void note(int length, int at, byte old, byte now, boolean water) {
        track.fit(length);
        if (age != track.age()) {
            age = track.age();
            touched.clear();
            before = new byte[length];
            taken = new byte[length];
            below = new Track.Mark[length];
            above = new Patch[length];
        }
        boolean hides = !water;
        if (track.isOnTop(this, at)) {
            hides |= taken[at] == 0;
        } else {
            before[at] = touched.get(at) ? lift(at, old) : old;
            touched.set(at);
            above[at] = null;
            below[at] = track.top(at);
            link(below[at], at, this);
        }
        taken[at] = hides ? 0 : Texel.taken(before[at], now);
        track.put(this, at);
    }

    /** Takes the stroke out of the canvas. Whether that changed how it looks. */
    boolean undo(Canvas canvas) {
        if (age != track.age()) {
            return false;
        }
        int size = canvas.size();
        boolean changed = false;
        for (int at = touched.nextSetBit(0); at >= 0; at = touched.nextSetBit(at + 1)) {
            changed |= canvas.set(at % size, at / size, takeOut(at, canvas.get(at % size, at / size)));
        }
        touched.clear();
        return changed;
    }

    private byte takeOut(int at, byte shown) {
        if (above[at] != null) {
            return lift(at, shown);
        }
        track.setTop(at, below[at]);
        link(below[at], at, null);
        return before[at];
    }

    /**
     * Takes the stroke out of a texel from below others.
     *
     * @param shown how the texel looks
     * @return how it looks without the stroke, which differs only where all above it is water
     */
    private byte lift(int at, byte shown) {
        Patch next = above[at];
        next.below[at] = below[at];
        link(below[at], at, next);
        byte look = before[at];
        while (next != null) {
            next.before[at] = look;
            if (!next.isWater(at)) {
                return shown;
            }
            look = Texel.washed(look, next.taken[at]);
            next = next.above[at];
        }
        return look;
    }

    private static void link(Track.Mark mark, int at, Patch above) {
        if (mark != null && mark.patch() != null) {
            mark.patch().above[at] = above;
        }
    }

    /** Whether undoing it brings paint back to a canvas that is bare. */
    boolean bringsBack() {
        return age == track.age() && touched.stream().anyMatch(this::bringsBack);
    }

    private boolean bringsBack(int at) {
        byte look = before[at];
        for (Patch next = above[at]; next != null; next = next.above[at]) {
            if (!next.isWater(at)) {
                return false;
            }
            look = Texel.washed(look, next.taken[at]);
        }
        return look != Texel.BARE;
    }

    /** Makes what is left of the stroke last, as it can't be undone any more. */
    void settle() {
        if (age != track.age()) {
            return;
        }
        Track.Mark settled = null;
        for (int at = touched.nextSetBit(0); at >= 0; at = touched.nextSetBit(at + 1)) {
            if (isWater(at)) {
                soak(at);
                continue;
            }
            long time = (above[at] == null ? track.top(at) : above[at].below[at]).time();
            settled = settled == null || settled.time() != time ? new Track.Mark(null, owner, time) : settled;
            replace(at, settled);
            bury(below[at], at);
        }
    }

    /** Leaves what water took to the stroke below, to be undone with it. */
    private void soak(int at) {
        Patch under = below[at] == null ? null : below[at].patch();
        if (under != null && under.isWater(at)) {
            under.taken[at] += taken[at];
        }
        replace(at, below[at]);
        link(below[at], at, above[at]);
    }

    private void replace(int at, Track.Mark with) {
        if (above[at] == null) {
            track.setTop(at, with);
        } else {
            above[at].below[at] = with;
        }
    }

    /** Lets every stroke from this one down forget a texel, as it is under what can't be undone. */
    private static void bury(Track.Mark highest, int at) {
        Track.Mark mark = highest;
        while (mark != null && mark.patch() != null) {
            Patch patch = mark.patch();
            mark = patch.below[at];
            patch.touched.clear(at);
            patch.below[at] = null;
            patch.above[at] = null;
        }
    }

    /** Whether the stroke changed nothing here. */
    boolean isEmpty() {
        return touched.isEmpty();
    }

    /** The texels across the canvas it is for. */
    int size() {
        return (int) Math.round(Math.sqrt(before.length));
    }

    UUID owner() {
        return owner;
    }

    boolean isWater(int at) {
        return taken[at] > 0;
    }

    Track.Mark below(int at) {
        return below[at];
    }

    /** Whose the paint on the canvas is now. */
    Track.Painters painters(Canvas canvas) {
        return track.painters(canvas);
    }
}
