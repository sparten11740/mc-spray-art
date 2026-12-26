package dev.sprayart.paint;

/**
 * One puff of a tool on a plane. Paint and water are dense in the middle and speckled toward the edge. Server and
 * client paint it alike, so it counts in whole numbers only. Lengths are in 1/256 of a block.
 *
 * @param paint its index, and 0 for water and the eraser, which have none
 * @param u where its middle is across the canvas, which may lie beyond it for a spot spilling over from a neighbor
 * @param v the same, down the canvas
 * @param seed varies the speckles from puff to puff, but not between canvases of the same puff
 */
public record Spot(Tool tool, int u, int v, int radius, int paint, int strength, int seed) {
    public static final int BLOCK = 256;
    /** Three quarters of a block. One twice as wide takes four times as long to paint. */
    public static final int MAX_RADIUS = BLOCK * 3 / 4;
    /** Farther off no spot reaches a canvas, and the squares below stay well inside an int. */
    private static final int FARTHEST = 2 * BLOCK;
    private static final int NOISE = 256;
    /** The width of a texel. */
    private static final int TEXEL = BLOCK / Canvas.SIZE;

    public Spot {
        if (radius < 1 || radius > MAX_RADIUS || strength < 1 || strength > Texel.FULL || far(u) || far(v)
            || !Paint.exists(paint)) {
            throw new IllegalArgumentException("No such spot");
        }
    }

    /** Compared on both sides, as the smallest int has no absolute value. */
    private static boolean far(int offset) {
        return offset < -FARTHEST || offset > FARTHEST;
    }

    /** What a spot is made by. */
    public enum Tool {
        /** Adds paint. */
        CAN,
        /** Thins paint of any color, as the pressure washer's water does. */
        WATER,
        /** Takes off all paint within a sharp edge. */
        ERASER
    }

    /** A spot of paint. */
    public Spot(int u, int v, int radius, int paint, int strength, int seed) {
        this(Tool.CAN, u, v, radius, paint, strength, seed);
    }

    /** A spot that takes paint off. */
    public static Spot cleaning(Tool tool, int u, int v, int radius, int strength, int seed) {
        return new Spot(tool, u, v, radius, 0, strength, seed);
    }

    /**
     * The same spot as a canvas next to its own sees it, for a spot whose middle is on its own canvas.
     *
     * @param across from -1 to 1, as no spot reaches farther
     * @param down the same
     */
    public Spot seenFrom(int across, int down) {
        return new Spot(tool, u - across * BLOCK, v - down * BLOCK, radius, paint, strength, seed);
    }

    /** The same spot farther across and down the canvas, however far a mod has its block from its place. */
    public Spot moved(int across, int down) {
        return new Spot(tool, within(u + across), within(v + down), radius, paint, strength, seed);
    }

    /** One that is too far off to reach the canvas stays so. */
    private static int within(int offset) {
        return Math.max(-FARTHEST, Math.min(FARTHEST, offset));
    }

    /** The same spot as far from the right as this is from the left. */
    public Spot mirrored() {
        return new Spot(tool, BLOCK - u, v, radius, paint, strength, seed);
    }

    /** Whether its circle reaches the canvas. */
    public boolean touches() {
        int du = u - Math.max(0, Math.min(BLOCK, u));
        int dv = v - Math.max(0, Math.min(BLOCK, v));
        return du * du + dv * dv < radius * radius;
    }

    /** Paints a canvas without painters, as clients have them. Whether anything changed. */
    public boolean paint(Canvas canvas) {
        return paint(canvas, null);
    }

    /**
     * Paints the canvas in the name of the patch's owner. Whether anything changed.
     *
     * @param patch notes what did, to be undone, or null where nobody will
     */
    boolean paint(Canvas canvas, Patch patch) {
        int painter = patch == null ? Painters.UNKNOWN : Painters.number(patch.owner());
        int toX = last(u);
        int toY = last(v);
        boolean changed = false;
        for (int y = first(v); y <= toY; y++) {
            for (int x = first(u); x <= toX; x++) {
                changed |= paint(canvas, patch, painter, x, y);
            }
        }
        return changed;
    }

    private int first(int middle) {
        return Math.max(0, Math.floorDiv(middle - radius, TEXEL));
    }

    private int last(int middle) {
        return Math.min(Canvas.SIZE - 1, Math.floorDiv(middle + radius, TEXEL));
    }

    private boolean paint(Canvas canvas, Patch patch, int painter, int x, int y) {
        int du = x * TEXEL + TEXEL / 2 - u;
        int dv = y * TEXEL + TEXEL / 2 - v;
        int at = y * Canvas.SIZE + x;
        int old = canvas.cell(at);
        byte texel = after(Canvas.texel(old), du * du + dv * dv, noise(du, dv));
        if (texel == Canvas.texel(old)) {
            return false;
        }
        // Water leaves the paint to its painter.
        int now = Canvas.cell(texel, tool == Tool.CAN ? painter : Canvas.painter(old));
        canvas.set(at, now);
        if (patch != null) {
            patch.note(at, old, now, tool == Tool.WATER);
        }
        return true;
    }

    private byte after(byte old, int distanceSquared, int noise) {
        if (tool == Tool.ERASER) {
            return distanceSquared < radius * radius ? Texel.BARE : old;
        }
        int coverage = coverage(distanceSquared, noise & NOISE - 1);
        if (coverage == 0) {
            return old;
        }
        return tool == Tool.WATER ? Texel.washed(old, coverage)
            : Texel.sprayed(old, paint, coverage, noise >>> 8 & NOISE - 1);
    }

    /** Falls off with the square of the distance; the noise decides whether a part of a level counts as one. */
    private int coverage(int distanceSquared, int noise) {
        int whole = radius * radius;
        if (distanceSquared >= whole) {
            return 0;
        }
        int share = (int) ((long) strength * NOISE * (whole - distanceSquared) / whole);
        return Math.min(Texel.FULL, (share + noise) / NOISE);
    }

    /** From the place within the spot, so that a spot over an edge has the same speckles on both sides. */
    private int noise(int du, int dv) {
        int hash = seed * 0x9E3779B9 ^ du * 0x85EBCA6B ^ dv * 0xC2B2AE35;
        hash = (hash ^ hash >>> 15) * 0x2C1B3C6D;
        return hash ^ hash >>> 13;
    }
}
