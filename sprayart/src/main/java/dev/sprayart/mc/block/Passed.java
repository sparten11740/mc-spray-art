package dev.sprayart.mc.block;

import java.util.List;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
//? if >=26.3 {
/*import net.minecraft.world.level.block.RedstoneWireBlock;
*///?} else
import net.minecraft.world.level.block.RedStoneWireBlock;
//? if >=1.21 {
import net.minecraft.world.level.block.BaseTorchBlock;
//?} else
/*import net.minecraft.world.level.block.TorchBlock;*/

/** What spray goes past, onto the wall behind it: air, water, small things that one does not bump into, and fire. */
final class Passed implements BlockKind {
    private static final List<Class<? extends Block>> ALL = List.of(AbstractBannerBlock.class, AirBlock.class,
        BaseFireBlock.class, BasePressurePlateBlock.class, BaseRailBlock.class, ButtonBlock.class, EndPortalBlock.class,
        LeverBlock.class, LiquidBlock.class,
        NetherPortalBlock.class, SignBlock.class, TripWireBlock.class, TripWireHookBlock.class,
        //? if >=26.3 {
        /*RedstoneWireBlock.class,
        *///?} else
        RedStoneWireBlock.class,
        //? if >=1.21 {
        BaseTorchBlock.class
        //?} else
        /*TorchBlock.class*/
    );

    @Override
    public boolean has(Block block) {
        return ALL.stream().anyMatch(kind -> kind.isInstance(block));
    }

    @Override
    public boolean holdsPaint() {
        return false;
    }
}
