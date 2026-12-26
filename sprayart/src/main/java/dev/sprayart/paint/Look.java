package dev.sprayart.paint;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * How a canvas looks, in bytes, as worlds save it and clients are sent it. A texel is a byte: the number of its paint
 * and its coverage. That number is the paint's index where all of them have one that fits. With mixed colors, the bytes
 * begin with a table of the paints on the canvas, and the number is a place there. Neither way may change, as worlds
 * have both.
 */
final class Look {
    /** Comes first where there is a table. Without one, that is what {@link Packing} begins with. */
    private static final byte TABLE = 2;
    /** So many paints fit in a byte with their coverage. */
    private static final int IN_A_BYTE = 0xFF / Texel.FULL;
    /** Before the texels: that there is a table, and how many paints it has. */
    private static final int HEADER = 1 + 2;
    /** No look has more bytes. Those of a canvas with another paint on each texel take a second byte each. */
    static final int LONGEST = HEADER + Integer.BYTES * Canvas.TEXELS + 2 + 2 * Packing.LONGEST;

    private Look() {
    }

    static byte[] pack(int[] texels) {
        boolean plain = IntStream.of(texels).allMatch(texel -> texel == Texel.BARE || Texel.paint(texel) < Paint.COUNT);
        return plain ? Packing.pack(plane(texels, null, 0)) : packWithTable(texels);
    }

    private static byte[] packWithTable(int[] texels) {
        Map<Integer, Integer> table = new LinkedHashMap<>();
        for (int texel : texels) {
            if (texel != Texel.BARE) {
                table.putIfAbsent(Texel.paint(texel), table.size());
            }
        }
        byte[] low = Packing.pack(plane(texels, table, 0));
        byte[] high = table.size() > IN_A_BYTE ? Packing.pack(plane(texels, table, Byte.SIZE)) : new byte[0];
        ByteBuffer out = ByteBuffer.allocate(HEADER + Integer.BYTES * table.size() + 2 + low.length + high.length)
            .put(TABLE).putShort((short) table.size());
        table.keySet().forEach(out::putInt);
        return out.putShort((short) low.length).put(low).put(high).array();
    }

    /**
     * Eight bits of each texel.
     *
     * @param table the number of each paint, or null where that is its index
     * @param shift the lowest of the bits
     */
    private static byte[] plane(int[] texels, Map<Integer, Integer> table, int shift) {
        byte[] plane = new byte[Canvas.TEXELS];
        for (int at = 0; at < Canvas.TEXELS; at++) {
            int texel = texels[at];
            if (texel != Texel.BARE) {
                int paint = table == null ? Texel.paint(texel) : table.get(Texel.paint(texel));
                plane[at] = (byte) (paint * Texel.FULL + Texel.coverage(texel) >> shift);
            }
        }
        return plane;
    }

    /** The texels, or null where the bytes are not a look that this version knows. */
    static int[] unpack(byte[] look) {
        if (look.length == 0 || look[0] != TABLE) {
            return texels(Packing.unpack(look), null, null);
        }
        try {
            return unpackWithTable(ByteBuffer.wrap(look, 1, look.length - 1));
        } catch (BufferUnderflowException e) {
            return null;
        }
    }

    private static int[] unpackWithTable(ByteBuffer in) {
        int count = Short.toUnsignedInt(in.getShort());
        if (count > Canvas.TEXELS) {
            return null;
        }
        int[] table = new int[count];
        for (int place = 0; place < count; place++) {
            table[place] = in.getInt();
        }
        byte[] low = bytes(in, Short.toUnsignedInt(in.getShort()));
        byte[] high = bytes(in, in.remaining());
        if (count > IN_A_BYTE) {
            byte[] plane = Packing.unpack(high);
            return plane == null ? null : texels(Packing.unpack(low), plane, table);
        }
        return high.length > 0 ? null : texels(Packing.unpack(low), null, table);
    }

    private static byte[] bytes(ByteBuffer in, int count) {
        byte[] bytes = new byte[Math.min(count, Packing.LONGEST + 1)];
        in.get(bytes);
        return bytes;
    }

    private static int[] texels(byte[] low, byte[] high, int[] table) {
        if (low == null) {
            return null;
        }
        int[] texels = new int[Canvas.TEXELS];
        for (int at = 0; at < Canvas.TEXELS; at++) {
            int number = low[at] & 0xFF | (high == null ? 0 : (high[at] & 0xFF) << Byte.SIZE);
            if (number == 0) {
                continue;
            }
            int place = (number - 1) / Texel.FULL;
            int paint = table == null ? place : place < table.length ? table[place] : Paint.NONE;
            if (!Paint.exists(paint) || table == null && paint >= Paint.COUNT) {
                return null;
            }
            texels[at] = Texel.of(paint, (number - 1) % Texel.FULL + 1);
        }
        return texels;
    }
}
