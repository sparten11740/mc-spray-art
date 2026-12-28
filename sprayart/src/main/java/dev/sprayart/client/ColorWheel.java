package dev.sprayart.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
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
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Open while its key is held. A flick of the mouse turns a jet of paint to one of eight colors, and letting go takes
 * it. A key, a click or the mouse's wheel sets one of three sizes at once. A can for each kind of paint has a wheel of
 * its own, by its key or a click. Cans and sizes are in a column on the right, level with the wheel and clear of the
 * hotbar. Letting go without a flick takes the last color of the kind, and a tap goes back to the paint before.
 */
final class ColorWheel extends WorldScreen {
    private static final Dial DIAL = new Dial(Palette.SIZE);
    private static final List<Finish> KINDS = List.of(Finish.values());
    /** Lengths in the pixels of the interface, which has 240 from top to bottom at least. */
    private static final int RADIUS = 66;
    /** How far the wheel is above the middle of the screen, as hearts and hotbar are at its bottom. */
    private static final int ABOVE = 8;
    /** The middle of the column right of the wheel's, and that of the keys. */
    private static final int COLUMN = 108;
    private static final int KEYS = 134;
    /** Down the column, the middle of the first can and of the next, and that of the sizes, after a gap. */
    private static final int FIRST_CAN = -58;
    private static final int CANS_APART = 34;
    private static final int SIZES = 54;
    /** That of what opens the choice of paints, above the cans. */
    private static final int EDIT = -88;
    /** How far the can of the kind that is shown stands out toward the wheel. */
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
    /** What the can sprays now and did before, and its last paint of each kind. Null and empty for other tools. */
    private final Paint current;
    private final Paint before;
    private final List<Paint> last;
    private final WheelTexture.Shown load;
    private final Consumer<Paint> takePaint;
    private final IntConsumer takeWidth;
    private final Edit edit;
    private Stick stick = new Stick(REACH);
    /** The kind on the wheel. */
    private Finish kind;
    /** Where the mouse was when it was last looked at, or null before the first frame. */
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

    /** Opens the choice of the wheel's paints, which there is in Creative. */
    interface Edit {
        /**
         * @param kind the one on the wheel
         * @param byKey whether its key was pressed, and may still be down
         */
        void open(Finish kind, boolean byKey);
    }

    ColorWheel(KeyMapping key, ItemStack tool, Consumer<Paint> takePaint, IntConsumer takeWidth, Edit edit) {
        super(Component.translatable(key.getName()), key);
        this.takePaint = takePaint;
        this.takeWidth = takeWidth;
        this.edit = edit;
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

    /** Where the mouse is now, as no frame may have seen it yet. */
    private int[] pointer() {
        MouseHandler hand = Minecraft.getInstance().mouseHandler;
        Window window = Minecraft.getInstance().getWindow();
        //? if >=1.21.11 {
        /*return new int[] {(int) hand.getScaledXPos(window), (int) hand.getScaledYPos(window)};
        *///?} else {
        return new int[] {(int) (hand.xpos() * width / window.getScreenWidth()),
            (int) (hand.ypos() * height / window.getScreenHeight())};
        //?}
    }

    private void follow(int[] now) {
        if (mouse != null) {
            stick.move(now[0] - mouse[0], now[1] - mouse[1]);
        }
        mouse = now;
    }

    @Override
    public void tick() {
        ticks++;
    }

    @Override
    boolean letGo() {
        // Before the game has the mouse back. A quick flick may be over between two frames.
        follow(pointer());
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

    @Override
    boolean scrolled(double notches) {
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

    /** Whether it was the key for the next size, of a kind, whose wheel is shown then, or of the wheel's paints. */
    @Override
    boolean pressed(int keyCode) {
        if (keyCode == BrushSizes.KEY) {
            resize((step + 1) % ToolWidth.STEPS);
            return true;
        }
        if (keyCode == PaletteScreen.KEY && mayEdit()) {
            edit.open(kind, true);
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

    private boolean mayEdit() {
        return current != null && load.free();
    }

    /** Whether a size, a can or the wheel's paints were clicked. The way there was no flick. */
    @Override
    boolean clicked(double x, double y) {
        double right = x - width / 2.0 - COLUMN;
        int size = BrushSizes.at(right, y - sizesY());
        if (size >= 0) {
            rest(x, y);
            resize(size);
            return true;
        }
        if (mayEdit() && Math.abs(right) <= CANS_APART / 2.0 && Math.abs(y - editY()) <= PaletteScreen.ICON) {
            edit.open(kind, false);
            return true;
        }
        for (int index = 0; index < last.size(); index++) {
            if (right >= -WheelTexture.CAN / 2.0 - LIFT && right <= KEYS - COLUMN + KeyCap.WIDTH / 2.0
                && Math.abs(y - canY(index)) <= CANS_APART / 2.0) {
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

    /** From where the column is measured, so that the middle of all that is in it is level with the wheel's. */
    private int columnY() {
        int top = mayEdit() ? EDIT - PaletteScreen.ICON : FIRST_CAN - WheelTexture.CAN / 2;
        int bottom = SIZES + BrushSizes.HALF;
        return middleY() - (top + bottom) / 2;
    }

    private int editY() {
        return columnY() + EDIT;
    }

    private int canY(int index) {
        return columnY() + FIRST_CAN + index * CANS_APART;
    }

    private int sizesY() {
        return current == null ? middleY() : columnY() + SIZES;
    }

    @Override
    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(0, 0, width, height, DARK);
        BrushSizes.draw(graphics, width / 2 + COLUMN, sizesY(), width / 2 + KEYS, step);
        if (current == null) {
            for (Blot.Run run : WATERS.get(step).runs()) {
                graphics.fill(width / 2 + run.left(), middleY() + run.top(), width / 2 + run.right(),
                    middleY() + run.bottom(), WHITE);
            }
            return;
        }
        follow(new int[] {mouseX, mouseY});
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
            WheelTexture.can(graphics, lit ? shown : last.get(index), width / 2 + COLUMN - (lit ? LIFT : 0),
                canY(index), lit ? 255 : 128);
            KeyCap.draw(graphics, (char) ('1' + index), width / 2 + KEYS, canY(index), lit);
        }
        if (mayEdit()) {
            PaletteScreen.icon(graphics, paints, width / 2 + COLUMN, editY());
            KeyCap.draw(graphics, PaletteScreen.CAP, width / 2 + KEYS, editY(), true);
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
        Batch.draw(graphics, () -> droplets(graphics, paint, right, below, length, now / NANOS * FLIGHTS % 1));
    }

    private void droplets(GuiGraphics graphics, Paint paint, double right, double below, double length, double time) {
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
}
