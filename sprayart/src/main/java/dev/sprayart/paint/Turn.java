package dev.sprayart.paint;

/**
 * How blocks are turned around their vertical axis on their way to another place.
 *
 * @param quarters how many quarters of a turn, clockwise as seen from above, from 0 to 3
 */
public record Turn(int quarters) {
    private static final int ALL = 4;
    /** The faces around a block, each a quarter clockwise from the one before. */
    private static final Face[] AROUND = {Face.NORTH, Face.EAST, Face.SOUTH, Face.WEST};

    /** @param east how far to the east, and south how far to the south, what was to the north of a block is now */
    public static Turn northTo(int east, int south) {
        return new Turn(east > 0 ? 1 : south > 0 ? 2 : east < 0 ? 3 : 0);
    }

    /** Where a face is afterwards. */
    public Face face(Face before) {
        for (int at = 0; at < ALL; at++) {
            if (AROUND[at] == before) {
                return AROUND[(at + quarters) % ALL];
            }
        }
        return before;
    }

    /** Whether the paint on a face is turned with it. On an upright one it looks as before. */
    boolean turns(Face face) {
        return quarters != 0 && (face == Face.UP || face == Face.DOWN);
    }

    /** The paint of a floor or a ceiling, turned with its block. */
    Canvas canvas(Face face, Canvas before) {
        Canvas after = new Canvas();
        for (int at = 0; at < Canvas.TEXELS; at++) {
            double across = (at % Canvas.SIZE + 0.5) / Canvas.SIZE;
            double down = (at / Canvas.SIZE + 0.5) / Canvas.SIZE;
            double x = face.point(0, across, down) - 0.5;
            double z = face.point(2, across, down) - 0.5;
            for (int quarter = 0; quarter < quarters; quarter++) {
                double east = -z;
                z = x;
                x = east;
            }
            int left = (int) (face.fromLeft(x + 0.5, 0, z + 0.5) * Canvas.SIZE);
            int top = (int) (face.fromTop(x + 0.5, 0, z + 0.5) * Canvas.SIZE);
            after.set(top * Canvas.SIZE + left, before.cell(at));
        }
        return after;
    }
}
