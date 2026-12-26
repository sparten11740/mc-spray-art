package dev.sprayart.paint;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * How a canvas looks to a player who paints on it: as the server has it, and on top the player's own spots that the
 * server has yet to answer. Whatever the server says takes the place of what was guessed.
 */
public final class Sketch {
    /** As the server has it, packed, or no bytes where it is bare. */
    private byte[] look = {};
    /** The oldest first. */
    private final Deque<Guess> guesses = new ArrayDeque<>();
    /** How it looks with these, or null without any. */
    private Canvas guessed;
    /** Whether the server told of it since it last answered. */
    private boolean told;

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

    /** Whether the server has yet to answer. */
    public boolean isGuessed() {
        return !guesses.isEmpty();
    }

    /** Takes in how the server has it, packed, or no bytes where it is bare. */
    public void tell(byte[] now) {
        look = now;
        told = true;
        guessAgain();
    }

    /** Puts a spot on it before the server does. Whether that changed anything. */
    public boolean guess(int tick, Spot spot) {
        Canvas now = seen();
        boolean changed = now != null && spot.paint(now);
        if (changed) {
            guesses.add(new Guess(tick, spot));
            guessed = now;
        }
        return changed;
    }

    /** The server is done with a tick, so what it told shows all that came of the guesses up to then. */
    public Answer answered(int tick) {
        if (!guesses.removeIf(guess -> guess.tick <= tick)) {
            return Answer.NONE;
        }
        Answer answer = told ? Answer.PAINTED : Answer.REFUSED;
        told = false;
        guessAgain();
        return answer;
    }

    private void guessAgain() {
        guessed = null;
        Canvas now = guesses.isEmpty() ? null : seen();
        if (now != null) {
            guesses.forEach(guess -> guess.spot.paint(now));
        }
        guessed = now;
    }
}
