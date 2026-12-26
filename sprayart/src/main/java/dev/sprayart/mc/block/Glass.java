package dev.sprayart.mc.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.IronBarsBlock;
//? if >=1.21
import net.minecraft.world.level.block.WaterloggedTransparentBlock;
//? if >=26.4 {
/*import net.minecraft.world.level.block.sounds.BlockSoundSets;
import java.util.Optional;
*///?} else
import net.minecraft.world.level.block.SoundType;

/** Glass of any kind, and ice and slime. Paint is on all of it, also where its texture is clear. */
final class Glass implements BlockKind {
    @Override
    public boolean has(Block block) {
        return block instanceof HalfTransparentBlock && !isGrate(block)
            || block instanceof IronBarsBlock && soundsLikeGlass(block);
    }

    /** Grates have holes, and are glass to the game alone. */
    private static boolean isGrate(Block block) {
        //? if >=1.21 {
        return block instanceof WaterloggedTransparentBlock;
        //?} else
        /*return false;*/
    }

    /** Iron bars are the same as panes to the game, but for their sound. */
    private static boolean soundsLikeGlass(Block block) {
        //? if >=26.4 {
        /*return block.defaultBlockState().getSounds().equals(Optional.of(BlockSoundSets.GLASS));
        *///?} else
        return block.defaultBlockState().getSoundType() == SoundType.GLASS;
    }

    @Override
    public boolean isClear() {
        return true;
    }
}
