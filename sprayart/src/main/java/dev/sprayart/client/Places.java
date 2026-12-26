package dev.sprayart.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sprayart.paint.Dial;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Palette;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The places of a can, to choose one of: the wheel of a kind of paint on the left of the screen, and a can for each
 * kind on the right, with its key. All points are from the middle of the screen, which has 320 pixels of the interface
 * across and 240 down at least.
 */
final class Places {
    private static final Dial DIAL = new Dial(Palette.SIZE);
    private static final int WHEEL = -86;
    private static final int RADIUS = 52;
    private static final int CAN_ABOVE = 4;
    private static final int NAME_BELOW = 17;
    private static final int CANS = 122;
    private static final int KEYS = 148;
    private static final int CANS_APART = 34;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BRIGHT = 255;
    private static final int DIM = 128;
    private Load load;
    private Finish kind;
    private int place;

    /**
     * @param now the paint whose place is chosen at first
     * @param free whether the can's paint is never used up
     */
    Places(Load load, Finish kind, Paint now, boolean free) {
        this.kind = kind;
        take(load, free);
        place = Math.max(0, paints().indexOf(now));
    }

    /** Shows what the can holds now. */
    void take(Load now, boolean free) {
        load = now;
        WheelTexture.show(new WheelTexture.Shown(now, free));
    }

    Load load() {
        return load;
    }

    Finish kind() {
        return kind;
    }

    /** The one that is chosen, clockwise from the top. */
    int place() {
        return place;
    }

    /** The paints of the wheel that is shown. */
    List<Paint> paints() {
        return load.paints(kind);
    }

    /** The paint at the place that is chosen. */
    Paint paint() {
        return paints().get(place);
    }

    /** Whether a key is that of a kind, which is shown then. */
    boolean pressed(int keyCode) {
        for (Finish finish : Finish.values()) {
            if (keyCode == InputConstants.KEY_1 + finish.ordinal()
                || keyCode == InputConstants.KEY_NUMPAD1 + finish.ordinal()) {
                kind = finish;
                return true;
            }
        }
        return false;
    }

    /** Whether there is a place or a can at a point, which is chosen then. */
    boolean clicked(double x, double y) {
        double right = x - WHEEL;
        if (Math.abs(Math.hypot(right, y) - RADIUS) <= WheelTexture.CHOSEN) {
            place = DIAL.at(right, y);
            return true;
        }
        for (Finish finish : Finish.values()) {
            if (Math.abs(x - CANS) <= WheelTexture.CAN && Math.abs(y - canY(finish)) <= CANS_APART / 2.0) {
                kind = finish;
                return true;
            }
        }
        return false;
    }

    private static int canY(Finish finish) {
        return (finish.ordinal() - 1) * CANS_APART;
    }

    /** @param named the paint of the can in the middle of the wheel, and its name */
    void draw(GuiGraphics graphics, Font font, Paint named, int middleX, int middleY) {
        for (int index = 0; index < Palette.SIZE; index++) {
            WheelTexture.blot(graphics, kind, index, index == place,
                middleX + WHEEL + (int) Math.round(RADIUS * DIAL.right(index)),
                middleY + (int) Math.round(RADIUS * DIAL.below(index)));
        }
        WheelTexture.can(graphics, named, middleX + WHEEL, middleY - CAN_ABOVE, BRIGHT);
        graphics.drawCenteredString(font, PaintClient.name(named), middleX + WHEEL, middleY + NAME_BELOW, WHITE);
        for (Finish finish : Finish.values()) {
            boolean lit = finish == kind;
            WheelTexture.can(graphics, load.paints(finish).get(place), middleX + CANS, middleY + canY(finish),
                lit ? BRIGHT : DIM);
            KeyCap.draw(graphics, (char) ('1' + finish.ordinal()), middleX + KEYS, middleY + canY(finish), lit);
        }
    }
}
