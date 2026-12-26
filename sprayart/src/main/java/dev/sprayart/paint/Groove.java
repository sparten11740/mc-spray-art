package dev.sprayart.paint;

/**
 * Paint on snow lies in a groove, whose floor is in the shadow of the walls around it. This is how it looks straight
 * from the front. Paint too thin to press the snow down is only on it.
 */
public final class Groove implements Effect {
    /** The least coverage that presses the snow down. */
    private static final int HEAVY = 2;
    /** How much of thinner paint is seen. */
    private static final double THIN = 0.8;
    /** How far the shadow of a wall falls, in texels. */
    private static final int REACH = 3;
    private static final int DARK = 0x101830;
    /** How dark the floor is next to a wall above it, beside it and below it. */
    private static final double ABOVE = 0.3;
    private static final double BESIDE = 0.22;
    private static final double BELOW = 0.14;
    /**
     * How dark a wall is that faces neither up nor down, and how much more or less one is that does. Each is darker
     * than the floor, as in any hole in the ground. If one were lighter, the paint would seem to stick out.
     */
    private static final double WALL = 0.45;
    private static final double FACING = 0.13;
    private final Canvas paint;
    private final int pixel;
    private final boolean[] open = new boolean[Canvas.TEXELS];

    /** @param pixel the texels across a pixel of the paint, as it is shown */
    public Groove(Canvas paint, int pixel) {
        this.paint = paint;
        this.pixel = pixel;
        for (int at = 0; at < Canvas.TEXELS; at++) {
            open[at] = Texel.coverage(Canvas.texel(paint.cell(at))) >= HEAVY;
        }
    }

    @Override
    public boolean isDeep() {
        return true;
    }

    @Override
    public Dent dent(Relief relief) {
        Dent dent = new Dent(this, relief);
        return dent.size() == 0 ? null : dent;
    }

    @Override
    public Floor floor(Dent dent) {
        return new Floor(this, dent, paint);
    }

    @Override
    public int seen(int x, int y, int argb) {
        return isOpen(x, y) ? floor(x, y, argb) : (int) (THIN * (argb >>> 24)) << 24 | argb & 0xFFFFFF;
    }

    /** Paint at the bottom, which hides all of the snow. */
    int floor(int x, int y, int argb) {
        double dark = 0;
        for (int off = pixel; off <= REACH; off += pixel) {
            double most = !isOpen(x, y - off) ? ABOVE : !isOpen(x - off, y) || !isOpen(x + off, y) ? BESIDE
                : !isOpen(x, y + off) ? BELOW : 0;
            dark = Math.max(dark, most * (1 - (double) (off - pixel) / REACH));
        }
        return darkened(argb, dark);
    }

    /** @param down how much the wall faces down, from -1 to 1 */
    static int wall(int argb, double down) {
        return darkened(argb, WALL + FACING * down);
    }

    /** Past the canvas it goes on as at its edge, as the next one is not known. */
    boolean isOpen(int x, int y) {
        return open[inside(y) * Canvas.SIZE + inside(x)];
    }

    private static int inside(int at) {
        return Math.max(0, Math.min(Canvas.SIZE - 1, at));
    }

    private static int darkened(int argb, double share) {
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int part = argb >> shift & 255;
            rgb |= (int) Math.round(part + ((DARK >> shift & 255) - part) * share) << shift;
        }
        return 0xFF000000 | rgb;
    }
}
