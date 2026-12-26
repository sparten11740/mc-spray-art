package dev.sprayart.mc.block;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BaseCoralWallFanBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

/** Petals, coral fans and the like. All there is of them faces up or down, so paint on their rims is not seen. */
final class Flat implements BlockKind {
    @Override
    public boolean has(Block block) {
        return block instanceof BaseCoralWallFanBlock || Outline.lies(block);
    }

    @Override
    public BlockHitResult sprayed(BlockHitResult hit, Player player) {
        return hit.withDirection(player.getXRot() < 0 ? Direction.DOWN : Direction.UP);
    }
}
