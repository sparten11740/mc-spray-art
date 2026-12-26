package dev.sprayart.mc.block;

import java.util.List;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.NetherSproutsBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;

/** Crops and the like. They stand as other plants do, but their outline is too low or thin to tell. */
final class SmallPlants extends Upright {
    private static final List<Class<? extends Block>> ALL = List.of(AttachedStemBlock.class, CropBlock.class,
        MangrovePropaguleBlock.class, NetherSproutsBlock.class, NetherWartBlock.class, StemBlock.class);

    @Override
    public boolean has(Block block) {
        return ALL.stream().anyMatch(kind -> kind.isInstance(block));
    }
}
