package dev.sprayart.mixin;

import dev.sprayart.mc.Sponge;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Asks before a block is placed, once the block it is used on and the mods that protect land have had their say. */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
        at = @At("HEAD"), cancellable = true)
    private void sprayart$wipe(UseOnContext use, CallbackInfoReturnable<InteractionResult> result) {
        if (Sponge.wipes(use)) {
            result.setReturnValue(InteractionResult.SUCCESS);
        }
    }
}
