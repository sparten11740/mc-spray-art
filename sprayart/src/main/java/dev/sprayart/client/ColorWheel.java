package dev.sprayart.client;

import dev.sprayart.mc.ToolWidth;
import dev.sprayart.paint.Dial;
import dev.sprayart.paint.PaintColor;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.9 {
/*import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
*///?}
import net.minecraft.network.chat.Component;

/**
 * Open while its key is held: pointing chooses a color, the mouse's wheel a width, and letting go takes them. A tap
 * goes on to the next color.
 */
final class ColorWheel extends Screen {
    /** In the order that the creative inventory has dyes in, as neighbors look alike there. */
    private static final List<PaintColor> COLORS = List.of(PaintColor.WHITE, PaintColor.LIGHT_GRAY, PaintColor.GRAY,
        PaintColor.BLACK, PaintColor.BROWN, PaintColor.RED, PaintColor.ORANGE, PaintColor.YELLOW, PaintColor.LIME,
        PaintColor.GREEN, PaintColor.CYAN, PaintColor.LIGHT_BLUE, PaintColor.BLUE, PaintColor.PURPLE,
        PaintColor.MAGENTA, PaintColor.PINK);
    private static final Dial DIAL = new Dial(COLORS.size());
    /** Lengths in the pixels of the interface. */
    private static final int RADIUS = 62;
    private static final int CHIP = 9;
    private static final int CHOSEN = 12;
    /** Closer to the middle than this, the mouse points at no color. */
    private static final int STILL = 16;
    /** The radius of the dot that shows the width, at the tool's own. */
    private static final int DOT = 10;
    private static final int TEXT_BELOW = 26;
    /** Held shorter than this, in ticks, the key was tapped. */
    private static final int TAP = 6;
    private static final int EDGE = 0xFF000000;
    private static final int CHOSEN_EDGE = 0xFFFFFFFF;
    private static final int OPAQUE = 0xFF000000;
    private final KeyMapping key;
    private final PaintColor current;
    private final Consumer<PaintColor> takeColor;
    private final IntConsumer takeWidth;
    private PaintColor pointed;
    private int step;
    private int ticks;

    /** @param current the color set now, or null for a tool that has none and lets one choose the width alone */
    ColorWheel(KeyMapping key, PaintColor current, int step, Consumer<PaintColor> takeColor, IntConsumer takeWidth) {
        super(Component.translatable(key.getName()));
        this.key = key;
        this.current = current;
        this.step = step;
        this.takeColor = takeColor;
        this.takeWidth = takeWidth;
    }

    /** The color after another one, as a tap chooses it. */
    static PaintColor after(PaintColor color) {
        return COLORS.get((COLORS.indexOf(color) + 1) % COLORS.size());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        ticks++;
    }

    private boolean letGo() {
        onClose();
        if (current == null) {
            return true;
        }
        if (pointed != null) {
            takeColor.accept(pointed);
        } else if (ticks < TAP) {
            takeColor.accept(after(current));
        }
        return true;
    }

    private boolean scrolled(double notches) {
        int now = ToolWidth.within(step + (int) Math.signum(notches));
        if (now != step) {
            step = now;
            takeWidth.accept(step);
        }
        return true;
    }

    private void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        int middleX = width / 2;
        int middleY = height / 2;
        if (current == null) {
            dot(graphics, middleX, middleY, ToolWidth.scale(DOT, step), CHOSEN_EDGE);
            return;
        }
        boolean points = Math.hypot(mouseX - middleX, mouseY - middleY) >= STILL;
        pointed = points ? COLORS.get(DIAL.at(mouseX - middleX, mouseY - middleY)) : null;
        PaintColor shown = pointed == null ? current : pointed;
        for (int index = 0; index < COLORS.size(); index++) {
            PaintColor color = COLORS.get(index);
            int x = middleX + (int) Math.round(RADIUS * DIAL.right(index));
            int y = middleY + (int) Math.round(RADIUS * DIAL.below(index));
            int half = color == shown ? CHOSEN : CHIP;
            square(graphics, x, y, half, color == shown ? CHOSEN_EDGE : EDGE);
            square(graphics, x, y, half - 1, OPAQUE | color.rgb());
        }
        dot(graphics, middleX, middleY, ToolWidth.scale(DOT, step), OPAQUE | shown.rgb());
        graphics.drawCenteredString(font, Component.translatable("color.minecraft." + shown.id()), middleX,
            middleY + TEXT_BELOW, CHOSEN_EDGE);
    }

    private static void square(GuiGraphics graphics, int x, int y, int half, int argb) {
        graphics.fill(x - half, y - half, x + half, y + half, argb);
    }

    private static void dot(GuiGraphics graphics, int x, int y, int radius, int argb) {
        for (int row = -radius; row < radius; row++) {
            int half = (int) Math.round(Math.sqrt(radius * radius - (row + 0.5) * (row + 0.5)));
            graphics.fill(x - half, y + row, x + half, y + row + 1, argb);
        }
    }

    //? if >=26.4 {
    /*@Override
    public void extractRenderState(GuiGraphics graphics) {
        draw(graphics, graphics.mouseX(), graphics.mouseY());
    }

    // The world stays in plain view behind it.
    @Override
    public void extractBackground(GuiGraphics graphics) {
    }
    *///?} else if >=26.1 {
    /*@Override
    public void extractRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        draw(graphics, mouseX, mouseY);
    }

    // The world stays in plain view behind it.
    @Override
    public void extractBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }
    *///?} else {
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        draw(graphics, mouseX, mouseY);
    }
    //?}

    //? if >=1.21 && <26.1 {
    /** The world stays in plain view behind it. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }
    //?}

    //? if >=1.21.9 {
    /*@Override
    public boolean keyReleased(KeyEvent event) {
        return key.matches(event) ? letGo() : super.keyReleased(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return key.matchesMouse(event) ? letGo() : super.mouseReleased(event);
    }
    *///?} else {
    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        return key.matches(keyCode, scanCode) ? letGo() : super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return key.matchesMouse(button) ? letGo() : super.mouseReleased(mouseX, mouseY, button);
    }
    //?}

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double across, double notches) {
        return scrolled(notches);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double notches) {
        return scrolled(notches);
    }
    *///?}
}
