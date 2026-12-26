package dev.sprayart.client;

//? if <1.21.11
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;
*///?} else if >=1.21.11
/*import net.minecraft.client.renderer.RenderPipelines;*/
import net.minecraft.resources.ResourceLocation;

/**
 * A square part of a texture, to be drawn on the screen.
 *
 * @param textureSide of the whole texture, which is square too
 */
record Picture(ResourceLocation texture, int textureSide, int left, int top, int side) {
    /** The picture of one of the game's items. */
    static ResourceLocation item(String name) {
        String path = "textures/item/" + name + ".png";
        //? if <1.21 {
        /*return new ResourceLocation(path);
        *///?} else
        return ResourceLocation.withDefaultNamespace(path);
    }

    /** Draws it as large as it is, in a color, which white leaves as it is. */
    void draw(GuiGraphics graphics, int x, int y, int argb) {
        draw(graphics, x, y, side, side, argb);
    }

    /** Draws it stretched. */
    void draw(GuiGraphics graphics, int x, int y, int width, int height, int argb) {
        //? if >=26.4 {
        /*graphics.blit(GuiPipeline.TEXTURED, texture, x, y, left, top, width, height, side, side, textureSide,
            textureSide, argb);
        *///?} else if >=1.21.11 {
        /*graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, left, top, width, height, side, side, textureSide,
            textureSide, argb);
        *///?} else {
        RenderSystem.enableBlend();
        graphics.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f,
            (argb >>> 24) / 255f);
        graphics.blit(texture, x, y, width, height, left, top, side, side, textureSide, textureSide);
        graphics.setColor(1, 1, 1, 1);
        //?}
    }
}
