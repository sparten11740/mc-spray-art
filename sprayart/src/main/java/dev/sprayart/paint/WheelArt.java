package dev.sprayart.paint;

import java.util.Random;
import java.util.stream.IntStream;

/** The pictures of the wheel, each a square of pixels in rows, as alpha, red, green and blue. */
public final class WheelArt {
    /** The pixels across a picture, which has its middle at half of them. */
    public static final int SIDE = 64;
    /** The size of a dot in a square of glitter, and how many there are across. */
    private static final int DOT = 4;
    private static final int DOTS = 4;
    private static final int MIDDLE = SIDE / 2;
    private static final int OPAQUE = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;
    /** The light rim that sets black paint off from a dark world. */
    private static final int RIM = 2;
    private static final int RIM_COLOR = 0xFFB9BCC4;
    /** The radius of a blot with hardly any paint left, and of the ring of an empty one, as parts of a full one's. */
    private static final double SMALLEST = 0.4;
    private static final double RING = 0.7;
    /** A can's picture is this wide and stands in the middle too. */
    private static final int CAN = 32;
    private final int[] pixels = new int[SIDE * SIDE];

    /** Each part of a dark color is below this. */
    private static final int DARK = 0x30;

    private WheelArt() {
    }

    /**
     * What is left of a paint: a blot that shrinks as it is used up, and a ring in the end.
     *
     * @param radius of a full one
     * @param share from 0 to 1
     */
    public static int[] left(Paint paint, int radius, double share, long seed) {
        if (share > 0) {
            return blot(paint, (int) Math.round(radius * (SMALLEST + (1 - SMALLEST) * Math.sqrt(share))), seed);
        }
        WheelArt art = new WheelArt();
        int argb = isDark(paint) && paint.finish() != Finish.NEON ? RIM_COLOR
            : OPAQUE | paint.rgb();
        for (int at = 0; at < SIDE * SIDE; at++) {
            double distance = Math.hypot(at % SIDE - MIDDLE, at / SIDE - MIDDLE);
            art.pixels[at] = Math.abs(distance - radius * RING) < 0.6 ? argb : 0;
        }
        return art.pixels;
    }

    /** Whether a paint is too dark to be seen before the wheel without a rim. */
    private static boolean isDark(Paint paint) {
        return IntStream.of(16, 8, 0).allMatch(shift -> (paint.rgb() >> shift & 0xFF) < DARK);
    }

    /** A blot of paint. Neon shines a little around it, and glitter sparkles. */
    public static int[] blot(Paint paint, int radius, long seed) {
        WheelArt art = new WheelArt();
        Random dice = new Random(seed);
        if (paint.finish() == Finish.NEON) {
            art.shine(paint.rgb(), 0.34, radius * 0.4, radius * 2);
        } else if (isDark(paint)) {
            Blot.of(radius + RIM, seed).runs().forEach(run -> art.fill(run, () -> RIM_COLOR));
        }
        Blot.of(radius, seed).runs().forEach(run ->
            art.fill(run, () -> OPAQUE | paint.rgb(dice.nextInt(Paint.DICE))));
        if (paint.finish() == Finish.GLITTER) {
            art.star(-Math.round(radius * 0.35f), -Math.round(radius * 0.35f), Math.max(2, Math.round(radius * 0.3f)));
            art.star(Math.round(radius * 0.4f), Math.round(radius * 0.25f), Math.max(1, Math.round(radius * 0.18f)));
        }
        return art.pixels;
    }

    /** The shine behind a can of neon, in white to be colored. */
    public static int[] canShine() {
        WheelArt art = new WheelArt();
        art.shine(0xFFFFFF, 0.6, 5, CAN / 2.0);
        return art.pixels;
    }

    /** The sparkles on a can of glitter. */
    public static int[] canSparkles() {
        WheelArt art = new WheelArt();
        art.star(-4, -4, 3);
        art.star(3, -1, 2);
        art.star(-2, 11, 1);
        art.star(4, 8, 1);
        return art.pixels;
    }

    /** What makes a square of a color one of its glitter, in dots, in the upper left corner of the picture. */
    public static int[] specks() {
        WheelArt art = new WheelArt();
        for (int at = 0; at < art.pixels.length; at++) {
            int dot = at % SIDE / DOT + at / SIDE / DOT * DOTS;
            art.pixels[at] = Math.max(at % SIDE, at / SIDE) < DOT * DOTS ? Paint.speck(dot * 37 % Paint.DICE) : 0;
        }
        return art.pixels;
    }

    /** Evenly fades out from one distance to another. */
    private void shine(int rgb, double strength, double from, double to) {
        for (int at = 0; at < pixels.length; at++) {
            double distance = Math.hypot(at % SIDE - MIDDLE, at / SIDE - MIDDLE);
            double left = Math.max(0, Math.min(1, (to - distance) / (to - from)));
            pixels[at] = (int) Math.round(255 * strength * left) << 24 | rgb;
        }
    }

    /** What gives each pixel its color. */
    @FunctionalInterface
    private interface Color {
        int next();
    }

    private void fill(Blot.Run run, Color color) {
        int width = run.right() - run.left();
        for (int at = 0; at < width * (run.bottom() - run.top()); at++) {
            set(run.left() + at % width, run.top() + at / width, color.next());
        }
    }

    private void star(int x, int y, int radius) {
        for (int at = -radius; at <= radius; at++) {
            set(x + at, y, WHITE);
            set(x, y + at, WHITE);
        }
        if (radius > 2) {
            fill(new Blot.Run(x - 1, y - 1, x + 2, y + 2), () -> WHITE);
        }
    }

    /** Sets a pixel, given from the middle. */
    private void set(int x, int y, int argb) {
        pixels[(MIDDLE + y) * SIDE + MIDDLE + x] = argb;
    }
}
