package dev.sprayart.net;

/**
 * Tells a client that the server has done all it does for one of its ticks, by the number the client gave it. The paint
 * that came of it was sent before. It goes the same way as a {@link PaintMessage}, and is one byte, which no such is.
 */
public record DoneMessage(int tick) {
    /** The numbers of ticks start over there. */
    public static final int TICKS = 128;

    public byte[] encode() {
        return new byte[] {(byte) tick};
    }

    public static boolean is(byte[] message) {
        return message.length == 1 && message[0] >= 0;
    }

    /** @param message that is one */
    public static DoneMessage decode(byte[] message) {
        return new DoneMessage(message[0]);
    }
}
