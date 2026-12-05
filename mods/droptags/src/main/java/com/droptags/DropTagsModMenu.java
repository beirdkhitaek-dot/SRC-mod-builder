package com.droptags;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Registers the config screen with Mod Menu. Mod Menu is optional at runtime. */
public class DropTagsModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return DropTagsConfigScreen::new;
    }
}
