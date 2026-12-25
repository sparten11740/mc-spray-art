package dev.sprayart.paint;

import java.util.Arrays;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** A byte for each texel of a canvas, packed: a byte for how, then the bytes, deflated where that is shorter. */
final class Packing {
    /** No canvas packs to more bytes. */
    static final int LONGEST = 1 + Canvas.TEXELS;
    private static final byte RAW = 0;
    private static final byte DEFLATED = 1;
    private static final ThreadLocal<Deflater> DEFLATER =
        ThreadLocal.withInitial(() -> new Deflater(Deflater.BEST_SPEED, true));
    private static final ThreadLocal<Inflater> INFLATER = ThreadLocal.withInitial(() -> new Inflater(true));

    private Packing() {
    }

    static byte[] pack(byte[] bytes) {
        byte[] packed = new byte[LONGEST];
        Deflater deflater = DEFLATER.get();
        deflater.reset();
        deflater.setInput(bytes);
        deflater.finish();
        int deflated = deflater.deflate(packed, 1, Canvas.TEXELS);
        if (deflater.finished()) {
            packed[0] = DEFLATED;
            return Arrays.copyOf(packed, 1 + deflated);
        }
        packed[0] = RAW;
        System.arraycopy(bytes, 0, packed, 1, Canvas.TEXELS);
        return packed;
    }

    /** One byte for each texel, or null where these are broken or packed in a way this version doesn't know. */
    static byte[] unpack(byte[] packed) {
        if (packed.length == 0) {
            return null;
        }
        return switch (packed[0]) {
            case RAW -> packed.length == LONGEST ? Arrays.copyOfRange(packed, 1, LONGEST) : null;
            case DEFLATED -> inflate(packed);
            default -> null;
        };
    }

    /** Exactly as many bytes as texels, with nothing left over on either side, or null. */
    private static byte[] inflate(byte[] packed) {
        Inflater inflater = INFLATER.get();
        inflater.reset();
        inflater.setInput(packed, 1, packed.length - 1);
        byte[] bytes = new byte[LONGEST];
        int read = 0;
        try {
            int more = inflater.inflate(bytes);
            while (more > 0) {
                read += more;
                more = inflater.inflate(bytes, read, bytes.length - read);
            }
        } catch (DataFormatException e) {
            return null;
        }
        boolean whole = read == Canvas.TEXELS && inflater.finished() && inflater.getRemaining() == 0;
        return whole ? Arrays.copyOf(bytes, Canvas.TEXELS) : null;
    }
}
