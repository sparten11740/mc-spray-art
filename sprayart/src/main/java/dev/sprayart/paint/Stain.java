package dev.sprayart.paint;

/**
 * Paint on a player. It builds up as they are sprayed, wears off by itself, and is not saved.
 *
 * @param left the ticks until it is gone
 * @param edge the ticks until it is gone from the edge of what the player sees, 0 where it never was there
 */
public record Stain(Paint paint, int left, int edge) {
    /** In ticks, how long the most there can be of it lasts. */
    public static final int LONGEST = 400;
    /** What a tick of spraying adds, which has a player covered in a second. */
    private static final int A_TICK = LONGEST / 20;
    /** Clients let it wear off by themselves. They are told of no less than this, in ticks. */
    private static final int NEWS = 40;

    public Stain {
        if (left > LONGEST || edge < 0 || edge > left) {
            throw new IllegalArgumentException("No such stain");
        }
    }

    /** None yet, on one who is sprayed with a paint. */
    public static Stain none(Paint paint) {
        return new Stain(paint, 0, 0);
    }

    /**
     * After a tick of spraying. The new paint takes the place of another.
     *
     * @param onEdge whether this tick's paint gets onto the edge of the player's view too
     */
    public Stain sprayed(Paint with, boolean onEdge) {
        return new Stain(with, Math.min(LONGEST, left + A_TICK), onEdge ? Math.min(LONGEST, edge + A_TICK) : edge);
    }

    /** After a tick. */
    public Stain worn() {
        return new Stain(paint, Math.max(0, left - 1), Math.max(0, edge - 1));
    }

    public Stain washed() {
        return none(paint);
    }

    public boolean isGone() {
        return left == 0;
    }

    /** How much of the player it covers, up to 1. */
    public double share() {
        return (double) left / LONGEST;
    }

    /** How much of the edge it covers, up to 1. */
    public double edgeShare() {
        return (double) edge / LONGEST;
    }

    /** Whether clients that have it in another way need to be told. */
    public boolean isNewsTo(Stain other) {
        return isGone() != other.isGone() || !paint.equals(other.paint) || edge > 0 != other.edge > 0
            || Math.max(Math.abs(left - other.left), Math.abs(edge - other.edge)) >= NEWS;
    }
}
