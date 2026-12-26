package dev.sprayart.paint;

/**
 * Paint on a player. It builds up as they are sprayed, wears off by itself, and is not saved.
 *
 * @param left the ticks until it is gone
 * @param edge whether it also colors the edge of what the player sees
 */
public record Stain(Paint paint, int left, boolean edge) {
    /** In ticks, how long the most there can be of it lasts. */
    public static final int LONGEST = 400;
    /** What a tick of spraying adds, which has a player covered in a second. */
    private static final int A_TICK = LONGEST / 20;
    /** Clients let it wear off by themselves. They are told of no less than this, in ticks. */
    private static final int NEWS = 40;

    public Stain {
        if (left < 0 || left > LONGEST) {
            throw new IllegalArgumentException("No such stain");
        }
    }

    /** None yet, on one who is sprayed with a paint. */
    public static Stain none(Paint paint) {
        return new Stain(paint, 0, false);
    }

    /** After a tick of spraying. The new paint takes the place of another. */
    public Stain sprayed(Paint with, boolean onEdge) {
        return new Stain(with, Math.min(LONGEST, left + A_TICK), edge || onEdge);
    }

    /** After a tick. */
    public Stain worn() {
        return new Stain(paint, Math.max(0, left - 1), edge);
    }

    public Stain washed() {
        return new Stain(paint, 0, false);
    }

    public boolean isGone() {
        return left == 0;
    }

    /** How much of the player it covers, up to 1. */
    public double share() {
        return (double) left / LONGEST;
    }

    /** Whether clients that have it in another way need to be told. */
    public boolean isNewsTo(Stain other) {
        return isGone() != other.isGone() || !paint.equals(other.paint) || edge != other.edge
            || Math.abs(left - other.left) >= NEWS;
    }
}
