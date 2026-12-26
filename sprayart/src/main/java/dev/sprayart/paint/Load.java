package dev.sprayart.paint;

import java.util.Comparator;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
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
        .flatMap(finish -> Palette.of(finish).stream()).mapToLong(paint -> place(paint, 0)).toArray());
    /** Each place's paint, by its index in the upper 32 bits, and how much is left. Never changed. */
    private final long[] places;

    private Load(long[] places) {
        this.places = places;
    }

    private static long place(Paint paint, int left) {
        return (long) paint.index() << Integer.SIZE | left;
    }

    private static int left(long place) {
        return (int) place;
    }

    private static int paint(long place) {
        return (int) (place >> Integer.SIZE);
    }

    /** As saved on a can, or an empty one where that is nothing a can may hold. */
    public static Load of(int[] saved) {
        long[] places = saved.length == PLACES ? IntStream.of(saved).mapToLong(Load::old).toArray() : places(saved);
        boolean fits = places.length == PLACES && IntStream.range(0, PLACES).allMatch(at -> fits(at, places[at]))
            && LongStream.of(places).map(Load::paint).distinct().count() == PLACES;
        return fits ? new Load(places) : EMPTY;
    }

    /** A place as cans had it before there were mixed colors, in one number. */
    private static long old(int place) {
        return (long) (place >>> 16) << Integer.SIZE | place & 0xFFFF;
    }

    private static long[] places(int[] saved) {
        return IntStream.range(0, saved.length / 2)
            .mapToLong(at -> (long) saved[2 * at] << Integer.SIZE | saved[2 * at + 1] & 0xFFFFFFFFL).toArray();
    }

    private static boolean fits(int at, long place) {
        return Paint.exists(paint(place)) && Paint.finish(paint(place)).ordinal() == at / Palette.SIZE
            && left(place) >= 0 && left(place) <= MOST;
    }

    /** For each place the index of its paint and how much is left. */
    public int[] saved() {
        return LongStream.of(places).flatMap(place -> LongStream.of(paint(place), left(place)))
            .mapToInt(number -> (int) number).toArray();
    }

    /** The paints of a kind, clockwise from the top. */
    public List<Paint> paints(Finish finish) {
        int first = finish.ordinal() * Palette.SIZE;
        return IntStream.range(first, first + Palette.SIZE).mapToObj(at -> Paint.of(paint(places[at]))).toList();
    }

    /** How many puffs of a paint are left. */
    public int left(Paint paint) {
        int at = at(paint);
        return at < 0 ? 0 : left(places[at]);
    }

    private int at(Paint paint) {
        return IntStream.range(0, PLACES).filter(at -> paint(places[at]) == paint.index()).findFirst().orElse(-1);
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
        int aside = left(places[to]) == 0 ? to : emptyFor(Paint.of(paint(places[to])));
        return aside < 0 ? this : with(aside, places[to]).with(to, place(paint, 0));
    }

    /**
     * With so many puffs of a paint at the place of its kind's wheel that a player chose. What was there goes to an
     * empty place, or is poured out where there is none. Nothing where there is no room for all of the puffs.
     */
    public Optional<Load> mixed(int place, Paint paint, int puffs) {
        int to = paint.finish().ordinal() * Palette.SIZE + place;
        Load placed = placed(place, paint);
        Load poured = placed.at(paint) == to ? placed : with(to, place(paint, 0));
        int left = poured.left(paint) + puffs;
        return left > MOST ? Optional.empty() : Optional.of(poured.with(to, place(paint, left)));
    }

    /**
     * The empty place whose paint looks most like the new one, so that a color is about where one expects it. One with
     * a mixed color is the last to go, as only its player knows how to mix that again.
     */
    private int emptyFor(Paint paint) {
        int first = paint.finish().ordinal() * Palette.SIZE;
        return IntStream.range(first, first + Palette.SIZE).filter(at -> left(places[at]) == 0).boxed()
            .min(Comparator.<Integer, Boolean>comparing(at -> Paint.of(paint(places[at])).isMixed())
                .thenComparing(at -> unlike(paint, at))).orElse(-1);
    }

    private int unlike(Paint paint, int at) {
        int other = Paint.of(paint(places[at])).rgb();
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

    private Load with(int at, long place) {
        long[] changed = places.clone();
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
