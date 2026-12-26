package dev.sprayart.mc.block;

import java.util.List;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ConduitBlock;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
//? if <26.2
import net.minecraft.world.level.block.BedBlock;
//? if >=1.21.11
/*import net.minecraft.world.level.block.CopperGolemStatueBlock;*/

/** Chests and the like, which the game draws as it does creatures, so that there is no model to paint on. */
final class DrawnApart implements BlockKind {
    private static final List<Class<? extends Block>> ALL = List.of(AbstractChestBlock.class, AbstractSkullBlock.class,
        //? if <26.2
        BedBlock.class,
        //? if >=1.21.11
        /*CopperGolemStatueBlock.class,*/
        ConduitBlock.class, DecoratedPotBlock.class, ShulkerBoxBlock.class);

    @Override
    public boolean has(Block block) {
        return ALL.stream().anyMatch(kind -> kind.isInstance(block));
    }

    @Override
    public boolean holdsPaint() {
        return false;
    }
}
