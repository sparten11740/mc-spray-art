package dev.sprayart.paint;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What a can sprays: a color of one kind. Where there are many, as on a canvas, it goes by its index.
 *
 * @param color the game's own one, or null where a player mixed it
 */
public record Paint(Finish finish, PaintColor color, int rgb) {
    /** Above every index of a paint in one of the game's colors. Not each below it is a paint. */
    public static final int COUNT = Finish.values().length * PaintColor.COUNT;
    /** The index of no paint. */
    public static final int NONE = -1;
    /** Above every index. */
    public static final int INDICES = 1 << 27;
    /** How many different dice there are for a texel. */
    public static final int DICE = 256;
    private static final int WHITE = 0xFFFFFF;
    /** Where the index of a mixed paint has its kind, above its color. */
    private static final int KIND = 24;
    /** The index of a mixed paint has this as well, which puts it above all others. */
    private static final int MIXED = 1 << 26;
    private static final Finish[] FINISHES = Finish.values();
    /** How much of glitter is white, in percent. */
    private static final int SPECKS = 12;
    private static final Paint[] ALL = IntStream.range(0, COUNT).mapToObj(Paint::make).toArray(Paint[]::new);
    /** A can on the screen asks for its paint in each frame. */
    private static final Map<String, Paint> BY_ID = Stream.of(ALL).filter(Objects::nonNull)
        .collect(Collectors.toUnmodifiableMap(Paint::id, paint -> paint));

    /** The names that were last read, each where its hash puts it, as the game asks a can many times a frame. */
    private static final Named[] NAMED = new Named[64];

    /** What a name that is none of the game's paints stands for, which is null where it is no paint at all. */
    private record Named(String id, Paint paint) {
    }

    public Paint {
        if (color == null ? rgb < 0 || rgb > WHITE : !finish.has(color) || rgb != finish.rgb(color)) {
            throw new IllegalArgumentException("No " + finish + " paint is " + color + " " + rgb);
        }
    }

    public Paint(Finish finish, PaintColor color) {
        this(finish, color, finish.rgb(color));
    }

    /** Paint of any color, which is one of the game's own where it is the same. */
    public static Paint mixed(Finish finish, int rgb) {
        return BY_ID.values().stream().filter(paint -> paint.finish == finish && paint.rgb == rgb).findAny()
            .orElseGet(() -> new Paint(finish, null, rgb));
    }

    private static Paint make(int index) {
        Finish finish = finish(index);
        PaintColor color = PaintColor.of(index % PaintColor.COUNT);
        return finish.has(color) ? new Paint(finish, color) : null;
    }

    public static boolean exists(int index) {
        return index >= MIXED ? index < INDICES && (index - MIXED) >> KIND < FINISHES.length
            : index >= 0 && index < COUNT && ALL[index] != null;
    }

    /** @param index of a paint that exists */
    public static Paint of(int index) {
        return index < COUNT ? ALL[index] : new Paint(finish(index), null, index & WHITE);
    }

    /** The kind of a paint that exists. */
    static Finish finish(int index) {
        return FINISHES[index < COUNT ? index / PaintColor.COUNT : (index - MIXED) >> KIND];
    }

    /** The paint of that id, or the other one where there is none. */
    public static Paint of(String id, Paint otherwise) {
        Paint known = BY_ID.get(id);
        if (known != null) {
            return known;
        }
        int at = id.hashCode() & NAMED.length - 1;
        Named named = NAMED[at];
        if (named == null || !named.id.equals(id)) {
            named = new Named(id, read(id));
            NAMED[at] = named;
        }
        return named.paint != null ? named.paint : otherwise;
    }

    private static Paint read(String id) {
        return Stream.of(FINISHES).filter(finish -> id.startsWith(prefix(finish)))
            .flatMap(finish -> color(id.substring(prefix(finish).length())).map(rgb -> mixed(finish, rgb)).stream())
            .findAny().orElse(null);
    }

    /** A color from six digits, as in web pages, or nothing where it is something else. */
    public static Optional<Integer> color(String digits) {
        boolean fits = digits.length() == 6 && digits.chars().allMatch(digit -> Character.digit(digit, 16) >= 0);
        return fits ? Optional.of(Integer.parseInt(digits, 16)) : Optional.empty();
    }

    private static String prefix(Finish finish) {
        return finish.name().toLowerCase(Locale.ROOT) + ".";
    }

    public boolean isMixed() {
        return color == null;
    }

    public int index() {
        return isMixed() ? MIXED | finish.ordinal() << KIND | rgb
            : finish.ordinal() * PaintColor.COUNT + color.ordinal();
    }

    /** Its name in saves, such as neon.light_blue, or neon.ff8800 where it is mixed. */
    public String id() {
        return prefix(finish) + (isMixed() ? digits() : color.id());
    }

    /** Its color in six digits, as in web pages. */
    public String digits() {
        return String.format(Locale.ROOT, "%06x", rgb);
    }

    /**
     * Its color at one texel, as glitter has white, lighter and darker specks in it.
     *
     * @param dice below {@link #DICE}, by chance, but the same for a texel each time, or the specks would flicker
     */
    public int rgb(int dice) {
        int percent = 100 * dice / DICE;
        if (finish != Finish.GLITTER || percent >= 42) {
            return rgb;
        }
        if (percent >= 30) {
            return mix(rgb, 0, 35);
        }
        return percent >= SPECKS ? mix(rgb, WHITE, 50) : WHITE;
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
