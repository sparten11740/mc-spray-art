package dev.sprayart.mc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The ships of other mods, where any has some. Without those all blocks are where the level has them. */
public final class Ships {
    /** How far from a way the middle of a block, or a place on a thing, may be that is hit on it, in blocks. */
    private static final double BESIDE = 2;
    private static volatile List<Fleet> fleets = List.of();

    /** All ships that a mod has. Both sides ask, each for its own levels. */
    public interface Fleet {
        /** The ship whose deck a chunk belongs to, as it is in this tick, or null for a chunk of the world. */
        Ship at(Level level, int chunkX, int chunkZ);

        /** The same as the frame shows it that is drawn now. Only a client asks. */
        Ship shown(Level level, int chunkX, int chunkZ);

        /** Those that may have blocks within a part of the world. */
        List<Ship> in(Level level, AABB box);
    }

    private Ships() {
    }

    /** Called as the mod starts, for each mod that has ships. */
    public static synchronized void add(Fleet fleet) {
        List<Fleet> all = new ArrayList<>(fleets);
        all.add(fleet);
        fleets = List.copyOf(all);
    }

    /**
     * Has others instead for a while, as the tests do.
     *
     * @return those there were before
     */
    public static synchronized List<Fleet> swap(List<Fleet> others) {
        List<Fleet> before = fleets;
        fleets = List.copyOf(others);
        return before;
    }

    /** The ship that a block belongs to, or null for one of the world. */
    public static Ship at(Level level, BlockPos pos) {
        for (Fleet fleet : fleets) {
            Ship ship = fleet.at(level, pos.getX() >> 4, pos.getZ() >> 4);
            if (ship != null) {
                return ship;
            }
        }
        return null;
    }

    /** The ship whose deck a chunk belongs to, as the frame shows it that is drawn now, or null. */
    public static Ship shown(Level level, int chunkX, int chunkZ) {
        for (Fleet fleet : fleets) {
            Ship ship = fleet.shown(level, chunkX, chunkZ);
            if (ship != null) {
                return ship;
            }
        }
        return null;
    }

    /** Those in a part of the world, as their outer bounds tell. */
    public static List<Ship> in(Level level, AABB box) {
        List<Ship> ships = new ArrayList<>();
        fleets.forEach(fleet -> ships.addAll(fleet.in(level, box)));
        return ships;
    }

    /** Those on a way through the world. */
    public static List<Ship> between(Level level, Vec3 from, Vec3 to) {
        return in(level, new AABB(from, to));
    }

    /** Where in the world a place at a block is, which is on the deck where the block belongs to a ship. */
    public static Vec3 toWorld(Level level, BlockPos pos, Vec3 at) {
        Ship ship = at(level, pos);
        return ship == null ? at : ship.toWorld(at);
    }

    /** Where in the world the middle of a block is. */
    public static Vec3 middle(Level level, BlockPos pos) {
        return toWorld(level, pos, Vec3.atCenterOf(pos));
    }

    /**
     * The first block that a way through the world hits, on a ship or not. Where that is, is given as the level has the
     * block, so on the deck.
     *
     * @param look what it hits between two places
     */
    static BlockHitResult hit(Level level, Vec3 from, Vec3 to, BiFunction<Vec3, Vec3, ClipContext> look) {
        List<Ship> near = between(level, from, to);
        BlockHitResult first = near.isEmpty() ? level.clip(look.apply(from, to)) : through(level, look.apply(from, to));
        for (Ship ship : near) {
            BlockHitResult hit = through(level, look.apply(ship.toDeck(from), ship.toDeck(to)));
            if (hit != null && (first == null || ship.toWorld(hit.getLocation()).distanceToSqr(from)
                < toWorld(level, first.getBlockPos(), first.getLocation()).distanceToSqr(from))) {
                first = hit;
            }
        }
        boolean hits = first != null && first.getType() != HitResult.Type.MISS
            && isOnWay(middle(level, first.getBlockPos()), from, to);
        return hits ? first : BlockHitResult.miss(to, Direction.UP, BlockPos.containing(to));
    }

    /**
     * Where in the world something was hit, or null where that is not on the way at all.
     *
     * @param pos the block that it is at, and where that is, both as the level has them
     */
    static Vec3 met(Level level, BlockPos pos, Vec3 at, Vec3 from, Vec3 to) {
        Vec3 met = toWorld(level, pos, at);
        return isOnWay(met, from, to) ? met : null;
    }

    /**
     * Whether something is where it was hit. What a mod has on ships that are not known here is at its own place,
     * perhaps millions of blocks away, and nothing that reckons with that distance would ever end.
     */
    private static boolean isOnWay(Vec3 hit, Vec3 from, Vec3 to) {
        return hit.closerThan(from, from.distanceTo(to) + BESIDE);
    }

    /** What the game itself does to find the first block that is hit, or null. Mods have it look at ships as well. */
    private static BlockHitResult through(Level level, ClipContext way) {
        return BlockGetter.traverseBlocks(way.getFrom(), way.getTo(), way, (each, pos) -> at(level, each, pos),
            each -> null);
    }

    private static BlockHitResult at(Level level, ClipContext way, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return level.clipWithInteractionOverride(way.getFrom(), way.getTo(), pos,
            way.getBlockShape(state, level, pos), state);
    }
}
