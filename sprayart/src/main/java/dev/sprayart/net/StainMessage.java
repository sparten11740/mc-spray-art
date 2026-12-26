package dev.sprayart.net;

import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Stain;
import java.nio.ByteBuffer;
import java.util.UUID;

/** Tells a client of the paint on a player, which then wears off there by itself. */
public record StainMessage(UUID player, Stain stain) implements ServerMessage {
    /** The player's id, the paint, how long it lasts, and whether it colors the edge of the player's view. */
    private static final int LENGTH = 16 + 1 + 2 + 1;

    @Override
    public Kind kind() {
        return Kind.STAIN;
    }

    @Override
    public byte[] body() {
        return ByteBuffer.allocate(LENGTH).putLong(player.getMostSignificantBits())
            .putLong(player.getLeastSignificantBits()).put((byte) stain.paint().index())
            .putShort((short) stain.left()).put((byte) (stain.edge() ? 1 : 0)).array();
    }

    static StainMessage decode(byte[] body) {
        if (body.length != LENGTH) {
            throw new IllegalArgumentException("Not a stain");
        }
        ByteBuffer in = ByteBuffer.wrap(body);
        UUID player = new UUID(in.getLong(), in.getLong());
        int paint = in.get();
        int left = in.getShort();
        int edge = in.get();
        if (!Paint.exists(paint) || edge < 0 || edge > 1) {
            throw new IllegalArgumentException("No such stain");
        }
        return new StainMessage(player, new Stain(Paint.of(paint), left, edge == 1));
    }
}
