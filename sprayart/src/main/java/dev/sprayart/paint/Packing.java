package dev.sprayart.paint;

import java.util.Arrays;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** A canvas's texels at rest: a byte for how they are packed, then the texels, deflated where that is shorter. */
final class Packing {
    private static final byte RAW = 0;
    private static final byte DEFLATED = 1;
    private static final ThreadLocal<Deflater> DEFLATER =
        ThreadLocal.withInitial(() -> new Deflater(Deflater.BEST_SPEED, true));
    private static final ThreadLocal<Inflater> INFLATER = ThreadLocal.withInitial(() -> new Inflater(true));

    private Packing() {
    }

    /** Never longer than the texels and one byte. */
    static byte[] pack(Canvas canvas) {
        int length = canvas.size() * canvas.size();
        byte[] texels = new byte[length];
        canvas.copyTo(texels);
        byte[] packed = new byte[1 + length];
        Deflater deflater = DEFLATER.get();
        deflater.reset();
        deflater.setInput(texels);
        deflater.finish();
        int deflated = deflater.deflate(packed, 1, length);
        if (deflater.finished()) {
            packed[0] = DEFLATED;
            return Arrays.copyOf(packed, 1 + deflated);
        }
        packed[0] = RAW;
        System.arraycopy(texels, 0, packed, 1, length);
        return packed;
    }

    /** The canvas, or null where the bytes are broken or packed in a way this version doesn't know. */
    static Canvas unpack(byte[] packed, int size) {
        if (packed.length == 0) {
            return null;
        }
        byte[] texels = switch (packed[0]) {
            case RAW -> Arrays.copyOfRange(packed, 1, packed.length);
            case DEFLATED -> inflate(packed, size * size);
            default -> null;
        };
        return texels == null ? null : Canvas.read(size, texels);
    }

    /** Exactly so many bytes, with nothing left over on either side, or null. */
    private static byte[] inflate(byte[] packed, int length) {
        Inflater inflater = INFLATER.get();
        inflater.reset();
        inflater.setInput(packed, 1, packed.length - 1);
        byte[] texels = new byte[length + 1];
        int read = 0;
        try {
            int more = inflater.inflate(texels);
            while (more > 0) {
                read += more;
                more = inflater.inflate(texels, read, texels.length - read);
            }
        } catch (DataFormatException e) {
            return null;
        }
        boolean whole = read == length && inflater.finished() && inflater.getRemaining() == 0;
        return whole ? Arrays.copyOf(texels, length) : null;
    }
}
