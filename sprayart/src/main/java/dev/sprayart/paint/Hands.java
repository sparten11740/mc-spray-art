package dev.sprayart.paint;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The paint that spraying leaves on a player's own hands.
 *
 * @param smears the colors in the order in which they came
 * @param sprayed when the player sprayed last, as a game time
 */
public record Hands(List<Smear> smears, long sprayed) {
    /** So many colors are on them at most. */
    public static final int MOST = 4;
    /** After so many ticks of spraying they are covered. */
    public static final int FULL = 1200;
    /** For how long the paint stays after the last spray, in ticks. In the last part of it, it fades. */
    public static final int STAYS = 6000;
    private static final int FADES = 1200;
    public static final Hands CLEAN = new Hands(List.of(), 0);

    /** @param amount of one color, in ticks of spraying */
    public record Smear(Paint paint, int amount) {
    }

    /**
     * What is seen of a color.
     *
     * @param step of the pictures in {@link StainArt}. The colors that came later cover a part of it.
     */
    public record Look(Paint paint, int step) {
    }

    public Hands {
        smears = List.copyOf(smears);
    }

    /** After another tick of spraying. Once the hands are covered, it takes the place of older paint. */
    public Hands sprayed(Paint with, long now) {
        List<Smear> next = new ArrayList<>(at(now).smears);
        int own = 0;
        while (own < next.size() && !next.get(own).paint.equals(with)) {
            own++;
        }
        if (own == next.size()) {
            next.add(new Smear(with, 0));
        }
        next.set(own, new Smear(with, next.get(own).amount + 1));
        if (total(next) > FULL) {
            int oldest = own == 0 && next.size() > 1 ? 1 : 0;
            next.set(oldest, new Smear(next.get(oldest).paint, next.get(oldest).amount - 1));
        }
        next.removeIf(smear -> smear.amount == 0);
        if (next.size() > MOST) {
            // The one with the least goes, and of several the oldest, so that a new color doesn't clean the hands.
            next.remove(next.subList(0, MOST).stream().min(Comparator.comparingInt(Smear::amount)).orElseThrow());
        }
        return new Hands(next, now);
    }

    /** After water took as much as so many ticks of spraying put there, of each color its part. */
    public Hands washed(int ticks) {
        int total = total(smears);
        return total <= ticks ? CLEAN : scaled(total - ticks, total);
    }

    /** As they are at a time, with what faded by then. */
    private Hands at(long now) {
        long left = sprayed + STAYS - now;
        return left >= FADES ? this : scaled((int) Math.max(0, left), FADES);
    }

    private Hands scaled(int part, int of) {
        return new Hands(smears.stream().map(smear -> new Smear(smear.paint, smear.amount * part / of))
            .filter(smear -> smear.amount > 0).toList(), sprayed);
    }

    private static int total(List<Smear> smears) {
        return smears.stream().mapToInt(Smear::amount).sum();
    }

    public boolean isClean(long now) {
        return at(now).smears.isEmpty();
    }

    /** What is seen of them at a time, to be drawn in this order. */
    public List<Look> looks(long now) {
        List<Smear> left = at(now).smears;
        List<Look> looks = new ArrayList<>();
        for (int at = 0; at < left.size(); at++) {
            int covered = total(left.subList(at, left.size()));
            Look look = new Look(left.get(at).paint, Math.min(StainArt.STEPS - 1, covered * StainArt.STEPS / FULL));
            // What covers as much is on the very same pixels, and hides the one before.
            looks.removeIf(before -> before.step == look.step);
            looks.add(look);
        }
        return looks;
    }
}
