package dev.sprayart.mixin.sable;

import dev.sprayart.compat.sable.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Asks Sable where it moves blocks to. */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.SubLevelAssemblyHelper$AssemblyTransform", remap = false)
abstract class AssemblyTransformMixin implements Move {
    @Shadow(remap = false)
    public abstract BlockPos apply(BlockPos from);

    @Shadow(remap = false)
    public abstract ServerLevel getLevel();

    @Override
    public BlockPos sprayart$to(BlockPos from) {
        return apply(from);
    }

    @Override
    public ServerLevel sprayart$level() {
        return getLevel();
    }
}
