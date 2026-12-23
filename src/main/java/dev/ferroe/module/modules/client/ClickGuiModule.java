package dev.ferroe.module.modules.client;

import dev.ferroe.FerroeClient;
import dev.ferroe.gui.ClickGuiScreen;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.settings.StringSetting;
import dev.ferroe.gui.NeverSkidScreen;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import java.util.Objects;
import net.minecraft.client.Minecraft;

public class ClickGuiModule extends Module {
    public final BooleanSetting lowEnd = addSetting(new BooleanSetting(
            "Low-end Mode", "Turns off blur, background picture and glow. On by default on phones", dev.ferroe.gui.look.LowEnd.isAndroid()));
    public final BooleanSetting blur = addSetting(new BooleanSetting("Blur", "Blur the world behind the GUI", true));
    public final SliderSetting blurStrength = addSetting(new SliderSetting("Blur Strength", "Background blur amount", 6.0, 1.0, 10.0, 1.0));
    public final ModeSetting font = addSetting(new ModeSetting("Font", "GUI font", "Custom", "Custom", "Soft"));
    public final ModeSetting theme = addSetting(new ModeSetting(
            "Theme", "Accent theme", "Custom",
            "Ferroe", "Amethyst", "Midnight", "Orchid", "Lavender", "Rainbow", "Custom"));
    public final ColorSetting accent = addSetting(new ColorSetting(
            "Accent", "Custom accent color (Custom theme)", 0xFFEDEDEF));
    public final ModeSetting guiStyle = addSetting(new ModeSetting(
            "GUI Style", "Pick the menu layout", "Sidebar Glass", "Sidebar Glass", "Terminal", "Dropdown iOS"));
    public final SliderSetting guiScale = addSetting(new SliderSetting(
            "GUI Scale", "Scales the whole menu (panels, text, buttons) up or down", 1.0, 0.6, 1.5, 0.05));
    public final ModeSetting fillStyle = addSetting(new ModeSetting(
            "Fill Style", "How panels are filled", "Gradient", "Gradient", "Solid", "Glass", "Aurora"));
    public final ColorSetting colorA = addSetting(new ColorSetting("Color A", "Gradient start (black by default)", 0xFF0A0A0C));
    public final ColorSetting colorB = addSetting(new ColorSetting("Color B", "Gradient end (grey/white by default)", 0xFF4B4B52));
    public final ModeSetting bgMode = addSetting(new ModeSetting(
            "Background", "None, one photo, or a folder of frames (video)", "None", "None", "Image", "Frames"));
    public final StringSetting bgFile = addSetting(new StringSetting(
            "Background File", "File (or folder for Frames) inside .minecraft/neverskid/backgrounds", "", 64, "photo.png"));
    public final ModeSetting bgFit = addSetting(new ModeSetting(
            "Background Fit", "Cover fills the screen, Contain shows all, Stretch squeezes", "Cover", "Cover", "Contain", "Stretch"));
    public final SliderSetting bgDim = addSetting(new SliderSetting("Background Dim", "Darken the background so text stays readable", 35.0, 0.0, 90.0, 5.0));
    public final SliderSetting bgFps = addSetting(new SliderSetting("Frames FPS", "Playback speed for Frames", 24.0, 1.0, 60.0, 1.0));
    public final BooleanSetting uiSounds = addSetting(new BooleanSetting(
            "UI Sounds", "Play soft ClickGUI sounds", true));

    private String lastTheme = "";
    private int lastAccent = Integer.MIN_VALUE;
    private Boolean lastSounds;
    /** Prevents enable/disable ↔ screen open/close recursion. */
    private boolean syncingGui;

    public ClickGuiModule() {
        super("NeverSkid", "Menu style, colors, gradient and custom background", Category.CLIENT);
        getKeybind().set(344); // RSHIFT
        SliderSetting strength = blurStrength;
        BooleanSetting blurOn = blur;
        Objects.requireNonNull(blurOn);
        strength.visibleWhen(blurOn::get);
        ColorSetting accentSetting = accent;
        ModeSetting themeSetting = theme;
        Objects.requireNonNull(themeSetting);
        accentSetting.visibleWhen(() -> themeSetting.is("Custom"));
        bgFile.visibleWhen(() -> !bgMode.is("None"));
        bgFit.visibleWhen(() -> !bgMode.is("None"));
        bgDim.visibleWhen(() -> !bgMode.is("None"));
        bgFps.visibleWhen(() -> bgMode.is("Frames"));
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
            mc.setScreen(createScreen(mc.screen));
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

    public ClickGuiScreen createScreen(net.minecraft.client.gui.screens.Screen parent) {
        return switch (guiStyle.get()) {
            case "Terminal" -> new NeverSkidScreen(parent, true);
            case "Sidebar Glass" -> new NeverSkidScreen(parent, false);
            default -> new ClickGuiScreen(parent);
        };
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.screen instanceof ClickGuiScreen cs && !cs.styleId().equals(guiStyle.get())) {
            mc.setScreen(createScreen(cs.parentScreen()));
        }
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
