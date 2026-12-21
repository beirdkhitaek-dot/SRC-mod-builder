package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.module.Module;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.client.HudModule;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.anim.Easing;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Enabled-modules HUD — flat text rows with a short outer tick (not 67-style
 * filled bars + glowing side strips).
 */
public class ArrayListHud extends HudComponent {
    // Intrinsic sizes match the former ~1.18 HUD scale look, so scale 1.0 is the default.
    private static final float ENTRY_HEIGHT = 20.65F;
    private static final float FONT_SIZE = 15.93F;
    private static final float TICK_W = 3.54F;
    private static final float GAP = 3.54F; // text ↔ accent tick
    private static final float PAD_OUTER = 5.9F; // wash past text on the far side
    private final ModuleManager modules;
    private final ThemeManager themes;
    private final Map<Module, Animation> slide = new HashMap<>();

    public ArrayListHud(ModuleManager modules, HudModule hudModule, ThemeManager themes, BooleanSupplier visible) {
        super("arraylist", 1.0F, 0.008F, visible);
        this.modules = modules;
        this.themes = themes;
    }

    private float rowWidth(float textW) {
        return textW + PAD_OUTER + GAP + TICK_W;
    }

    private List<Module> animatedEntries(NVGRenderer vg) {
        List<Module> list = new ArrayList<>();
        for (Module module : modules.all()) {
            if (!module.showsInArrayList()) {
                continue;
            }
            Animation anim = slide.computeIfAbsent(module, m -> new Animation(220.0F, m.isEnabled() ? 1.0F : 0.0F, Easing.EASE_OUT_CUBIC));
            anim.setTarget(module.isEnabled() ? 1.0F : 0.0F);
            if (module.isEnabled() || anim.value() > 0.01F) {
                list.add(module);
            }
        }
        list.sort(Comparator.comparingDouble((Module m) -> vg.textWidth(m.getName(), FONT_SIZE)).reversed());
        return list;
    }

    @Override
    public float measureWidth(NVGRenderer vg) {
        float max = 40.0F;
        for (Module m : animatedEntries(vg)) {
            max = Math.max(max, rowWidth(vg.textWidth(m.getName(), FONT_SIZE)));
        }
        return max;
    }

    @Override
    public float measureHeight(NVGRenderer vg) {
        float h = 0.0F;
        for (Module m : animatedEntries(vg)) {
            h += ENTRY_HEIGHT * slide.get(m).value();
        }
        return Math.max(ENTRY_HEIGHT, h);
    }

    @Override
    public void render(NVGRenderer vg, float x, float y, float w, float h) {
        Theme theme = themes.current();
        boolean right = rightAnchored();
        float rowY = y;
        for (Module m : animatedEntries(vg)) {
            float t = slide.get(m).value();
            if (t <= 0.01F) {
                continue;
            }
            // Slightly brighter accent so the edge tick reads clearly.
            int accent = Colors.lerp(theme.accent(), Colors.rgb(255, 255, 255), 0.18F);
            float textW = vg.textWidth(m.getName(), FONT_SIZE);
            float barW = rowWidth(textW);
            float slideOff = (1.0F - t) * (barW + 10.0F) * (right ? 1 : -1);
            float barX = Math.round((right ? x + w - barW : x) + slideOff);
            float rowTop = Math.round(rowY);
            // Wash/tick share the same inset box; text uses middle align + tiny optical nudge.
            float boxY = rowTop + 1.0F;
            float boxH = ENTRY_HEIGHT - 2.0F;
            float textY = boxY + boxH * 0.5F + 0.5F;
            vg.save();
            vg.alpha(t);
            // Soft wash — ~7.5% more opaque than prior 0.42.
            vg.rect(barX, boxY, barW, boxH, 2.0F, HudWash.FILL);
            float tickX = right ? barX + barW - TICK_W : barX;
            // Full-height tick for a stronger edge mark.
            vg.rect(tickX, boxY, TICK_W, boxH, 0.6F, Colors.withAlpha(accent, 1.0F));
            float textX = Math.round(right ? tickX - GAP - textW : barX + TICK_W + GAP);
            vg.text(m.getName(), textX, textY, FONT_SIZE, theme.textPrimary());
            vg.restore();
            rowY += ENTRY_HEIGHT * t;
        }
    }
}
