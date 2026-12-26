package dev.sprayart.paint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Where paint lies deeper than the wall around it. The game has drawn the wall by then, and nothing can be drawn behind
 * it. So each opening in it is drawn as the window it is, with what the eye sees through it of the {@link Floor}. That
 * is moved toward the eye, the more the flatter the eye looks. Where it would be past the edge there is one of the
 * walls, and past the edge of the canvas there is the next one.
 */
public final class Dent {
    /** Farther away than this, in blocks, it is flat. */
    public static final double FAR = 24;
    /** The part of the way there on which it gets flatter. */
    private static final double FADE = 1.0 / 3;
    /** In blocks. A layer of snow is a little thicker. */
    private static final double DEPTH = 3.0 / Canvas.SIZE;
    /** The floor is moved no farther than this, in blocks, or paint far off would be all walls. */
    static final double MOST = 4.0 / Canvas.SIZE;
    /** The middle of the first texel and of the last. */
    private static final double FIRST = 0.5 / Canvas.SIZE;
    private static final double LAST = 1 - FIRST;
    /** An opening may be cut in so many both ways, by the canvas that is seen: the one before, this one or the next. */
    private static final int CUTS = 3;
    private final double plane;
    private final boolean[] open = new boolean[Canvas.TEXELS];
    private final List<Opening> openings = new ArrayList<>();

    /** A rectangle, from 0 at the left and the top of the canvas to 1. */
    private record Opening(double left, double top, double right, double bottom) {
    }

    /**
     * Where the eye is.
     *
     * @param across where it is before the canvas, in blocks from its left, as is down from its top
     * @param share how far the floor is moved for each block that the eye is off to the side
     * @param away how far it is from the middle of the canvas, in blocks
     */
    public record Eye(double across, double down, double share, double away) {
        /** The same where a dent gets flatter toward some distance, in blocks, or null from there on. */
        public Eye until(double far) {
            double near = Math.min(1, (1 - away / far) / FADE);
            return near > 0 ? new Eye(across, down, near * share, away) : null;
        }

        /** What is seen at a place on the canvas, across it or down. It may be past the edge. */
        private double seen(double at, double eye) {
            return at + share * (at - eye);
        }

        /** Where on the canvas a place of the floor is seen, across it or down. */
        private double place(double floor, double eye) {
            return (floor + share * eye) / (1 + share);
        }
    }

    /**
     * A part of an opening, and what is seen there. All is from 0 to 1, at the left or the right of it, or at its top
     * or bottom. There are thousands in a frame, so one is used over and over.
     */
    public static final class Window {
        private Eye eye;
        private double left;
        private double top;
        private double right;
        private double bottom;
        private int nextAcross;
        private int nextDown;

        /** Moves to a part of an opening. Whether there is any. */
        private boolean isAt(Opening opening, int part) {
            nextAcross = part % CUTS - 1;
            nextDown = part / CUTS - 1;
            left = Math.max(opening.left, begin(nextAcross, eye.across));
            right = Math.min(opening.right, end(nextAcross, eye.across));
            top = Math.max(opening.top, begin(nextDown, eye.down));
            bottom = Math.min(opening.bottom, end(nextDown, eye.down));
            return left < right && top < bottom;
        }

        private double begin(int next, double from) {
            return next < 0 ? 0 : eye.place(next, from);
        }

        private double end(int next, double from) {
            return next > 0 ? 1 : eye.place(next + 1, from);
        }

        /** Where on the canvas it is. */
        public double across(int right) {
            return right == 0 ? left : this.right;
        }

        public double down(int bottom) {
            return bottom == 0 ? top : this.bottom;
        }

        /** How many canvases farther on the one is that is seen there, from -1 to 1. */
        public int nextAcross() {
            return nextAcross;
        }

        public int nextDown() {
            return nextDown;
        }

        /**
         * What is seen of the floor.
         *
         * @param own whether it is that of this canvas, which goes on past the edge as it is there
         */
        public double floorAcross(int right, boolean own) {
            return floor(eye.seen(across(right), eye.across), nextAcross, own);
        }

        public double floorDown(int bottom, boolean own) {
            return floor(eye.seen(down(bottom), eye.down), nextDown, own);
        }

        private static double floor(double seen, int next, boolean own) {
            return own && next != 0 ? Math.max(FIRST, Math.min(LAST, seen)) : Math.max(0, Math.min(1, seen - next));
        }
    }

    /** @param relief what the paint is on, or null for a whole side of a cube. Only what is flat has openings */
    Dent(Groove groove, Relief relief) {
        plane = relief == null ? 0 : relief.plane();
        for (int at = 0; at < Canvas.TEXELS && !Double.isNaN(plane); at++) {
            open[at] = groove.isOpen(at % Canvas.SIZE, at / Canvas.SIZE)
                && (relief == null || !Double.isNaN(relief.depth(at)));
        }
        boolean[] left = open.clone();
        for (int at = 0; at < Canvas.TEXELS; at++) {
            if (left[at]) {
                openings.add(take(left, at % Canvas.SIZE, at / Canvas.SIZE));
            }
        }
    }

    /** Takes a large rectangle, as each is drawn on its own. */
    private static Opening take(boolean[] from, int left, int top) {
        int right = left;
        while (right < Canvas.SIZE && from[top * Canvas.SIZE + right]) {
            right++;
        }
        int bottom = top;
        while (bottom < Canvas.SIZE && isWhole(from, bottom * Canvas.SIZE + left, right - left)) {
            Arrays.fill(from, bottom * Canvas.SIZE + left, bottom * Canvas.SIZE + right, false);
            bottom++;
        }
        return new Opening((double) left / Canvas.SIZE, (double) top / Canvas.SIZE, (double) right / Canvas.SIZE,
            (double) bottom / Canvas.SIZE);
    }

    private static boolean isWhole(boolean[] row, int from, int length) {
        for (int at = from; at < from + length; at++) {
            if (!row[at]) {
                return false;
            }
        }
        return true;
    }

    /** Whether a texel is in an opening. What the block does not reach up to is not. */
    boolean isOpen(int texel) {
        return open[texel];
    }

    /** How many openings it has. */
    public int size() {
        return openings.size();
    }

    /** How far within the block the wall around it is, in blocks. */
    public double plane() {
        return plane;
    }

    /** An eye at x, y and z within the block or around it, or null where it is behind the wall or too far away. */
    public Eye eye(Face face, double x, double y, double z) {
        double across = face.fromLeft(x, y, z);
        double down = face.fromTop(x, y, z);
        double before = plane - face.within(x, y, z);
        double aside = Math.hypot(across - 0.5, down - 0.5);
        double away = Math.hypot(aside, before);
        return before <= 0 || away >= FAR ? null
            : new Eye(across, down, Math.min(DEPTH / before, MOST / (aside + 0.5)), away);
    }

    /** Whether any of what another canvas sees of this one is in an opening. If not, that is not of the same groove. */
    public boolean isOpenIn(Window window) {
        int right = (int) Math.ceil(window.floorAcross(1, false) * Canvas.SIZE);
        int bottom = (int) Math.ceil(window.floorDown(1, false) * Canvas.SIZE);
        boolean any = false;
        for (int y = (int) (window.floorDown(0, false) * Canvas.SIZE); y < bottom && !any; y++) {
            int x = (int) (window.floorAcross(0, false) * Canvas.SIZE);
            while (x < right && !open[y * Canvas.SIZE + x]) {
                x++;
            }
            any = x < right;
        }
        return any;
    }

    /** Goes through all that the eye sees in the openings, with the same window for each part. */
    public void draw(Eye eye, Window window, Consumer<Window> parts) {
        window.eye = eye;
        for (Opening opening : openings) {
            for (int part = 0; part < CUTS * CUTS; part++) {
                draw(opening, part, window, parts);
            }
        }
    }

    private static void draw(Opening opening, int part, Window window, Consumer<Window> parts) {
        if (window.isAt(opening, part)) {
            parts.accept(window);
        }
    }

    /**
     * How far from its place a texel is seen, across and down where 1 is all of the canvas, or null where an edge hides
     * it. Paint too thin for the floor is not moved.
     */
    public double[] moved(Eye eye, int texel) {
        if (!open[texel]) {
            return new double[2];
        }
        double fromLeft = (texel % Canvas.SIZE + 0.5) / Canvas.SIZE;
        double fromTop = (texel / Canvas.SIZE + 0.5) / Canvas.SIZE;
        double across = eye.place(fromLeft, eye.across);
        double down = eye.place(fromTop, eye.down);
        boolean on = Math.min(across, down) >= 0 && Math.max(across, down) < 1;
        return on && open[(int) (down * Canvas.SIZE) * Canvas.SIZE + (int) (across * Canvas.SIZE)]
            ? new double[] {across - fromLeft, down - fromTop} : null;
    }
}
