package dev.sprayart.mixin;

import dev.sprayart.server.Graffiti;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hears of every block that is set, however it is, as no loader tells of them all. */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    //? if >=1.21.5 {
    /*@Inject(method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)"
        + "Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"))
    private void sprayart$replacing(BlockPos pos, BlockState state, int flags,
        CallbackInfoReturnable<BlockState> result) {
        Graffiti.replacing((LevelChunk) (Object) this, pos);
    }
    *///?} else {
    @Inject(method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)"
        + "Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"))
    private void sprayart$replacing(BlockPos pos, BlockState state, boolean moved,
        CallbackInfoReturnable<BlockState> result) {
        Graffiti.replacing((LevelChunk) (Object) this, pos);
    }
    //?}
}
