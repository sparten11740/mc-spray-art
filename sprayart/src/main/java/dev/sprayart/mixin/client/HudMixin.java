package dev.sprayart.mixin.client;

import dev.sprayart.client.StainLook;
//? if >=1.21 && <26.4
import net.minecraft.client.DeltaTracker;
//? if >=26.2 {
/*import net.minecraft.client.gui.Hud;
*///?} else
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.2 {
/*/^* Has paint around the view drawn first, below all else. ^/
@Mixin(Hud.class)
*///?} else {
/** Has paint around the view drawn first, below all else. Forge 1.20.1 draws the screen in its own way, and tells. */
@Mixin(Gui.class)
//?}
abstract class HudMixin {
    //? if >=26.4 {
    /*@Inject(method = "extractCameraOverlays", at = @At("HEAD"))
    private void sprayart$drawStain(GuiGraphics graphics, CallbackInfo info) {
        StainLook.drawView(graphics);
    }
    *///?} else if >=1.21 {
    //? if >=26.1 {
    /*@Inject(method = "extractCameraOverlays", at = @At("HEAD"))
    *///?} else
    @Inject(method = "renderCameraOverlays", at = @At("HEAD"))
    private void sprayart$drawStain(GuiGraphics graphics, DeltaTracker time, CallbackInfo info) {
        StainLook.drawView(graphics);
    }
    //?} else {
    /*@Inject(method = "render", at = @At("HEAD"))
    private void sprayart$drawStain(GuiGraphics graphics, float partialTick, CallbackInfo info) {
        StainLook.drawView(graphics);
    }
    *///?}
}
