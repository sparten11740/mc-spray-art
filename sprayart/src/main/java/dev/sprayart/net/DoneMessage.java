package dev.sprayart.net;

/**
 * Tells a client that the server has done all it does for one of its ticks, by the number the client gave it. The paint
 * that came of it was sent before.
 */
public record DoneMessage(int tick) implements ServerMessage {
    /** The numbers of ticks start over there. */
    public static final int TICKS = 128;

    public DoneMessage {
        if (tick < 0 || tick >= TICKS) {
            throw new IllegalArgumentException("No such tick");
        }
    }

    @Override
    public Kind kind() {
        return Kind.DONE;
    }

    @Override
    public byte[] body() {
        return new byte[] {(byte) tick};
    }

    static DoneMessage decode(byte[] body) {
        if (body.length != 1) {
            throw new IllegalArgumentException("Not the number of a tick");
        }
        return new DoneMessage(body[0]);
    }
}
