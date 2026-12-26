package dev.sprayart.mc.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.VineBlock;

/** What may lie on several sides of its block at once. It is flat on each, however large its outline is. */
final class Vines implements BlockKind {
    @Override
    public boolean has(Block block) {
        return block instanceof VineBlock || block instanceof MultifaceBlock;
    }
}
