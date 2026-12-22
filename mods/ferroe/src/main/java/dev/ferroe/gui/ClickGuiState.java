package dev.ferroe.gui;

import com.google.gson.JsonObject;
import dev.ferroe.module.Category;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class ClickGuiState {
    public static final String SEARCH_PANEL = "__search__";
    public static final String THEMES_PANEL = "__themes__";
    private static final float PANEL_W = 210.0F;
    private static final float PANEL_GAP = 12.0F;
    private static final float PANEL_SPACING = PANEL_W + PANEL_GAP;
    private final Map<String, PanelState> panels = new LinkedHashMap<>();
    private final Set<String> expandedModules = new HashSet<>();
    private boolean laidOut;
    private boolean customized;
    private boolean viewportSane;
    private float lastLayoutWidth = -1.0F;
    private float lastLayoutHeight = -1.0F;

    public ClickGuiState() {
        for (Category category : Category.values()) {
            panels.put(category.name(), new PanelState(16.0F, 58.0F));
        }
        panels.put(SEARCH_PANEL, new PanelState(16.0F, 58.0F));
        panels.put(THEMES_PANEL, new PanelState(16.0F, 58.0F));
    }

    public void markCustomized() { customized = true; }

    /** Matches Panel.SANE_UI_SIZE — below this the viewport is not a real window. */
    private static final float SANE_UI_SIZE = 200.0F;

    /**
     * Called when the UI viewport changes (every NVG frame and on window resize).
     * Recovers default layout after minimise/restore and when panels were crushed
     * together by a transient narrow viewport.
     */
    public void onViewportChanged(float uiWidth, float uiHeight) {
        boolean sane = uiWidth >= SANE_UI_SIZE && uiHeight >= SANE_UI_SIZE;
        if (sane && !this.viewportSane && !this.customized) {
            this.laidOut = false;
        }
        if (sane && !this.customized && this.panelsAppearStacked()) {
            this.laidOut = false;
        }
        this.viewportSane = sane;
        this.ensureDefaultLayout(uiWidth, uiHeight);
    }

    /** True when several category panels share the same crushed x coordinate. */
    private boolean panelsAppearStacked() {
        Category[] order = {
            Category.COMBAT, Category.MISC, Category.DONUT, Category.RENDER, Category.CLIENT, Category.ADDON, Category.CHUKL_VISUAL
        };
        int sameX = 0;
        float refX = Float.NaN;
        for (Category category : order) {
            float x = this.panel(category.name()).x;
            if (Float.isNaN(refX)) {
                refX = x;
                sameX = 1;
            } else if (Math.abs(x - refX) <= 4.0F) {
                ++sameX;
            }
        }
        return sameX >= 3;
    }

    public void ensureDefaultLayout(float uiWidth, float uiHeight) {
        if (customized) return;
        // A minimised launch reports a near-zero viewport. Laying out against it
        // and recording that as done leaves the panels wherever that produced and
        // never retries, so the default layout is only accepted once the window
        // has a real size.
        if (uiWidth < SANE_UI_SIZE || uiHeight < SANE_UI_SIZE) return;
        if (laidOut && uiWidth == lastLayoutWidth && uiHeight == lastLayoutHeight) return;
        laidOut = true;
        lastLayoutWidth = uiWidth;
        lastLayoutHeight = uiHeight;

        Category[] leftOrder = {
            Category.COMBAT, Category.MISC, Category.DONUT, Category.RENDER, Category.CLIENT, Category.ADDON, Category.CHUKL_VISUAL
        };
        float startX = 12.0F;
        float catY = 52.0F;
        for (int i = 0; i < leftOrder.length; i++) {
            PanelState ps = panel(leftOrder[i].name());
            ps.x = startX + i * PANEL_SPACING;
            ps.y = catY;
            ps.collapsed = false;
        }

        // SEARCH sits immediately to the right of CLIENT with the same gap.
        PanelState search = panel(SEARCH_PANEL);
        search.x = startX + leftOrder.length * PANEL_SPACING;
        search.y = catY;
        search.collapsed = false;
    }

    public PanelState panel(String key) {
        return panels.computeIfAbsent(key, k -> new PanelState(16.0F, 58.0F));
    }

    public boolean isExpanded(String moduleKey) { return expandedModules.contains(moduleKey); }

    public void setExpanded(String moduleKey, boolean expanded) {
        if (expanded) {
            expandedModules.clear();
            expandedModules.add(moduleKey);
        } else {
            expandedModules.remove(moduleKey);
        }
    }

    public void collapseAllModules() {
        expandedModules.clear();
    }

    /** Expand one module and collapse every other (accordion). */
    public void expandOnly(String moduleKey) {
        expandedModules.clear();
        expandedModules.add(moduleKey);
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("v", 3);
        json.addProperty("custom", customized);
        for (Map.Entry<String, PanelState> entry : panels.entrySet()) {
            JsonObject p = new JsonObject();
            p.addProperty("x", entry.getValue().x);
            p.addProperty("y", entry.getValue().y);
            p.addProperty("collapsed", entry.getValue().collapsed);
            json.add(entry.getKey(), p);
        }
        return json;
    }

    public void fromJson(JsonObject json) {
        if (json == null || !json.has("v")) return;
        // v1 pinned SEARCH to the far right; v2 predates dropping the
        // Basefinding panel, so its saved columns leave a hole between DONUT
        // and RENDER. Either way, force a one-time re-layout.
        int version = json.get("v").getAsInt();
        if (version < 3) {
            customized = false;
            laidOut = false;
            return;
        }
        if (json.has("custom") && json.get("custom").getAsBoolean()) {
            laidOut = true;
            customized = true;
            for (Map.Entry<String, PanelState> entry : panels.entrySet()) {
                JsonObject p = json.getAsJsonObject(entry.getKey());
                if (p == null) continue;
                if (p.has("x")) entry.getValue().x = p.get("x").getAsFloat();
                if (p.has("y")) entry.getValue().y = p.get("y").getAsFloat();
                if (p.has("collapsed")) entry.getValue().collapsed = p.get("collapsed").getAsBoolean();
            }
        }
    }

    public static class PanelState {
        public float x;
        public float y;
        public boolean collapsed;
        PanelState(float x, float y) { this.x = x; this.y = y; }
    }
}
