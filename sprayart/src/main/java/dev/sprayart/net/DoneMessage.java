package dev.sprayart.net;

/**
 * Tells a client that the server has done all it does for one of its ticks, by the number the client gave it. The paint
 * that came of it was sent before.
 *
 * @param denied whether the player is not allowed to paint where they aimed last
 */
public record DoneMessage(int tick, boolean denied) implements ServerMessage {
    /** The numbers of ticks start over there. */
    public static final int TICKS = 128;

    public DoneMessage {
        if (tick < 0 || tick >= TICKS) {
            throw new IllegalArgumentException("No such tick");
        }
    }

    /** Whether it may be about a tick, by the client's own count, of which it has only the end. */
    public boolean isFor(int counted) {
        return counted % TICKS == tick;
    }

    @Override
    public Kind kind() {
        return Kind.DONE;
    }

    @Override
    public byte[] body() {
        return new byte[] {(byte) (denied ? tick + TICKS : tick)};
    }

    static DoneMessage decode(byte[] body) {
        if (body.length != 1) {
            throw new IllegalArgumentException("Not the number of a tick");
        }
        return new DoneMessage(body[0] & TICKS - 1, body[0] < 0);
    }
}
