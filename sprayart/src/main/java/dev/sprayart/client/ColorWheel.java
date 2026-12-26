package dev.sprayart.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.ToolWidth;
import dev.sprayart.paint.Blot;
import dev.sprayart.paint.Dial;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Palette;
import dev.sprayart.paint.Stick;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.9 {
/*import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
*///?}
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Open while its key is held. A flick of the mouse turns a jet of paint to one of eight colors, and letting go takes
 * it. A key, a click or the mouse's wheel sets one of three sizes at once. A can below for each kind of paint has a
 * wheel of its own, by its key or a click. Letting go without a flick takes the last color of the kind, and a tap goes
 * back to the paint before.
 */
final class ColorWheel extends Screen {
    private static final Dial DIAL = new Dial(Palette.SIZE);
    private static final List<Finish> KINDS = List.of(Finish.values());
    /** Lengths in the pixels of the interface, which has 240 from top to bottom at least. */
    private static final int RADIUS = 66;
    /** How far the wheel is above the middle of the screen, and the middle of the cans below the wheel's. */
    private static final int ABOVE = 22;
    private static final int CANS_BELOW = 106;
    private static final int CANS_APART = 42;
    /** The middle of the sizes right of the wheel's, with a gap to the cans, and below it for a tool without paint. */
    private static final int SIZES_ASIDE = 96;
    private static final int SIZES_BELOW = 60;
    /** How far the can of the kind that is shown stands out. */
    private static final int LIFT = 3;
    private static final int NAME_BELOW = 17;
    /** The middle of the wheel's can is a little above the wheel's, to leave room for the name. */
    private static final int CAN_ABOVE = 4;
    /** From the middle of the wheel, where the jet starts and how far it flies. */
    private static final int JET_START = 16;
    private static final int JET = RADIUS - JET_START - 10;
    /** How far the mouse moves to point as far as it goes. */
    private static final int REACH = 30;
    private static final int DROPLETS = 90;
    /** How often in a second a droplet of the jet flies all the way. */
    private static final double FLIGHTS = 2.5;
    /** How wide the jet is to either side where it ends, as a part of its length, at the tool's own width. */
    private static final double SPREAD = 0.13;
    /** In seconds, how long the jet takes for most of a turn, and a can that was shaken to come to rest. */
    private static final double TURN = 0.05;
    private static final double SHAKE = 0.45;
    private static final int SHAKEN_BY = 5;
    private static final double SHAKES = 55;
    private static final double NANOS = 1e9;
    /** Held shorter than this, in ticks, the key was tapped. */
    private static final int TAP = 5;
    /** For a tool without paint, the blot that shows its width, with the radius at the tool's own. */
    private static final int WATER = 13;
    private static final List<Blot> WATERS = IntStream.range(0, ToolWidth.STEPS)
        .mapToObj(step -> Blot.of(ToolWidth.scale(WATER, step), step)).toList();
    private static final int WHITE = 0xFFFFFFFF;
    private static final int OPAQUE = 0xFF000000;
    private static final int DARK = 0x800B0B0F;
    private final KeyMapping key;
    /** What the can sprays now and did before, and its last paint of each kind. Null and empty for other tools. */
    private final Paint current;
    private final Paint before;
    private final List<Paint> last;
    private final WheelTexture.Shown load;
    private final Consumer<Paint> takePaint;
    private final IntConsumer takeWidth;
    private Stick stick = new Stick(REACH);
    /** The kind on the wheel. */
    private Finish kind;
    /** Where the mouse was in the frame before, or null before the first. */
    private int[] mouse;
    /** Where the jet points, in turns clockwise from the top. */
    private double turn;
    private long drawn = System.nanoTime();
    /** When another kind was chosen, or long ago. */
    private long shaken = drawn - (long) (SHAKE * NANOS);
    private int step;
    /** Whether another size was chosen. */
    private boolean resized;
    private int ticks;

    ColorWheel(KeyMapping key, ItemStack tool, Consumer<Paint> takePaint, IntConsumer takeWidth) {
        super(Component.translatable(key.getName()));
        this.key = key;
        this.takePaint = takePaint;
        this.takeWidth = takeWidth;
        step = ToolWidth.of(tool);
        boolean paints = SprayTool.isCan(tool);
        current = paints ? CanPaint.of(tool) : null;
        before = paints ? CanPaint.before(tool) : null;
        load = new WheelTexture.Shown(CanLoad.of(tool), Minecraft.getInstance().player.getAbilities().instabuild);
        last = paints ? KINDS.stream().map(finish -> CanPaint.last(tool, finish)).toList() : List.of();
        if (paints) {
            kind = current.finish();
            turn = (double) Math.max(0, paints().indexOf(current)) / Palette.SIZE;
            WheelTexture.show(load);
        }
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
        boolean tapped = ticks < TAP && !resized && !stick.points() && kind == current.finish();
        Paint chosen = tapped ? before : shown();
        if (!chosen.equals(current)) {
            takePaint.accept(chosen);
        }
        return true;
    }

    /** What letting go takes. */
    private Paint shown() {
        return stick.points() ? paints().get(stick.at(DIAL)) : last.get(kind.ordinal());
    }

    /** Those on the wheel. */
    private List<Paint> paints() {
        return load.load().paints(kind);
    }

    private boolean isEmpty(Paint paint) {
        return !load.free() && load.load().left(paint) == 0;
    }

    private boolean scrolled(double notches) {
        resize(ToolWidth.within(step + (int) Math.signum(notches)));
        return true;
    }

    private void resize(int now) {
        if (now != step) {
            step = now;
            resized = true;
            takeWidth.accept(step);
        }
    }

    /** Whether it was the key for the next size, or of a kind, whose wheel is shown then. */
    private boolean pressed(int keyCode) {
        if (keyCode == BrushSizes.KEY) {
            resize((step + 1) % ToolWidth.STEPS);
            return true;
        }
        for (int index = 0; index < last.size(); index++) {
            if (keyCode == InputConstants.KEY_1 + index || keyCode == InputConstants.KEY_NUMPAD1 + index) {
                show(KINDS.get(index));
                return true;
            }
        }
        return false;
    }

    /** Whether a size or a can was clicked. The way there was no flick. */
    private boolean clicked(double x, double y) {
        int size = BrushSizes.at(x - sizesX(), y - sizesY());
        if (size >= 0) {
            rest(x, y);
            resize(size);
            return true;
        }
        for (int index = 0; index < last.size(); index++) {
            double right = x - canX(index);
            double below = y - canY();
            if (Math.abs(right) <= CANS_APART / 2.0 && below >= -WheelTexture.CAN / 2.0 - LIFT
                && below < WheelTexture.CAN / 2.0 + KeyCap.HEIGHT + LIFT) {
                rest(x, y);
                show(KINDS.get(index));
                return true;
            }
        }
        return false;
    }

    /** Forgets the way to here, also the last of it, which no frame has seen yet. */
    private void rest(double x, double y) {
        stick = new Stick(REACH);
        mouse = new int[] {(int) x, (int) y};
    }

    private void show(Finish chosen) {
        if (chosen != kind) {
            kind = chosen;
            shaken = System.nanoTime();
            Minecraft.getInstance().player.playSound(Sprays.RATTLE, Sprays.RATTLE_VOLUME, 1);
        }
    }

    private int middleY() {
        return height / 2 - ABOVE;
    }

    private int canX(int index) {
        return width / 2 + (index - 1) * CANS_APART;
    }

    private int canY() {
        return height / 2 - ABOVE + CANS_BELOW;
    }

    private int sizesX() {
        return width / 2 + (current == null ? 0 : SIZES_ASIDE);
    }

    private int sizesY() {
        return current == null ? height / 2 + SIZES_BELOW : canY();
    }

    private void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(0, 0, width, height, DARK);
        BrushSizes.draw(graphics, sizesX(), sizesY(), sizesY() + WheelTexture.CAN / 2 + 1, step);
        if (current == null) {
            for (Blot.Run run : WATERS.get(step).runs()) {
                graphics.fill(width / 2 + run.left(), height / 2 + run.top(), width / 2 + run.right(),
                    height / 2 + run.bottom(), WHITE);
            }
            return;
        }
        if (mouse != null) {
            stick.move(mouseX - mouse[0], mouseY - mouse[1]);
        }
        mouse = new int[] {mouseX, mouseY};
        List<Paint> paints = paints();
        Paint shown = shown();
        int place = paints.indexOf(shown);
        for (int index = 0; index < paints.size(); index++) {
            WheelTexture.blot(graphics, kind, index, index == place,
                width / 2 + (int) Math.round(RADIUS * DIAL.right(index)),
                middleY() + (int) Math.round(RADIUS * DIAL.below(index)));
        }
        long now = System.nanoTime();
        jet(graphics, shown, place, now);
        WheelTexture.can(graphics, shown, width / 2 + shake(now), middleY() - CAN_ABOVE, 255);
        for (int index = 0; index < last.size(); index++) {
            boolean lit = KINDS.get(index) == kind;
            WheelTexture.can(graphics, lit ? shown : last.get(index), canX(index), canY() - (lit ? LIFT : 0),
                lit ? 255 : 128);
            KeyCap.draw(graphics, (char) ('1' + index), canX(index), canY() + WheelTexture.CAN / 2 + 1, lit);
        }
        graphics.drawCenteredString(font, PaintClient.name(shown, isEmpty(shown)), width / 2,
            middleY() + NAME_BELOW, WHITE);
    }

    /** How far aside the wheel's can is, after another kind was chosen. */
    private int shake(long now) {
        double since = (now - shaken) / NANOS;
        return (int) Math.round(Math.sin(since * SHAKES) * SHAKEN_BY * Math.max(0, 1 - since / SHAKE));
    }

    /**
     * Droplets that fly toward the paint, as wide as the tool sprays, or none of an empty one. The jet turns the
     * shorter way round.
     *
     * @param place of the paint on the wheel, or -1 for one that is not on it: the jet goes up then, and half as far
     */
    private void jet(GuiGraphics graphics, Paint paint, int place, long now) {
        double ahead = (double) Math.max(0, place) / Palette.SIZE - turn;
        turn += (ahead - Math.rint(ahead)) * (1 - Math.exp((drawn - now) / NANOS / TURN));
        drawn = now;
        double right = Math.sin(2 * Math.PI * turn);
        double below = -Math.cos(2 * Math.PI * turn);
        double length = place < 0 ? JET / 2.0 : JET;
        double time = now / NANOS * FLIGHTS % 1;
        Random random = new Random(0);
        int droplets = isEmpty(paint) ? 0 : ToolWidth.scale(DROPLETS, step);
        for (int droplet = 0; droplet < droplets; droplet++) {
            double along = JET_START + length * ((random.nextDouble() + time) % 1);
            double spread = ToolWidth.scale(1000, step) / 1000.0 * SPREAD * along;
            double aside = spread * (random.nextDouble() + random.nextDouble() - 1);
            int x = width / 2 + (int) Math.round(right * along - below * aside);
            int y = middleY() + (int) Math.round(below * along + right * aside);
            graphics.fill(x, y, x + 1, y + 1, OPAQUE | paint.rgb(random.nextInt(Paint.DICE)));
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
    public boolean keyPressed(KeyEvent event) {
        return !key.matches(event) && pressed(event.key()) || super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return clicked(event.x(), event.y()) || super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return key.matches(event) ? letGo() : super.keyReleased(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return key.matchesMouse(event) ? letGo() : super.mouseReleased(event);
    }
    *///?} else {
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return !key.matches(keyCode, scanCode) && pressed(keyCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return clicked(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
    }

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
