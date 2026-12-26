package dev.sprayart.paint;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * How a canvas looks to a player who paints on it: as the server has it, and on top the player's own spots that the
 * server has yet to answer. Whatever the server says takes the place of what was guessed, once it has answered.
 */
public final class Sketch {
    /** As the server has it, packed, or no bytes where it is bare. */
    private byte[] look = {};
    /** The oldest first. */
    private final Deque<Guess> guesses = new ArrayDeque<>(0);
    /** How it looks with these, kept while the player's tool is on it, or null. */
    private Canvas guessed;
    /** Whether the server told of it since it last answered. */
    private boolean told;
    /** Whether it looks another way since this was asked. */
    private boolean changed;

    /** A spot that the player's tool puts there in some tick. */
    private record Guess(int tick, Spot spot) {
    }

    /** What the server made of guesses. */
    public enum Answer { NONE, PAINTED, REFUSED }

    /** What the player sees, not to be changed, or null where it can't be read. */
    public Canvas seen() {
        return guessed != null ? guessed : look.length == 0 ? new Canvas() : Canvas.unpack(look);
    }

    /** Whether there is nothing on it, and nothing to wait for. */
    public boolean isBare() {
        return look.length == 0 && guesses.isEmpty();
    }

    /** Whether the player's tool is on it, so that the server's answers matter. */
    public boolean isOpen() {
        return guessed != null;
    }

    /** Whether it looks another way since this was last asked. */
    public boolean takeChange() {
        boolean was = changed;
        changed = false;
        return was;
    }

    /**
     * Takes in how the server has it, packed, or no bytes where it is bare. With guesses on it, that is seen as soon as
     * the server answers, which it does right after, and mostly is what was guessed.
     */
    public void tell(byte[] now) {
        look = now;
        told = true;
        if (guesses.isEmpty()) {
            guessed = null;
            changed = true;
        }
    }

    /** Puts a spot on it before the server does. */
    public void guess(int tick, Spot spot) {
        guessed = seen();
        if (guessed != null && spot.paint(guessed)) {
            // What it told before is no answer to this.
            told &= !guesses.isEmpty();
            guesses.add(new Guess(tick, spot));
            changed = true;
        }
    }

    /** The server is done with a tick, so what it told shows all that came of the guesses up to then. */
    public Answer answered(int tick) {
        Answer answer = Answer.NONE;
        if (guesses.removeIf(guess -> guess.tick <= tick)) {
            answer = told ? Answer.PAINTED : Answer.REFUSED;
            told = false;
            Canvas before = guessed;
            guessed = null;
            Canvas now = seen();
            if (now != null) {
                guesses.forEach(guess -> guess.spot.paint(now));
            }
            guessed = now;
            changed |= now == null || !now.looksLike(before);
        }
        if (guesses.isEmpty()) {
            guessed = null;
        }
        return answer;
    }
}
