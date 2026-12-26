package dev.sprayart.paint;

/** What the wall does to the look of a canvas, a texel at a time. The paint itself stays as it is. */
public interface Effect {
    /** Leaves everything as it is. */
    Effect NONE = (x, y, argb) -> argb;

    /**
     * What is seen of a texel, in rows from the upper left.
     *
     * @param argb how its paint looks on a plain wall, or 0 where it is bare
     */
    int seen(int x, int y, int argb);

    /** Whether paint may lie deeper than the wall. */
    default boolean isDeep() {
        return false;
    }

    /**
     * Where it does, or null if that is nowhere.
     *
     * @param relief what the paint is on, or null for a whole side of a cube
     */
    default Dent dent(Relief relief) {
        return null;
    }

    /** What is seen in a dent that it has. */
    default Floor floor(Dent dent) {
        return null;
    }
}
