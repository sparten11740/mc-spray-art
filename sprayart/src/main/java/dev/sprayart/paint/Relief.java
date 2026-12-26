package dev.sprayart.paint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * The parts of a block's model that face the way of a canvas, and which of them is in front at each of its texels.
 * Blocks that look alike share one, as it never changes.
 */
public final class Relief {
    public static final Relief EMPTY = new Relief(List.of());
    /** A canvas has the largest parts of a model with more, or a tree full of baubles would cost as much as a house. */
    static final int MOST = 64;
    /** Closer than this, in blocks, parts are at the same depth. */
    private static final double SAME = 1e-3;
    /** A part farther before a cube than this, in blocks, is not on its side. */
    private static final double FLAT = 1e-5;
    /** The parts to draw. */
    private final List<Piece> pieces = new ArrayList<>();
    /** How far within the block each texel is, and not a number where nothing is there. */
    private final float[] depths = new float[Canvas.TEXELS];
    /** How bright the texture is, and 0 in a hole. */
    private final byte[] shades = new byte[Canvas.TEXELS];
    private final double within;
    private final boolean slanted;
    private final boolean open;

    private Relief(List<Piece> parts) {
        Arrays.fill(depths, Float.NaN);
        double[] ranks = new double[Canvas.TEXELS];
        Arrays.fill(ranks, Double.POSITIVE_INFINITY);
        for (Piece part : parts) {
            part.eachTexel((texel, depth, shade) -> lay(ranks, texel, depth + part.behind(), depth, shade));
            // Grass on the side of its block, say, is one more on the same place.
            if (pieces.stream().noneMatch(part::isWhere)) {
                pieces.add(part);
            }
        }
        within = parts.stream().mapToDouble(Piece::within).max().orElse(0);
        slanted = parts.stream().anyMatch(Piece::isSlanted);
        open = parts.stream().anyMatch(Piece::hasHoles);
    }

    public static Relief of(List<Piece> parts) {
        return new Relief(parts.size() <= MOST ? parts
            : parts.stream().sorted(Comparator.comparingDouble(Piece::area).reversed()).limit(MOST).toList());
    }

    private void lay(double[] ranks, int texel, double rank, double depth, int shade) {
        if (rank < ranks[texel] - SAME) {
            ranks[texel] = rank;
            depths[texel] = (float) depth;
            shades[texel] = (byte) shade;
        } else if (rank < ranks[texel] + SAME) {
            shades[texel] = (byte) Math.max(shades[texel] & 255, shade);
        }
    }

    public List<Piece> pieces() {
        return pieces;
    }

    public boolean isEmpty() {
        return pieces.isEmpty();
    }

    /** How far within the block the farthest of it is, in blocks. */
    public double within() {
        return within;
    }

    /** How far within the block all of it is, in blocks, or not a number where it isn't flat. */
    double plane() {
        boolean flat = !slanted && pieces.stream().allMatch(piece -> piece.nearest() > within - SAME);
        return flat ? within : Double.NaN;
    }

    /** Whether a part of it is turned away from the canvas, and so is seen from farther round than the canvas. */
    public boolean isSlanted() {
        return slanted;
    }

    /** Whether its texture has holes. */
    public boolean hasHoles() {
        return open;
    }

    /**
     * Whether it is the whole side of a cube, with nothing before it and nothing that sticks out around it.
     *
     * @param filled whether paint is on the holes of its texture too
     */
    public boolean isCube(boolean filled) {
        return pieces.stream().anyMatch(piece -> piece.isWhole() && (filled || !piece.hasHoles()))
            && pieces.stream().allMatch(piece -> piece.nearest() > -FLAT && !piece.isOver());
    }

    /** The texture's shade at a texel, up to 255, and 0 where it has a hole or nothing is there. */
    public int shade(int texel) {
        return shades[texel] & 255;
    }

    /** How far within the block a texel is, in blocks. Not a number where nothing is there. */
    public double depth(int texel) {
        return depths[texel];
    }

    /**
     * How far within the block the nearest of a square around a texel is, in blocks. Not a number where nothing is at
     * the texel itself.
     *
     * @param arm how many texels it goes each way
     */
    public double nearest(int texel, int arm) {
        double nearest = depths[texel];
        for (int at = 0; at < (2 * arm + 1) * (2 * arm + 1) && !Double.isNaN(nearest); at++) {
            int x = texel % Canvas.SIZE + at % (2 * arm + 1) - arm;
            int y = texel / Canvas.SIZE + at / (2 * arm + 1) - arm;
            boolean on = Math.min(x, y) >= 0 && Math.max(x, y) < Canvas.SIZE;
            // The smaller of a number and none is none.
            float depth = on ? depths[y * Canvas.SIZE + x] : Float.NaN;
            nearest = Float.isNaN(depth) ? nearest : Math.min(nearest, depth);
        }
        return nearest;
    }
}
