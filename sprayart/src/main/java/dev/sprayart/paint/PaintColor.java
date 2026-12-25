package dev.sprayart.paint;

import java.util.Locale;

/** The colors of paint, those of the game's dyes. A texel saves its color by the place here, so the order is fixed. */
public enum PaintColor {
    WHITE(0xF9FFFE, 0xFFD8A8), ORANGE(0xF9801D, 0xFF7A10), MAGENTA(0xC74EBD, 0xFF2BD6),
    LIGHT_BLUE(0x3AB3DA, 0x1FE6FF), YELLOW(0xFED83D, 0xFFE81A), LIME(0x80C71F, 0xA8FF1A), PINK(0xF38BAA, 0xFF5CB4),
    GRAY(0x474F52, PaintColor.NO_NEON), LIGHT_GRAY(0x9D9D97, PaintColor.NO_NEON), CYAN(0x169C9C, 0x00FFC4),
    PURPLE(0x8932B8, 0xB13CFF), BLUE(0x3C44AA, 0x2E6BFF), BROWN(0x835432, 0xFFB000), GREEN(0x5E7C16, 0x1AFF5C),
    RED(0xB02E26, 0xFF3A1A), BLACK(0x1D1D21, 0x6A1BFF);

    public static final int COUNT = 16;
    static final int NO_NEON = -1;
    private static final PaintColor[] ALL = values();
    private final int rgb;
    private final int neon;
    private final String id = name().toLowerCase(Locale.ROOT);

    PaintColor(int rgb, int neon) {
        this.rgb = rgb;
        this.neon = neon;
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

    /** The neon color made with its dye, from the palette of Neon Art, or {@link #NO_NEON}. */
    int neon() {
        return neon;
    }

    /** Its name as the game's items and translations have it, such as light_blue. */
    public String id() {
        return id;
    }
}
