package dev.sprayart.paint;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What a can holds: eight places for each kind of paint, as on the wheel, each with a paint and how much of it is left.
 * A paint stays in its place when it runs out, until another one needs the room.
 */
public final class Load {
    /** What one dye gives, in puffs of a quarter of a second. */
    public static final int DYE = 120;
    /** What a place holds. */
    public static final int MOST = 8 * DYE;
    private static final int PLACES = Finish.values().length * Palette.SIZE;
    /** The colors of the wheel in Creative, with nothing left of any. */
    private static final Load EMPTY = new Load(Stream.of(Finish.values())
        .flatMap(finish -> Palette.of(finish).stream()).mapToInt(paint -> place(paint, 0)).toArray());
    /** Each place's paint, by its index in the upper 16 bits, and how much is left. Never changed. */
    private final int[] places;

    private Load(int[] places) {
        this.places = places;
    }

    private static int place(Paint paint, int left) {
        return paint.index() << 16 | left;
    }

    private static int left(int place) {
        return place & 0xFFFF;
    }

    /** As saved on a can, or an empty one where that is nothing a can may hold. */
    public static Load of(int[] saved) {
        boolean fits = saved.length == PLACES && IntStream.range(0, PLACES).allMatch(at -> fits(at, saved[at]))
            && IntStream.of(saved).map(place -> place >>> 16).distinct().count() == PLACES;
        return fits ? new Load(saved.clone()) : EMPTY;
    }

    private static boolean fits(int at, int place) {
        int paint = place >>> 16;
        return Paint.exists(paint) && Paint.of(paint).finish().ordinal() == at / Palette.SIZE && left(place) <= MOST;
    }

    public int[] saved() {
        return places.clone();
    }

    /** The paints of a kind, clockwise from the top. */
    public List<Paint> paints(Finish finish) {
        int first = finish.ordinal() * Palette.SIZE;
        return IntStream.range(first, first + Palette.SIZE).mapToObj(at -> Paint.of(places[at] >>> 16)).toList();
    }

    /** How many puffs of a paint are left. */
    public int left(Paint paint) {
        int at = at(paint);
        return at < 0 ? 0 : left(places[at]);
    }

    private int at(Paint paint) {
        return IntStream.range(0, PLACES).filter(at -> places[at] >>> 16 == paint.index()).findFirst().orElse(-1);
    }

    /** With one more dye of a paint, or nothing where there is no room for all of it. */
    public Optional<Load> filled(Paint paint) {
        int at = at(paint) >= 0 ? at(paint) : emptyFor(paint);
        int left = left(paint);
        return at < 0 || left + DYE > MOST ? Optional.empty() : Optional.of(with(at, place(paint, left + DYE)));
    }

    /**
     * With a paint at a place of its kind's wheel. Where it has another place, the two paints swap theirs. If not, and
     * there is any left of the one that was there, that goes to an empty place, or stays where there is none.
     */
    public Load placed(int place, Paint paint) {
        int to = paint.finish().ordinal() * Palette.SIZE + place;
        int from = at(paint);
        if (from >= 0) {
            return with(to, places[from]).with(from, places[to]);
        }
        int aside = left(places[to]) == 0 ? to : emptyFor(Paint.of(places[to] >>> 16));
        return aside < 0 ? this : with(aside, places[to]).with(to, place(paint, 0));
    }

    /** The empty place whose paint looks most like the new one, so that a color is about where one expects it. */
    private int emptyFor(Paint paint) {
        int first = paint.finish().ordinal() * Palette.SIZE;
        return IntStream.range(first, first + Palette.SIZE).filter(at -> left(places[at]) == 0).boxed()
            .min((one, other) -> Integer.compare(unlike(paint, one), unlike(paint, other))).orElse(-1);
    }

    private int unlike(Paint paint, int at) {
        int other = Paint.of(places[at] >>> 16).rgb();
        return IntStream.of(0, 8, 16).map(shift -> (paint.rgb() >> shift & 0xFF) - (other >> shift & 0xFF))
            .map(apart -> apart * apart).sum();
    }

    /** With one puff less of a paint that has any left. */
    public Load used(Paint paint) {
        int left = left(paint);
        if (left == 0) {
            throw new IllegalArgumentException("No " + paint.id() + " left");
        }
        return with(at(paint), place(paint, left - 1));
    }

    private Load with(int at, int place) {
        int[] changed = places.clone();
        changed[at] = place;
        return new Load(changed);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Load load && Arrays.equals(places, load.places);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(places);
    }
}
