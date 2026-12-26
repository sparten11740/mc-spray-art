package dev.sprayart.paint;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * The look of what is seen through the openings of a {@link Dent}, side by side on a canvas: the floor of the groove
 * where the openings are, and its walls around them.
 */
public final class Floor implements Effect {
    /** So many texels around an opening are its walls, no fewer than the floor is moved both ways together. */
    private static final int WALLS = 6;
    /** Which way a wall faces is taken from the openings so many texels around it. */
    private static final int AROUND = 4;
    private static final int[] ACROSS = {1, 0, -1, 0};
    private static final int[] DOWN = {0, 1, 0, -1};
    private final Groove groove;
    private final Dent dent;
    /** The paint of the floor, and on the walls that of the floor beside them. */
    private final Canvas paint = new Canvas();
    /** How far each wall is from the floor, in texels. */
    private final int[] away = new int[Canvas.TEXELS];
    /** How much each wall faces down the canvas, from -1 to 1. */
    private final double[] facing = new double[Canvas.TEXELS];

    /** Has the walls painted as the floor beside them, and shaded by the way they face, from the openings outwards. */
    Floor(Groove groove, Dent dent, Canvas from) {
        this.groove = groove;
        this.dent = dent;
        Queue<Integer> next = new ArrayDeque<>();
        for (int at = 0; at < Canvas.TEXELS; at++) {
            if (dent.isOpen(at)) {
                int kind = Texel.paint(Canvas.texel(from.cell(at)));
                paint.set(at, Canvas.cell(Texel.of(kind, Texel.FULL), Painters.UNKNOWN));
                next.add(at);
            }
        }
        while (!next.isEmpty()) {
            int at = next.remove();
            for (int way = 0; way < ACROSS.length && away[at] < WALLS; way++) {
                spread(next, at, at % Canvas.SIZE + ACROSS[way], at / Canvas.SIZE + DOWN[way]);
            }
        }
    }

    private void spread(Queue<Integer> next, int from, int x, int y) {
        int to = y * Canvas.SIZE + x;
        if (Math.min(x, y) < 0 || Math.max(x, y) >= Canvas.SIZE || paint.cell(to) != 0) {
            return;
        }
        paint.set(to, paint.cell(from));
        away[to] = away[from] + 1;
        facing[to] = away[from] == 0 ? facing(x, y) : facing[from];
        next.add(to);
    }

    /** A wall faces the openings around it. */
    private double facing(int x, int y) {
        double across = 0;
        double down = 0;
        for (int at = 0; at < (2 * AROUND + 1) * (2 * AROUND + 1); at++) {
            int offX = at % (2 * AROUND + 1) - AROUND;
            int offY = at / (2 * AROUND + 1) - AROUND;
            boolean open = groove.isOpen(x + offX, y + offY);
            across += open ? offX : 0;
            down += open ? offY : 0;
        }
        double length = Math.hypot(across, down);
        return length == 0 ? 0 : down / length;
    }

    /** The paint to draw this look of. */
    public Canvas paint() {
        return paint;
    }

    @Override
    public int seen(int x, int y, int argb) {
        int wall = argb == 0 ? 0 : Groove.wall(argb, facing[y * Canvas.SIZE + x]);
        return dent.isOpen(y * Canvas.SIZE + x) ? groove.floor(x, y, argb) : wall;
    }
}
