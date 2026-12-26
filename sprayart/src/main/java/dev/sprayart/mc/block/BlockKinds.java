package dev.sprayart.mc.block;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Tells which kind a block is of. A kind more takes a class and its place in this list. */
public final class BlockKinds {
    /** The first that has a block counts, and the last has them all. */
    private static final List<BlockKind> ALL = List.of(new Passed(), new DrawnApart(), new Glass(), new Snow(),
        new Vines(), new GrowingPlants(), new SmallPlants(), new Copper(), new Flat(), new Upright(),
        block -> true);
    private static final List<Covering> COVERINGS = List.of(new Slabs());
    private static final Map<Block, BlockKind> KNOWN = new ConcurrentHashMap<>();

    private BlockKinds() {
    }

    public static BlockKind of(Block block) {
        return KNOWN.computeIfAbsent(block, asked -> ALL.stream().filter(kind -> kind.has(asked)).findFirst()
            .orElseThrow());
    }

    /** Whether the paint on a side of a block stays as another takes its place. */
    public static boolean keeps(BlockState before, BlockState after, Direction side) {
        return of(before.getBlock()).keeps(before, after, side)
            && COVERINGS.stream().noneMatch(covering -> covering.covers(before, after, side));
    }
}
