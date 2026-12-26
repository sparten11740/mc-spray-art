package dev.sprayart.client;

import com.mojang.blaze3d.vertex.PoseStack;
//? if <1.21.11 {
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.UUID;
//?}
//? if >=1.21.11 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
*///?} else {
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
//?}
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

//? if >=1.21.11 {
/*/^* Paint on a player's model, over the skin and below the armor. ^/
public final class StainLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /^* After the skin, which is at 0. Within one order the game draws the pictures in any. ^/
    private static final int ORDER = 1;

    public StainLayer(RenderLayerParent<AvatarRenderState, PlayerModel> player) {
        super(player);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yaw,
        float pitch) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity player = level == null ? null : level.getEntity(state.id);
        if (player != null && !state.isInvisible) {
            Coat.each(player.getUUID(), (coat, place) -> renderColoredCutoutModel(getParentModel(), coat.picture(),
                pose, out, coat.light(light), state, coat.argb(), ORDER + place));
        }
    }

    /^* Paint on the arm that players see of their own. ^/
    public static void drawArm(PoseStack pose, SubmitNodeCollector out, int light, ModelPart arm) {
        Coat.each(Minecraft.getInstance().player.getUUID(), (coat, place) -> out.order(ORDER + place)
            .submitModelPart(arm, pose, RenderTypes.entityTranslucent(coat.picture()), coat.light(light),
            OverlayTexture.NO_OVERLAY, null, coat.argb()/^? if <26.3 {^/, null/^?}^/));
    }
*///?} else {
/** Paint on a player's model, over the skin and below the armor. */
public final class StainLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public StainLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> player) {
        super(player);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource out, int light, AbstractClientPlayer player, float swing,
        float swings, float partialTick, float age, float yaw, float pitch) {
        if (!player.isInvisible()) {
            Coat.each(player.getUUID(), (coat, place) -> draw(coat, pose, out, light, player));
        }
    }

    private void draw(Coat coat, PoseStack pose, MultiBufferSource out, int light, AbstractClientPlayer player) {
        //? if >=1.21 {
        renderColoredCutoutModel(getParentModel(), coat.picture(), pose, out, coat.light(light), player, coat.argb());
        //?} else {
        /*int rgb = coat.paint().rgb();
        renderColoredCutoutModel(getParentModel(), coat.picture(), pose, out, coat.light(light), player,
            (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
        *///?}
    }

    /** Paint on the arm that players see of their own, and on its sleeve. */
    public static void drawArm(PoseStack pose, MultiBufferSource out, int light, UUID player, ModelPart... parts) {
        Coat.each(player, (coat, place) -> {
            for (ModelPart part : parts) {
                draw(coat, pose, out.getBuffer(RenderType.entityTranslucent(coat.picture())), light, part);
            }
        });
    }

    private static void draw(Coat coat, PoseStack pose, VertexConsumer out, int light, ModelPart part) {
        //? if >=1.21 {
        part.render(pose, out, coat.light(light), OverlayTexture.NO_OVERLAY, coat.argb());
        //?} else {
        /*int rgb = coat.paint().rgb();
        part.render(pose, out, coat.light(light), OverlayTexture.NO_OVERLAY, (rgb >> 16 & 255) / 255f,
            (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1);
        *///?}
    }
//?}
}
