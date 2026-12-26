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

    /** Whether it may also draw on the bare wall around the paint. */
    default boolean marksWall() {
        return false;
    }
}
