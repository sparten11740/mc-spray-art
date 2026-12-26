package dev.sprayart.net;

import dev.sprayart.paint.Hands;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.StainArt;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Tells a client of the paint on a player's hands as it is now, with no colors where they are clean. */
public record HandsMessage(UUID player, List<Hands.Look> looks) implements ServerMessage {
    private static final int ID = 16;

    @Override
    public Kind kind() {
        return Kind.HANDS;
    }

    @Override
    public byte[] body() {
        ByteBuffer body = ByteBuffer.allocate(ID + 2 * looks.size()).putLong(player.getMostSignificantBits())
            .putLong(player.getLeastSignificantBits());
        looks.forEach(look -> body.put((byte) look.paint().index()).put((byte) look.step()));
        return body.array();
    }

    static HandsMessage decode(byte[] body) {
        if (body.length < ID || body.length % 2 != 0 || body.length > ID + 2 * Hands.MOST) {
            throw new IllegalArgumentException("Not a message of hands");
        }
        ByteBuffer in = ByteBuffer.wrap(body);
        UUID player = new UUID(in.getLong(), in.getLong());
        List<Hands.Look> looks = new ArrayList<>();
        while (in.hasRemaining()) {
            int paint = in.get();
            int step = in.get();
            if (!Paint.exists(paint) || step < 0 || step >= StainArt.STEPS) {
                throw new IllegalArgumentException("No such paint on hands");
            }
            looks.add(new Hands.Look(Paint.of(paint), step));
        }
        return new HandsMessage(player, looks);
    }
}
