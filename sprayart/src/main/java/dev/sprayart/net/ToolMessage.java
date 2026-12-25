package dev.sprayart.net;

import dev.sprayart.paint.Texel;

/**
 * What a client asks of the server about the tool in hand.
 *
 * @param value the color's index, and 0 for what takes none
 */
public record ToolMessage(Kind kind, int value) {
    private static final Kind[] KINDS = Kind.values();

    /** What is asked. */
    public enum Kind {
        /** To take back the last stroke. */
        UNDO,
        /** To paint in another color. */
        COLOR
    }

    public byte[] encode() {
        return new byte[] {(byte) kind.ordinal(), (byte) value};
    }

    /** @throws IllegalArgumentException where it is no such message, whoever sent it */
    public static ToolMessage decode(byte[] bytes) {
        if (bytes.length != 2 || bytes[0] < 0 || bytes[0] >= KINDS.length || bytes[1] < 0
            || bytes[1] >= (KINDS[bytes[0]] == Kind.COLOR ? Texel.COLORS : 1)) {
            throw new IllegalArgumentException("Not a tool message");
        }
        return new ToolMessage(KINDS[bytes[0]], bytes[1]);
    }
}
