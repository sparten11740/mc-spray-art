package dev.sprayart.client;

//? if <1.21 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The mod's settings, opened from the list of mods. A change is seen and kept at once. */
public final class SettingsScreen extends Screen {
    private static final int WIDE = 260;
    private static final int HIGH = 20;
    private static final int TOP = 20;
    private static final int DONE_WIDE = 200;
    private static final int DONE_ABOVE = 28;
    private final Screen from;

    /** @param from where it goes back to */
    public SettingsScreen(Screen from) {
        super(Component.translatable("screen.sprayart.settings"));
        this.from = from;
    }

    @Override
    protected void init() {
        // Some versions center a text in its widget, and others don't.
        int wide = font.width(title);
        addRenderableWidget(new StringWidget((width - wide) / 2, TOP, wide, font.lineHeight, title, font));
        addRenderableWidget(Button.builder(pixels(), SettingsScreen::changePixels)
            .bounds((width - WIDE) / 2, height / 3, WIDE, HIGH)
            .tooltip(Tooltip.create(Component.translatable("screen.sprayart.pixels.about"))).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds((width - DONE_WIDE) / 2, height - DONE_ABOVE, DONE_WIDE, HIGH).build());
    }

    private static void changePixels(Button button) {
        ClientSettings.setPixelated(!ClientSettings.isPixelated());
        button.setMessage(pixels());
    }

    private static Component pixels() {
        return Component.translatable("screen.sprayart.pixels",
            Component.translatable("screen.sprayart.pixels." + (ClientSettings.isPixelated() ? "large" : "fine")));
    }

    // The later ones draw what is behind a screen by themselves.
    //? if <1.21 {
    /*@Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }
    *///?}

    @Override
    public void onClose() {
        PaintClient.open(from);
    }
}
