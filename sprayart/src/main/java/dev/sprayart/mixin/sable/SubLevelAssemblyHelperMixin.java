package dev.sprayart.mixin.sable;

import dev.sprayart.compat.sable.Move;
import dev.sprayart.server.Graffiti;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hears of all blocks that Sable moves, to have their paint go along: into a ship, out of it or into another. */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.SubLevelAssemblyHelper", remap = false)
abstract class SubLevelAssemblyHelperMixin {
    @Inject(method = "moveBlocks", at = @At("TAIL"), remap = false)
    private static void sprayart$moved(ServerLevel level, @Coerce Object transform, Iterable<BlockPos> blocks,
        CallbackInfo done) {
        if (transform instanceof Move move) {
            Graffiti.moved(level, move.sprayart$level(), blocks, move::sprayart$to);
        }
    }
}
