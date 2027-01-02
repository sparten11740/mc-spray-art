package dev.sprayart.paint;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntToDoubleFunction;
import java.util.function.ToDoubleBiFunction;

/**
 * The light that neon paint gives off, of one canvas or of several together. All of it is sums weighted by strength, so
 * the light moves and changes color smoothly as more is sprayed.
 */
public final class Glow {
    /** For how much of the way to the farthest light the light fades. */
    private static final double FADE = 0.25;
    /** 1 for a canvas full of neon. */
    private double strength;
    private double red;
    private double green;
    private double blue;
    private double x;
    private double y;
    private double z;

    /**
     * The canvases that glow as one: those in a square on a plane. Its size is always the same, as all lights would
     * jump if it changed.
     *
     * @param depth which of the planes of the face it is
     */
    public record Cell(Face face, int depth, long across, long down) {
        /** In blocks. Larger ones look like lamps on the wall and mix colors, and smaller ones need more lights. */
        private static final int SIZE = 2;

        public static Cell of(Face.Cell block, Face face) {
            double x = block.x() + 0.5;
            double y = block.y() + 0.5;
            double z = block.z() + 0.5;
            return new Cell(face, face.depth(block), Math.floorDiv(face.across(x, y, z), (long) SIZE * Spot.BLOCK),
                Math.floorDiv(face.down(x, y, z), (long) SIZE * Spot.BLOCK));
        }
    }

    /**
     * The glow of a canvas, or null where none of its neon is seen.
     *
     * @param depth how far within the block each texel is, in blocks, and not a number where the block has nothing
     */
    public static Glow of(Canvas canvas, Face.Cell block, Face face, IntToDoubleFunction depth) {
        Glow glow = new Glow();
        for (int at = 0; at < Canvas.TEXELS; at++) {
            int texel = Canvas.texel(canvas.cell(at));
            double within = Texel.isNeon(texel) ? depth.applyAsDouble(at) : Double.NaN;
            if (!Double.isNaN(within)) {
                double across = (at % Canvas.SIZE + 0.5) / Canvas.SIZE;
                double down = (at / Canvas.SIZE + 0.5) / Canvas.SIZE;
                glow.add(texel, block.x() + face.point(0, across, down, within),
                    block.y() + face.point(1, across, down, within), block.z() + face.point(2, across, down, within));
            }
        }
        return glow.strength == 0 ? null : glow;
    }

    private void add(int texel, double atX, double atY, double atZ) {
        double share = (double) Texel.coverage(texel) / Texel.FULL / Canvas.TEXELS;
        int rgb = Paint.of(Texel.paint(texel)).rgb();
        strength += share;
        red += share * (rgb >> 16 & 0xFF) / 0xFF;
        green += share * (rgb >> 8 & 0xFF) / 0xFF;
        blue += share * (rgb & 0xFF) / 0xFF;
        x += share * atX;
        y += share * atY;
        z += share * atZ;
    }

    public void add(Glow other) {
        strength += other.strength;
        red += other.red;
        green += other.green;
        blue += other.blue;
        x += other.x;
        y += other.y;
        z += other.z;
    }

    public double strength() {
        return strength;
    }

    public double x() {
        return x / strength;
    }

    public double y() {
        return y / strength;
    }

    public double z() {
        return z / strength;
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

    /**
     * Those nearest to a point. Toward the farthest that still shines they get dimmer, so that none pops up or goes out
     * as the point moves.
     *
     * @param most how many shine at most
     * @param far how far away they shine at most, in blocks
     * @param away how far from the point each is, in blocks
     */
    public static <K> Map<K, Glow> nearest(Map<K, Glow> glows, int most, double far, ToDoubleBiFunction<K, Glow> away) {
        double[] distances = glows.entrySet().stream()
            .mapToDouble(glow -> away.applyAsDouble(glow.getKey(), glow.getValue())).sorted().toArray();
        double limit = distances.length > most ? Math.min(far, distances[most]) : far;
        Map<K, Glow> near = new HashMap<>();
        glows.forEach((key, glow) -> {
            double share = Math.min(1, (1 - away.applyAsDouble(key, glow) / limit) / FADE);
            if (share > 0) {
                near.put(key, glow.dimmed(share));
            }
        });
        return near;
    }

    private Glow dimmed(double share) {
        Glow dimmed = new Glow();
        dimmed.strength = strength * share;
        dimmed.red = red * share;
        dimmed.green = green * share;
        dimmed.blue = blue * share;
        dimmed.x = x * share;
        dimmed.y = y * share;
        dimmed.z = z * share;
        return dimmed;
    }

    /** How far it is from a point, in blocks. */
    public double distance(double toX, double toY, double toZ) {
        double dx = x() - toX;
        double dy = y() - toY;
        double dz = z() - toZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
