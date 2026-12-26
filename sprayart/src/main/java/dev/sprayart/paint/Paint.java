package dev.sprayart.paint;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** What a can sprays: a color of one kind. Where there are many, as on a canvas, it goes by its index. */
public record Paint(Finish finish, PaintColor color) {
    /** Above every index. Not each below it is a paint. */
    public static final int COUNT = Finish.values().length * PaintColor.COUNT;
    /** How many different dice there are for a texel. */
    public static final int DICE = 256;
    private static final int WHITE = 0xFFFFFF;
    /** How much of glitter is white, in percent. */
    private static final int SPECKS = 12;
    private static final Paint[] ALL = IntStream.range(0, COUNT).mapToObj(Paint::make).toArray(Paint[]::new);
    /** A can on the screen asks for its paint in each frame. */
    private static final Map<String, Paint> BY_ID = Stream.of(ALL).filter(Objects::nonNull)
        .collect(Collectors.toUnmodifiableMap(Paint::id, paint -> paint));

    public Paint {
        if (!finish.has(color)) {
            throw new IllegalArgumentException("No " + finish + " paint is " + color);
        }
    }

    private static Paint make(int index) {
        Finish finish = Finish.values()[index / PaintColor.COUNT];
        PaintColor color = PaintColor.of(index % PaintColor.COUNT);
        return finish.has(color) ? new Paint(finish, color) : null;
    }

    public static boolean exists(int index) {
        return index >= 0 && index < COUNT && ALL[index] != null;
    }

    /** @param index of a paint that exists */
    public static Paint of(int index) {
        return ALL[index];
    }

    /** The paint of that id, or the other one where there is none. */
    public static Paint of(String id, Paint otherwise) {
        return BY_ID.getOrDefault(id, otherwise);
    }

    public int index() {
        return finish.ordinal() * PaintColor.COUNT + color.ordinal();
    }

    /** Its name in saves, such as neon.light_blue. */
    public String id() {
        return finish.name().toLowerCase(Locale.ROOT) + "." + color.id();
    }

    public int rgb() {
        return finish.rgb(color);
    }

    /**
     * Its color at one texel, as glitter has white, lighter and darker specks in it.
     *
     * @param dice below {@link #DICE}, by chance, but the same for a texel each time, or the specks would flicker
     */
    public int rgb(int dice) {
        int percent = 100 * dice / DICE;
        if (finish != Finish.GLITTER || percent >= 42) {
            return rgb();
        }
        if (percent >= 30) {
            return mix(rgb(), 0, 35);
        }
        return percent >= SPECKS ? mix(rgb(), WHITE, 50) : WHITE;
    }

    /** What lies on the plain color of glitter for a throw of the dice, as alpha, red, green and blue. */
    static int speck(int dice) {
        int percent = 100 * dice / DICE;
        if (percent >= 30) {
            return percent < 42 ? 0x59000000 : 0;
        }
        return percent >= SPECKS ? 0x80FFFFFF : 0xFFFFFFFF;
    }

    /** Whether it has one of glitter's white specks at a texel, by the same dice. */
    public boolean isSpeck(int dice) {
        return finish == Finish.GLITTER && 100 * dice / DICE < SPECKS;
    }

    /** One color with so many percent of another in it. */
    private static int mix(int rgb, int other, int percent) {
        int mixed = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            int from = rgb >> shift & 0xFF;
            mixed |= from + ((other >> shift & 0xFF) - from) * percent / 100 << shift;
        }
        return mixed;
    }
}
