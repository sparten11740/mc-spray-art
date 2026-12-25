package dev.sprayart.paint;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Which stroke changed each texel of one canvas last, kept as long as any stroke on it can be undone. With what each
 * patch knows to be below its own change, a texel has its strokes in a stack, and any of them can be taken out.
 */
final class Track {
    private final Set<Patch> patches = new LinkedHashSet<>();
    /** By texel, null where the paint is from before the track began. */
    private Mark[] top = {};
    private Mark newest;
    private int age;
    private boolean begun;
    private UUID first;
    private UUID last;

    /**
     * What a painter changed until another came in between. Later ones have a higher time.
     *
     * @param patch the stroke, or null once it can't be undone any more
     */
    record Mark(Patch patch, UUID painter, long time) {
    }

    /** Whose paint on a canvas came first and last, each null if unknown. */
    record Painters(UUID first, UUID last) {
    }

    /** Notes whose paint was there before the track began, or null for nobody's or unknown. */
    void begin(UUID firstPainter, UUID lastPainter) {
        if (!begun) {
            begun = true;
            first = firstPainter;
            last = lastPainter;
        }
    }

    /** Starts anew where the canvas was made again at another size. */
    void fit(int length) {
        if (top.length != length) {
            top = new Mark[length];
            age++;
        }
    }

    /** How often it started anew. What a patch noted before that is void. */
    int age() {
        return age;
    }

    Mark top(int at) {
        return top[at];
    }

    boolean isOnTop(Patch patch, int at) {
        return top[at] != null && top[at].patch == patch;
    }

    void put(Patch patch, int at) {
        if (newest == null || newest.patch != patch) {
            newest = new Mark(patch, patch.owner(), newest == null ? 0 : newest.time + 1);
        }
        top[at] = newest;
    }

    void setTop(int at, Mark mark) {
        top[at] = mark;
    }

    /** Lets go of a patch that is done with, so that nothing keeps it. */
    void release(Patch patch) {
        patches.remove(patch);
        if (newest != null && newest.patch == patch) {
            newest = new Mark(null, null, newest.time);
        }
    }

    Set<Patch> patches() {
        return patches;
    }

    /** Whose the paint on the canvas is. Water leaves it to whoever painted what it thins. */
    Painters painters(Canvas canvas) {
        boolean earlier = false;
        Mark oldest = null;
        Mark latest = null;
        for (int at = 0; at < top.length; at++) {
            if (canvas.get(at % canvas.size(), at / canvas.size()) == Texel.BARE) {
                continue;
            }
            Mark mark = paintAt(at);
            if (mark == null) {
                earlier = true;
                continue;
            }
            oldest = oldest == null || mark.time < oldest.time ? mark : oldest;
            latest = latest == null || mark.time > latest.time ? mark : latest;
        }
        return new Painters(earlier || oldest == null ? first : oldest.painter, latest == null ? last : latest.painter);
    }

    private Mark paintAt(int at) {
        Mark mark = top[at];
        while (mark != null && mark.patch != null && mark.patch.isWater(at)) {
            mark = mark.patch.below(at);
        }
        return mark;
    }
}
