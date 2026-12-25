package dev.sprayart.client;

import net.minecraft.client.gui.GuiGraphics;

/** A small key with a number on it, drawn below what it chooses. */
final class KeyCap {
    /** From the top of a key to where its edge ends. */
    static final int HEIGHT = 13;
    private static final int WIDTH = 11;
    private static final int FRONT = 2;
    private static final int EDGE = 0xFF0C0D12;
    private static final int DIGIT = 0xFF15161B;
    private static final int DIGIT_WIDTH = 3;
    /** The digits from 1 on, in rows of pixels. */
    private static final String[] DIGITS = {"010110010010111", "110001010100111", "110001010001110"};

    private KeyCap() {
    }

    /** @param index of the digit, from 0 for 1 on */
    static void draw(GuiGraphics graphics, int index, int middleX, int top, boolean lit) {
        int left = middleX - WIDTH / 2;
        int bottom = top + HEIGHT - 1;
        graphics.fill(left - 1, top - 1, left + WIDTH + 1, bottom + 1, EDGE);
        graphics.fill(left, top, left + WIDTH, bottom, lit ? 0xFFA9ADB6 : 0xFF5A5E68);
        graphics.fill(left, top, left + WIDTH, bottom - FRONT, lit ? 0xFFFFFFFF : 0xFF9A9EA8);
        for (int at = 0; at < DIGITS[index].length(); at++) {
            if (DIGITS[index].charAt(at) == '1') {
                int x = left + 4 + at % DIGIT_WIDTH;
                int y = top + 2 + at / DIGIT_WIDTH;
                graphics.fill(x, y, x + 1, y + 1, DIGIT);
            }
        }
    }
}
