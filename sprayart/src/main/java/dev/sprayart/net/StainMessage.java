package dev.sprayart.net;

import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Stain;
import java.nio.ByteBuffer;
import java.util.UUID;

/** Tells a client of the paint on a player, which then wears off there by itself. */
public record StainMessage(UUID player, Stain stain) implements ServerMessage {
    /** The player's id, the paint, and how long it lasts on them and at the edge of their view. */
    private static final int LENGTH = 16 + 1 + 2 + 2;

    @Override
    public Kind kind() {
        return Kind.STAIN;
    }

    @Override
    public byte[] body() {
        return ByteBuffer.allocate(LENGTH).putLong(player.getMostSignificantBits())
            .putLong(player.getLeastSignificantBits()).put((byte) stain.paint().index())
            .putShort((short) stain.left()).putShort((short) stain.edge()).array();
    }

    static StainMessage decode(byte[] body) {
        if (body.length != LENGTH) {
            throw new IllegalArgumentException("Not a stain");
        }
        ByteBuffer in = ByteBuffer.wrap(body);
        UUID player = new UUID(in.getLong(), in.getLong());
        int paint = in.get();
        if (!Paint.exists(paint)) {
            throw new IllegalArgumentException("No such stain");
        }
        return new StainMessage(player, new Stain(Paint.of(paint), in.getShort(), in.getShort()));
    }
}
