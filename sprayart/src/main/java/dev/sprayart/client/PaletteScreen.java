package dev.sprayart.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.paint.Dial;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Palette;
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
    private static final Dial DIAL = new Dial(Palette.SIZE);
    /** From the middle of the screen, which has 320 pixels of the interface across at least. */
    private static final int WHEEL = -86;
    private static final int RADIUS = 52;
    private static final int PAINTS = 4;
    private static final int CANS = 122;
    private static final int KEYS = 148;
    private static final int CANS_APART = 34;
    /** The paints are in squares, so many in a row. */
    private static final int IN_A_ROW = 4;
    private static final int SQUARE = 16;
    private static final int APART = 24;
    private static final int TITLE = 14;
    private static final int ABOUT = 28;
    private static final int NAME_BELOW = 17;
    private static final int DONE_WIDE = 120;
    private static final int DONE_HIGH = 20;
    private static final int DONE_ABOVE = 28;
    private static final int DARK = 0xB00B0B0F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFB4B8C0;
    private static final int OPAQUE = 0xFF000000;
    private final Placing placing;
    private Load load;
    private Finish kind;
    /** Where on the wheel the next paint goes. */
    private int place;
    private boolean held;

    /** Has a paint take a place on the can's wheel. */
    interface Placing {
        void place(int place, Paint paint);
    }

    /** @param held whether the key that closes it may still be down from opening it */
    PaletteScreen(KeyMapping key, ItemStack can, Finish kind, boolean held, Placing placing) {
        super(Component.translatable("screen.sprayart.palette"), key);
        this.placing = placing;
        this.kind = kind;
        this.held = held;
        take(CanLoad.of(can));
        place = Math.max(0, load.paints(kind).indexOf(CanPaint.of(can)));
    }

    private void take(Load now) {
        load = now;
        WheelTexture.show(new WheelTexture.Shown(load, true));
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
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds((width - DONE_WIDE) / 2, height - DONE_ABOVE, DONE_WIDE, DONE_HIGH).build());
    }

    /** All paints of the kind that is shown. */
    private List<Paint> paints() {
        return IntStream.range(0, Paint.COUNT).filter(Paint::exists).mapToObj(Paint::of)
            .filter(paint -> paint.finish() == kind).toList();
    }

    private int squareX(int index) {
        return width / 2 + PAINTS + index % IN_A_ROW * APART;
    }

    private int squareY(int index) {
        return height / 2 - 2 * APART + (APART - SQUARE) / 2 + index / IN_A_ROW * APART;
    }

    private int canY(Finish finish) {
        return height / 2 + (finish.ordinal() - 1) * CANS_APART;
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

    /** The place of the wheel at a point, or -1. */
    private int placeAt(double x, double y) {
        double right = x - width / 2.0 - WHEEL;
        double below = y - height / 2.0;
        return Math.abs(Math.hypot(right, below) - RADIUS) <= WheelTexture.CHOSEN ? DIAL.at(right, below) : -1;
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
        for (Finish finish : Finish.values()) {
            if (keyCode == InputConstants.KEY_1 + finish.ordinal()
                || keyCode == InputConstants.KEY_NUMPAD1 + finish.ordinal()) {
                kind = finish;
                return true;
            }
        }
        return false;
    }

    @Override
    boolean clicked(double x, double y) {
        Paint paint = paintAt(x, y);
        if (paint != null) {
            take(load.placed(place, paint));
            placing.place(place, paint);
            return true;
        }
        if (placeAt(x, y) >= 0) {
            place = placeAt(x, y);
            return true;
        }
        for (Finish finish : Finish.values()) {
            boolean across = Math.abs(x - width / 2.0 - CANS) <= WheelTexture.CAN;
            if (across && Math.abs(y - canY(finish)) <= CANS_APART / 2.0) {
                kind = finish;
                return true;
            }
        }
        return false;
    }

    @Override
    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(0, 0, width, height, DARK);
        graphics.drawCenteredString(font, title, width / 2, TITLE, WHITE);
        graphics.drawCenteredString(font, Component.translatable("screen.sprayart.palette.about"), width / 2, ABOUT,
            GRAY);
        List<Paint> wheel = load.paints(kind);
        for (int index = 0; index < wheel.size(); index++) {
            WheelTexture.blot(graphics, kind, index, index == place,
                width / 2 + WHEEL + (int) Math.round(RADIUS * DIAL.right(index)),
                height / 2 + (int) Math.round(RADIUS * DIAL.below(index)));
        }
        Paint pointed = paintAt(mouseX, mouseY);
        Paint named = pointed != null ? pointed : wheel.get(place);
        WheelTexture.can(graphics, named, width / 2 + WHEEL, height / 2 - 4, 255);
        graphics.drawCenteredString(font, PaintClient.name(named), width / 2 + WHEEL, height / 2 + NAME_BELOW, WHITE);
        List<Paint> paints = paints();
        for (int index = 0; index < paints.size(); index++) {
            Paint paint = paints.get(index);
            int edge = paint.equals(wheel.get(place)) ? WHITE : wheel.contains(paint) ? GRAY : OPAQUE;
            square(graphics, paint, squareX(index), squareY(index), edge);
        }
        for (Finish finish : Finish.values()) {
            boolean lit = finish == kind;
            WheelTexture.can(graphics, load.paints(finish).get(place), width / 2 + CANS, canY(finish), lit ? 255 : 128);
            KeyCap.draw(graphics, (char) ('1' + finish.ordinal()), width / 2 + KEYS, canY(finish), lit);
        }
    }

    /** @param edge the color around it, which tells whether the wheel has it */
    private static void square(GuiGraphics graphics, Paint paint, int left, int top, int edge) {
        graphics.fill(left - 2, top - 2, left + SQUARE + 2, top + SQUARE + 2, edge);
        graphics.fill(left, top, left + SQUARE, top + SQUARE, OPAQUE | paint.rgb());
        if (paint.finish() == Finish.GLITTER) {
            WheelTexture.specks(graphics, left, top, SQUARE);
        }
    }
}
