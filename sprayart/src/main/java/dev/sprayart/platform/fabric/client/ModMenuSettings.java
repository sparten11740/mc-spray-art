package dev.sprayart.platform.fabric.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.sprayart.client.SettingsScreen;

/** Gives Mod Menu's list a button for the settings. Only Mod Menu loads it, so players may go without that mod. */
public final class ModMenuSettings implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return SettingsScreen::new;
    }
}
