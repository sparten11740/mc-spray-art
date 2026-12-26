package dev.sprayart.net;

import dev.sprayart.paint.ChunkPaint;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the server tells a client about the paint in one chunk: how some canvases look now, or that it hears no more of
 * the chunk. A canvas is always sent whole, so a message can be sent again or be overtaken without harm.
 *
 * @param forget whether the client is to forget the chunk, and then there are no canvases
 * @param canvases each canvas packed, by its key, or no bytes where it is bare
 */
public record PaintMessage(int x, int z, boolean forget, Map<Integer, byte[]> canvases) implements ServerMessage {
    /** Two chunk coordinates, whether to forget it, and the count. */
    private static final int HEADER = 4 + 4 + 1 + 2;
    private static final int BEFORE_EACH = 4 + 2;

    public static PaintMessage forget(int x, int z) {
        return new PaintMessage(x, z, true, Map.of());
    }

    /** What a canvas adds to a message. */
    public static int bytes(byte[] packed) {
        return BEFORE_EACH + packed.length;
    }

    @Override
    public Kind kind() {
        return Kind.PAINT;
    }

    @Override
    public byte[] body() {
        int length = HEADER + canvases.values().stream().mapToInt(PaintMessage::bytes).sum();
        ByteBuffer out = ByteBuffer.allocate(length).putInt(x).putInt(z).put((byte) (forget ? 1 : 0))
            .putShort((short) canvases.size());
        canvases.forEach((key, packed) -> out.putInt(key).putShort((short) packed.length).put(packed));
        return out.array();
    }

    static PaintMessage decode(byte[] bytes) {
        try {
            ByteBuffer in = ByteBuffer.wrap(bytes);
            int x = in.getInt();
            int z = in.getInt();
            int forget = in.get();
            int count = Short.toUnsignedInt(in.getShort());
            check(forget == 0 || forget == 1 && count == 0);
            Map<Integer, byte[]> canvases = new LinkedHashMap<>();
            for (int each = 0; each < count; each++) {
                int key = in.getInt();
                int length = Short.toUnsignedInt(in.getShort());
                check(ChunkPaint.validKey(key) && length <= ChunkPaint.LONGEST_LOOK);
                byte[] packed = new byte[length];
                in.get(packed);
                check(canvases.put(key, packed) == null);
            }
            check(!in.hasRemaining());
            return new PaintMessage(x, z, forget == 1, canvases);
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("A paint message that ends early", e);
        }
    }

    private static void check(boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException("Not a paint message");
        }
    }
}
