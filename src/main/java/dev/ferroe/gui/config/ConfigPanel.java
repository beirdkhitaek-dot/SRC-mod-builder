package dev.ferroe.gui.config;

import dev.ferroe.FerroeClient;
import dev.ferroe.config.ConfigStore;
import dev.ferroe.gui.util.TextEditSupport;
import dev.ferroe.gui.util.UiButtons;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;

public class ConfigPanel {
    private static final float CARD_W = 640.0F;
    private static final float HEADER_H = 90.0F;
    private static final float FOOTER_H = 52.0F;
    private static final float ROW_H = 52.0F;
    private static final float ROW_GAP = 6.0F;
    private static final int IMPORT_MAX_LEN = 65536;
    private static final int DANGER = Colors.rgb(239, 68, 68);
    private static final int DANGER_BRIGHT = Colors.rgb(248, 113, 113);
    private static final ExecutorService IO_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ferroe-config-io");
        t.setDaemon(true);
        return t;
    });

    private final Animation openAnim = new Animation(160.0F, 0.0F);
    private boolean open;
    private float cardX;
    private float cardY;
    private float cardH;
    private final List<Hit> hits = new ArrayList<>();
    private float closeX;
    private float closeY;
    private float closeSize;
    private int selectedSlot = 0;
    private int renamingSlot = -1;
    private final StringBuilder renameBuffer = new StringBuilder();
    private final boolean[] renameSelectAll = {false};
    private int importingSlot = -1;
    private final StringBuilder importBuffer = new StringBuilder();
    private final boolean[] importSelectAll = {false};
    private String importError = null;
    private Confirm pendingConfirm;
    private float confirmOkX;
    private float confirmOkY;
    private float confirmOkW;
    private float confirmOkH;
    private float confirmCancelX;
    private float confirmCancelY;
    private float confirmCancelW;
    private float confirmCancelH;
    private float confirmCardX;
    private float confirmCardY;
    private float confirmCardW;
    private float confirmCardH;
    private float importFieldX;
    private float importFieldY;
    private float importFieldW;
    private float importFieldH;
    private float importPasteX;
    private float importPasteY;
    private float importPasteW;
    private float importPasteH;

    public boolean isOpen() {
        return open;
    }

    public void open() {
        open = true;
        openAnim.setTarget(1.0F);
        ConfigStore store = store();
        if (store != null) {
            int active = store.activeIndex();
            selectedSlot = active >= 0 ? active : 0;
        } else {
            selectedSlot = 0;
        }
    }

    public void close() {
        open = false;
        openAnim.setTarget(0.0F);
        cancelRename();
        cancelImport();
        pendingConfirm = null;
    }

    public boolean isListening() {
        return open && (renamingSlot >= 0 || importingSlot >= 0);
    }

    private ConfigStore store() {
        return FerroeClient.configStore();
    }

    public void render(NVGRenderer vg, float mx, float my, float uiWidth, float uiHeight) {
        float t = openAnim.value();
        if (t <= 0.002F && !open) {
            return;
        }
        Theme theme = FerroeClient.themes().current();
        vg.rect(0.0F, 0.0F, uiWidth, uiHeight, 0.0F, Colors.withAlpha(Colors.rgb(7, 7, 15), 0.55F * t));
        vg.save();
        vg.alpha(t);
        float scale = 0.97F + 0.03F * t;
        vg.translate(uiWidth / 2.0F, uiHeight / 2.0F);
        vg.scale(scale);
        vg.translate(-uiWidth / 2.0F, -uiHeight / 2.0F);
        ConfigStore store = store();
        cardH = HEADER_H + ConfigStore.SLOT_COUNT * (ROW_H + ROW_GAP) + FOOTER_H + 16.0F;
        cardX = (uiWidth - CARD_W) / 2.0F;
        cardY = (uiHeight - cardH) / 2.0F;
        vg.rectVaryingGradient(cardX, cardY, CARD_W, cardH, 10.0F, 10.0F, 10.0F, 10.0F, theme.background(), theme.backgroundTo());
        vg.rectOutline(cardX, cardY, CARD_W, cardH, 10.0F, 1.1F, Colors.withAlpha(theme.accent(), 0.28F));
        vg.rect(cardX + 1.0F, cardY + HEADER_H - 1.0F, CARD_W - 2.0F, 1.0F, 0.0F, Colors.withAlpha(theme.accent(), 0.18F));
        hits.clear();
        renderHeader(vg, theme, mx, my);
        float rowY = cardY + HEADER_H + 8.0F;
        for (int i = 0; i < ConfigStore.SLOT_COUNT; i++) {
            boolean active = store.activeIndex() == i;
            boolean selected = selectedSlot == i;
            renderSlot(vg, theme, store.slot(i), cardX + 16.0F, rowY, CARD_W - 32.0F, mx, my, active, selected);
            rowY += ROW_H + ROW_GAP;
        }
        renderFooter(vg, theme, store, mx, my);
        if (importingSlot >= 0) {
            renderImportDialog(vg, theme, mx, my, uiWidth, uiHeight);
        } else if (pendingConfirm != null) {
            renderConfirm(vg, theme, mx, my, uiWidth, uiHeight);
        }
        vg.restore();
    }

    private void renderHeader(NVGRenderer vg, Theme theme, float mx, float my) {
        vg.text("CONFIGS", cardX + 18.0F, cardY + 22.0F, 16.0F, theme.accentBright());
        closeSize = 12.0F;
        closeX = cardX + CARD_W - 18.0F - closeSize;
        closeY = cardY + 16.0F;
        boolean hover = mx >= closeX - 4.0F && mx <= closeX + closeSize + 4.0F && my >= closeY - 4.0F && my <= closeY + closeSize + 4.0F;
        if (hover) {
            vg.rect(closeX - 4.0F, closeY - 4.0F, closeSize + 8.0F, closeSize + 8.0F, 3.0F, Colors.withAlpha(theme.accent(), 0.16F));
        }
        vg.cross(closeX, closeY, closeSize, 1.6F, hover ? theme.accentBright() : theme.textMuted());
    }

    private void renderSlot(NVGRenderer vg, Theme theme, ConfigStore.Slot slot, float x, float y, float w, float mx, float my, boolean active, boolean selected) {
        boolean rowHover = mx >= x && mx <= x + w && my >= y && my <= y + ROW_H;
        boolean highlight = selected || active;
        vg.rect(x, y, w, ROW_H, 4.0F, Colors.withAlpha(theme.surfaceBody(), rowHover || highlight ? 0.98F : 0.88F));
        vg.rectOutline(x, y, w, ROW_H, 4.0F, 1.0F, Colors.withAlpha(theme.accent(), selected ? 0.50F : (active ? 0.32F : (rowHover ? 0.22F : 0.10F))));
        if (selected) {
            vg.rect(x, y + 5.0F, 2.5F, ROW_H - 10.0F, 1.2F, theme.accentBright());
        } else if (active) {
            vg.rect(x, y + 5.0F, 2.5F, ROW_H - 10.0F, 1.2F, Colors.withAlpha(theme.accent(), 0.55F));
        }
        float nameX = x + 14.0F;
        int nameColor = selected ? theme.accentSoft() : theme.textPrimary();
        if (renamingSlot == slot.index()) {
            renderRenameField(vg, theme, nameX, y + 10.0F, 220.0F);
        } else {
            vg.textTruncated(slot.name(), nameX, y + 20.0F, 14.0F, nameColor, 280.0F);
        }
        String status = renamingSlot == slot.index() ? "Enter to confirm · Esc to cancel" : (slot.filled() ? "Saved · " + relativeTime(slot.savedAt()) : "Empty slot");
        vg.text(status, nameX, y + 36.0F, 10.5F, theme.textMuted());
        layoutRowActions(vg, theme, slot, x + w - 12.0F, y, mx, my);
        hits.add(new Hit(Action.SELECT, slot.index(), x, y, w, ROW_H));
    }

    private void renderRenameField(NVGRenderer vg, Theme theme, float x, float y, float w) {
        float h = 18.0F;
        vg.rect(x, y, w, h, 4.0F, Colors.withAlpha(0xFF000000, 0.5F));
        vg.rectOutline(x, y, w, h, 4.0F, 1.1F, Colors.withAlpha(theme.accentBright(), 0.9F));
        float tx = x + 8.0F;
        float ty = y + h / 2.0F;
        float tw = vg.text(renameBuffer.toString(), tx, ty, 12.0F, theme.textPrimary());
        if (System.nanoTime() / 400_000_000L % 2L == 0L) {
            vg.rect(tx + tw + 1.5F, ty - 6.0F, 1.4F, 12.0F, 0.7F, theme.accentBright());
        }
    }

    private void layoutRowActions(NVGRenderer vg, Theme theme, ConfigStore.Slot slot, float rowRight, float rowY, float mx, float my) {
        if (!slot.filled()) {
            return;
        }
        float h = 24.0F;
        float gap = 6.0F;
        float font = 11.5F;
        float loadW = UiButtons.width(vg, "Load", font);
        float deleteW = UiButtons.width(vg, "Delete", font);
        float bx = rowRight - loadW - gap - deleteW;
        float by = rowY + (ROW_H - h) / 2.0F;

        boolean loadHover = hit(mx, my, bx, by, loadW, h);
        drawButton(vg, theme, bx, by, loadW, h, "Load", font, true, loadHover, false);
        hits.add(new Hit(Action.ACTIVATE, slot.index(), bx, by, loadW, h));
        bx += loadW + gap;

        boolean delHover = hit(mx, my, bx, by, deleteW, h);
        drawButton(vg, theme, bx, by, deleteW, h, "Delete", font, false, delHover, true);
        hits.add(new Hit(Action.DELETE, slot.index(), bx, by, deleteW, h));
    }

    private void renderFooter(NVGRenderer vg, Theme theme, ConfigStore store, float mx, float my) {
        float fy = cardY + cardH - FOOTER_H;
        vg.rect(cardX + 1.0F, fy, CARD_W - 2.0F, 1.0F, 0.0F, Colors.withAlpha(theme.accent(), 0.16F));

        ConfigStore.Slot slot = store.slot(Math.clamp(selectedSlot, 0, ConfigStore.SLOT_COUNT - 1));
        float h = 26.0F;
        float font = 11.5F;
        float gap = 6.0F;
        float by = fy + (FOOTER_H - h) / 2.0F;
        float sideGap = 14.0F;

        float resetW = UiButtons.width(vg, "Reset", font);
        float resetX = cardX + (CARD_W - resetW) / 2.0F;

        float saveW = UiButtons.width(vg, "Save", font);
        float importW = UiButtons.width(vg, "Import", font);
        float leftClusterW = saveW + gap + importW;
        float leftX = resetX - sideGap - leftClusterW;

        float renameW = UiButtons.width(vg, "Rename", font);
        float rightX = resetX + resetW + sideGap;

        drawFooterBtn(vg, theme, leftX, by, saveW, h, "Save", font, Action.SAVE, slot.index(), true, true, mx, my);
        drawFooterBtn(vg, theme, leftX + saveW + gap, by, importW, h, "Import", font, Action.IMPORT, slot.index(), false, true, mx, my);

        boolean resetHover = hit(mx, my, resetX, by, resetW, h);
        drawButton(vg, theme, resetX, by, resetW, h, "Reset", font, false, resetHover, true);
        hits.add(new Hit(Action.RESET, -1, resetX, by, resetW, h));

        drawFooterBtn(vg, theme, rightX, by, renameW, h, "Rename", font, Action.RENAME, slot.index(), false, true, mx, my);
    }

    private void drawFooterBtn(
            NVGRenderer vg,
            Theme theme,
            float x,
            float y,
            float w,
            float h,
            String label,
            float font,
            Action action,
            int slot,
            boolean primary,
            boolean enabled,
            float mx,
            float my) {
        if (enabled) {
            boolean hover = hit(mx, my, x, y, w, h);
            drawButton(vg, theme, x, y, w, h, label, font, primary, hover, false);
            hits.add(new Hit(action, slot, x, y, w, h));
        } else {
            vg.rect(x, y, w, h, 4.0F, Colors.withAlpha(0xFF000000, 0.22F));
            vg.rectOutline(x, y, w, h, 4.0F, 1.0F, Colors.withAlpha(theme.textDisabled(), 0.35F));
            vg.text(label, x + (w - vg.textWidth(label, font)) / 2.0F, y + h / 2.0F - 1.0F, font, theme.textDisabled());
        }
    }

    private void drawButton(NVGRenderer vg, Theme theme, float x, float y, float w, float h, String label, float font, boolean primary, boolean hover, boolean danger) {
        UiButtons.Style style = danger ? UiButtons.Style.DANGER : (primary ? UiButtons.Style.PRIMARY : UiButtons.Style.SECONDARY);
        UiButtons.draw(vg, theme, x, y, w, h, label, font, style, hover);
    }

    private void renderImportDialog(NVGRenderer vg, Theme theme, float mx, float my, float uiWidth, float uiHeight) {
        vg.rect(cardX, cardY, CARD_W, cardH, 10.0F, Colors.withAlpha(Colors.rgb(7, 7, 15), 0.55F));
        confirmCardW = 380.0F;
        confirmCardH = importError != null ? 188.0F : 168.0F;
        confirmCardX = (uiWidth - confirmCardW) / 2.0F;
        confirmCardY = (uiHeight - confirmCardH) / 2.0F;
        vg.rectVaryingGradient(confirmCardX, confirmCardY, confirmCardW, confirmCardH, 8.0F, 8.0F, 8.0F, 8.0F, theme.headerTop(), theme.background());
        vg.rectOutline(confirmCardX, confirmCardY, confirmCardW, confirmCardH, 8.0F, 1.1F, Colors.withAlpha(theme.accent(), 0.40F));
        vg.text("Import config JSON", confirmCardX + 18.0F, confirmCardY + 28.0F, 15.0F, theme.textPrimary());

        importFieldX = confirmCardX + 18.0F;
        importFieldY = confirmCardY + 64.0F;
        importFieldH = 28.0F;
        importPasteW = UiButtons.width(vg, "Paste", 11.0F);
        importPasteH = importFieldH;
        importPasteX = confirmCardX + confirmCardW - 18.0F - importPasteW;
        importPasteY = importFieldY;
        importFieldW = importPasteX - importFieldX - 8.0F;
        vg.rect(importFieldX, importFieldY, importFieldW, importFieldH, 4.0F, Colors.withAlpha(0xFF000000, 0.55F));
        vg.rectOutline(importFieldX, importFieldY, importFieldW, importFieldH, 4.0F, 1.1F,
                Colors.withAlpha(importError != null ? DANGER_BRIGHT : theme.accentBright(), 0.85F));
        String shown = importBuffer.toString();
        if (shown.length() > 42) {
            shown = shown.substring(0, 42) + "…";
        }
        float tx = importFieldX + 10.0F;
        float ty = importFieldY + importFieldH / 2.0F;
        if (importBuffer.isEmpty()) {
            vg.text("Paste config JSON", tx, ty, 12.0F, theme.textDisabled());
        } else {
            vg.text(shown, tx, ty, 12.5F, theme.textPrimary());
        }
        if (System.nanoTime() / 400_000_000L % 2L == 0L) {
            float tw = importBuffer.isEmpty() ? 0.0F : vg.textWidth(shown, 12.5F);
            vg.rect(tx + tw + 1.5F, ty - 7.0F, 1.4F, 14.0F, 0.7F, theme.accentBright());
        }

        boolean pasteHover = hit(mx, my, importPasteX, importPasteY, importPasteW, importPasteH);
        drawButton(vg, theme, importPasteX, importPasteY, importPasteW, importPasteH, "Paste", 11.0F, false, pasteHover, false);

        if (importError != null) {
            vg.textTruncated(importError, confirmCardX + 18.0F, confirmCardY + 108.0F, 11.0F, DANGER_BRIGHT, confirmCardW - 36.0F);
        }

        float h = 28.0F;
        float btnFont = 11.5F;
        confirmOkW = UiButtons.width(vg, "Import", btnFont);
        confirmCancelW = UiButtons.width(vg, "Cancel", btnFont);
        confirmOkH = h;
        confirmCancelH = h;
        confirmOkX = confirmCardX + confirmCardW - 18.0F - confirmOkW;
        confirmOkY = confirmCardY + confirmCardH - h - 16.0F;
        confirmCancelX = confirmOkX - 8.0F - confirmCancelW;
        confirmCancelY = confirmOkY;
        boolean okHover = hit(mx, my, confirmOkX, confirmOkY, confirmOkW, confirmOkH);
        boolean cancelHover = hit(mx, my, confirmCancelX, confirmCancelY, confirmCancelW, confirmCancelH);
        drawButton(vg, theme, confirmCancelX, confirmCancelY, confirmCancelW, confirmCancelH, "Cancel", btnFont, false, cancelHover, false);
        drawButton(vg, theme, confirmOkX, confirmOkY, confirmOkW, confirmOkH, "Import", btnFont, true, okHover, false);
    }

    private void renderConfirm(NVGRenderer vg, Theme theme, float mx, float my, float uiWidth, float uiHeight) {
        vg.rect(cardX, cardY, CARD_W, cardH, 10.0F, Colors.withAlpha(Colors.rgb(7, 7, 15), 0.55F));
        confirmCardW = 340.0F;
        confirmCardH = 130.0F;
        confirmCardX = (uiWidth - confirmCardW) / 2.0F;
        confirmCardY = (uiHeight - confirmCardH) / 2.0F;
        boolean danger = pendingConfirm.action() == Action.DELETE || pendingConfirm.action() == Action.RESET;
        vg.rectVaryingGradient(confirmCardX, confirmCardY, confirmCardW, confirmCardH, 8.0F, 8.0F, 8.0F, 8.0F, theme.headerTop(), theme.background());
        vg.rectOutline(confirmCardX, confirmCardY, confirmCardW, confirmCardH, 8.0F, 1.1F, Colors.withAlpha(danger ? DANGER : theme.accent(), 0.40F));
        vg.text(pendingConfirm.title(), confirmCardX + 18.0F, confirmCardY + 30.0F, 15.0F, theme.textPrimary());
        vg.text(pendingConfirm.body(), confirmCardX + 18.0F, confirmCardY + 52.0F, 11.5F, theme.textMuted());
        float h = 28.0F;
        float btnFont = 11.5F;
        String okLabel = switch (pendingConfirm.action()) {
            case DELETE -> "Delete";
            case RESET -> "Reset";
            case IMPORT -> "Import";
            default -> "Overwrite";
        };
        confirmOkW = UiButtons.width(vg, okLabel, btnFont);
        confirmCancelW = UiButtons.width(vg, "Cancel", btnFont);
        confirmOkH = h;
        confirmCancelH = h;
        confirmOkX = confirmCardX + confirmCardW - 18.0F - confirmOkW;
        confirmOkY = confirmCardY + confirmCardH - h - 16.0F;
        confirmCancelX = confirmOkX - 8.0F - confirmCancelW;
        confirmCancelY = confirmOkY;
        boolean okHover = mx >= confirmOkX && mx <= confirmOkX + confirmOkW && my >= confirmOkY && my <= confirmOkY + h;
        boolean cancelHover = mx >= confirmCancelX && mx <= confirmCancelX + confirmCancelW && my >= confirmOkY && my <= confirmOkY + h;
        drawButton(vg, theme, confirmCancelX, confirmCancelY, confirmCancelW, confirmCancelH, "Cancel", btnFont, false, cancelHover, false);
        drawButton(vg, theme, confirmOkX, confirmOkY, confirmOkW, confirmOkH, okLabel, btnFont, true, okHover, danger);
    }

    public boolean mouseScrolled(float mx, float my, double scrollY) {
        return false;
    }

    public boolean mouseClicked(float mx, float my, int button) {
        if (!open) {
            return false;
        }
        if (button != 0) {
            return true;
        }
        try {
            if (renamingSlot >= 0) {
                commitRename();
            }
            if (importingSlot >= 0) {
                if (hit(mx, my, importPasteX, importPasteY, importPasteW, importPasteH)) {
                    pasteIntoImport();
                    UiSounds.select();
                    return true;
                }
                if (hit(mx, my, confirmOkX, confirmOkY, confirmOkW, confirmOkH)) {
                    submitImportDialog();
                    return true;
                }
                if (hit(mx, my, confirmCancelX, confirmCancelY, confirmCancelW, confirmCancelH)
                        || !hit(mx, my, confirmCardX, confirmCardY, confirmCardW, confirmCardH)) {
                    cancelImport();
                    UiSounds.select();
                }
                return true;
            }
            if (pendingConfirm != null) {
                if (hit(mx, my, confirmOkX, confirmOkY, confirmOkW, confirmOkH)) {
                    runConfirm();
                } else if (hit(mx, my, confirmCancelX, confirmCancelY, confirmCancelW, confirmCancelH)
                        || !hit(mx, my, confirmCardX, confirmCardY, confirmCardW, confirmCardH)) {
                    pendingConfirm = null;
                    UiSounds.select();
                }
                return true;
            }
            if (mx >= closeX - 5.0F && mx <= closeX + closeSize + 5.0F
                    && my >= closeY - 5.0F && my <= closeY + closeSize + 5.0F) {
                close();
                UiSounds.guiClose();
                return true;
            }
            for (Hit h : List.copyOf(hits)) {
                if (h.contains(mx, my)) {
                    dispatch(h.action, h.slot);
                    return true;
                }
            }
            if (mx < cardX || mx > cardX + CARD_W || my < cardY || my > cardY + cardH) {
                close();
                UiSounds.guiClose();
            }
        } catch (Throwable ignored) {
            pendingConfirm = null;
            renamingSlot = -1;
            importingSlot = -1;
        }
        return true;
    }

    public boolean keyPressed(int keyCode) {
        if (!open) {
            return false;
        }
        if (importingSlot >= 0) {
            if (keyCode == 256) {
                cancelImport();
                UiSounds.select();
                return true;
            }
            if (keyCode == 257 || keyCode == 335) {
                submitImportDialog();
                return true;
            }
            TextEditSupport.handleKey(importBuffer, IMPORT_MAX_LEN, importSelectAll, keyCode);
            return true;
        }
        if (renamingSlot >= 0) {
            if (keyCode == 256) {
                cancelRename();
                return true;
            }
            if (keyCode == 257 || keyCode == 335) {
                commitRename();
                return true;
            }
            TextEditSupport.handleKey(renameBuffer, 24, renameSelectAll, keyCode);
            return true;
        }
        if (pendingConfirm != null) {
            switch (keyCode) {
                case 256 -> {
                    pendingConfirm = null;
                    UiSounds.select();
                }
                case 257, 335 -> runConfirm();
            }
            return true;
        }
        if (keyCode == 256) {
            close();
            UiSounds.guiClose();
        }
        return true;
    }

    public boolean charTyped(int codepoint) {
        if (open && importingSlot >= 0) {
            TextEditSupport.handleChar(importBuffer, IMPORT_MAX_LEN, importSelectAll, codepoint);
            importError = null;
            return true;
        }
        if (open && renamingSlot >= 0) {
            TextEditSupport.handleChar(renameBuffer, 24, renameSelectAll, codepoint);
            return true;
        }
        return false;
    }

    private void dispatch(Action action, int slot) {
        ConfigStore store = store();
        switch (action) {
            case SELECT -> {
                if (slot >= 0 && slot < ConfigStore.SLOT_COUNT) {
                    selectedSlot = slot;
                    UiSounds.select();
                }
            }
            case ACTIVATE -> {
                selectedSlot = slot;
                doActivate(slot);
            }
            case SAVE -> {
                selectedSlot = slot;
                if (store.slot(slot).filled()) {
                    pendingConfirm = new Confirm(Action.SAVE, slot, "Overwrite \"" + store.slot(slot).name() + "\"?", "Replace slot " + (slot + 1) + ".");
                    UiSounds.select();
                } else {
                    doSave(slot);
                }
            }
            case IMPORT -> {
                selectedSlot = slot;
                beginImport(slot);
            }
            case RENAME -> {
                selectedSlot = slot;
                beginRename(slot);
            }
            case DELETE -> {
                selectedSlot = slot;
                pendingConfirm = new Confirm(Action.DELETE, slot, "Delete \"" + store.slot(slot).name() + "\"?", "Permanently removes slot " + (slot + 1) + ".");
                UiSounds.select();
            }
            case RESET -> {
                pendingConfirm = new Confirm(Action.RESET, -1,
                        "Reset to defaults?",
                        "Disables modules and restores defaults. Saved configs stay.");
                UiSounds.select();
            }
        }
    }

    private void beginImport(int slot) {
        importingSlot = slot;
        importError = null;
        importBuffer.setLength(0);
        importSelectAll[0] = false;
        UiSounds.select();
    }

    private void cancelImport() {
        importingSlot = -1;
        importError = null;
        importBuffer.setLength(0);
        importSelectAll[0] = false;
    }

    private void pasteIntoImport() {
        String clip = TextEditSupport.clipboard();
        if (clip == null || clip.isBlank()) {
            importError = "Clipboard is empty";
            return;
        }
        String trimmed = clip.trim();
        if (trimmed.length() > IMPORT_MAX_LEN) {
            trimmed = trimmed.substring(0, IMPORT_MAX_LEN);
        }
        importBuffer.setLength(0);
        importBuffer.append(trimmed);
        importSelectAll[0] = false;
        importError = null;
    }

    private void submitImportDialog() {
        String payload = importBuffer.toString().trim();
        if (payload.isEmpty()) {
            importError = "Enter config JSON first";
            UiSounds.select();
            return;
        }
        importError = null;
        cancelImport();
        doMergeImport(payload);
    }

    private void runConfirm() {
        Confirm c = pendingConfirm;
        pendingConfirm = null;
        if (c == null) {
            return;
        }
        if (c.action() == Action.SAVE) {
            doSave(c.slot());
        } else if (c.action() == Action.DELETE) {
            doDelete(c.slot());
        } else if (c.action() == Action.RESET) {
            doReset();
        }
    }

    private void doReset() {
        store().resetRuntimeOnly();
        if (FerroeClient.sounds() != null) {
            FerroeClient.sounds().uiSounds.reset();
        }
        toast("Reset to defaults — not saved");
        UiSounds.toggle(false);
    }

    private void doDelete(int slot) {
        String name = store().slot(slot).name();
        if (store().delete(slot)) {
            toast("Deleted \"" + name + "\"");
            UiSounds.select();
        } else {
            toast("Couldn't delete config");
        }
    }

    private void doSave(int slot) {
        if (store().save(slot)) {
            toast("Saved to \"" + store().slot(slot).name() + "\"");
            UiSounds.toggle(true);
        } else {
            toast("Couldn't save config");
        }
    }

    private void doActivate(int slot) {
        if (store().activate(slot)) {
            toast("Loaded \"" + store().slot(slot).name() + "\"");
            UiSounds.toggle(true);
        } else {
            toast("That slot is empty");
        }
    }

    private void doMergeImport(String payload) {
        toast("Merging…");
        UiSounds.select();
        IO_EXEC.execute(() -> {
            ConfigStore.ImportResult result = store().mergeImport(payload);
            Minecraft.getInstance().execute(() -> {
                if (result.ok()) {
                    toast(result.message());
                    UiSounds.toggle(true);
                } else {
                    toast(result.message() != null ? result.message() : "Import failed");
                }
            });
        });
    }

    private void beginRename(int slot) {
        renamingSlot = slot;
        renameBuffer.setLength(0);
        renameBuffer.append(store().slot(slot).name());
        renameSelectAll[0] = renameBuffer.length() > 0;
        UiSounds.select();
    }

    private void commitRename() {
        if (renamingSlot >= 0) {
            store().rename(renamingSlot, renameBuffer.toString());
            renamingSlot = -1;
            renameSelectAll[0] = false;
        }
    }

    private void cancelRename() {
        renamingSlot = -1;
        renameSelectAll[0] = false;
    }

    private static boolean hit(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private void toast(String message) {
        if (FerroeClient.notifications() != null) {
            FerroeClient.notifications().pushInfo(message);
        }
    }

    private static String relativeTime(long savedAt) {
        if (savedAt <= 0L) {
            return "just now";
        }
        long diff = System.currentTimeMillis() - savedAt;
        if (diff < 60_000L) {
            return "just now";
        }
        long minutes = diff / 60_000L;
        if (minutes < 60L) {
            return minutes + "m ago";
        }
        long hours = minutes / 60L;
        return hours < 24L ? hours + "h ago" : hours / 24L + "d ago";
    }

    private enum Action {
        SELECT, ACTIVATE, SAVE, IMPORT, RENAME, DELETE, RESET
    }

    private record Hit(Action action, int slot, float x, float y, float w, float h) {
        boolean contains(float mx, float my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record Confirm(Action action, int slot, String title, String body) {}
}
