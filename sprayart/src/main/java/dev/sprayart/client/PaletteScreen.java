package dev.sprayart.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Paint;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Chooses the eight paints of each kind that a can's wheel has, in Creative: a click on a place of the wheel on the
 * left, and one on the paint for it on the right. A paint that has a place already swaps with the one there.
 */
final class PaletteScreen extends WorldScreen {
    /** The key that opens it from the wheel, and what its cap shows. */
    static final int KEY = InputConstants.KEY_E;
    static final char CAP = 'E';
    /** Half of what the sign for it is across. */
    static final int ICON = 8;
    /** The paints are in squares, so many in a row. */
    private static final int IN_A_ROW = 4;
    private static final int SQUARE = 16;
    private static final int APART = 24;
    /** The edge around each of them. */
    private static final int EDGE = 2;
    private static final int PAINTS_WIDE = 3 * APART + SQUARE + 2 * EDGE;
    private static final int TITLE = 14;
    private static final int ABOUT = 28;
    private static final int DONE_WIDE = 120;
    private static final int DONE_HIGH = 20;
    private static final int DONE_ABOVE = 28;
    private static final int DARK = 0xB00B0B0F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFB4B8C0;
    private static final int OPAQUE = 0xFF000000;
    private final Placing placing;
    /** Of which the next paint goes to the one that is chosen. */
    private final Places places;
    private boolean held;
    /** Where the first paint is across. */
    private int first;

    /** Has a paint take a place on the can's wheel. */
    interface Placing {
        void place(int place, Paint paint);
    }

    /** @param held whether the key that closes it may still be down from opening it */
    PaletteScreen(KeyMapping key, ItemStack can, Finish kind, boolean held, Placing placing) {
        super(Component.translatable("screen.sprayart.palette"), key);
        this.placing = placing;
        this.held = held;
        places = new Places(CanLoad.of(can), kind, CanPaint.of(can), true);
    }

    /** Four small squares in the colors of the wheel's first paints. */
    static void icon(GuiGraphics graphics, List<Paint> paints, int middleX, int middleY) {
        Batch.draw(graphics, () -> squares(graphics, paints, middleX, middleY));
    }

    private static void squares(GuiGraphics graphics, List<Paint> paints, int middleX, int middleY) {
        for (int index = 0; index < 4; index++) {
            int left = middleX + (index % 2 == 0 ? -ICON + 1 : 1);
            int top = middleY + (index < 2 ? -ICON + 1 : 1);
            graphics.fill(left - 1, top - 1, left + ICON - 1, top + ICON - 1, OPAQUE);
            graphics.fill(left, top, left + ICON - 2, top + ICON - 2, OPAQUE | paints.get(index * 2 + 1).rgb());
        }
    }

    @Override
    protected void init() {
        first = places.spread(width, height, PAINTS_WIDE) + EDGE;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds((width - DONE_WIDE) / 2, height - DONE_ABOVE, DONE_WIDE, DONE_HIGH).build());
    }

    /** All paints of the kind that is shown. */
    private List<Paint> paints() {
        return IntStream.range(0, Paint.COUNT).filter(Paint::exists).mapToObj(Paint::of)
            .filter(paint -> paint.finish() == places.kind()).toList();
    }

    private int squareX(int index) {
        return first + index % IN_A_ROW * APART;
    }

    private int squareY(int index) {
        return height / 2 - 2 * APART + (APART - SQUARE) / 2 + index / IN_A_ROW * APART;
    }

    /** The paint whose square is at a point, or null. */
    private Paint paintAt(double x, double y) {
        List<Paint> paints = paints();
        return IntStream.range(0, paints.size()).filter(index -> isIn(x - squareX(index), y - squareY(index)))
            .mapToObj(paints::get).findFirst().orElse(null);
    }

    private static boolean isIn(double right, double below) {
        return Math.min(right, below) >= 0 && Math.max(right, below) < SQUARE;
    }

    @Override
    void released(int keyCode) {
        held &= keyCode != KEY;
    }

    @Override
    boolean pressed(int keyCode) {
        if (keyCode == KEY) {
            // A key that is held is pressed again and again.
            if (!held) {
                onClose();
            }
            return true;
        }
        return places.pressed(keyCode);
    }

    @Override
    boolean clicked(double x, double y) {
        Paint paint = paintAt(x, y);
        if (paint != null) {
            places.take(places.load().placed(places.place(), paint), true);
            placing.place(places.place(), paint);
            return true;
        }
        return places.clicked(x, y);
    }

    @Override
    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(0, 0, width, height, DARK);
        graphics.drawCenteredString(font, title, width / 2, TITLE, WHITE);
        graphics.drawCenteredString(font, Component.translatable("screen.sprayart.palette.about"), width / 2, ABOUT,
            GRAY);
        Paint pointed = paintAt(mouseX, mouseY);
        places.draw(graphics, font, pointed != null ? pointed : places.paint());
        List<Paint> wheel = places.paints();
        List<Paint> paints = paints();
        for (int index = 0; index < paints.size(); index++) {
            Paint paint = paints.get(index);
            int edge = paint.equals(places.paint()) ? WHITE : wheel.contains(paint) ? GRAY : OPAQUE;
            square(graphics, paint, squareX(index), squareY(index), edge);
        }
    }

    /** @param edge the color around it, which tells whether the wheel has it */
    private static void square(GuiGraphics graphics, Paint paint, int left, int top, int edge) {
        graphics.fill(left - EDGE, top - EDGE, left + SQUARE + EDGE, top + SQUARE + EDGE, edge);
        graphics.fill(left, top, left + SQUARE, top + SQUARE, OPAQUE | paint.rgb());
        if (paint.finish() == Finish.GLITTER) {
            WheelTexture.specks(graphics, left, top, SQUARE);
        }
    }
}
