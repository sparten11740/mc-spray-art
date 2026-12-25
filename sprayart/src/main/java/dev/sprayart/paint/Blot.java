package dev.sprayart.paint;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A sprayed blot in square pixels: full in the middle, speckled at the edge, and running down in a few places. */
public record Blot(List<Run> runs) {
    /** Pixels of paint side by side, from the middle of the blot, with the end left out. */
    public record Run(int left, int top, int right, int bottom) {
    }

    /** Up to this part of the radius the paint covers everything, and from the last on nothing. */
    private static final double FULL = 0.82;
    private static final double BARE = 1.32;
    private static final double THICKEST = 0.55;
    private static final int DRIPS = 3;

    /** The same seed always gives the same blot. */
    public static Blot of(int radius, long seed) {
        Random random = new Random(seed);
        List<Run> runs = new ArrayList<>();
        int far = (int) Math.ceil(radius * BARE);
        for (int y = -far; y <= far; y++) {
            addRow(runs, y, far, radius, random);
        }
        for (int drip = 0; drip < DRIPS; drip++) {
            int x = (int) Math.round((random.nextDouble() * 1.2 - 0.6) * radius);
            int top = radius / 2;
            runs.add(new Run(x, top, x + 1, radius + 2 + random.nextInt(Math.max(1, radius / 2))));
        }
        return new Blot(List.copyOf(runs));
    }

    private static void addRow(List<Run> runs, int y, int far, int radius, Random random) {
        int start = -far;
        for (int x = -far; x <= far + 1; x++) {
            if (x <= far && covers(Math.hypot(x, y) / radius, random)) {
                continue;
            }
            if (x > start) {
                runs.add(new Run(start, y, x, y + 1));
            }
            start = x + 1;
        }
    }

    private static boolean covers(double distance, Random random) {
        return distance < FULL || random.nextDouble() < (BARE - distance) / (BARE - FULL) * THICKEST;
    }
}
