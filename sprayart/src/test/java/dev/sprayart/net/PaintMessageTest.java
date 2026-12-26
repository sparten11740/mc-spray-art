package dev.sprayart.net;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sprayart.paint.ChunkPaint;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** A client must read what the server sends and refuse everything else without harm. */
final class PaintMessageTest {
    private static PaintMessage message() {
        Map<Integer, byte[]> canvases = new LinkedHashMap<>();
        canvases.put(ChunkPaint.key(1, 70, 2, 3), new byte[] {1, 2, 3});
        canvases.put(ChunkPaint.key(15, -64, 0, 0), new byte[0]);
        canvases.put(ChunkPaint.key(0, 319, 15, 5), new byte[1025]);
        return new PaintMessage(-1_875_000, 12, false, canvases);
    }

    @Test
    void messagesReadBack() {
        PaintMessage read = (PaintMessage) ServerMessage.decode(message().encode());
        assertEquals(-1_875_000, read.x());
        assertEquals(12, read.z());
        assertFalse(read.forget());
        assertEquals(message().canvases().keySet(), read.canvases().keySet());
        message().canvases().forEach((key, packed) -> assertArrayEquals(packed, read.canvases().get(key)));
        assertEquals(PaintMessage.forget(3, -4), ServerMessage.decode(PaintMessage.forget(3, -4).encode()));
    }

    @Test
    void whatIsNoMessageIsRefused() {
        byte[] good = message().encode();
        for (int length = 0; length < good.length; length++) {
            byte[] cut = Arrays.copyOf(good, length);
            assertThrows(IllegalArgumentException.class, () -> ServerMessage.decode(cut));
        }
        assertThrows(IllegalArgumentException.class, () -> ServerMessage.decode(Arrays.copyOf(good, good.length + 1)));
        Map<Integer, byte[]> tooLong = Map.of(ChunkPaint.key(0, 0, 0, 0), new byte[ChunkPaint.LONGEST_LOOK + 1]);
        byte[] longer = new PaintMessage(0, 0, false, tooLong).encode();
        assertThrows(IllegalArgumentException.class, () -> ServerMessage.decode(longer));
    }

    /** Only the one kind of exception that a receiver expects, whatever arrives. */
    @Test
    void noiseNeverDoesWorse() {
        Random random = new Random(1);
        byte[] good = message().encode();
        for (int round = 0; round < 20_000; round++) {
            byte[] bytes = good.clone();
            for (int change = random.nextInt(4); change >= 0; change--) {
                bytes[random.nextInt(round % 2 == 0 ? 24 : bytes.length)] = (byte) random.nextInt();
            }
            try {
                ServerMessage.decode(bytes);
            } catch (IllegalArgumentException refused) {
                assertEquals(IllegalArgumentException.class, refused.getClass());
            }
        }
    }
}
