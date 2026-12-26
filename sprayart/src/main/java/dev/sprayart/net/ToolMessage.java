package dev.sprayart.net;

import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Palette;
import java.util.function.IntPredicate;

/**
 * What a client asks of the server about the tool in hand.
 *
 * @param value the paint's index, the step of the width, the number of the tick, or a place on the wheel times the
 *     number of paints plus the paint's index, and 0 for what takes none
 */
public record ToolMessage(Kind kind, int value) {
    private static final Kind[] KINDS = Kind.values();
    /** No value is as large. */
    private static final int MOST = 1 << 16;

    /** What is asked. */
    public enum Kind {
        /** To take back the last stroke. */
        UNDO(value -> value == 0),
        /** To spray another paint. */
        PAINT(Paint::exists),
        /** To paint wider or finer. */
        WIDTH(value -> value < ToolMessage.MOST),
        /** To say when it is done with this tick of the client, in which its tool was in use. */
        TICK(value -> value < DoneMessage.TICKS),
        /** To have a paint at a place of the can's wheel. */
        PLACE(value -> value / Paint.COUNT < Palette.SIZE && Paint.exists(value % Paint.COUNT)),
        /** To know that the key is up which had a sponge wipe. */
        LET_GO(value -> value == 0);

        private final IntPredicate takes;

        Kind(IntPredicate takes) {
            this.takes = takes;
        }
    }

    public static ToolMessage place(int place, Paint paint) {
        return new ToolMessage(Kind.PLACE, place * Paint.COUNT + paint.index());
    }

    /** The paint in the value, for the kinds that have one. */
    public Paint paint() {
        return Paint.of(value % Paint.COUNT);
    }

    /** The place in the value, for the kind that has one. */
    public int place() {
        return value / Paint.COUNT;
    }

    public byte[] encode() {
        return new byte[] {(byte) kind.ordinal(), (byte) (value >> 8), (byte) value};
    }

    /** @throws IllegalArgumentException where it is no such message, whoever sent it */
    public static ToolMessage decode(byte[] bytes) {
        if (bytes.length != 3 || bytes[0] < 0 || bytes[0] >= KINDS.length) {
            throw new IllegalArgumentException("Not a tool message");
        }
        ToolMessage message = new ToolMessage(KINDS[bytes[0]], (bytes[1] & 255) << 8 | bytes[2] & 255);
        if (!message.kind.takes.test(message.value)) {
            throw new IllegalArgumentException("Not a value for " + message.kind);
        }
        return message;
    }
}
