package dev.sprayart.paint;

/**
 * What a tool puts on a wall, wherever it points.
 *
 * @param radius in 1/256 of a block, as every length here
 * @param paint its index, and 0 for a tool that has none
 */
public record Brush(Spot.Tool tool, int radius, int paint, int strength) {
    /** How far a block may be drawn from its place, as plants are. */
    private static final int LOOSE = Spot.BLOCK / 4;

    /** Takes a spot, seen from the canvas of the block it falls on. */
    @FunctionalInterface
    public interface Wall {
        void paint(Face.Cell block, Spot spot);

        /** The spot as it is on the canvas of a block, which may be drawn a little off its place. */
        default Spot on(Face.Cell block, Spot spot) {
            return spot;
        }
    }

    /** A point on a plane of a face. */
    public record Point(Face face, int depth, long across, long down) {
        /** Whether a line can be drawn from one to the other. */
        public boolean isLevelWith(Point other) {
            return face == other.face && depth == other.depth;
        }

        /** Varies the speckles from point to point, and from puff to puff at the same one. */
        private int seed(int stays) {
            return (int) (across * 0x9E3779B1L + down * 0x85EBCA77L) + stays * 0xC2B2AE35;
        }
    }

    /**
     * One puff, on every canvas that it reaches.
     *
     * @param stays how many there were at this point right before
     */
    public void puff(Point at, int stays, Wall wall) {
        int seed = at.seed(stays);
        long bottom = cell(at.down + radius + LOOSE);
        for (long down = cell(at.down - radius - LOOSE); down <= bottom; down++) {
            puffRow(at, down, seed, wall);
        }
    }

    private void puffRow(Point at, long down, int seed, Wall wall) {
        long right = cell(at.across + radius + LOOSE);
        for (long across = cell(at.across - radius - LOOSE); across <= right; across++) {
            Face.Cell block = at.face.block(at.depth, across, down);
            Spot spot = wall.on(block, new Spot(tool, (int) (at.across - across * Spot.BLOCK),
                (int) (at.down - down * Spot.BLOCK), radius, paint, strength, seed));
            if (spot.touches()) {
                wall.paint(block, spot);
            }
        }
    }

    /**
     * The puffs of a line, close enough to look like one, but for its start, which was painted before.
     *
     * @param most how many puffs it may take. A longer line has gaps, as from a hand that moves too fast
     * @param stays how many puffs there were at its end right before, where it starts there too
     */
    public void line(Point from, Point to, int most, int stays, Wall wall) {
        double length = Math.hypot(to.across - from.across, to.down - from.down);
        int puffs = (int) Math.max(1, Math.min(most, Math.ceil(length * 3 / radius)));
        for (int puff = 1; puff <= puffs; puff++) {
            puff(new Point(to.face, to.depth, between(from.across, to.across, puff, puffs),
                between(from.down, to.down, puff, puffs)), stays, wall);
        }
    }

    private static long between(long from, long to, int step, int steps) {
        return from + (to - from) * step / steps;
    }

    private static long cell(long at) {
        return Math.floorDiv(at, (long) Spot.BLOCK);
    }
}
