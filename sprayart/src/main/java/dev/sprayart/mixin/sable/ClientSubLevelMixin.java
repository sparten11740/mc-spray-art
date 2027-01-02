package dev.sprayart.mixin.sable;

import dev.sprayart.compat.sable.Shaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Asks a ship of Sable for its light. */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.ClientSubLevel", remap = false)
abstract class ClientSubLevelMixin implements Shaded {
    @Shadow(remap = false)
    public abstract int scaleLightColor(int light);

    @Override
    public int sprayart$shaded(int light) {
        return scaleLightColor(light);
    }
}
