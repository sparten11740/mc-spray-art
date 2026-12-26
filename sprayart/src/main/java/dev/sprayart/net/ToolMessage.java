package dev.sprayart.net;

import dev.sprayart.paint.Paint;
import java.util.function.IntPredicate;

/**
 * What a client asks of the server about the tool in hand.
 *
 * @param value the paint's index, the step of the width or the number of the tick, and 0 for what takes none
 */
public record ToolMessage(Kind kind, int value) {
    private static final Kind[] KINDS = Kind.values();

    /** What is asked. */
    public enum Kind {
        /** To take back the last stroke. */
        UNDO(value -> value == 0),
        /** To spray another paint. */
        PAINT(Paint::exists),
        /** To paint wider or finer. */
        WIDTH(value -> value >= 0),
        /** To say when it is done with this tick of the client, in which its tool was in use. */
        TICK(value -> value >= 0);

        private final IntPredicate takes;

        Kind(IntPredicate takes) {
            this.takes = takes;
        }
    }

    public byte[] encode() {
        return new byte[] {(byte) kind.ordinal(), (byte) value};
    }

    /** @throws IllegalArgumentException where it is no such message, whoever sent it */
    public static ToolMessage decode(byte[] bytes) {
        if (bytes.length != 2 || bytes[0] < 0 || bytes[0] >= KINDS.length
            || !KINDS[bytes[0]].takes.test(bytes[1])) {
            throw new IllegalArgumentException("Not a tool message");
        }
        return new ToolMessage(KINDS[bytes[0]], bytes[1]);
    }
}
