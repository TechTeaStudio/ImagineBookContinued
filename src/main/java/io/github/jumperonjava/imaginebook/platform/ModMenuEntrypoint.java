package io.github.jumperonjava.imaginebook.platform;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import io.github.jumperonjava.imaginebook.ui.SettingsScreen;

/** The gear beside the mod in Mod Menu. Loaded by Mod Menu only, so the mod runs without it. */
public final class ModMenuEntrypoint implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return SettingsScreen::new;
    }
}
