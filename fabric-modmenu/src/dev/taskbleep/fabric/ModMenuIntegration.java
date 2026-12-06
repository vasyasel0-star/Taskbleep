package dev.taskbleep.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.taskbleep.mc.AlertConfigScreen;

/** Opens the Taskbleep settings screen from Mod Menu's "Configure" button. */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return AlertConfigScreen::new;
    }
}
