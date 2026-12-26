package dev.sprayart.client;

import net.minecraft.client.gui.GuiGraphics;

/** Draws many small rectangles at once. The old versions else send each to the graphics card by itself. */
final class Batch {
    private Batch() {
    }

    /** @param fills only fills rectangles, as pictures need settings of their own */
    static void draw(GuiGraphics graphics, Runnable fills) {
        //? if <1.21.11 {
        graphics.drawManaged(fills);
        //?} else
        /*fills.run();*/
    }
}
