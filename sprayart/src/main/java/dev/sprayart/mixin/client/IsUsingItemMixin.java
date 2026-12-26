package dev.sprayart.mixin.client;

//? if >=1.21.4 {
/*import dev.sprayart.client.Grip;
import dev.sprayart.mc.SprayTool;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.IsUsingItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/^* Has a tool of this mod look in use without a break. ^/
@Mixin(IsUsingItem.class)
abstract class IsUsingItemMixin {
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void sprayart$isInUse(ItemStack stack, ClientLevel level, LivingEntity user, int seed,
        ItemDisplayContext shown, CallbackInfoReturnable<Boolean> info) {
        if (stack.getItem() instanceof SprayTool) {
            info.setReturnValue(Grip.isInUse(user, stack));
        }
    }
}
*///?}
