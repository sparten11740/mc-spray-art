package dev.sprayart.client;

import dev.sprayart.paint.Shade;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Where a color is mixed: a field with all shades of one hue, a strip of the rainbow beside it, and below them a bar
 * each for red, green and blue. Each is dragged with the mouse, and its wheel moves the one below it by a small step.
 */
final class Mixer {
    /** In the pixels of the interface, from the upper left corner of the field. */
    private static final int FIELD_WIDE = 80;
    private static final int FIELD_HIGH = 64;
    private static final int STRIP = 88;
    private static final int STRIP_WIDE = 12;
    private static final int BARS = 76;
    private static final int BARS_APART = 14;
    private static final int BAR = 10;
    private static final int BAR_WIDE = 64;
    private static final int BAR_HIGH = 8;
    private static final int NUMBER = 88;
    /** What all of it takes. */
    static final int WIDE = STRIP + STRIP_WIDE;
    static final int HIGH = BARS + 2 * BARS_APART + BAR_HIGH;
    private static final int LETTER = 3;
    private static final int STEP = 2;
    private static final int MOST = 0xFF;
    private static final int OPAQUE = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;
    private Shade shade;
    private int rgb;
    /** What the mouse drags, or null. */
    private Part held;
    private Part pointed;

    /** What can be dragged. The bars are last, in the order of their colors. */
    private enum Part {
        FIELD, STRIP, RED, GREEN, BLUE;

        /** Where in a color the part of this bar is. */
        private int shift() {
            return 8 * (BLUE.ordinal() - ordinal());
        }

        private int top() {
            return BARS + (ordinal() - RED.ordinal()) * BARS_APART;
        }

        private boolean isAt(double x, double y) {
            return switch (this) {
                case FIELD -> isIn(x, y, FIELD_WIDE, FIELD_HIGH);
                case STRIP -> isIn(x - Mixer.STRIP, y, STRIP_WIDE, FIELD_HIGH);
                default -> isIn(x - BAR, y - top(), BAR_WIDE, BAR_HIGH);
            };
        }

        private static boolean isIn(double x, double y, int wide, int high) {
            return x >= 0 && y >= 0 && x < wide && y < high;
        }
    }

    Mixer(int rgb) {
        shade = Shade.of(rgb, new Shade(0, 1, 1));
        this.rgb = rgb;
    }

    int rgb() {
        return rgb;
    }

    /** Has it show a color that was written or chosen elsewhere. */
    void set(int color) {
        rgb = color;
        shade = Shade.of(color, shade);
    }

    private void set(Shade mixed) {
        shade = mixed;
        rgb = mixed.rgb();
    }

    /** Whether the mouse has hold of something there. */
    boolean clicked(double x, double y) {
        held = at(x, y);
        dragged(x, y);
        return held != null;
    }

    private static Part at(double x, double y) {
        for (Part part : Part.values()) {
            if (part.isAt(x, y)) {
                return part;
            }
        }
        return null;
    }

    void dropped() {
        held = null;
    }

    /** The mouse is at a point, with its button down where anything is held. */
    void dragged(double x, double y) {
        pointed = held == null ? at(x, y) : held;
        if (held == null) {
            return;
        }
        double down = y / (FIELD_HIGH - 1);
        switch (held) {
            case FIELD -> set(new Shade(shade.hue(), x / (FIELD_WIDE - 1), 1 - down));
            case STRIP -> set(new Shade(down, shade.strength(), shade.light()));
            default -> set(held, (int) Math.round(MOST * (x - BAR) / (BAR_WIDE - 1)));
        }
    }

    private void set(Part bar, int value) {
        int within = Math.max(0, Math.min(MOST, value));
        set(rgb & ~(MOST << bar.shift()) | within << bar.shift());
    }

    /** Whether there is a bar below the mouse, which moves by one for each notch. */
    boolean scrolled(double notches) {
        if (pointed == null || pointed.ordinal() < Part.RED.ordinal()) {
            return false;
        }
        set(pointed, (rgb >> pointed.shift() & MOST) + (int) Math.signum(notches));
        return true;
    }

    void draw(GuiGraphics graphics, Font font, int left, int top) {
        Batch.draw(graphics, () -> fills(graphics, left, top));
        for (Part bar : new Part[] {Part.RED, Part.GREEN, Part.BLUE}) {
            int y = top + bar.top();
            graphics.drawCenteredString(font, bar.name().substring(0, 1), left + LETTER, y, WHITE);
            graphics.drawCenteredString(font, String.valueOf(rgb >> bar.shift() & MOST), left + NUMBER, y, WHITE);
        }
    }

    private void fills(GuiGraphics graphics, int left, int top) {
        frame(graphics, left, top, FIELD_WIDE, FIELD_HIGH);
        for (int x = 0; x < FIELD_WIDE; x += STEP) {
            int bright = new Shade(shade.hue(), (double) x / (FIELD_WIDE - STEP), 1).rgb();
            graphics.fillGradient(left + x, top, left + x + STEP, top + FIELD_HIGH, OPAQUE | bright, OPAQUE);
        }
        frame(graphics, left + STRIP, top, STRIP_WIDE, FIELD_HIGH);
        for (int sixth = 0; sixth < Shade.SIXTHS; sixth++) {
            graphics.fillGradient(left + STRIP, top + FIELD_HIGH * sixth / Shade.SIXTHS, left + STRIP + STRIP_WIDE,
                top + FIELD_HIGH * (sixth + 1) / Shade.SIXTHS, OPAQUE | hue(sixth), OPAQUE | hue(sixth + 1));
        }
        for (Part bar : new Part[] {Part.RED, Part.GREEN, Part.BLUE}) {
            bar(graphics, bar, left + BAR, top + bar.top());
        }
        int hue = top + (int) Math.round(shade.hue() * (FIELD_HIGH - 1));
        ring(graphics, left + STRIP - 1, hue - 1, STRIP_WIDE + 2, 3);
        ring(graphics, left + (int) Math.round(shade.strength() * (FIELD_WIDE - 1)) - 2,
            top + (int) Math.round((1 - shade.light()) * (FIELD_HIGH - 1)) - 2, 5, 5);
    }

    private static int hue(int sixth) {
        return new Shade((double) sixth / Shade.SIXTHS, 1, 1).rgb();
    }

    /** What each place on a bar would make of the color. */
    private void bar(GuiGraphics graphics, Part bar, int left, int top) {
        frame(graphics, left, top, BAR_WIDE, BAR_HIGH);
        int others = OPAQUE | rgb & ~(MOST << bar.shift());
        for (int x = 0; x < BAR_WIDE; x += STEP) {
            int part = MOST * x / (BAR_WIDE - STEP);
            graphics.fill(left + x, top, left + x + STEP, top + BAR_HIGH, others | part << bar.shift());
        }
        int value = rgb >> bar.shift() & MOST;
        ring(graphics, left + value * (BAR_WIDE - 1) / MOST - 1, top - 1, 3, BAR_HIGH + 2);
    }

    private static void frame(GuiGraphics graphics, int left, int top, int wide, int high) {
        graphics.fill(left - 1, top - 1, left + wide + 1, top + high + 1, OPAQUE);
    }

    /** A white ring with a black one around it, to be seen on any color. */
    private static void ring(GuiGraphics graphics, int left, int top, int wide, int high) {
        edge(graphics, left - 1, top - 1, wide + 2, high + 2, OPAQUE);
        edge(graphics, left, top, wide, high, WHITE);
    }

    private static void edge(GuiGraphics graphics, int left, int top, int wide, int high, int argb) {
        graphics.fill(left, top, left + wide, top + 1, argb);
        graphics.fill(left, top + high - 1, left + wide, top + high, argb);
        graphics.fill(left, top + 1, left + 1, top + high - 1, argb);
        graphics.fill(left + wide - 1, top + 1, left + wide, top + high - 1, argb);
    }
}
