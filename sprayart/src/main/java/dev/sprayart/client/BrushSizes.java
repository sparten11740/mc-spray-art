package dev.sprayart.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sprayart.mc.ToolWidth;
import java.util.stream.IntStream;
import net.minecraft.client.gui.GuiGraphics;

/** The sizes a tool sprays in, as dots below each other with the chosen one lit, beside the key that goes on. */
final class BrushSizes {
    /** The key's code, which is another since 26.3, and what its cap shows. */
    static final int KEY = InputConstants.KEY_C;
    private static final char CAP = 'C';
    /** Each dot's radius, and how far its middle is below that of all. */
    private static final int[] RADII = {2, 4, 7};
    private static final int[] MIDDLES = {-18, -5, 13};
    /** How far the dots reach up and down from the middle of all. */
    static final int HALF = 20;
    /** How far beside a dot a click still counts. */
    private static final int NEAR = 3;
    private static final int LIT = 0xFFFFFFFF;
    private static final int UNLIT = 0xFF6A6E78;

    private BrushSizes() {
    }

    /** @param keyX the middle of the key's cap */
    static void draw(GuiGraphics graphics, int middleX, int middleY, int keyX, int chosen) {
        Batch.draw(graphics, () -> dots(graphics, middleX, middleY, chosen));
        KeyCap.draw(graphics, CAP, keyX, middleY, true);
    }

    private static void dots(GuiGraphics graphics, int middleX, int middleY, int chosen) {
        for (int step = 0; step < ToolWidth.STEPS; step++) {
            dot(graphics, middleX, middleY + MIDDLES[step], RADII[step], step == chosen ? LIT : UNLIT);
        }
    }

    private static void dot(GuiGraphics graphics, int x, int y, int radius, int argb) {
        for (int row = -radius; row <= radius; row++) {
            int half = (int) Math.sqrt((radius + 0.5) * (radius + 0.5) - row * row);
            graphics.fill(x - half, y + row, x + half + 1, y + row + 1, argb);
        }
    }

    /** The size whose dot is at a point, given from the middle of all, or -1. */
    static int at(double right, double below) {
        return IntStream.range(0, ToolWidth.STEPS).filter(step -> Math.abs(right) <= RADII[2] + NEAR
            && Math.abs(below - MIDDLES[step]) <= RADII[step] + NEAR).findFirst().orElse(-1);
    }
}
