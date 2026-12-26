package dev.sprayart.mixin.client;

import dev.sprayart.client.StainLayer;
//? if >=1.21.11 {
/*import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
*///?} else {
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
//?}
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
}
