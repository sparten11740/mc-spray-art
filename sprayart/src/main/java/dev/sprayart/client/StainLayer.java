package dev.sprayart.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Stain;
//? if >=1.21.11 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
*///?} else {
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
//?}
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

//? if >=1.21.11 {
/*/^* Paint on a player's model, over the skin and below the armor. ^/
public final class StainLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /^* After the skin, which is at 0. ^/
    private static final int ORDER = 1;

    public StainLayer(RenderLayerParent<AvatarRenderState, PlayerModel> player) {
        super(player);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yaw,
        float pitch) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity player = level == null ? null : level.getEntity(state.id);
        Stain stain = player == null || state.isInvisible ? null : StainedPlayers.on(player.getUUID());
        if (stain != null) {
            renderColoredCutoutModel(getParentModel(), StainLook.skin(stain), pose, out, light(stain, light), state,
                OPAQUE | stain.paint().rgb(), ORDER);
        }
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
        Stain stain = player.isInvisible() ? null : StainedPlayers.on(player.getUUID());
        if (stain != null) {
            int rgb = stain.paint().rgb();
            //? if >=1.21 {
            renderColoredCutoutModel(getParentModel(), StainLook.skin(stain), pose, out, light(stain, light), player,
                OPAQUE | rgb);
            //?} else {
            /*renderColoredCutoutModel(getParentModel(), StainLook.skin(stain), pose, out, light(stain, light), player,
                (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
            *///?}
        }
    }
//?}

    private static final int OPAQUE = 0xFF000000;
    /** The most light there is. */
    private static final int BRIGHT = 0xF000F0;

    /** Neon glows on a player too. */
    private static int light(Stain stain, int light) {
        return stain.paint().finish() == Finish.NEON ? BRIGHT : light;
    }
}
