package dev.sprayart.gametest;

import static dev.sprayart.gametest.SprayChecks.require;

import dev.sprayart.mc.Aim;
import dev.sprayart.mc.PaintItem;
import dev.sprayart.mc.ToolWidth;
import dev.sprayart.net.ToolMessage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

/** Paint is on blocks of any shape and on plants, and goes past what hangs before a wall. */
final class ShapeChecks {
    /** How far down one looks for the floor behind a rail, and for the top of a slab, in degrees. */
    private static final float TO_FLOOR = 17;
    private static final float TO_SLAB = 3;
    private final SprayChecks at;
    private final BlockPos wall;

    ShapeChecks(SprayChecks at) {
        this.at = at;
        wall = at.wall;
    }

    void run() {
        // A little higher, as many have an edge in the middle.
        at.player.setPos(at.player.getX(), at.player.getY() + 0.1, at.player.getZ());
        checkShapes();
        checkPassed();
        checkChanges();
        checkPlants();
    }

    private void checkShapes() {
        BlockState snow = Blocks.SNOW.defaultBlockState();
        BlockState lichen = Blocks.GLOW_LICHEN.defaultBlockState();
        for (BlockState shape : List.of(Blocks.GLASS.defaultBlockState(), Blocks.TINTED_GLASS.defaultBlockState(),
            Blocks.GLASS_PANE.defaultBlockState(), Blocks.IRON_BARS.defaultBlockState(), slab(SlabType.TOP),
            Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH),
            Blocks.OAK_FENCE.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState(),
            Blocks.FERN.defaultBlockState(), Blocks.COBWEB.defaultBlockState(),
            lichen.setValue(MultifaceBlock.getFaceProperty(Direction.SOUTH), true),
            snow.setValue(SnowLayerBlock.LAYERS, 7))) {
            at.become(shape);
            require(texels(Direction.NORTH) == 0, "paint goes with the block before " + shape);
            at.spray();
            require(texels(Direction.NORTH) > 0, shape + " takes paint");
        }
        at.become(snow.setValue(SnowLayerBlock.LAYERS, SnowLayerBlock.MAX_HEIGHT));
        require(texels(Direction.NORTH) > 0, "paint stays on snow that grows");
    }

    /** What takes none lets spray by, also onto the floor below it. */
    private void checkPassed() {
        for (Block none : List.of(Blocks.TORCH, Blocks.CHEST, Blocks.RAIL)) {
            at.become(none);
            at.spray();
            require(texels(Direction.NORTH) == 0, none + " takes no paint");
        }
        BlockPos floor = wall.below();
        at.level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        at.become(Blocks.RAIL);
        at.player.setXRot(TO_FLOOR);
        at.spray();
        require(at.texels(floor, Direction.UP) > 0, "the floor below a rail takes paint");
        at.player.setXRot(0);
        at.level.setBlockAndUpdate(floor, Blocks.AIR.defaultBlockState());
    }

    private void checkChanges() {
        at.become(slab(SlabType.TOP));
        at.spray();
        at.become(slab(SlabType.DOUBLE));
        require(texels(Direction.NORTH) > 0, "paint stays on the side of a slab that gets a second one");
        at.become(slab(SlabType.BOTTOM));
        at.player.setXRot(TO_SLAB);
        at.spray();
        require(texels(Direction.UP) > 0, "the top of a slab takes paint");
        at.become(slab(SlabType.DOUBLE));
        require(texels(Direction.UP) == 0, "paint between two slabs does not come out on top");
        at.player.setXRot(0);
        at.become(Blocks.TWISTING_VINES);
        at.spray();
        at.become(Blocks.TWISTING_VINES_PLANT);
        require(texels(Direction.NORTH) > 0, "paint stays on a vine that grows");
    }

    /** A plant has the paint on its side toward the player, also from above, and is cleaned from all around. */
    private void checkPlants() {
        ItemStack can = at.player.getMainHandItem();
        for (PaintItem cleaner : new PaintItem[] {PaintItem.ERASER, PaintItem.PRESSURE_WASHER}) {
            at.become(Blocks.AIR);
            at.become(Blocks.FERN);
            at.heard(ToolMessage.Kind.WIDTH, 0);
            stand(false);
            at.spray();
            require(texels(Direction.NORTH) > 0, "a fern takes paint");
            at.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(cleaner.item()));
            at.heard(ToolMessage.Kind.WIDTH, ToolWidth.STEPS - 1);
            stand(true);
            at.spray();
            require(texels(Direction.NORTH) == 0, cleaner + " cleans a fern from another side");
            at.player.setItemInHand(InteractionHand.MAIN_HAND, can);
        }
    }

    /** Has the player look at the middle of a plant, wherever in its block it grows, from the east or the north. */
    private void stand(boolean east) {
        Vec3 plant = Vec3.atCenterOf(wall).add(Aim.offset(at.level.getBlockState(wall), at.level, wall));
        at.player.setPos(plant.x + (east ? 2 : 0), at.player.getY(), plant.z - (east ? 0 : 2));
        at.player.setYRot(east ? 90 : 0);
    }

    private static BlockState slab(SlabType type) {
        return Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    private int texels(Direction side) {
        return at.texels(wall, side);
    }
}
