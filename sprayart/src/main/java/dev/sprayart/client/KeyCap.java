package dev.sprayart.client;

import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;

/** A small key with its sign on it, drawn beside what it chooses. */
final class KeyCap {
    /** From the top of a key to where its edge ends. */
    private static final int HEIGHT = 13;
    static final int WIDTH = 11;
    private static final int FRONT = 2;
    private static final int EDGE = 0xFF0C0D12;
    private static final int SIGN = 0xFF15161B;
    private static final int SIGN_WIDTH = 3;
    /** Each in rows of pixels. */
    private static final Map<Character, String> SIGNS = Map.of('1', "010110010010111", '2', "110001010100111",
        '3', "110001010001110", 'C', "011100100100011", 'E', "111100110100111");

    private KeyCap() {
    }

    static void draw(GuiGraphics graphics, char key, int middleX, int middleY, boolean lit) {
        Batch.draw(graphics, () -> fill(graphics, key, middleX, middleY, lit));
    }

    private static void fill(GuiGraphics graphics, char key, int middleX, int middleY, boolean lit) {
        int left = middleX - WIDTH / 2;
        int top = middleY - HEIGHT / 2;
        int bottom = top + HEIGHT - 1;
        graphics.fill(left - 1, top - 1, left + WIDTH + 1, bottom + 1, EDGE);
        graphics.fill(left, top, left + WIDTH, bottom, lit ? 0xFFA9ADB6 : 0xFF5A5E68);
        graphics.fill(left, top, left + WIDTH, bottom - FRONT, lit ? 0xFFFFFFFF : 0xFF9A9EA8);
        String sign = SIGNS.get(key);
        for (int at = 0; at < sign.length(); at++) {
            if (sign.charAt(at) == '1') {
                int x = left + 4 + at % SIGN_WIDTH;
                int y = top + 2 + at / SIGN_WIDTH;
                graphics.fill(x, y, x + 1, y + 1, SIGN);
            }
        }
    }
}
