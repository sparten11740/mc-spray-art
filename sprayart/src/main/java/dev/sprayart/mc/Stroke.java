package dev.sprayart.mc;

import dev.sprayart.paint.Brush;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Spot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * What a tool does as its player holds the key, tick by tick. The server works it out, and so does the player's own
 * client, which shows it at once. Both do so alike, down to the speckles.
 */
public final class Stroke {
    /** What one tick may paint at most, however fast the player turns. */
    private static final int PUFFS_A_TICK = 16;
    /** A line longer than this, in 1/256 of a block, starts anew: the player looked elsewhere. */
    private static final int LONGEST_LINE = 3 * Spot.BLOCK;
    private final Line line = new Line();
    /** Water goes through grass, and so has a line on the wall behind it too. */
    private final Line behind = new Line();

    /** Takes the spots on canvases that a player may paint by the game's own rules. */
    @FunctionalInterface
    public interface Spots {
        void put(BlockPos pos, Direction side, Spot spot);
    }

    /** Starts anew, as the player presses the key or looked elsewhere. */
    public void begin() {
        line.begin();
        behind.begin();
    }

    /**
     * Goes on for a tick to where the player looks now.
     *
     * @param reach how far, in blocks, as water may end before the reach of its tool
     */
    public void go(Player player, SprayTool tool, double reach, Spots spots) {
        Aim aim = Aim.of(player, reach).orElse(null);
        line.go(player, tool, aim, spots);
        if (tool.tool() == Spot.Tool.WATER) {
            behind.go(player, tool, Aim.past(player, reach)
                .filter(wall -> aim != null && !wall.block().equals(aim.block())).orElse(null), spots);
        }
    }

    /** What is between two ticks on one wall. */
    private static final class Line {
        private Brush.Point last;
        /** For how many ticks the player has looked at the same point. */
        private int stays;

        void begin() {
            last = null;
            stays = 0;
        }

        /** @param aim where the player looks, or null where that is nothing with paint */
        void go(Player player, SprayTool tool, Aim aim, Spots spots) {
            if (aim == null) {
                begin();
                return;
            }
            Brush.Point point = aim.point();
            Brush brush = tool.brush(aim.distance(), player.getUseItem());
            Brush.Wall wall = new Side(player, aim.side(), spots);
            stays = point.equals(last) ? stays + 1 : 0;
            if (last != null && last.isLevelWith(point) && isNear(last, point)) {
                brush.line(last, point, PUFFS_A_TICK, stays, wall);
            } else {
                brush.puff(point, stays, wall);
            }
            last = point;
        }

        private static boolean isNear(Brush.Point from, Brush.Point to) {
            return Math.abs(from.across() - to.across()) <= LONGEST_LINE
                && Math.abs(from.down() - to.down()) <= LONGEST_LINE;
        }
    }

    /** Whether a player may use their tool on a side of a block that is loaded, by the game's own rules. */
    public static boolean isAllowed(Player player, BlockPos pos, Direction side) {
        return player.mayBuild() && player.level().mayInteract(player, pos)
            && player.mayUseItemAt(pos, side, player.getUseItem());
    }

    /** The sides of all blocks that face as the one the player aims at. */
    private record Side(Player player, Direction side, Spots spots) implements Brush.Wall {
        @Override
        public Spot on(Face.Cell block, Spot spot) {
            Level level = player.level();
            BlockPos pos = pos(block);
            return level.isLoaded(pos) ? Aim.on(level, pos, side, spot) : spot;
        }

        @Override
        public void paint(Face.Cell block, Spot spot) {
            Level level = player.level();
            BlockPos pos = pos(block);
            if (!level.isLoaded(pos)) {
                return;
            }
            if (spot.tool() == Spot.Tool.CAN) {
                put(pos, side, spot);
            } else {
                Walls.kind(level.getBlockState(pos)).clean(side, spot, (each, cleaned) -> put(pos, each, cleaned));
            }
        }

        private void put(BlockPos pos, Direction on, Spot spot) {
            if (Walls.isOpen(player.level(), pos, on) && isAllowed(player, pos, on)) {
                spots.put(pos, on, spot);
            }
        }

        private static BlockPos pos(Face.Cell cell) {
            return new BlockPos(cell.x(), cell.y(), cell.z());
        }
    }
}
