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
 * kind on the right, with its key. Between them is room for what the screen is about. All of it is centered on the
 * middle of the screen, which has 320 pixels of the interface across and 240 down at least.
 */
final class Places {
    private static final Dial DIAL = new Dial(Palette.SIZE);
    private static final int RADIUS = 52;
    /** What the wheel takes across, and the cans with their keys. */
    private static final int WHEEL_WIDE = 132;
    private static final int CANS_WIDE = 42;
    /** How far they are at most from what is between them. */
    private static final int MOST_APART = 44;
    private static final int CAN_ABOVE = 4;
    private static final int NAME_BELOW = 17;
    private static final int CAN_WIDE = 16;
    /** From the middle of a can to that of its key. */
    private static final int KEY = 28;
    private static final int CANS_APART = 48;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BRIGHT = 255;
    private static final int DIM = 128;
    private Load load;
    private Finish kind;
    private int place;
    /** Where the middle of the wheel and that of the cans are across, and that of all down. */
    private int wheel;
    private int cans;
    private int middle;

    /**
     * @param now the paint whose place is chosen at first
     * @param free whether the can's paint is never used up
     */
    Places(Load load, Finish kind, Paint now, boolean free) {
        this.kind = kind;
        take(load, free);
        place = Math.max(0, paints().indexOf(now));
    }

    /** Spreads them out on a screen, with room for something so wide between them, and says where that begins. */
    int spread(int width, int height, int between) {
        int taken = WHEEL_WIDE + between + CANS_WIDE;
        int apart = Math.min(MOST_APART, (width - taken) / 4);
        int left = (width - taken) / 2 - apart;
        wheel = left + WHEEL_WIDE / 2;
        cans = left + WHEEL_WIDE + between + 2 * apart + CAN_WIDE / 2;
        middle = height / 2;
        return left + WHEEL_WIDE + apart;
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
        double right = x - wheel;
        double below = y - middle;
        if (Math.abs(Math.hypot(right, below) - RADIUS) <= WheelTexture.CHOSEN) {
            place = DIAL.at(right, below);
            return true;
        }
        for (Finish finish : Finish.values()) {
            if (x >= cans - CAN_WIDE && x <= cans + KEY + KeyCap.WIDTH
                && Math.abs(y - canY(finish)) <= CANS_APART / 2.0) {
                kind = finish;
                return true;
            }
        }
        return false;
    }

    private int canY(Finish finish) {
        return middle + (finish.ordinal() - 1) * CANS_APART;
    }

    /** @param named the paint of the can in the middle of the wheel, and its name */
    void draw(GuiGraphics graphics, Font font, Paint named) {
        for (int index = 0; index < Palette.SIZE; index++) {
            WheelTexture.blot(graphics, kind, index, index == place,
                wheel + (int) Math.round(RADIUS * DIAL.right(index)),
                middle + (int) Math.round(RADIUS * DIAL.below(index)));
        }
        WheelTexture.can(graphics, named, wheel, middle - CAN_ABOVE, BRIGHT);
        graphics.drawCenteredString(font, PaintClient.name(named), wheel, middle + NAME_BELOW, WHITE);
        for (Finish finish : Finish.values()) {
            boolean lit = finish == kind;
            WheelTexture.can(graphics, load.paints(finish).get(place), cans, canY(finish), lit ? BRIGHT : DIM);
            KeyCap.draw(graphics, (char) ('1' + finish.ordinal()), cans + KEY, canY(finish), lit);
        }
    }
}
