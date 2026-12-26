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
    /** A paint and its step. */
    private static final int LOOK = Integer.BYTES + 1;

    @Override
    public Kind kind() {
        return Kind.HANDS;
    }

    @Override
    public byte[] body() {
        ByteBuffer body = ByteBuffer.allocate(ID + LOOK * looks.size()).putLong(player.getMostSignificantBits())
            .putLong(player.getLeastSignificantBits());
        looks.forEach(look -> body.putInt(look.paint().index()).put((byte) look.step()));
        return body.array();
    }

    static HandsMessage decode(byte[] body) {
        if (body.length < ID || (body.length - ID) % LOOK != 0 || body.length > ID + LOOK * Hands.MOST) {
            throw new IllegalArgumentException("Not a message of hands");
        }
        ByteBuffer in = ByteBuffer.wrap(body);
        UUID player = new UUID(in.getLong(), in.getLong());
        List<Hands.Look> looks = new ArrayList<>();
        while (in.hasRemaining()) {
            int paint = in.getInt();
            int step = in.get();
            if (!Paint.exists(paint) || step < 0 || step >= StainArt.STEPS) {
                throw new IllegalArgumentException("No such paint on hands");
            }
            looks.add(new Hands.Look(Paint.of(paint), step));
        }
        return new HandsMessage(player, looks);
    }
}
