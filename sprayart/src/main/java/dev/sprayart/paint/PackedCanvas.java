package dev.sprayart.paint;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.function.IntUnaryOperator;

/**
 * A canvas at rest.
 *
 * @param look the texels packed, as clients are sent them, also where this version can't read them
 * @param painters the numbers of those who painted it
 * @param shares for each texel the place of its painter among those, from 1, and 0 for an unknown one, all packed. No
 *     bytes where one painted it all
 */
record PackedCanvas(byte[] look, int[] painters, byte[] shares) {
    private static final byte[] ONE_PAINTER = {};
    /** As many as fit in a byte. The paint of any more is nobody's. */
    private static final int MOST_PAINTERS = 255;

    static PackedCanvas of(Canvas canvas) {
        byte[] texels = new byte[Canvas.TEXELS];
        byte[] shares = new byte[Canvas.TEXELS];
        int[] painters = {};
        boolean shared = false;
        for (int at = 0; at < Canvas.TEXELS; at++) {
            int cell = canvas.cell(at);
            texels[at] = Canvas.texel(cell);
            if (cell == 0) {
                continue;
            }
            int painter = Canvas.painter(cell);
            int place = placeOf(painter, painters);
            if (place == painters.length && painter != Painters.UNKNOWN && place < MOST_PAINTERS) {
                painters = Arrays.copyOf(painters, place + 1);
                painters[place] = painter;
            }
            shares[at] = place == painters.length ? 0 : (byte) (place + 1);
            shared |= shares[at] != 1;
        }
        return new PackedCanvas(Packing.pack(texels), painters,
            shared && painters.length > 0 ? Packing.pack(shares) : ONE_PAINTER);
    }

    /** The place after the last where the painter isn't among them. */
    private static int placeOf(int painter, int[] painters) {
        int place = 0;
        while (place < painters.length && painters[place] != painter) {
            place++;
        }
        return place;
    }

    /** The canvas, or null where it can't be read. Where only the shares can't, its painters are unknown. */
    Canvas unpack() {
        Canvas canvas = Canvas.unpack(look);
        if (canvas == null || painters.length == 0) {
            return canvas;
        }
        byte[] places = shares.length == 0 ? null : Packing.unpack(shares);
        int all = shares.length == 0 ? 1 : 0;
        for (int at = 0; at < Canvas.TEXELS; at++) {
            int place = places == null ? all : places[at] & 0xFF;
            int painter = place == 0 || place > painters.length ? Painters.UNKNOWN : painters[place - 1];
            canvas.set(at, Canvas.cell(Canvas.texel(canvas.cell(at)), painter));
        }
        return canvas;
    }

    /** @param numbers gives a painter the number that the save has */
    void write(DataOutputStream out, IntUnaryOperator numbers) throws IOException {
        out.writeShort(look.length);
        out.write(look);
        out.writeByte(painters.length);
        for (int painter : painters) {
            out.writeShort(numbers.applyAsInt(painter));
        }
        out.writeShort(shares.length);
        out.write(shares);
    }

    /** @param numbers gives the painter that a number of the save means */
    static PackedCanvas read(DataInputStream in, IntUnaryOperator numbers) throws IOException {
        byte[] look = bytes(in);
        int[] painters = new int[in.readUnsignedByte()];
        for (int place = 0; place < painters.length; place++) {
            painters[place] = numbers.applyAsInt(in.readUnsignedShort());
        }
        return new PackedCanvas(look, painters, bytes(in));
    }

    private static byte[] bytes(DataInputStream in) throws IOException {
        byte[] bytes = new byte[in.readUnsignedShort()];
        in.readFully(bytes);
        return bytes;
    }
}
