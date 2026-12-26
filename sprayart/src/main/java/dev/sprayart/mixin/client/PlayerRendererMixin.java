package dev.sprayart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sprayart.client.StainLayer;
//? if >=1.21.11 {
/*import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Avatar;
*///?} else {
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
//?}
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=1.21.11 {
/*/^* Has players drawn with the paint that is on them. ^/
@Mixin(AvatarRenderer.class)
abstract class PlayerRendererMixin<A extends Avatar & ClientAvatarEntity>
    extends LivingEntityRenderer<A, AvatarRenderState, PlayerModel> {
    private PlayerRendererMixin(EntityRendererProvider.Context context, PlayerModel model, float shadow) {
        super(context, model, shadow);
    }
*///?} else {
/** Has players drawn with the paint that is on them. */
@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin
    extends LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private PlayerRendererMixin(EntityRendererProvider.Context context, PlayerModel<AbstractClientPlayer> model,
        float shadow) {
        super(context, model, shadow);
    }
//?}

    @Inject(method = "<init>", at = @At("TAIL"))
    private void sprayart$addStain(CallbackInfo info) {
        addLayer(new StainLayer(this));
    }

    //? if >=1.21.11 {
    /*@Inject(method = "renderHand", at = @At("TAIL"))
    private void sprayart$paintArm(PoseStack pose, SubmitNodeCollector out, int light, ResourceLocation skin,
        ModelPart arm, boolean sleeve, CallbackInfo info) {
        StainLayer.drawArm(pose, out, light, arm);
    }
    *///?} else {
    @Inject(method = "renderHand", at = @At("TAIL"))
    private void sprayart$paintArm(PoseStack pose, MultiBufferSource out, int light, AbstractClientPlayer player,
        ModelPart arm, ModelPart sleeve, CallbackInfo info) {
        StainLayer.drawArm(pose, out, light, player.getUUID(), arm, sleeve);
    }
    //?}
}
