package dev.sprayart.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sprayart.mc.ToolWidth;
import java.util.stream.IntStream;
import net.minecraft.client.gui.GuiGraphics;

/** The sizes a tool sprays in, as a row of dots with the chosen one lit, above the key that goes to the next. */
final class BrushSizes {
    /** The key's code, which is another since 26.3, and what its cap shows. */
    static final int KEY = InputConstants.KEY_C;
    private static final char CAP = 'C';
    /** Each dot's radius, and where its middle is from that of the row. */
    private static final int[] RADII = {2, 4, 7};
    private static final int[] MIDDLES = {-18, -5, 13};
    /** How far beside a dot a click still counts. */
    private static final int NEAR = 3;
    private static final int LIT = 0xFFFFFFFF;
    private static final int UNLIT = 0xFF6A6E78;

    private BrushSizes() {
    }

    /** @param keyTop the top of the key's cap */
    static void draw(GuiGraphics graphics, int middleX, int middleY, int keyTop, int chosen) {
        for (int step = 0; step < ToolWidth.STEPS; step++) {
            dot(graphics, middleX + MIDDLES[step], middleY, RADII[step], step == chosen ? LIT : UNLIT);
        }
        KeyCap.draw(graphics, CAP, middleX, keyTop, true);
    }

    private static void dot(GuiGraphics graphics, int x, int y, int radius, int argb) {
        for (int row = -radius; row <= radius; row++) {
            int half = (int) Math.sqrt((radius + 0.5) * (radius + 0.5) - row * row);
            graphics.fill(x - half, y + row, x + half + 1, y + row + 1, argb);
        }
    }

    /** The size whose dot is at a point, given from the middle of the row, or -1. */
    static int at(double right, double below) {
        return IntStream.range(0, ToolWidth.STEPS).filter(step -> Math.abs(below) <= RADII[2] + NEAR
            && Math.abs(right - MIDDLES[step]) <= RADII[step] + NEAR).findFirst().orElse(-1);
    }
}
