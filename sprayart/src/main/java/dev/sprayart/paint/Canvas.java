package dev.sprayart.paint;

import java.util.Arrays;

/** The paint on one block face, a square of texels in rows. It knows which part changed since it was last asked. */
public final class Canvas {
    /** The texels across a new canvas. A chunk that has paint keeps the size it began with. */
    public static final int DETAIL = 32;
    private final int size;
    private final byte[] texels;
    private int painted;
    private int minX;
    private int minY;
    private int maxX;
    private int maxY;

    public Canvas(int size) {
        this(size, new byte[size * size]);
    }

    private Canvas(int size, byte[] texels) {
        if (!supports(size)) {
            throw new IllegalArgumentException("No canvas of " + size + " texels");
        }
        this.size = size;
        this.texels = texels;
        for (byte texel : texels) {
            painted += texel == Texel.BARE ? 0 : 1;
        }
        clean();
    }

    /** A canvas read back, which takes the texels as its own, or null where they are not one's. */
    static Canvas read(int size, byte[] texels) {
        if (texels.length != size * size) {
            return null;
        }
        for (byte texel : texels) {
            if (!Texel.valid(texel)) {
                return null;
            }
        }
        return new Canvas(size, texels);
    }

    static boolean supports(int size) {
        return size == 16 || size == 32;
    }

    public int size() {
        return size;
    }

    public byte get(int x, int y) {
        return texels[y * size + x];
    }

    /** Whether that changed it. */
    boolean set(int x, int y, byte texel) {
        int at = y * size + x;
        byte old = texels[at];
        if (old == texel) {
            return false;
        }
        painted += (texel == Texel.BARE ? 0 : 1) - (old == Texel.BARE ? 0 : 1);
        texels[at] = texel;
        minX = Math.min(minX, x);
        minY = Math.min(minY, y);
        maxX = Math.max(maxX, x);
        maxY = Math.max(maxY, y);
        return true;
    }

    public boolean isBare() {
        return painted == 0;
    }

    public boolean isDirty() {
        return maxX >= 0;
    }

    /** The changed columns and rows, ends included. Only of a dirty canvas. */
    public Area dirty() {
        return new Area(minX, minY, maxX, maxY);
    }

    public void clean() {
        minX = size;
        minY = size;
        maxX = -1;
        maxY = -1;
    }

    void copyTo(byte[] target) {
        System.arraycopy(texels, 0, target, 0, texels.length);
    }

    /** Whether both hold the same paint. */
    public boolean sameAs(Canvas other) {
        return Arrays.equals(texels, other.texels);
    }

    /** A rectangle of texels, ends included. */
    public record Area(int minX, int minY, int maxX, int maxY) {
    }
}
