package dev.sprayart.client;

import com.mojang.blaze3d.platform.NativeImage;
//? if <1.21.4
import com.mojang.blaze3d.systems.RenderSystem;
import dev.sprayart.mc.PaintItem;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.WheelArt;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;
*///?} else if >=1.21.11
/*import net.minecraft.client.renderer.RenderPipelines;*/
import net.minecraft.resources.ResourceLocation;

/**
 * The blots and cans of the wheel. A blot has hundreds of pixels, and the game is slow to draw as many rectangles, so
 * each is one picture on a sheet, made when a wheel opens on a can that has changed.
 */
final class WheelTexture {
    /** The radius of a blot, and of the one that is chosen. */
    static final int BLOT = 11;
    static final int CHOSEN = 14;
    /** The pixels across a can, on the screen as in its picture. */
    static final int CAN = 32;
    private static final int ACROSS = 8;
    private static final int SHEET = ACROSS * WheelArt.SIDE;
    /** On the sheet, after the two rows of blots of each kind. */
    private static final int SHINE = 2 * ACROSS * Finish.values().length;
    private static final int SPARKLES = SHINE + 1;
    private static final int WHITE = 0xFFFFFF;
    private static final ResourceLocation ID = PaintAtlas.id("paint_wheel");
    private static final Picture CAN_PICTURE = can("");
    private static final Picture LABEL = can("_label");
    private static AtlasTexture sheet;
    /** What the sheet shows, or null before the first. */
    private static Shown shown;

    private WheelTexture() {
    }

    /** A square part of a square texture. */
    private record Picture(ResourceLocation texture, int textureSide, int left, int top, int side) {
        /** Draws it in a color, which white leaves as it is. */
        void draw(GuiGraphics graphics, int x, int y, int argb) {
            //? if >=26.4 {
            /*graphics.blit(GuiPipeline.TEXTURED, texture, x, y, left, top, side, side, textureSide, textureSide, argb);
            *///?} else if >=1.21.11 {
            /*graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, left, top, side, side, textureSide,
                textureSide, argb);
            *///?} else {
            RenderSystem.enableBlend();
            graphics.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f,
                (argb >>> 24) / 255f);
            graphics.blit(texture, x, y, left, top, side, side, textureSide, textureSide);
            graphics.setColor(1, 1, 1, 1);
            //?}
        }
    }

    private static Picture can(String layer) {
        return new Picture(PaintAtlas.id("textures/item/" + PaintItem.SPRAY_CAN.path() + layer + ".png"), CAN, 0, 0,
            CAN);
    }

    /**
     * What a can holds.
     *
     * @param free whether its paint is never used up
     */
    record Shown(Load load, boolean free) {
        private double share(Paint paint) {
            return free ? 1 : (double) load.left(paint) / Load.MOST;
        }
    }

    /** Has the sheet on the graphics card, with the paints of a can. */
    static void show(Shown can) {
        if (can.equals(shown)) {
            return;
        }
        if (sheet == null) {
            sheet = new AtlasTexture(ID, SHEET);
        }
        shown = can;
        try (NativeImage image = new NativeImage(SHEET, SHEET, true)) {
            for (Finish finish : Finish.values()) {
                putBlots(image, finish);
            }
            put(image, SHINE, WheelArt.canShine());
            put(image, SPARKLES, WheelArt.canSparkles());
            sheet.write(image, 0, 0);
        }
    }

    private static void putBlots(NativeImage image, Finish finish) {
        List<Paint> paints = shown.load.paints(finish);
        for (int index = 0; index < paints.size(); index++) {
            Paint paint = paints.get(index);
            double share = shown.share(paint);
            put(image, blot(finish, index, false), WheelArt.left(paint, BLOT, share, index));
            put(image, blot(finish, index, true), WheelArt.left(paint, CHOSEN, share, index));
        }
    }

    private static int blot(Finish finish, int index, boolean chosen) {
        return (2 * finish.ordinal() + (chosen ? 1 : 0)) * ACROSS + index;
    }

    private static void put(NativeImage image, int place, int[] pixels) {
        int left = place % ACROSS * WheelArt.SIDE;
        int top = place / ACROSS * WheelArt.SIDE;
        for (int at = 0; at < pixels.length; at++) {
            AtlasTexture.set(image, left + at % WheelArt.SIDE, top + at / WheelArt.SIDE, pixels[at]);
        }
    }

    private static void draw(GuiGraphics graphics, int place, int middleX, int middleY, int argb) {
        new Picture(ID, SHEET, place % ACROSS * WheelArt.SIDE, place / ACROSS * WheelArt.SIDE, WheelArt.SIDE)
            .draw(graphics, middleX - WheelArt.SIDE / 2, middleY - WheelArt.SIDE / 2, argb);
    }

    /** One of the eight blots of a kind. */
    static void blot(GuiGraphics graphics, Finish finish, int index, boolean chosen, int middleX, int middleY) {
        draw(graphics, blot(finish, index, chosen), middleX, middleY, 0xFF000000 | WHITE);
    }

    /** @param alpha from 0 to 255 */
    static void can(GuiGraphics graphics, Paint paint, int middleX, int middleY, int alpha) {
        int see = alpha << 24;
        if (paint.finish() == Finish.NEON) {
            draw(graphics, SHINE, middleX, middleY, see | paint.rgb());
        }
        CAN_PICTURE.draw(graphics, middleX - CAN / 2, middleY - CAN / 2, see | WHITE);
        LABEL.draw(graphics, middleX - CAN / 2, middleY - CAN / 2, see | paint.rgb());
        if (paint.finish() == Finish.GLITTER) {
            draw(graphics, SPARKLES, middleX, middleY, see | WHITE);
        }
    }
}
