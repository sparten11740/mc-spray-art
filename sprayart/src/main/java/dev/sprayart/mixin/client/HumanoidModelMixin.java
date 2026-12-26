package dev.sprayart.mixin.client;

import dev.sprayart.client.Grip;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
*///?} else
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Has players point the tool they use. The model of their armor moves as they do. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Shadow
    @Final
    public ModelPart head;
    @Shadow
    @Final
    public ModelPart rightArm;
    @Shadow
    @Final
    public ModelPart leftArm;

    //? if >=1.21.11 {
    /*@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void sprayart$point(HumanoidRenderState state, CallbackInfo info) {
        ClientLevel level = Minecraft.getInstance().level;
        if (state.isUsingItem && level != null && state instanceof AvatarRenderState avatar
            && level.getEntity(avatar.id) instanceof Player player) {
            Grip.point(player, head, rightArm, leftArm);
        }
    }
    *///?} else {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void sprayart$point(LivingEntity entity, float swing, float swings, float age, float yaw, float pitch,
        CallbackInfo info) {
        if (entity instanceof Player player) {
            Grip.point(player, head, rightArm, leftArm);
        }
    }
    //?}
}
