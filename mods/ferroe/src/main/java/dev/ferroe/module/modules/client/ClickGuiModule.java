package dev.ferroe.module.modules.client;

import dev.ferroe.FerroeClient;
import dev.ferroe.gui.ClickGuiScreen;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import java.util.Objects;
import net.minecraft.client.Minecraft;

public class ClickGuiModule extends Module {
    public final BooleanSetting blur = addSetting(new BooleanSetting("Blur", "Blur the world behind the GUI", true));
    public final SliderSetting blurStrength = addSetting(new SliderSetting("Blur Strength", "Background blur amount", 6.0, 1.0, 10.0, 1.0));
    public final ModeSetting font = addSetting(new ModeSetting("Font", "GUI font", "Custom", "Custom", "Soft"));
    public final ModeSetting theme = addSetting(new ModeSetting(
            "Theme", "Accent theme", "Ferroe",
            "Ferroe", "Amethyst", "Midnight", "Orchid", "Lavender", "Rainbow", "Custom"));
    public final ColorSetting accent = addSetting(new ColorSetting(
            "Accent", "Custom accent color (Custom theme)", 0xFFA855F7));
    public final BooleanSetting uiSounds = addSetting(new BooleanSetting(
            "UI Sounds", "Play soft ClickGUI sounds", true));

    private String lastTheme = "";
    private int lastAccent = Integer.MIN_VALUE;
    private Boolean lastSounds;
    /** Prevents enable/disable ↔ screen open/close recursion. */
    private boolean syncingGui;

    public ClickGuiModule() {
        super("Ferroe+", "Opens the Ferroe Client menu — themes, blur, fonts", Category.CLIENT);
        getKeybind().set(344); // RSHIFT
        SliderSetting strength = blurStrength;
        BooleanSetting blurOn = blur;
        Objects.requireNonNull(blurOn);
        strength.visibleWhen(blurOn::get);
        ColorSetting accentSetting = accent;
        ModeSetting themeSetting = theme;
        Objects.requireNonNull(themeSetting);
        accentSetting.visibleWhen(() -> themeSetting.is("Custom"));
    }

    @Override
    public boolean showsInArrayList() {
        // Only while the menu is open (module enable follows the GUI).
        return isEnabled();
    }

    /** Sync enabled flag from ClickGUI open/close without re-entering screen logic. */
    public void syncFromScreen(boolean open) {
        if (isEnabled() == open) {
            return;
        }
        syncingGui = true;
        try {
            setEnabled(open);
        } finally {
            syncingGui = false;
        }
    }

    @Override
    protected void onEnable() {
        if (syncingGui) {
            forceApplyAppearance();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && !(mc.screen instanceof ClickGuiScreen)) {
            mc.setScreen(new ClickGuiScreen(mc.screen));
        }
        forceApplyAppearance();
    }

    @Override
    protected void onDisable() {
        if (syncingGui) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.screen instanceof ClickGuiScreen screen) {
            screen.closeFromModule();
        }
    }

    /** Pull current ThemeManager / SoundSettings into Ferroe+ settings after config load. */
    public void syncFromManagers() {
        ThemeManager themes = FerroeClient.themes();
        if (themes != null && themes.current() != null) {
            Theme cur = themes.current();
            String name = cur.isCustom() ? "Custom" : cur.getName();
            if (theme.getModes().contains(name)) {
                theme.set(name);
            }
            if (cur.isCustom()) {
                accent.set(cur.accent());
            }
        }
        if (FerroeClient.sounds() != null) {
            uiSounds.set(FerroeClient.sounds().uiSounds.get());
        }
        forceApplyAppearance();
    }

    public void forceApplyAppearance() {
        lastTheme = "";
        lastAccent = Integer.MIN_VALUE;
        lastSounds = null;
        applyAppearance();
    }

    @Override
    public void onTick() {
        applyAppearance();
    }

    /** Apply theme / sound settings from Ferroe+ into managers. Safe to call every frame. */
    public void applyAppearance() {
        ThemeManager themes = FerroeClient.themes();
        if (themes == null) {
            return;
        }
        String selected = theme.get();
        int accentArgb = accent.get() | 0xFF000000;
        if (!selected.equals(lastTheme) || ("Custom".equals(selected) && accentArgb != lastAccent)) {
            lastTheme = selected;
            lastAccent = accentArgb;
            if ("Custom".equals(selected)) {
                Theme custom = themes.ensureEditableCustom();
                custom.setAccent(accentArgb);
                themes.select(custom);
            } else {
                themes.selectByName(selected);
            }
        }
        boolean sounds = uiSounds.get();
        if (lastSounds == null || sounds != lastSounds) {
            lastSounds = sounds;
            if (FerroeClient.sounds() != null) {
                FerroeClient.sounds().uiSounds.set(sounds);
            }
        }
    }
}
