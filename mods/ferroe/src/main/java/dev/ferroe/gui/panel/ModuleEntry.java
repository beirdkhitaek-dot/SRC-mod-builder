package dev.ferroe.gui.panel;

import dev.ferroe.gui.ClickGuiState;
import dev.ferroe.gui.widget.BlockListWidget;
import dev.ferroe.gui.widget.BooleanWidget;
import dev.ferroe.gui.widget.ColorWidget;
import dev.ferroe.gui.widget.IconListWidget;
import dev.ferroe.gui.widget.KeybindWidget;
import dev.ferroe.gui.widget.ModeWidget;
import dev.ferroe.gui.widget.PillToggle;
import dev.ferroe.gui.widget.SettingWidget;
import dev.ferroe.gui.widget.SliderWidget;
import dev.ferroe.gui.widget.StringWidget;
import dev.ferroe.module.Module;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.BlockListSetting;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.settings.IconListSetting;
import dev.ferroe.settings.KeybindSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.Setting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.settings.StringSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import java.util.ArrayList;
import java.util.List;

public class ModuleEntry {
    public static final float ROW_H = 30.0F;
    private static final float ACTIVE_ROW_PAD_X = 6.0F;
    private static final float ACTIVE_ROW_PAD_Y = 3.0F;
    private static final float ACTIVE_ROW_RADIUS = 6.0F;
    private final Module module;
    private final ThemeManager themes;
    private final ClickGuiState state;
    private final String key;
    private final List<SettingWidget> widgets = new ArrayList<>();
    private final Animation hover = new Animation(140.0F, 0.0F);
    private final Animation enable = new Animation(160.0F, 0.0F);
    private final Animation expand;
    private float x, y, width;
    /** Full settings body height from last render — used for click hit-tests. */
    private float lastSettingsHeight;

    public ModuleEntry(Module module, ThemeManager themes, ClickGuiState state) {
        this.module = module;
        this.themes = themes;
        this.state = state;
        this.key = module.getName() + "@" + module.getCategory().name();
        this.expand = new Animation(190.0F, state.isExpanded(this.key) ? 1.0F : 0.0F);
        this.enable.snapTo(module.isEnabled() ? 1.0F : 0.0F);
        for (Setting<?> setting : module.getSettings()) {
            if (setting instanceof BooleanSetting b) widgets.add(new BooleanWidget(themes, b));
            else if (setting instanceof SliderSetting s) widgets.add(new SliderWidget(themes, s));
            else if (setting instanceof ModeSetting m) widgets.add(new ModeWidget(themes, m));
            else if (setting instanceof ColorSetting c) widgets.add(new ColorWidget(themes, c));
            else if (setting instanceof BlockListSetting bl) widgets.add(new BlockListWidget(themes, bl));
            else if (setting instanceof IconListSetting il) widgets.add(new IconListWidget(themes, il));
            else if (setting instanceof StringSetting str) widgets.add(new StringWidget(themes, str));
            else if (setting instanceof KeybindSetting k) widgets.add(new KeybindWidget(themes, k));
        }
        widgets.add(new KeybindWidget(themes, module.getKeybind()));
    }

    public Module getModule() { return module; }

    public void setBounds(float x, float y, float width) {
        this.x = x;
        this.y = y;
        this.width = width;
    }

    private float settingsHeight(NVGRenderer vg) {
        float widgetW = Math.max(24.0F, width - 24.0F);
        float h = 6.0F;
        for (SettingWidget widget : widgets) {
            if (widget.isVisible()) {
                widget.setBounds(x + 12.0F, 0.0F, widgetW);
                h += widget.height(vg) + 3.0F;
            }
        }
        return h + 3.0F;
    }

    public float height(NVGRenderer vg) {
        expand.setTarget(state.isExpanded(key) ? 1.0F : 0.0F);
        float t = expand.value();
        return ROW_H + (t <= 0.005F ? 0.0F : t * settingsHeight(vg));
    }

    public void render(NVGRenderer vg, float mx, float my, float fadeAlpha) {
        Theme theme = themes.current();
        boolean hovered = mx >= x && mx <= x + width && my >= y && my <= y + ROW_H;
        if (hovered && hover.getTarget() < 0.5F) UiSounds.hover();
        hover.setTarget(hovered ? 1.0F : 0.0F);
        enable.setTarget(module.isEnabled() ? 1.0F : 0.0F);
        expand.setTarget(state.isExpanded(key) ? 1.0F : 0.0F);
        float hoverT = hover.value();
        float enableT = enable.value();
        float expandT = expand.value();
        vg.save();
        vg.alpha(fadeAlpha);
        if (enableT > 0.01F) {
            float ax = x + ACTIVE_ROW_PAD_X;
            float ay = y + ACTIVE_ROW_PAD_Y;
            float aw = width - ACTIVE_ROW_PAD_X * 2.0F;
            float ah = ROW_H - ACTIVE_ROW_PAD_Y * 2.0F;
            vg.rect(ax, ay, aw, ah, ACTIVE_ROW_RADIUS, theme.moduleRowActiveFill(enableT));
            vg.rectOutline(ax, ay, aw, ah, ACTIVE_ROW_RADIUS, 0.55F,
                    Colors.withAlpha(theme.accent(), enableT * 0.11F));
        }
        if (hoverT > 0.01F) {
            float hoverStrength = enableT > 0.5F ? 0.5F : 1.0F;
            vg.rect(x, y, width, ROW_H, 0.0F, theme.rowHover(hoverT * hoverStrength));
        }
        vg.line(x + 8.0F, y + ROW_H, x + width - 8.0F, y + ROW_H, 0.55F, theme.divider());
        float textY = y + 15.0F;
        int baseText = Colors.lerp(theme.textMuted(), theme.textPrimary(), hoverT);
        int activeText = theme.accentSoft();
        vg.text(module.getName(), x + 10.0F, textY, 14.0F, Colors.lerp(baseText, activeText, enableT));
        PillToggle.render(vg, x + width - 10.0F, textY, enableT, theme);
        if (expandT > 0.005F) {
            float settingsH = settingsHeight(vg);
            lastSettingsHeight = settingsH;
            settingsH *= expandT;
            vg.save();
            vg.scissor(x, y + ROW_H, width, settingsH);
            vg.alpha(expandT);
            vg.line(x + 10.0F, y + ROW_H + 3.0F, x + width - 10.0F, y + ROW_H + 3.0F, 0.55F, theme.divider());
            float wy = y + ROW_H + 10.0F;
            for (SettingWidget widget : widgets) {
                if (widget.isVisible()) {
                    widget.setBounds(x + 12.0F, wy, width - 24.0F);
                    widget.render(vg, mx, my);
                    wy += widget.height(vg) + 3.0F;
                }
            }
            vg.restore();
        }
        vg.restore();
    }

    public void collapseVisuals() {
        expand.snapTo(0.0F);
        expand.setTarget(0.0F);
    }

    public boolean mouseClickedHeader(float mx, float my, int button) {
        if (mx < x || mx > x + width || my < y || my > y + ROW_H) {
            return false;
        }
        if (button == 0) {
            module.toggle();
            enable.setTarget(module.isEnabled() ? 1.0F : 0.0F);
            UiSounds.toggle(module.isEnabled());
        } else if (button == 1) {
            boolean wantOpen = !state.isExpanded(key);
            if (wantOpen) {
                state.expandOnly(key);
            } else {
                state.setExpanded(key, false);
            }
            expand.setTarget(wantOpen ? 1.0F : 0.0F);
            UiSounds.select();
        }
        return true;
    }

    public boolean mouseClickedSettings(float mx, float my, int button) {
        if (!state.isExpanded(key)) {
            return false;
        }
        float bodyH = lastSettingsHeight * expand.value();
        if (bodyH <= 0.5F || mx < x || mx > x + width || my < y + ROW_H || my > y + ROW_H + bodyH) {
            return false;
        }
        float wy = y + ROW_H + 10.0F;
        for (SettingWidget widget : widgets) {
            if (widget.isVisible()) {
                widget.setBounds(x + 12.0F, wy, width - 24.0F);
                if (widget.mouseClicked(mx, my, button)) {
                    return true;
                }
                wy += widget.layoutHeight() + 3.0F;
            }
        }
        return false;
    }

    public boolean mouseClicked(float mx, float my, int button) {
        if (mouseClickedHeader(mx, my, button)) {
            return true;
        }
        return mouseClickedSettings(mx, my, button);
    }

    public void mouseDragged(float mx, float my) {
        float wy = y + ROW_H + 10.0F;
        for (SettingWidget widget : widgets) {
            if (widget.isVisible()) {
                widget.setBounds(x + 12.0F, wy, width - 24.0F);
                widget.mouseDragged(mx, my);
                wy += widget.layoutHeight() + 3.0F;
            }
        }
    }

    public void mouseReleased() {
        for (SettingWidget widget : widgets) {
            widget.mouseReleased();
        }
    }

    public boolean keyPressed(int keyCode) {
        for (SettingWidget widget : widgets) {
            if (widget.keyPressed(keyCode)) return true;
        }
        return false;
    }

    public boolean charTyped(int codepoint) {
        for (SettingWidget widget : widgets) {
            if (widget.charTyped(codepoint)) return true;
        }
        return false;
    }

    public boolean isListening() {
        for (SettingWidget widget : widgets) {
            if (widget.isListening()) return true;
        }
        return false;
    }

    public boolean isDraggingWidget() {
        for (SettingWidget widget : widgets) {
            if (widget.isDragging()) return true;
        }
        return false;
    }
}
