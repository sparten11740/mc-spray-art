package dev.sprayart.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.9 {
/*import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
*///?}
import net.minecraft.network.chat.Component;

/** A screen over the world, which goes on and stays in plain view. The game's versions each call it another way. */
abstract class WorldScreen extends Screen {
    /** What opened it. */
    private final KeyMapping key;

    WorldScreen(Component title, KeyMapping key) {
        super(title);
        this.key = key;
    }

    /** Draws it, below any buttons. */
    abstract void draw(GuiGraphics graphics, int mouseX, int mouseY);

    /** Another key than the one that opened it was pressed. Whether it is one of the screen's. */
    abstract boolean pressed(int keyCode);

    /** Whether there is anything at that point. */
    abstract boolean clicked(double x, double y);

    /** The mouse's wheel was turned. Whether that does anything. */
    boolean scrolled(double notches) {
        return false;
    }

    /** Another key was let go. */
    void released(int keyCode) {
    }

    /** A button of the mouse was let go. */
    void dropped() {
    }

    /** The key that opened it was let go. Whether that does anything. */
    boolean letGo() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    //? if >=26.4 {
    /*@Override
    public void extractRenderState(GuiGraphics graphics) {
        draw(graphics, graphics.mouseX(), graphics.mouseY());
        super.extractRenderState(graphics);
    }

    // The world stays in plain view behind it.
    @Override
    public void extractBackground(GuiGraphics graphics) {
    }
    *///?} else if >=26.1 {
    /*@Override
    public void extractRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        draw(graphics, mouseX, mouseY);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    // The world stays in plain view behind it.
    @Override
    public void extractBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }
    *///?} else {
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        draw(graphics, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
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
        released(event.key());
        return key.matches(event) && letGo() || super.keyReleased(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dropped();
        return key.matchesMouse(event) && letGo() || super.mouseReleased(event);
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
        released(keyCode);
        return key.matches(keyCode, scanCode) && letGo() || super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dropped();
        return key.matchesMouse(button) && letGo() || super.mouseReleased(mouseX, mouseY, button);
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
