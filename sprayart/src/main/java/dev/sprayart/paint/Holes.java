package dev.sprayart.paint;

/** Paint on a texture with holes, as leaves have: it is on what is there of the block, whose pattern shows through. */
public final class Holes implements Effect {
    /** How bright paint is on the darkest of the texture, out of 255. */
    private static final int DARKEST = 115;
    private final Relief relief;
    private final Effect look;

    /** @param look what else the block does to the look of the paint */
    public Holes(Relief relief, Effect look) {
        this.relief = relief;
        this.look = look;
    }

    @Override
    public boolean marksWall() {
        return look.marksWall();
    }

    @Override
    public int seen(int x, int y, int bare) {
        int argb = look.seen(x, y, bare);
        int shade = relief.shade(y * Canvas.SIZE + x);
        int bright = DARKEST + (255 - DARKEST) * shade / 255;
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            rgb |= (argb >> shift & 255) * bright / 255 << shift;
        }
        return shade == 0 ? 0 : argb & 0xFF000000 | rgb;
    }
}
