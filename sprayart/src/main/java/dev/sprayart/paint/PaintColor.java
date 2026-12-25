package dev.sprayart.paint;

import java.util.Locale;

/** The colors of paint, those of the game's dyes. A texel saves its color by the place here, so the order is fixed. */
public enum PaintColor {
    WHITE(0xF9FFFE), ORANGE(0xF9801D), MAGENTA(0xC74EBD), LIGHT_BLUE(0x3AB3DA), YELLOW(0xFED83D), LIME(0x80C71F),
    PINK(0xF38BAA), GRAY(0x474F52), LIGHT_GRAY(0x9D9D97), CYAN(0x169C9C), PURPLE(0x8932B8), BLUE(0x3C44AA),
    BROWN(0x835432), GREEN(0x5E7C16), RED(0xB02E26), BLACK(0x1D1D21);

    private static final PaintColor[] ALL = values();
    private final int rgb;
    private final String id = name().toLowerCase(Locale.ROOT);

    PaintColor(int rgb) {
        this.rgb = rgb;
    }

    public static PaintColor of(int index) {
        return ALL[index];
    }

    /** The color of that name, or the other one where there is none. */
    public static PaintColor of(String id, PaintColor otherwise) {
        for (PaintColor color : ALL) {
            if (color.id.equals(id)) {
                return color;
            }
        }
        return otherwise;
    }

    public int rgb() {
        return rgb;
    }

    /** Its name as the game's items and translations have it, such as light_blue. */
    public String id() {
        return id;
    }
}
