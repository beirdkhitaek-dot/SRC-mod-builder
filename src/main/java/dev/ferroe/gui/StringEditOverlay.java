package dev.ferroe.gui;

import dev.ferroe.gui.util.TextEditSupport;
import dev.ferroe.gui.util.UiButtons;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.StringSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;

/**
 * Modal string editor — same family as ConfigPanel import / block picker overlays.
 */
public class StringEditOverlay {
    private static final float CARD_W = 420.0F;
    private static final float CARD_H = 168.0F;

    private final Animation openAnim = new Animation(140.0F, 0.0F);
    private final ThemeManager themes;
    private StringSetting setting;
    private final StringBuilder buffer = new StringBuilder();
    private String original = "";
    private final boolean[] selectAll = {false};
    private boolean open;

    private float cardX;
    private float cardY;
    private float fieldX;
    private float fieldY;
    private float fieldW;
    private float fieldH;
    private float closeX;
    private float closeY;
    private float closeSize;
    private float cancelX;
    private float cancelY;
    private float cancelW;
    private float cancelH;
    private float saveX;
    private float saveY;
    private float saveW;
    private float saveH;

    public StringEditOverlay(ThemeManager themes) {
        this.themes = themes;
    }

    public boolean isOpen() {
        return open;
    }

    public boolean isListening() {
        return open;
    }

    public void open(StringSetting setting) {
        this.setting = setting;
        this.original = setting.get() != null ? setting.get() : "";
        this.buffer.setLength(0);
        this.buffer.append(this.original);
        this.selectAll[0] = false;
        this.open = true;
        this.openAnim.setTarget(1.0F);
        UiSounds.select();
    }

    public void cancel() {
        if (setting != null) {
            setting.set(original);
        }
        close();
    }

    public void save() {
        if (setting != null) {
            setting.set(buffer.toString());
            UiSounds.toggle(true);
        }
        close();
    }

    private void close() {
        open = false;
        openAnim.setTarget(0.0F);
        setting = null;
        buffer.setLength(0);
        selectAll[0] = false;
        UiSounds.guiClose();
    }

    public void render(NVGRenderer vg, float mx, float my, float uiWidth, float uiHeight) {
        float t = openAnim.value();
        if (t <= 0.002F && !open) {
            return;
        }
        Theme theme = themes.current();
        cardX = (uiWidth - CARD_W) / 2.0F;
        cardY = (uiHeight - CARD_H) / 2.0F;

        vg.save();
        vg.alpha(t);
        vg.rect(0.0F, 0.0F, uiWidth, uiHeight, 0.0F, Colors.withAlpha(0x06060E, 0.55F));

        vg.rectVaryingGradient(cardX, cardY, CARD_W, CARD_H, 14.0F, 14.0F, 14.0F, 14.0F,
                theme.headerTop(), theme.background());
        vg.rectOutline(cardX, cardY, CARD_W, CARD_H, 14.0F, 1.3F, Colors.withAlpha(theme.accentBright(), 0.55F));

        String title = setting != null ? setting.getName() : "Edit";
        vg.textGradient(title, cardX + 18.0F, cardY + 26.0F, 15.0F, theme.accentBright(), theme.accent());

        closeSize = 14.0F;
        closeX = cardX + CARD_W - 18.0F - closeSize;
        closeY = cardY + 14.0F;
        boolean closeHover = hit(mx, my, closeX - 4.0F, closeY - 4.0F, closeSize + 8.0F, closeSize + 8.0F);
        if (closeHover) {
            vg.rect(closeX - 5.0F, closeY - 5.0F, closeSize + 10.0F, closeSize + 10.0F, 6.0F,
                    Colors.withAlpha(theme.accent(), 0.18F));
        }
        vg.cross(closeX, closeY, closeSize, 1.8F, closeHover ? theme.accentBright() : theme.textMuted());

        fieldX = cardX + 18.0F;
        fieldY = cardY + 52.0F;
        fieldW = CARD_W - 36.0F;
        fieldH = 32.0F;
        vg.rect(fieldX, fieldY, fieldW, fieldH, 10.0F, Colors.withAlpha(0xFF000000, 0.55F));
        vg.rectOutline(fieldX, fieldY, fieldW, fieldH, 10.0F, 1.2F, Colors.withAlpha(theme.accentBright(), 0.85F));

        float textX = fieldX + 12.0F;
        float textY = fieldY + fieldH / 2.0F;
        int maxLen = setting != null ? setting.getMaxLength() : 256;
        String shown = buffer.toString();
        if (shown.isEmpty()) {
            String ph = setting != null ? setting.getPlaceholder() : "";
            vg.text(ph, textX, textY, 13.0F, theme.textDisabled());
        } else {
            float tw = vg.textWidth(shown, 13.0F);
            if (selectAll[0]) {
                vg.rect(textX - 2.0F, textY - 8.0F, tw + 4.0F, 16.0F, 3.0F, Colors.withAlpha(theme.accent(), 0.35F));
            }
            vg.text(shown, textX, textY, 13.0F, theme.textPrimary());
        }
        if (!selectAll[0] && System.nanoTime() / 400_000_000L % 2L == 0L) {
            float tw = shown.isEmpty() ? 0.0F : vg.textWidth(shown, 13.0F);
            vg.rect(textX + tw + 1.5F, textY - 7.0F, 1.4F, 14.0F, 0.7F, theme.accentBright());
        }

        float btnH = 28.0F;
        float btnY = cardY + CARD_H - 18.0F - btnH;
        float btnFont = 12.0F;
        cancelW = UiButtons.width(vg, "Cancel", btnFont);
        saveW = UiButtons.width(vg, "Save", btnFont);
        saveX = cardX + CARD_W - 18.0F - saveW;
        saveY = btnY;
        saveH = btnH;
        cancelX = saveX - 10.0F - cancelW;
        cancelY = btnY;
        cancelH = btnH;

        boolean cancelHover = hit(mx, my, cancelX, cancelY, cancelW, cancelH);
        boolean saveHover = hit(mx, my, saveX, saveY, saveW, saveH);
        drawButton(vg, theme, cancelX, cancelY, cancelW, cancelH, "Cancel", btnFont, false, cancelHover);
        drawButton(vg, theme, saveX, saveY, saveW, saveH, "Save", btnFont, true, saveHover);

        vg.restore();
    }

    public boolean mouseClicked(float mx, float my, int button) {
        if (!open || button != 0) {
            return open;
        }
        if (hit(mx, my, closeX - 4.0F, closeY - 4.0F, closeSize + 8.0F, closeSize + 8.0F)) {
            cancel();
            return true;
        }
        if (hit(mx, my, cancelX, cancelY, cancelW, cancelH)) {
            cancel();
            return true;
        }
        if (hit(mx, my, saveX, saveY, saveW, saveH)) {
            save();
            return true;
        }
        if (hit(mx, my, fieldX, fieldY, fieldW, fieldH)) {
            selectAll[0] = false;
            UiSounds.select();
            return true;
        }
        if (mx < cardX || mx > cardX + CARD_W || my < cardY || my > cardY + CARD_H) {
            cancel();
            return true;
        }
        return true;
    }

    public boolean keyPressed(int keyCode) {
        if (!open || setting == null) {
            return false;
        }
        if (keyCode == 256) {
            cancel();
            return true;
        }
        if (keyCode == 257 || keyCode == 335) {
            save();
            return true;
        }
        TextEditSupport.handleKey(buffer, setting.getMaxLength(), selectAll, keyCode);
        return true;
    }

    public boolean charTyped(int codepoint) {
        if (!open || setting == null) {
            return false;
        }
        return TextEditSupport.handleChar(buffer, setting.getMaxLength(), selectAll, codepoint);
    }

    private static void drawButton(NVGRenderer vg, Theme theme, float x, float y, float w, float h,
                                   String label, float font, boolean primary, boolean hover) {
        UiButtons.draw(vg, theme, x, y, w, h, label, font,
                primary ? UiButtons.Style.PRIMARY : UiButtons.Style.SECONDARY, hover);
    }

    private static boolean hit(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
