package dev.sprayart.paint;

/**
 * Makes paint on snow look pressed into it: in the shadow of its edge at the upper left, where the light is from, and
 * lit at the lower right. The snow around it gets a rim.
 */
public final class Groove implements Effect {
    /** How far the shadow falls, in texels. */
    private static final int REACH = 4;
    private static final double DEEP = 0.12;
    private static final double SHADOW = 0.5;
    private static final double SHINE = 0.35;
    private static final double RIM = 0.45;
    private static final int DARK = 0x101830;
    private static final int LIT = 0xFFFFFF;
    /** Snow in the shade. */
    private static final int SHADED = 0xA9BCD6;
    private final double[] covers = new double[Canvas.TEXELS];
    private final int pixel;

    /** @param pixel the texels across a pixel of the paint, as it is shown */
    public Groove(Canvas paint, int pixel) {
        this.pixel = pixel;
        for (int at = 0; at < Canvas.TEXELS; at++) {
            covers[at] = (double) Texel.coverage(Canvas.texel(paint.cell(at))) / Texel.FULL;
        }
    }

    @Override
    public boolean marksWall() {
        return true;
    }

    @Override
    public int seen(int x, int y, int argb) {
        double here = cover(x, y);
        if (here == 0) {
            double above = Math.max(cover(x + pixel, y), cover(x, y + pixel));
            return above == 0 ? argb : (int) (255 * RIM * above) << 24 | SHADED;
        }
        double dark = 0;
        double lit = 0;
        for (int off = pixel; off <= REACH; off += pixel) {
            double less = 1 - (double) (off - pixel) / REACH;
            dark = Math.max(dark, less * (here - Math.min(cover(x - off, y), cover(x, y - off))));
            lit = Math.max(lit, less * (here - Math.min(cover(x + off, y), cover(x, y + off))));
        }
        int rgb = mixed(mixed(argb, DARK, DEEP + SHADOW * dark), LIT, SHINE * lit * (1 - dark));
        return argb & 0xFF000000 | rgb;
    }

    /** Past the canvas it goes on as at its edge, as the next one is not known. */
    private double cover(int x, int y) {
        return covers[inside(y) * Canvas.SIZE + inside(x)];
    }

    private static int inside(int at) {
        return Math.max(0, Math.min(Canvas.SIZE - 1, at));
    }

    private static int mixed(int from, int to, double share) {
        int mixed = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int part = from >> shift & 255;
            mixed |= (int) Math.round(part + ((to >> shift & 255) - part) * share) << shift;
        }
        return mixed;
    }
}
