package dev.sprayart.paint;

import java.util.List;
import java.util.stream.Stream;

/** The eight paints of each kind that the wheel offers. The same place is about the same color in each. */
public final class Palette {
    /** How many of a kind there are. */
    public static final int SIZE = 8;
    private static final List<List<Paint>> PAINTS = List.of(
        paints(Finish.MATTE, PaintColor.WHITE, PaintColor.YELLOW, PaintColor.ORANGE, PaintColor.RED, PaintColor.PINK,
            PaintColor.LIGHT_BLUE, PaintColor.LIME, PaintColor.BLACK),
        paints(Finish.GLITTER, PaintColor.WHITE, PaintColor.YELLOW, PaintColor.ORANGE, PaintColor.RED, PaintColor.PINK,
            PaintColor.LIGHT_BLUE, PaintColor.LIME, PaintColor.BLACK),
        paints(Finish.NEON, PaintColor.WHITE, PaintColor.YELLOW, PaintColor.ORANGE, PaintColor.RED, PaintColor.PINK,
            PaintColor.BLUE, PaintColor.GREEN, PaintColor.PURPLE));

    private Palette() {
    }

    private static List<Paint> paints(Finish finish, PaintColor... colors) {
        return Stream.of(colors).map(color -> new Paint(finish, color)).toList();
    }

    /** Clockwise from the top. */
    public static List<Paint> of(Finish finish) {
        return PAINTS.get(finish.ordinal());
    }
}
