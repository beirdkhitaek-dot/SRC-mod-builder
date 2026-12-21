package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

public class KeystrokesHud extends HudComponent {
    private static final float KEY = 26.0F;
    private static final float GAP = 3.0F;
    private static final float FONT = 12.5F;
    private final ThemeManager themes;
    private final Map<String, Animation> press = new HashMap<>();

    public KeystrokesHud(ThemeManager themes, BooleanSupplier visible) {
        super("keystrokes", 0.03F, 0.72F, visible);
        this.themes = themes;
    }

    @Override
    public float measureWidth(NVGRenderer vg) {
        return 84.0F;
    }

    @Override
    public float measureHeight(NVGRenderer vg) {
        return 55.0F + 29.0F + 18.6F;
    }

    private float pressT(String id, boolean down) {
        Animation anim = press.computeIfAbsent(id, k -> new Animation(110.0F, 0.0F));
        anim.setTarget(down ? 1.0F : 0.0F);
        return anim.value();
    }

    private void key(NVGRenderer vg, Theme theme, String id, String label, boolean down, float x, float y, float w, float h) {
        float t = pressT(id, down);
        int bg = Colors.lerp(HudWash.FILL, Colors.withAlpha(theme.accent(), 0.55F), t);
        vg.rect(x, y, w, h, HudWash.RADIUS, bg);
        int fg = Colors.lerp(theme.textMuted(), Colors.rgb(255, 255, 255), t);
        vg.text(label, x + (w - vg.textWidth(label, FONT)) / 2.0F, y + h / 2.0F, FONT, fg);
    }

    @Override
    public void render(NVGRenderer vg, float x, float y, float w, float h) {
        Theme theme = themes.current();
        Options options = Minecraft.getInstance().options;
        key(vg, theme, "w", "W", isDown(options.keyUp), x + KEY + GAP, y, KEY, KEY);
        float row = y + 29.0F;
        key(vg, theme, "a", "A", isDown(options.keyLeft), x, row, KEY, KEY);
        key(vg, theme, "s", "S", isDown(options.keyDown), x + KEY + GAP, row, KEY, KEY);
        key(vg, theme, "d", "D", isDown(options.keyRight), x + 58.0F, row, KEY, KEY);
        row += 29.0F;
        float half = (w - GAP) / 2.0F;
        key(vg, theme, "lmb", "LMB", isDown(options.keyAttack), x, row, half, KEY);
        key(vg, theme, "rmb", "RMB", isDown(options.keyUse), x + half + GAP, row, half, KEY);
        row += 29.0F;
        float spaceT = pressT("space", isDown(options.keyJump));
        float sh = 15.6F;
        int bg = Colors.lerp(HudWash.FILL, Colors.withAlpha(theme.accent(), 0.55F), spaceT);
        vg.rect(x, row, w, sh, HudWash.RADIUS, bg);
        vg.rect(x + w * 0.25F, row + sh / 2.0F - 1.25F, w * 0.5F, 2.5F, 1.25F, Colors.lerp(theme.textMuted(), Colors.rgb(255, 255, 255), spaceT));
    }

    private static boolean isDown(KeyMapping mapping) {
        return mapping.isDown();
    }
}
