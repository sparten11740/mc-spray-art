package dev.sprayart.paint;

import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * The paint on one block face, a square of texels in rows. The server also knows who painted each. A cell is both: the
 * painter's number above the texel's byte, and 0 where the wall is bare.
 */
public final class Canvas {
    /** The texels across. */
    public static final int SIZE = 32;
    static final int TEXELS = SIZE * SIZE;
    private static final int TEXEL_BITS = 8;
    private final int[] cells = new int[TEXELS];
    private int painted;

    /** A canvas as a client is sent it, without painters, or null where the bytes are not one's. */
    public static Canvas unpack(byte[] look) {
        byte[] texels = Packing.unpack(look);
        if (texels == null) {
            return null;
        }
        Canvas canvas = new Canvas();
        for (int at = 0; at < TEXELS; at++) {
            if (!Texel.valid(texels[at])) {
                return null;
            }
            canvas.set(at, cell(texels[at], Painters.UNKNOWN));
        }
        return canvas;
    }

    static int cell(byte texel, int painter) {
        return texel == Texel.BARE ? 0 : painter << TEXEL_BITS | texel & 0xFF;
    }

    static byte texel(int cell) {
        return (byte) cell;
    }

    static int painter(int cell) {
        return cell >>> TEXEL_BITS;
    }

    public byte get(int x, int y) {
        return texel(cells[y * SIZE + x]);
    }

    /** Who painted there, or null where nobody did or nobody knows. */
    public UUID painter(int x, int y) {
        return Painters.painter(painter(cells[y * SIZE + x]));
    }

    /** All cells, and no copy of them. */
    int[] cells() {
        return cells;
    }

    int cell(int at) {
        return cells[at];
    }

    /** Whether that changed it. */
    boolean set(int at, int cell) {
        int old = cells[at];
        painted += (cell == 0 ? 0 : 1) - (old == 0 ? 0 : 1);
        cells[at] = cell;
        return old != cell;
    }

    /** Takes off what one painter painted, or everyone where that is null. Whether there was any. */
    boolean clear(UUID painter, Patch patch) {
        int number = painter == null ? Painters.UNKNOWN : Painters.number(painter);
        boolean changed = false;
        for (int at = 0; at < TEXELS; at++) {
            int old = cells[at];
            if (old != 0 && (painter == null || painter(old) == number)) {
                set(at, 0);
                patch.note(at, old, 0, false);
                changed = true;
            }
        }
        return changed;
    }

    /** Whether any texel is such a one. */
    public boolean has(Predicate<Byte> kind) {
        return IntStream.of(cells).anyMatch(cell -> kind.test(texel(cell)));
    }

    public boolean isBare() {
        return painted == 0;
    }
}
