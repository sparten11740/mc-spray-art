package dev.sprayart.net;

import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Palette;
import java.nio.ByteBuffer;
import java.util.function.IntPredicate;

/**
 * What a client asks of the server about the tool in hand.
 *
 * @param value the paint's index, the step of the width, the number of the tick, or a place on the wheel times the
 *     number of indices plus the paint's index, and 0 for what takes none
 */
public record ToolMessage(Kind kind, int value) {
    private static final Kind[] KINDS = Kind.values();
    /** No value is as large. */
    private static final int MOST = 1 << 16;
    /** A message with a paint has more bytes. The one for each tick has none. */
    private static final int SHORT = 1 + Short.BYTES;
    private static final int LONG = 1 + Integer.BYTES;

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
        PLACE(Kind::isPlaced),
        /** To know that the key is up which had a sponge wipe. */
        LET_GO(value -> value == 0),
        /** To have a mixed paint filled into a place of the can, at a bench. */
        MIX(Kind::isPlaced);

        private final IntPredicate takes;

        Kind(IntPredicate takes) {
            this.takes = takes;
        }

        private static boolean isPlaced(int value) {
            return value >= 0 && value / Paint.INDICES < Palette.SIZE && Paint.exists(value % Paint.INDICES);
        }

        private boolean hasPaint() {
            return this == PAINT || this == PLACE || this == MIX;
        }
    }

    public static ToolMessage place(int place, Paint paint) {
        return at(Kind.PLACE, place, paint);
    }

    public static ToolMessage mix(int place, Paint paint) {
        return at(Kind.MIX, place, paint);
    }

    private static ToolMessage at(Kind kind, int place, Paint paint) {
        return new ToolMessage(kind, place * Paint.INDICES + paint.index());
    }

    /** The paint in the value, for the kinds that have one. A forged one may call a color of the game's mixed. */
    public Paint paint() {
        Paint paint = Paint.of(value % Paint.INDICES);
        return paint.isMixed() ? Paint.mixed(paint.finish(), paint.rgb()) : paint;
    }

    /** The place in the value, for the kinds that have one. */
    public int place() {
        return value / Paint.INDICES;
    }

    public byte[] encode() {
        ByteBuffer out = ByteBuffer.allocate(kind.hasPaint() ? LONG : SHORT).put((byte) kind.ordinal());
        return (kind.hasPaint() ? out.putInt(value) : out.putShort((short) value)).array();
    }

    /** @throws IllegalArgumentException where it is no such message, whoever sent it */
    public static ToolMessage decode(byte[] bytes) {
        if (bytes.length == 0 || bytes[0] < 0 || bytes[0] >= KINDS.length) {
            throw new IllegalArgumentException("Not a tool message");
        }
        Kind kind = KINDS[bytes[0]];
        if (bytes.length != (kind.hasPaint() ? LONG : SHORT)) {
            throw new IllegalArgumentException("Not as long as one for " + kind);
        }
        ByteBuffer in = ByteBuffer.wrap(bytes, 1, bytes.length - 1);
        ToolMessage message = new ToolMessage(kind, kind.hasPaint() ? in.getInt() : Short.toUnsignedInt(in.getShort()));
        if (!kind.takes.test(message.value)) {
            throw new IllegalArgumentException("Not a value for " + kind);
        }
        return message;
    }
}
