package dev.sprayart.mc;

import dev.sprayart.paint.Brush;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Spot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What a tool does as its player holds the key, tick by tick. The server works it out, and so does the player's own
 * client, which shows it at once. Both do so alike, down to the speckles.
 */
public final class Stroke {
    /** What one tick may paint at most, however fast the player turns. Water on two walls shares it. */
    private static final int PUFFS_A_TICK = 16;
    /** A line longer than this, in 1/256 of a block, starts anew: the player looked elsewhere. */
    private static final int LONGEST_LINE = 3 * Spot.BLOCK;
    private final Line line = new Line();
    /** Water goes through grass, and so has a line on the wall behind it too. */
    private final Line behind = new Line();

    /** Takes the spots on canvases. Whether the player may paint there is up to it. */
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
     * @param tick the client's number of it, which varies the speckles alike on both sides
     * @param reach how far, in blocks, as water may end before the reach of its tool
     */
    public void go(Player player, SprayTool tool, int tick, double reach, Spots spots) {
        Aim aim = Aim.of(player, reach).orElse(null);
        Aim wall = aim == null || !tool.flow().goesPastPlants() ? null
            : Aim.past(player, reach).filter(past -> !past.block().equals(aim.block())).orElse(null);
        Puffs puffs = new Puffs(player, tool, tick, wall == null ? PUFFS_A_TICK : PUFFS_A_TICK / 2, spots);
        line.go(puffs, aim);
        behind.go(puffs, wall);
    }

    /** What comes out in a tick, and no more than so much of it on each wall. */
    private record Puffs(Player player, SprayTool tool, int tick, int most, Spots spots) {
    }

    /** What is between two ticks on one wall. */
    private static final class Line {
        private Brush.Point last;

        void begin() {
            last = null;
        }

        /** @param aim where the player looks, or null where that is nothing with paint */
        void go(Puffs puffs, Aim aim) {
            if (aim == null) {
                begin();
                return;
            }
            Brush.Point point = aim.point();
            Brush brush = puffs.tool.brush(aim.distance(), puffs.player.getUseItem());
            Brush.Wall wall = new Side(puffs.player, aim.side(), puffs.spots);
            if (last != null && last.isLevelWith(point) && isNear(last, point)) {
                brush.line(last, point, puffs.most, puffs.tick, wall);
            } else {
                brush.puff(point, puffs.tick, wall);
            }
            last = point;
        }

        private static boolean isNear(Brush.Point from, Brush.Point to) {
            return Math.abs(from.across() - to.across()) <= LONGEST_LINE
                && Math.abs(from.down() - to.down()) <= LONGEST_LINE;
        }
    }

    /** Whether a player may use a tool on a side of a block that is loaded, by the game's own rules. */
    public static boolean isAllowed(Player player, ItemStack tool, BlockPos pos, Direction side) {
        return player.mayBuild() && player.level().mayInteract(player, pos)
            && player.mayUseItemAt(pos, side, tool);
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
            if (Walls.isOpen(player.level(), pos, on)) {
                spots.put(pos, on, spot);
            }
        }

        private static BlockPos pos(Face.Cell cell) {
            return new BlockPos(cell.x(), cell.y(), cell.z());
        }
    }
}
