package dev.sprayart.paint;

/**
 * The faces of a block, in the game's own order of directions, and how a canvas lies on each. Its first texel is at the
 * top left for someone who looks at the face, with north at the top of a floor and south at the top of a ceiling. Saved
 * paint relies on both.
 */
public enum Face {
    DOWN(1, 0, 1, 2, -1),
    UP(1, 0, 1, 2, 1),
    NORTH(2, 0, -1, 1, -1),
    SOUTH(2, 0, 1, 1, -1),
    WEST(0, 2, 1, 1, -1),
    EAST(0, 2, -1, 1, -1);

    private static final Face[] ALL = values();
    /** Which of x, y and z it looks along, and which way each side of its canvas runs. */
    private final int normal;
    private final int acrossAxis;
    private final int acrossSign;
    private final int downAxis;
    private final int downSign;

    Face(int normal, int acrossAxis, int acrossSign, int downAxis, int downSign) {
        this.normal = normal;
        this.acrossAxis = acrossAxis;
        this.acrossSign = acrossSign;
        this.downAxis = downAxis;
        this.downSign = downSign;
    }

    /** A block's place in the world. */
    public record Cell(int x, int y, int z) {
        private int along(int axis) {
            return axis == 0 ? x : axis == 1 ? y : z;
        }
    }

    /** @param index as {@link ChunkPaint#key} takes it */
    public static Face of(int index) {
        return ALL[index];
    }

    /** Where a point is across the face's plane, in 1/256 of a block. */
    public long across(double x, double y, double z) {
        return onPlane(acrossSign * along(acrossAxis, x, y, z));
    }

    /** Where a point is down the face's plane, in 1/256 of a block. */
    public long down(double x, double y, double z) {
        return onPlane(downSign * along(downAxis, x, y, z));
    }

    /** Which plane a block's face is on, among all planes of this face. */
    public int depth(Cell block) {
        return block.along(normal);
    }

    /** The block whose face is so many canvases across and down the plane at a depth. */
    public Cell block(int depth, long across, long down) {
        int[] at = new int[3];
        at[normal] = depth;
        at[acrossAxis] = block(acrossSign, across);
        at[downAxis] = block(downSign, down);
        return new Cell(at[0], at[1], at[2]);
    }

    /** The block whose canvas is so many farther across and down than that of another. */
    public Cell beside(Cell block, int across, int down) {
        int[] at = {block.x, block.y, block.z};
        at[acrossAxis] += acrossSign * across;
        at[downAxis] += downSign * down;
        return new Cell(at[0], at[1], at[2]);
    }

    /**
     * A point of a block's canvas in the world: x, y or z, by the axis, from 0 to 1 within the block.
     *
     * @param across from 0 at the left to 1, as is down from the top
     */
    public double point(int axis, double across, double down) {
        if (axis == acrossAxis) {
            return acrossSign > 0 ? across : 1 - across;
        }
        if (axis == downAxis) {
            return downSign > 0 ? down : 1 - down;
        }
        return this == UP || this == SOUTH || this == EAST ? 1 : 0;
    }

    /** The same for a point that is so far behind the canvas, in blocks. */
    double point(int axis, double across, double down, double within) {
        double at = point(axis, across, down);
        return axis != normal ? at : at > 0 ? at - within : at + within;
    }

    /** Where a point within a block is on its canvas, from 0 at the left to 1. The reverse of {@link #point}. */
    double fromLeft(double x, double y, double z) {
        double at = along(acrossAxis, x, y, z);
        return acrossSign > 0 ? at : 1 - at;
    }

    /** Where a point within a block is on its canvas, from 0 at the top to 1. */
    double fromTop(double x, double y, double z) {
        double at = along(downAxis, x, y, z);
        return downSign > 0 ? at : 1 - at;
    }

    /** How far behind the canvas a point within a block is, in blocks. */
    double within(double x, double y, double z) {
        return point(normal, 0, 0) - outward(x, y, z);
    }

    /** How far a way leads out of the block through this face. */
    double outward(double x, double y, double z) {
        double at = along(normal, x, y, z);
        return point(normal, 0, 0) > 0 ? at : -at;
    }

    private static double along(int axis, double x, double y, double z) {
        return axis == 0 ? x : axis == 1 ? y : z;
    }

    private static long onPlane(double blocks) {
        return (long) Math.floor(blocks * Spot.BLOCK);
    }

    /** A side that runs against its axis starts each block at its far end. */
    private static int block(int sign, long cell) {
        return (int) (sign > 0 ? cell : -cell - 1);
    }
}
