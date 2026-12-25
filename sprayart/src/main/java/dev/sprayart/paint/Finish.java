package dev.sprayart.paint;

/** The kinds of paint there are. A texel saves its kind by the place here, so the order is fixed. */
public enum Finish {
    /** The plain one, in the colors of the game's dyes. */
    MATTE,
    /** The same colors with specks that sparkle. */
    GLITTER,
    /** Bright colors of its own, one for each dye that has any. */
    NEON;

    public boolean has(PaintColor color) {
        return this != NEON || color.neon() != PaintColor.NO_NEON;
    }

    int rgb(PaintColor color) {
        return this == NEON ? color.neon() : color.rgb();
    }
}
