package dev.sprayart.client;

import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.Mixing;
import dev.sprayart.mc.MixingBench;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Paint;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Opened at a bench: fills a place of the can in hand with any color, mixed with the mouse or written as six digits.
 * The can is the server's, and what it holds is shown as soon as that says so.
 */
final class MixingScreen extends WorldScreen {
    private static final int DIGITS_WIDE = 62;
    private static final int DIGITS_HIGH = 16;
    /** From the top of the mixer to the digits below it, and to where those end. */
    private static final int DIGITS = Mixer.HIGH + 12;
    private static final int MIXED_HIGH = DIGITS + DIGITS_HIGH;
    private static final int PART = 16;
    private static final int PARTS_APART = 20;
    private static final int TITLE = 10;
    private static final int ABOUT = 24;
    private static final int BUTTON_WIDE = 100;
    private static final int BUTTON_HIGH = 20;
    private static final int BUTTONS_ABOVE = 28;
    private static final int GAP = 8;
    /** What the price of a fill takes on the left of the buttons, and as much is free on their right. */
    private static final int PRICE_WIDE = 4 * PARTS_APART + GAP;
    private static final int DARK = 0xB00B0B0F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFB4B8C0;
    private static final int WARNING = 0xFFFFC04D;
    private static final int LACKING = 0xFFE0473C;
    private static final int HAVING = 0xFF5A5E68;
    private static final int FAINT = 0x60FFFFFF;
    private final Player player;
    private final BlockPos bench;
    private final BiConsumer<Integer, Paint> filling;
    private final Places places;
    private final Mixer mixer;
    private EditBox digits;
    private Button fill;
    /** Whether the digits had the keyboard when they were last drawn. */
    private boolean writing;
    /** The upper left corner of the mixer. */
    private int left;
    private int top;

    /** @param filling fills a place of the can with a paint */
    MixingScreen(KeyMapping key, Player player, BlockPos bench, ItemStack can,
        BiConsumer<Integer, Paint> filling) {
        super(Component.translatable("block.sprayart.color_mixing_bench"), key);
        this.player = player;
        this.bench = bench;
        this.filling = filling;
        Paint now = CanPaint.of(can);
        places = new Places(CanLoad.of(can), now.finish(), now, player.getAbilities().instabuild);
        mixer = new Mixer(now.rgb());
    }

    @Override
    protected void init() {
        left = places.spread(width, height, Mixer.WIDE);
        top = (height - MIXED_HIGH) / 2;
        digits = new EditBox(font, left + (Mixer.WIDE - DIGITS_WIDE) / 2, top + DIGITS, DIGITS_WIDE, DIGITS_HIGH,
            Component.translatable("screen.sprayart.mixing.digits"));
        digits.setMaxLength(7);
        digits.setValue(written());
        digits.setResponder(text -> Paint.color(text.replace("#", "")).ifPresent(mixer::set));
        addRenderableWidget(digits);
        int wide = Math.min(BUTTON_WIDE, (width - GAP) / 2 - PRICE_WIDE);
        fill = Button.builder(Component.translatable("screen.sprayart.mixing.fill"),
                button -> filling.accept(places.place(), paint()))
            .bounds(width / 2 - wide - GAP / 2, height - BUTTONS_ABOVE, wide, BUTTON_HIGH).build();
        addRenderableWidget(fill);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds(width / 2 + GAP / 2, height - BUTTONS_ABOVE, wide, BUTTON_HIGH).build());
    }

    private String written() {
        return String.format(Locale.ROOT, "#%06X", mixer.rgb());
    }

    /** What is mixed. */
    private Paint paint() {
        return Paint.mixed(places.kind(), mixer.rgb());
    }

    @Override
    public void tick() {
        Optional<ItemStack> can = SprayTool.held(player).filter(SprayTool::isCan);
        if (can.isEmpty() || !MixingBench.isAt(player, bench)) {
            onClose();
            return;
        }
        Load now = CanLoad.of(can.get());
        if (!now.equals(places.load())) {
            places.take(now, player.getAbilities().instabuild);
        }
    }

    @Override
    boolean pressed(int keyCode) {
        return !digits.isFocused() && places.pressed(keyCode);
    }

    @Override
    boolean clicked(double x, double y) {
        boolean own = mixer.clicked(x - left, y - top) || places.clicked(x, y);
        if (own) {
            setFocused(null);
        }
        return own;
    }

    @Override
    void dropped() {
        mixer.dropped();
    }

    @Override
    boolean scrolled(double notches) {
        return mixer.scrolled(notches);
    }

    @Override
    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        int middleX = width / 2;
        mixer.dragged(mouseX - left, mouseY - top);
        readyDigits();
        graphics.fill(0, 0, width, height, DARK);
        graphics.drawCenteredString(font, title, middleX, TITLE, WHITE);
        places.draw(graphics, font, paint());
        mixer.draw(graphics, font, left, top);
        List<Mixing.Part> parts = Mixing.parts(player, places.kind());
        for (int at = 0; at < parts.size(); at++) {
            part(graphics, parts.get(at), fill.getX() - GAP + PARTS_APART - PART - (parts.size() - at) * PARTS_APART,
                fill.getY() + (BUTTON_HIGH - PART) / 2);
        }
        Optional<Load> filled = places.load().mixed(places.place(), paint(), Mixing.puffs(player));
        boolean paid = parts.stream().allMatch(part -> part.isWith(player));
        fill.active = paid && filled.isPresent();
        about(graphics, paid, filled.orElse(null), middleX);
    }

    /** The digits follow the color. A click on them marks them all, so that what is typed or pasted replaces them. */
    private void readyDigits() {
        if (!digits.isFocused() && !digits.getValue().equals(written())) {
            digits.setValue(written());
        }
        if (digits.isFocused() && !writing) {
            digits.setCursorPosition(digits.getValue().length());
            digits.setHighlightPos(0);
        }
        writing = digits.isFocused();
    }

    /** Says what to do, or what keeps the paint out, or what goes for it. */
    private void about(GuiGraphics graphics, boolean paid, Load filled, int middleX) {
        Paint before = places.paint();
        boolean pours = filled != null && places.load().left(before) > 0 && filled.left(before) == 0;
        Component text = !paid ? Component.translatable("screen.sprayart.mixing.lacks")
            : filled == null ? Component.translatable("screen.sprayart.mixing.full")
            : pours ? Component.translatable("screen.sprayart.mixing.pours", PaintClient.name(before))
            : Component.translatable("screen.sprayart.mixing.about");
        graphics.drawCenteredString(font, text, middleX, ABOUT, paid && filled != null && !pours ? GRAY : WARNING);
    }

    /** The picture of what a mix takes one of, which is faint where the player has none. */
    private void part(GuiGraphics graphics, Mixing.Part part, int left, int top) {
        boolean has = part.isWith(player);
        graphics.fill(left - 1, top - 1, left + PART + 1, top + PART + 1, has ? HAVING : LACKING);
        graphics.fill(left, top, left + PART, top + PART, DARK | 0xFF000000);
        new Picture(picture(part), PART, 0, 0, PART).draw(graphics, left, top, has ? WHITE : FAINT);
    }

    private static ResourceLocation picture(Mixing.Part part) {
        return Picture.item(switch (part) {
            case RED -> "red_dye";
            case YELLOW -> "yellow_dye";
            case BLUE -> "blue_dye";
            case AMETHYST -> "amethyst_shard";
            case GLOW_INK -> "glow_ink_sac";
        });
    }
}
