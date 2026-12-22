package dev.ferroe.gui.panel;

import dev.ferroe.gui.ClickGuiState;
import dev.ferroe.gui.util.TextEditSupport;
import dev.ferroe.module.Module;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.render.nanovg.NVGIcons;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SearchPanel extends Panel {
    private static final float ENTRY_GAP = 3.0F;
    private static final float SEARCH_H = 28.0F;
    private static final float SEARCH_PAD = 6.0F;
    /** Gap below the search box before the first result row. */
    private static final float SEARCH_VGAP = 4.0F;
    /**
     * Panel.renderContent already starts 6px below the header; pull the field up so
     * top/bottom padding around the box match (~4px each when idle).
     */
    private static final float SEARCH_TOP_ADJUST = 2.0F;
    private static final float IDLE_BOTTOM_PAD = 4.0F;
    private final ModuleManager modules;
    private final ClickGuiState state;
    private final List<ModuleEntry> entries = new ArrayList<>();
    private final StringBuilder query = new StringBuilder();
    private boolean focused;
    private final boolean[] selectAll = {false};

    public SearchPanel(ModuleManager modules, ThemeManager themes, ClickGuiState state) {
        super(themes, state.panel(ClickGuiState.SEARCH_PANEL));
        this.modules = modules;
        this.state = state;
        for (Module module : modules.all()) {
            entries.add(new ModuleEntry(module, themes, state));
        }
    }

    @Override
    protected String title() {
        return "Search";
    }

    @Override
    protected int icon() {
        return NVGIcons.get("search");
    }

    private String filter() {
        return query.toString().toLowerCase(Locale.ROOT).trim();
    }

    private List<ModuleEntry> visibleEntries() {
        String q = filter();
        if (q.isEmpty()) {
            return List.of();
        }
        return entries.stream()
            .filter(e -> e.getModule().getName().toLowerCase(Locale.ROOT).contains(q))
            .toList();
    }

    private float searchFieldHeight() {
        // Includes a small gap below the search box before the first row.
        return SEARCH_H + SEARCH_VGAP;
    }

    /** Idle panel body: tight pad above/below the search box only. */
    private float idleContentHeight() {
        return 6.0F - SEARCH_TOP_ADJUST + SEARCH_H + IDLE_BOTTOM_PAD;
    }

    @Override
    protected float contentHeight(NVGRenderer vg) {
        if (filter().isEmpty()) {
            return idleContentHeight();
        }
        float entryWidth = WIDTH - SEARCH_PAD * 2.0F;
        for (ModuleEntry entry : entries) {
            entry.setBounds(this.layoutX() + SEARCH_PAD, 0.0F, entryWidth);
        }
        float h = searchFieldHeight() + 6.0F - SEARCH_TOP_ADJUST;
        List<ModuleEntry> visible = visibleEntries();
        if (visible.isEmpty()) {
            return h + 18.0F; // room for "No modules found"
        }
        for (ModuleEntry entry : visible) {
            h += entry.height(vg) + ENTRY_GAP;
        }
        return Math.max(h - ENTRY_GAP, searchFieldHeight());
    }

    private void renderSearchField(NVGRenderer vg, float x, float y, float width) {
        Theme theme = theme();
        float textY = y + SEARCH_H - 6.0F;
        vg.line(x, textY, x + width, textY, focused ? 1.25F : 0.75F,
                Colors.lerp(theme.divider(), theme.accent(), focused ? 0.65F : 0.0F));
        float textX = x + 2.0F;
        float labelY = y + SEARCH_H * 0.5F;
        if (query.isEmpty() && !focused) {
            vg.text("Search modules", textX, labelY, 12.5F, theme.textDisabled());
        } else {
            String text = query.toString();
            if (!text.isEmpty()) {
                float tw = vg.textWidth(text, 12.5F);
                if (focused && selectAll[0]) {
                    vg.rect(textX - 2.0F, labelY - 7.0F, tw + 4.0F, 14.0F, 2.0F, theme.rowHover(1.0F));
                }
                vg.text(text, textX, labelY, 12.5F, theme.textPrimary());
            }
            if (focused && !selectAll[0] && System.nanoTime() / 400_000_000L % 2L == 0L) {
                float w = text.isEmpty() ? 0.0F : vg.textWidth(text, 12.5F);
                vg.rect(textX + w + 1.5F, labelY - 6.0F, 1.2F, 12.0F, 0.5F, theme.textPrimary());
            }
        }
        if (!query.isEmpty()) {
            vg.cross(x + width - 16.0F, labelY - 6.0F, 12.0F, 1.4F, theme.textMuted());
        }
    }

    @Override
    protected void renderContent(NVGRenderer vg, float startY, float mx, float my, float viewTop, float viewBottom) {
        float fieldX = this.layoutX() + SEARCH_PAD;
        float fieldW = WIDTH - SEARCH_PAD * 2.0F;
        float fieldY = startY - SEARCH_TOP_ADJUST;
        renderSearchField(vg, fieldX, fieldY, fieldW);
        layoutResultBounds(vg, fieldY);
        float rowY = fieldY + searchFieldHeight();
        List<ModuleEntry> visible = visibleEntries();
        if (visible.isEmpty()) {
            if (!filter().isEmpty()) {
                vg.text("No modules found", this.layoutX() + 14.0F, rowY + 10.0F, 12.0F, theme().textDisabled());
            }
            return;
        }
        for (ModuleEntry entry : visible) {
            float h = entry.height(vg);
            if (rowY + h >= viewTop - 20.0F && rowY <= viewBottom + 20.0F) {
                float fade = edgeFade(rowY, rowY + h, viewTop, viewBottom);
                entry.render(vg, mx, my, fade);
            }
            rowY += h + ENTRY_GAP;
        }
    }

    private void layoutResultBounds(NVGRenderer vg, float fieldY) {
        float rowY = fieldY + searchFieldHeight();
        float entryWidth = 198.0F;
        for (ModuleEntry entry : visibleEntries()) {
            entry.setBounds(this.layoutX() + SEARCH_PAD, rowY, entryWidth);
            rowY += entry.height(vg) + ENTRY_GAP;
        }
    }

    private boolean searchFieldHit(float mx, float my, float startY) {
        float fieldX = this.layoutX() + SEARCH_PAD;
        float fieldW = WIDTH - SEARCH_PAD * 2.0F;
        return mx >= fieldX && mx <= fieldX + fieldW && my >= startY && my <= startY + SEARCH_H;
    }

    /** Unfocus search when the user clicks anywhere outside the search field. */
    public void blurIfClickOutside(float mx, float my) {
        float startY = this.layoutY() + HEADER_H + 6.0F - contentScroll() - SEARCH_TOP_ADJUST;
        if (!searchFieldHit(mx, my, startY)) {
            focused = false;
            selectAll[0] = false;
        }
    }

    public void collapseAllEntries() {
        for (ModuleEntry entry : entries) {
            entry.collapseVisuals();
        }
    }

    @Override
    public boolean mouseClicked(float mx, float my, int button) {
        float startY = this.layoutY() + HEADER_H + 6.0F - contentScroll() - SEARCH_TOP_ADJUST;
        if (searchFieldHit(mx, my, startY)) {
            if (button == 0) {
                float clearX = this.layoutX() + WIDTH - SEARCH_PAD - 22.0F;
                if (!query.isEmpty() && mx >= clearX - 4.0F && mx <= clearX + 16.0F) {
                    query.setLength(0);
                    selectAll[0] = false;
                } else {
                    focused = true;
                    selectAll[0] = false;
                }
                UiSounds.select();
                return true;
            }
        } else {
            focused = false;
            selectAll[0] = false;
        }
        float rowY = startY + searchFieldHeight();
        float entryWidth = 198.0F;
        NVGRenderer vg = NVGRenderer.get();
        List<ModuleEntry> visible = visibleEntries();
        float[] rowYs = new float[visible.size()];
        for (int i = 0; i < visible.size(); i++) {
            ModuleEntry entry = visible.get(i);
            entry.setBounds(this.layoutX() + SEARCH_PAD, rowY, entryWidth);
            rowYs[i] = rowY;
            rowY += entry.height(vg) + ENTRY_GAP;
        }
        for (int i = visible.size() - 1; i >= 0; --i) {
            ModuleEntry entry = visible.get(i);
            entry.setBounds(this.layoutX() + SEARCH_PAD, rowYs[i], entryWidth);
            if (entry.mouseClickedHeader(mx, my, button)) {
                return true;
            }
        }
        for (int i = visible.size() - 1; i >= 0; --i) {
            ModuleEntry entry = visible.get(i);
            entry.setBounds(this.layoutX() + SEARCH_PAD, rowYs[i], entryWidth);
            if (entry.mouseClickedSettings(mx, my, button)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void mouseDragged(float mx, float my) {
        for (ModuleEntry entry : visibleEntries()) {
            entry.mouseDragged(mx, my);
        }
    }

    @Override
    public void mouseReleased() {
        for (ModuleEntry entry : visibleEntries()) {
            entry.mouseReleased();
        }
    }

    @Override
    public boolean keyPressed(int keyCode) {
        if (focused) {
            if (keyCode == 256) {
                query.setLength(0);
                selectAll[0] = false;
                focused = false;
                return true;
            }
            if (keyCode == 257 || keyCode == 335) {
                focused = false;
                selectAll[0] = false;
                return true;
            }
            TextEditSupport.handleKey(query, 32, selectAll, keyCode);
            return true;
        }
        for (ModuleEntry entry : visibleEntries()) {
            if (entry.keyPressed(keyCode)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean charTyped(int codepoint) {
        if (focused) {
            TextEditSupport.handleChar(query, 32, selectAll, codepoint);
            return true;
        }
        for (ModuleEntry entry : visibleEntries()) {
            if (entry.charTyped(codepoint)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isListening() {
        if (focused) {
            return true;
        }
        for (ModuleEntry entry : visibleEntries()) {
            if (entry.isListening()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isDraggingWidget() {
        for (ModuleEntry entry : visibleEntries()) {
            if (entry.isDraggingWidget()) {
                return true;
            }
        }
        return false;
    }
}
