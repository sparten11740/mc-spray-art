package dev.sprayart.paint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A flat part of a block's model that faces the way of a canvas, whose paint is on it as if sprayed from straight
 * ahead. It is a parallelogram, as every part of the game's models is.
 */
public final class Piece {
    public static final int CORNERS = 4;
    /**
     * How far it may be turned away and still have paint: just over the 45 degrees that plants are. One that faces no
     * side as well as that has the paint of the side it faces best.
     */
    private static final double FACING = 0.6;
    private static final double STRAIGHT = 0.99;
    private static final double TINY = 1e-5;
    /** Closer than this, in blocks, two depths are one. */
    private static final double SAME = 1e-3;
    /** What hangs over the edge of a block by no more than this, in blocks, is not cut off. */
    private static final double LEAST = 1.0 / 64;
    /** A corner farther off than this, in blocks, is a mistake in the model. */
    private static final double FAR = 8;
    /** Farther than any part is within its block. */
    private static final double BEHIND = 100;
    private static final int AXES = 3;
    /** Corners go around it: the second is at the end of its first side, and the fourth at that of its last. */
    private static final int LAST = 3;
    private final double[] corners;
    private final double[] onCanvas;
    private final double[] onTexture;
    private final double[] deep;
    private final Pattern pattern;
    private final boolean slanted;
    private final boolean shaded;
    /** Whether it hangs over the edge, and has paint as in a mirror. */
    private boolean over;

    /** Takes each part of a piece on the canvas. */
    @FunctionalInterface
    interface Texels {
        /**
         * @param depth how far within the block it is, in blocks
         * @param shade that of the texture, up to 255, and 0 in a hole
         */
        void take(int texel, double depth, int shade);
    }

    private Piece(double[] corners, double[] onCanvas, double[] onTexture, double[] deep, Pattern pattern,
        boolean slanted, boolean shaded) {
        this.corners = corners;
        this.onCanvas = onCanvas;
        this.onTexture = onTexture;
        this.deep = deep;
        this.pattern = pattern;
        this.slanted = slanted;
        this.shaded = shaded;
    }

    /**
     * What a canvas has of a part of a model. None where that faces another way. A part that hangs over the edge of its
     * block is cut there, and the paint goes on as in a mirror, as no canvas is there.
     *
     * @param corners x, y and z of each within the block, against the clock for one who sees it
     * @param onTexture where each is on the texture, across and down, from 0 to 1
     * @param shaded whether the game draws it darker by the side it faces
     */
    public static List<Piece> of(Face face, double[] corners, double[] onTexture, Pattern pattern, boolean shaded) {
        double facing = isSane(corners) && isSane(onTexture) ? facing(face, corners) : 0;
        if (facing == 0) {
            return List.of();
        }
        double[] onCanvas = new double[2 * CORNERS];
        double[] deep = new double[CORNERS];
        for (int corner = 0; corner < CORNERS; corner++) {
            double x = corners[corner * AXES];
            double y = corners[corner * AXES + 1];
            double z = corners[corner * AXES + 2];
            onCanvas[corner * 2] = face.fromLeft(x, y, z);
            onCanvas[corner * 2 + 1] = face.fromTop(x, y, z);
            deep[corner] = face.within(x, y, z);
        }
        List<Piece> pieces = new ArrayList<>();
        new Piece(corners, onCanvas, onTexture, deep, pattern, facing < STRAIGHT, shaded).cut(0)
            .forEach(part -> pieces.addAll(part.cut(1)));
        pieces.forEach(Piece::fold);
        return pieces;
    }

    /** Whether it is all numbers, and none too far off to work with. */
    private static boolean isSane(double[] numbers) {
        return Arrays.stream(numbers).allMatch(number -> Math.abs(number) <= FAR);
    }

    /** The cosine of the angle between a part and the canvas, or 0 where it has no paint. */
    private static double facing(Face face, double[] at) {
        double[] normal = new double[AXES];
        double length = 0;
        double most = 0;
        for (int axis = 0; axis < AXES; axis++) {
            int next = (axis + 1) % AXES;
            int last = (axis + 2) % AXES;
            normal[axis] = (at[AXES + next] - at[next]) * (at[LAST * AXES + last] - at[last])
                - (at[AXES + last] - at[last]) * (at[LAST * AXES + next] - at[next]);
            length += normal[axis] * normal[axis];
            most = Math.max(most, Math.abs(normal[axis]));
        }
        double facing = face.outward(normal[0], normal[1], normal[2]) / Math.sqrt(length);
        return facing > Math.min(FACING, most / Math.sqrt(length) - TINY) ? facing : 0;
    }

    /** @param axis 0 to cut where one block ends across the canvas and the next begins, and 1 for down */
    private List<Piece> cut(int axis) {
        double from = onCanvas[axis];
        double first = onCanvas[2 + axis] - from;
        double last = onCanvas[LAST * 2 + axis] - from;
        if (Math.min(Math.abs(first), Math.abs(last)) > TINY) {
            // Turned within its plane, as no cut would leave parallelograms.
            return List.of(this);
        }
        boolean alongFirst = Math.abs(first) > Math.abs(last);
        double way = alongFirst ? first : last;
        List<Piece> parts = new ArrayList<>();
        double begin = 0;
        while (begin < 1 - TINY) {
            double at = from + way * begin;
            double edge = way > 0 ? Math.floor(at + LEAST) + 1 : Math.ceil(at - LEAST) - 1;
            double cut = (edge - from) / way;
            double end = Math.abs(way) * (1 - cut) > LEAST ? cut : 1;
            parts.add(part(alongFirst, begin, end));
            begin = end;
        }
        return parts;
    }

    private Piece part(boolean alongFirst, double begin, double end) {
        return new Piece(part(corners, alongFirst, begin, end), part(onCanvas, alongFirst, begin, end),
            part(onTexture, alongFirst, begin, end), part(deep, alongFirst, begin, end), pattern, slanted,
            shaded);
    }

    /** Some value or values of each corner, for a part of the way along the first or the last side. */
    private static double[] part(double[] of, boolean alongFirst, double begin, double end) {
        int each = of.length / CORNERS;
        double[] part = new double[of.length];
        for (int at = 0; at < of.length; at++) {
            int corner = at / each;
            int start = alongFirst ? corner == 0 || corner == 1 ? 0 : LAST : corner == 0 || corner == LAST ? 0 : 1;
            int stop = alongFirst ? start == 0 ? 1 : 2 : start == 0 ? LAST : 2;
            double share = (alongFirst ? corner == 0 || corner == LAST : corner < 2) ? begin : end;
            double from = of[start * each + at % each];
            part[at] = from + share * (of[stop * each + at % each] - from);
        }
        return part;
    }

    /** Has it on the canvas, with every second block past the edge the other way round. */
    private void fold() {
        for (int axis = 0; axis < 2; axis++) {
            double low = Math.min(Math.min(onCanvas[axis], onCanvas[2 + axis]),
                Math.min(onCanvas[4 + axis], onCanvas[6 + axis]));
            double high = Math.max(Math.max(onCanvas[axis], onCanvas[2 + axis]),
                Math.max(onCanvas[4 + axis], onCanvas[6 + axis]));
            double block = Math.floor((low + high) / 2);
            over |= block != 0;
            // One that was not cut may reach over the edge, and moves in as a whole.
            double in = Math.max(0, block - low) - Math.max(0, high - block - 1);
            for (int corner = 0; corner < CORNERS; corner++) {
                double at = onCanvas[corner * 2 + axis] - block + in;
                onCanvas[corner * 2 + axis] = Math.max(0, Math.min(1, block % 2 == 0 ? at : 1 - at));
            }
        }
    }

    /** Whether it is turned away from the canvas, as the leaves of plants are. */
    public boolean isSlanted() {
        return slanted;
    }

    /** Whether the game draws it darker by the side it faces, as it does not with plants. */
    public boolean isShaded() {
        return shaded;
    }

    /** A corner's x, y or z within the block. */
    public double at(int corner, int axis) {
        return corners[corner * AXES + axis];
    }

    /** Where a corner is on the canvas, from 0 at the left to 1. */
    public double across(int corner) {
        return onCanvas[corner * 2];
    }

    /** Where a corner is on the canvas, from 0 at the top to 1. */
    public double down(int corner) {
        return onCanvas[corner * 2 + 1];
    }

    /** How far within the block its farthest corner is. It is less than 0 where it sticks out. */
    public double within() {
        return Math.max(Math.max(deep[0], deep[1]), Math.max(deep[2], deep[LAST]));
    }

    /** The same for its nearest corner. */
    double nearest() {
        return Math.min(Math.min(deep[0], deep[1]), Math.min(deep[2], deep[LAST]));
    }

    /** Whether it hangs over the edge of its block, and so is seen beside a cube that hides the rest. */
    boolean isOver() {
        return over;
    }

    /** How much farther back it counts as, so that what hangs over is not before what is in the block. */
    double behind() {
        return over ? BEHIND : 0;
    }

    /** How much of the canvas it takes, up to 1. */
    double area() {
        return Math.abs((across(1) - across(0)) * (down(LAST) - down(0))
            - (down(1) - down(0)) * (across(LAST) - across(0)));
    }

    /** Whether it is all of the block's side. */
    boolean isWhole() {
        return !slanted && !over && area() > 1 - SAME && Arrays.stream(deep).allMatch(at -> Math.abs(at) < SAME);
    }

    /** Whether another one is on the very same place, as one a little before it would hide the paint. */
    boolean isWhere(Piece other) {
        return IntStream.range(0, corners.length).allMatch(at -> Math.abs(corners[at] - other.corners[at]) < TINY);
    }

    /** Goes through all texels of the canvas whose middle is on it. */
    void eachTexel(Texels texels) {
        int left = texel(Math.min(Math.min(across(0), across(1)), Math.min(across(2), across(LAST))));
        int right = texel(Math.max(Math.max(across(0), across(1)), Math.max(across(2), across(LAST))));
        int top = texel(Math.min(Math.min(down(0), down(1)), Math.min(down(2), down(LAST))));
        int bottom = texel(Math.max(Math.max(down(0), down(1)), Math.max(down(2), down(LAST))));
        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                show(texels, x, y);
            }
        }
    }

    private static int texel(double at) {
        return Math.min(Canvas.SIZE - 1, (int) (at * Canvas.SIZE));
    }

    /** Works out how far along the first and the last side a texel is, each from 0 to 1 where it is on the piece. */
    private void show(Texels texels, int texelX, int texelY) {
        double sideX = across(1) - across(0);
        double sideY = down(1) - down(0);
        double lastX = across(LAST) - across(0);
        double lastY = down(LAST) - down(0);
        double x = (texelX + 0.5) / Canvas.SIZE - across(0);
        double y = (texelY + 0.5) / Canvas.SIZE - down(0);
        double area = sideX * lastY - sideY * lastX;
        double first = (x * lastY - y * lastX) / area;
        double last = (sideX * y - sideY * x) / area;
        if (area != 0 && Math.min(first, last) >= 0 && Math.max(first, last) <= 1) {
            texels.take(texelY * Canvas.SIZE + texelX, between(deep, 1, 0, first, last),
                pattern.shade(between(onTexture, 2, 0, first, last), between(onTexture, 2, 1, first, last)));
        }
    }

    /**
     * Some value of each corner at a point between them.
     *
     * @param each how many values a corner has
     * @param at which of them it is
     */
    private static double between(double[] of, int each, int at, double first, double last) {
        return of[at] + first * (of[each + at] - of[at]) + last * (of[LAST * each + at] - of[at]);
    }

    /** Whether the texture on it has some. */
    boolean hasHoles() {
        return pattern.hasHoles();
    }
}
