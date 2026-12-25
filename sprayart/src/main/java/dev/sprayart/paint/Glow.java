package dev.sprayart.paint;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * The light that neon paint gives off, of one canvas or of several together. The place is a sum too, so that it moves
 * smoothly as more is sprayed.
 *
 * @param strength 1 for a canvas full of neon, and the sum of those together
 * @param red from 0 to 1 and times the strength, as are green, blue, x, y and z
 */
public record Glow(double strength, double red, double green, double blue, double x, double y, double z) {
    /** Lights of cells larger than this, in blocks, are few enough in any case. */
    private static final int LARGEST = 1 << 10;

    /** The canvases that glow as one: those on the same face of the blocks in a cube, so many blocks wide. */
    public record Cell(Face face, int size, int x, int y, int z) {
        static Cell of(Place place, int size) {
            Face.Cell block = place.block;
            return new Cell(place.face, size, Math.floorDiv(block.x(), size), Math.floorDiv(block.y(), size),
                Math.floorDiv(block.z(), size));
        }
    }

    /** Which face of which block a canvas is on. */
    public record Place(Face.Cell block, Face face) {
    }

    /** The glow of a canvas, or null where it has no neon. */
    public static Glow of(Canvas canvas, Place place) {
        double[] sums = new double[6];
        double strength = 0;
        for (int at = 0; at < Canvas.TEXELS; at++) {
            byte texel = Canvas.texel(canvas.cell(at));
            if (texel == Texel.BARE || Paint.of(Texel.paint(texel)).finish() != Finish.NEON) {
                continue;
            }
            double share = (double) Texel.coverage(texel) / Texel.FULL / Canvas.TEXELS;
            int rgb = Paint.of(Texel.paint(texel)).rgb();
            strength += share;
            for (int part = 0; part < 3; part++) {
                sums[part] += share * (rgb >> 16 - 8 * part & 0xFF) / 0xFF;
                sums[part + 3] += share * place.face.point(part, (at % Canvas.SIZE + 0.5) / Canvas.SIZE,
                    (at / Canvas.SIZE + 0.5) / Canvas.SIZE);
            }
        }
        Face.Cell block = place.block;
        return strength == 0 ? null : new Glow(strength, sums[0], sums[1], sums[2],
            sums[3] + strength * block.x(), sums[4] + strength * block.y(), sums[5] + strength * block.z());
    }

    private Glow plus(Glow other) {
        return new Glow(strength + other.strength, red + other.red, green + other.green, blue + other.blue,
            x + other.x, y + other.y, z + other.z);
    }

    /** Its color at full brightness. */
    public int rgb() {
        double most = brightest();
        return part(red / most) << 16 | part(green / most) << 8 | part(blue / most);
    }

    /** How much of its strength is left in its color, from 0 to 1: colors that differ make a darker one together. */
    public double brightness() {
        return brightest() / strength;
    }

    private double brightest() {
        return Math.max(red, Math.max(green, blue));
    }

    private static int part(double share) {
        return (int) Math.round(0xFF * share);
    }

    /** Joins those that are close to each other, in cells that are no larger than it takes for so many lights. */
    public static Map<Cell, Glow> joined(Map<Place, Glow> glows, int most) {
        for (int size = 1; ; size *= 2) {
            Map<Cell, Glow> joined = new HashMap<>();
            for (Map.Entry<Place, Glow> glow : glows.entrySet()) {
                joined.merge(Cell.of(glow.getKey(), size), glow.getValue(), Glow::plus);
            }
            if (joined.size() <= most || size >= LARGEST) {
                return joined;
            }
        }
    }
}
