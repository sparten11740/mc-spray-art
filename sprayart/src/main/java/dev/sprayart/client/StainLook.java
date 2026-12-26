package dev.sprayart.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sprayart.paint.Stain;
import dev.sprayart.paint.StainArt;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/** The pictures of paint on players, and the edge of the view of one who was sprayed. */
public final class StainLook {
    private static final ResourceLocation VIEW = PaintAtlas.id("stain/view");
    private static final List<ResourceLocation> SKINS = steps("stain/skin");
    private static final List<ResourceLocation> HANDS = steps("stain/hands");
    /** How much one sees of the paint at the edge, up to 255. */
    private static final int SEEN = 165;
    private static boolean ready;

    private StainLook() {
    }

    private static List<ResourceLocation> steps(String name) {
        return IntStream.range(0, StainArt.STEPS).mapToObj(step -> PaintAtlas.id(name + step)).toList();
    }

    /** Has the pictures on the graphics card before a frame needs one, as they take a few milliseconds. */
    static void ready() {
        if (!ready) {
            ready = true;
            for (int step = 0; step < StainArt.STEPS; step++) {
                put(SKINS.get(step), StainArt.SKIN, StainArt.skin(step));
                put(HANDS.get(step), StainArt.SKIN, StainArt.hands(step));
            }
            put(VIEW, StainArt.VIEW, StainArt.view());
        }
    }

    private static void put(ResourceLocation id, int side, int[] pixels) {
        try (NativeImage image = new NativeImage(side, side, true)) {
            for (int at = 0; at < pixels.length; at++) {
                AtlasTexture.set(image, at % side, at / side, pixels[at]);
            }
            new AtlasTexture(id, side).write(image, 0, 0);
        }
    }

    /** What is laid over a player's skin. */
    static ResourceLocation skin(Stain stain) {
        return SKINS.get(StainArt.step(stain));
    }

    static ResourceLocation hands(int step) {
        return HANDS.get(step);
    }

    /** Draws the edge below everything else on the screen. The middle stays clear. */
    public static void drawView(GuiGraphics graphics) {
        LocalPlayer player = Minecraft.getInstance().player;
        Stain stain = player == null ? null : StainedPlayers.on(player.getUUID());
        if (stain != null && stain.edge() > 0) {
            int argb = (int) (SEEN * Math.sqrt(stain.edgeShare())) << 24 | stain.paint().rgb();
            new Picture(VIEW, StainArt.VIEW, 0, 0, StainArt.VIEW)
                .draw(graphics, 0, 0, graphics.guiWidth(), graphics.guiHeight(), argb);
        }
    }
}
