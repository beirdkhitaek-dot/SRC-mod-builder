package dev.ferroe.gui;

import dev.ferroe.FerroeClient;
import dev.ferroe.gui.look.GuiLook;
import dev.ferroe.gui.widget.*;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.module.modules.client.ClickGuiModule;
import dev.ferroe.render.OverlayRenderer;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.*;
import dev.ferroe.theme.Theme;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * NeverSkid menus: "Terminal" (prompt + command search) and "Sidebar Glass"
 * (sidebar + settings + command search on a glass card). One class, two skins.
 */
public class NeverSkidScreen extends ClickGuiScreen {
    private static final float ROW = 24.0F;
    private static final int GREEN = 0xFF4ADE80;
    private static final int DIM = 0xFF7C8A80;

    private final boolean terminal;
    private final long openedAt = System.currentTimeMillis();
    private boolean addons;
    private int cat = -1; // -1 = all
    private final float[][] scopeBtn = new float[2][4];
    private String query = "";
    private Module open;
    private final List<SettingWidget> widgets = new ArrayList<>();
    private float listScroll;
    private float setScroll;
    private float setContentH;
    // layout, refreshed every frame
    private float wx, wy, ww, wh;
    private float lx, ly, lw, lh;
    private float sx, sy, sw, sh;
    private final float[][] tabs = new float[6][4];

    public NeverSkidScreen(Screen parent, boolean terminal) {
        super(parent);
        this.terminal = terminal;
    }

    @Override
    public String styleId() {
        return terminal ? "Terminal" : "Sidebar Glass";
    }

    private Theme theme() {
        return FerroeClient.themes().current();
    }

    /** Categories shown as tabs: the client ones, or just Addons. */
    private List<Category> cats() {
        List<Category> out = new ArrayList<>();
        for (Category c : Category.values()) {
            if (c.isAddon() == addons) {
                out.add(c);
            }
        }
        return out;
    }

    private List<Module> visible() {
        List<Module> out = new ArrayList<>();
        String q = query.trim().toLowerCase();
        List<Category> cats = cats();
        for (Module m : FerroeClient.modules().all()) {
            if (!q.isEmpty()) {
                if (m.getName().toLowerCase().contains(q) || m.getDescription().toLowerCase().contains(q)) {
                    out.add(m);
                }
            } else if (cat < 0 ? cats.contains(m.getCategory()) : m.getCategory() == cats.get(cat)) {
                out.add(m);
            }
        }
        return out;
    }

    private void layout(float uw, float uh) {
        ww = Math.min(terminal ? 760.0F : 820.0F, uw - 24.0F);
        wh = Math.min(terminal ? 430.0F : 480.0F, uh - 24.0F);
        wx = (uw - ww) / 2.0F;
        wy = (uh - wh) / 2.0F;
        int n = cats().size() + 1;
        scopeButtons();
        if (terminal) {
            float tx = wx + 14.0F;
            for (int i = 0; i < n; i++) {
                String label = tabLabel(i);
                float tw = label.length() * 7.2F + 16.0F;
                tabs[i][0] = tx; tabs[i][1] = wy + 36.0F; tabs[i][2] = tw; tabs[i][3] = 22.0F;
                tx += tw + 6.0F;
            }
            lx = wx + 12.0F; ly = wy + 92.0F; lw = ww * 0.45F; lh = wh - 104.0F;
        } else {
            float sideW = 150.0F;
            for (int i = 0; i < n; i++) {
                tabs[i][0] = wx + 10.0F; tabs[i][1] = wy + 84.0F + i * 30.0F; tabs[i][2] = sideW - 20.0F; tabs[i][3] = 26.0F;
            }
            lx = wx + sideW + 8.0F; ly = wy + 58.0F; lw = (ww - sideW - 24.0F) * 0.45F; lh = wh - 70.0F;
        }
        sx = lx + lw + 12.0F; sy = ly; sw = wx + ww - 12.0F - sx; sh = lh;
    }

    private void scopeButtons() {
        if (terminal) {
            scopeBtn[0] = new float[] {wx + ww - 150.0F, wy + 6.0F, 70.0F, 20.0F};
            scopeBtn[1] = new float[] {wx + ww - 76.0F, wy + 6.0F, 70.0F, 20.0F};
        } else {
            scopeBtn[0] = new float[] {wx + 10.0F, wy + 50.0F, 68.0F, 22.0F};
            scopeBtn[1] = new float[] {wx + 82.0F, wy + 50.0F, 62.0F, 22.0F};
        }
    }

    private String tabLabel(int i) {
        return i == 0 ? "all" : cats().get(i - 1).getDisplayName().toLowerCase();
    }

    private void openModule(Module m) {
        open = m;
        setScroll = 0;
        widgets.clear();
        if (m == null) {
            return;
        }
        var t = FerroeClient.themes();
        for (Setting<?> s : m.getSettings()) {
            if (s instanceof BooleanSetting b) widgets.add(new BooleanWidget(t, b));
            else if (s instanceof SliderSetting v) widgets.add(new SliderWidget(t, v));
            else if (s instanceof ModeSetting v) widgets.add(new ModeWidget(t, v));
            else if (s instanceof ColorSetting v) widgets.add(new ColorWidget(t, v));
            else if (s instanceof BlockListSetting v) widgets.add(new BlockListWidget(t, v));
            else if (s instanceof IconListSetting v) widgets.add(new IconListWidget(t, v));
            else if (s instanceof StringSetting v) widgets.add(new StringWidget(t, v));
            else if (s instanceof KeybindSetting v) widgets.add(new KeybindWidget(t, v));
        }
        widgets.add(new KeybindWidget(t, m.getKeybind()));
    }

    private static boolean in(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public void renderNvg(NVGRenderer vg, float mx, float my, float uw, float uh) {
        ClickGuiModule gm = FerroeClient.modules().clickGui;
        vg.setFontMode(gm.font.get());
        if (!vg.hasFont()) {
            return;
        }
        // "GUI Scale" — see ClickGuiScreen.renderNvg for the matching Dropdown-iOS path.
        float s = guiScale();
        mx /= s;
        my /= s;
        uw /= s;
        uh /= s;
        layout(uw, uh);
        float t = Math.min(1.0F, (System.currentTimeMillis() - openedAt) / 180.0F);
        Theme th = theme();
        vg.save();
        vg.scale(s);
        vg.alpha(t);
        GuiLook.drawBackdrop(vg, uw, uh, 1.0F);
        float r = terminal ? 6.0F : 18.0F;
        GuiLook.fillCard(vg, wx, wy, ww, wh, r, 1.0F);
        int text = terminal ? GREEN : th.textPrimary();
        int muted = terminal ? DIM : th.textMuted();

        if (terminal) {
            for (int i = 0; i < 3; i++) {
                vg.circle(wx + 16.0F + i * 16.0F, wy + 16.0F, 5.0F, new int[] {0xFFFF5F57, 0xFFFEBC2E, 0xFF28C840}[i]);
            }
            vg.text("neverskid — terminal", wx + ww / 2.0F - 60.0F, wy + 16.0F, 12.0F, muted);
            vg.line(wx, wy + 32.0F, wx + ww, wy + 32.0F, 1.0F, Colors.withAlpha(0xFFFFFFFF, 0.10F));
            boolean blink = (System.currentTimeMillis() / 500L) % 2 == 0;
            vg.text("neverskid@client:~$ " + query + (blink ? "_" : " "), wx + 14.0F, wy + 76.0F, 13.5F, GREEN);
        } else {
            vg.text("NeverSkid", wx + 18.0F, wy + 28.0F, 17.0F, text);
            vg.line(wx + 160.0F, wy + 14.0F, wx + 160.0F, wy + wh - 14.0F, 1.0F, Colors.withAlpha(0xFFFFFFFF, 0.10F));
            float bx = wx + 172.0F;
            float bw = ww - 172.0F - 14.0F;
            vg.rect(bx, wy + 14.0F, bw, 30.0F, 10.0F, Colors.withAlpha(0xFF000000, 0.28F));
            vg.rectOutline(bx, wy + 14.0F, bw, 30.0F, 10.0F, 0.7F, Colors.withAlpha(0xFFFFFFFF, 0.14F));
            boolean blink = (System.currentTimeMillis() / 500L) % 2 == 0;
            String shown = query.isEmpty() ? "Search modules and settings…" : query + (blink ? "|" : "");
            vg.text(shown, bx + 12.0F, wy + 29.0F, 13.0F, query.isEmpty() ? muted : text);
        }

        // category tabs
        int n = cats().size() + 1;
        for (int i = 0; i < 2; i++) {
            float[] sb = scopeBtn[i];
            boolean on = (i == 1) == addons;
            String lab = i == 0 ? "Client" : "Addons";
            if (terminal) {
                vg.text((on ? "<" : " ") + lab.toLowerCase() + (on ? ">" : " "), sb[0] + 4.0F, sb[1] + 11.0F, 12.0F, on ? GREEN : muted);
            } else {
                vg.rect(sb[0], sb[1], sb[2], sb[3], 11.0F, Colors.withAlpha(0xFFFFFFFF, on ? 0.20F : 0.06F));
                vg.text(lab, sb[0] + 12.0F, sb[1] + 11.0F, 12.0F, on ? text : muted);
            }
        }
        for (int i = 0; i < n; i++) {
            float[] b = tabs[i];
            boolean sel = (cat + 1) == i && query.isEmpty();
            boolean hov = in(mx, my, b[0], b[1], b[2], b[3]);
            if (terminal) {
                if (sel || hov) {
                    vg.rect(b[0], b[1], b[2], b[3], 4.0F, Colors.withAlpha(GREEN, sel ? 0.22F : 0.10F));
                }
                vg.text("[" + tabLabel(i) + "]", b[0] + 8.0F, b[1] + 11.0F, 12.5F, sel ? GREEN : muted);
            } else {
                if (sel) {
                    vg.rect(b[0], b[1], b[2], b[3], 9.0F, Colors.withAlpha(0xFFFFFFFF, 0.16F));
                } else if (hov) {
                    vg.rect(b[0], b[1], b[2], b[3], 9.0F, Colors.withAlpha(0xFFFFFFFF, 0.07F));
                }
                String label = i == 0 ? "All" : cats().get(i - 1).getDisplayName();
                vg.text(label, b[0] + 12.0F, b[1] + 13.0F, 13.0F, sel ? text : muted);
            }
        }

        // module list
        List<Module> mods = visible();
        float total = mods.size() * ROW;
        listScroll = Math.max(0, Math.min(listScroll, Math.max(0, total - lh)));
        vg.save();
        vg.scissor(lx, ly, lw, lh);
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            float ry = ly + i * ROW - listScroll;
            if (ry + ROW < ly || ry > ly + lh) {
                continue;
            }
            boolean sel = m == open;
            boolean hov = in(mx, my, lx, ry, lw, ROW) && in(mx, my, lx, ly, lw, lh);
            if (sel || hov) {
                vg.rect(lx, ry, lw - 4.0F, ROW - 2.0F, terminal ? 3.0F : 8.0F,
                        terminal ? Colors.withAlpha(GREEN, sel ? 0.16F : 0.07F) : Colors.withAlpha(0xFFFFFFFF, sel ? 0.14F : 0.06F));
            }
            boolean on = m.isEnabled();
            if (terminal) {
                vg.text((on ? "[x] " : "[ ] ") + m.getName(), lx + 6.0F, ry + 11.0F, 12.5F, on ? GREEN : muted);
            } else {
                vg.text(m.getName(), lx + 10.0F, ry + 11.0F, 13.0F, on ? text : muted);
                float px = lx + lw - 38.0F;
                vg.rect(px, ry + 5.0F, 26.0F, 14.0F, 7.0F, on ? Colors.withAlpha(0xFFFFFFFF, 0.85F) : Colors.withAlpha(0xFFFFFFFF, 0.18F));
                vg.circle(px + (on ? 19.0F : 7.0F), ry + 12.0F, 5.0F, on ? 0xFF111111 : 0xFFE8E8E8);
            }
        }
        vg.restore();
        if (mods.isEmpty()) {
            vg.text(terminal ? "no matches" : "Nothing found", lx + 8.0F, ly + 14.0F, 12.5F, muted);
        }

        // settings pane
        if (terminal) {
            vg.rect(sx - 6.0F, sy, sw + 6.0F, sh, 4.0F, Colors.withAlpha(0xFF000000, 0.30F));
        } else {
            vg.rect(sx - 6.0F, sy, sw + 6.0F, sh, 12.0F, Colors.withAlpha(0xFF000000, 0.22F));
        }
        if (open == null) {
            vg.text(terminal ? "# click a module to see its settings" : "Select a module", sx + 6.0F, sy + 16.0F, 12.5F, muted);
        } else {
            vg.text(terminal ? "# " + open.getName() : open.getName(), sx + 8.0F, sy + 16.0F, 14.0F, text);
            vg.textTruncated(open.getDescription(), sx + 8.0F, sy + 34.0F, 11.0F, muted, sw - 14.0F);
            float top = sy + 48.0F;
            float vh = sh - 52.0F;
            setScroll = Math.max(0, Math.min(setScroll, Math.max(0, setContentH - vh)));
            vg.save();
            vg.scissor(sx, top, sw, vh);
            float yy = top - setScroll;
            float start = yy;
            for (SettingWidget w : widgets) {
                if (!w.isVisible()) {
                    continue;
                }
                float h = w.height(vg);
                w.setBounds(sx + 8.0F, yy, sw - 18.0F);
                if (yy + h > top - 30 && yy < top + vh + 30) {
                    if (w.isDragging()) {
                        w.mouseDragged(mx, my);
                    }
                    w.render(vg, mx, my);
                }
                yy += h + 4.0F;
            }
            setContentH = yy - start;
            vg.restore();
        }
        vg.text(terminal ? "enter: open  ·  ctrl+enter: toggle  ·  esc: close" : "Enter opens the first result · Ctrl+Enter toggles",
                wx + 14.0F, wy + wh - 10.0F, 10.5F, muted);
        stringEditOverlay.render(vg, mx, my, uw, uh);
        vg.restore();
    }

    private boolean press(float mx, float my, int button) {
        if (stringEditOverlay.isOpen()) {
            stringEditOverlay.mouseClicked(mx, my, button);
            return true;
        }
        layout(scaledUiWidth(), scaledUiHeight());
        for (int i = 0; i < 2; i++) {
            if (in(mx, my, scopeBtn[i][0], scopeBtn[i][1], scopeBtn[i][2], scopeBtn[i][3])) {
                addons = i == 1;
                cat = -1;
                query = "";
                listScroll = 0;
                UiSounds.hover();
                return true;
            }
        }
        for (int i = 0; i < cats().size() + 1; i++) {
            if (in(mx, my, tabs[i][0], tabs[i][1], tabs[i][2], tabs[i][3])) {
                cat = i - 1;
                query = "";
                listScroll = 0;
                UiSounds.hover();
                return true;
            }
        }
        if (in(mx, my, lx, ly, lw, lh)) {
            List<Module> mods = visible();
            int idx = (int) ((my - ly + listScroll) / ROW);
            if (idx >= 0 && idx < mods.size()) {
                Module m = mods.get(idx);
                boolean toggleZone = terminal ? (mx < lx + 34.0F) : (mx > lx + lw - 46.0F);
                if ((toggleZone || button == 1) && !(m instanceof ClickGuiModule)) {
                    m.toggle();
                } else {
                    openModule(m);
                }
            }
            return true;
        }
        if (in(mx, my, sx, sy + 48.0F, sw, sh - 52.0F)) {
            for (SettingWidget w : widgets) {
                if (w.isVisible() && w.contains(mx, my) && w.mouseClicked(mx, my, button)) {
                    return true;
                }
            }
        }
        return true;
    }

    private void release() {
        if (stringEditOverlay.isOpen()) {
            return;
        }
        for (SettingWidget w : widgets) {
            w.mouseReleased();
        }
    }

    @Override
    public boolean dispatchPointerPressFromHandler(int button) {
        press(pointerX(), pointerY(), button);
        return true;
    }

    @Override
    public boolean dispatchPointerReleaseFromHandler(int button) {
        release();
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        float mx = pointerX();
        float my = pointerY();
        if (in(mx, my, lx, ly, lw, lh)) {
            listScroll -= (float) scrollY * ROW;
        } else if (in(mx, my, sx, sy, sw, sh)) {
            setScroll -= (float) scrollY * 24.0F;
        }
        return true;
    }

    private SettingWidget listening() {
        for (SettingWidget w : widgets) {
            if (w.isListening()) {
                return w;
            }
        }
        return null;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (stringEditOverlay.isOpen()) {
            stringEditOverlay.keyPressed(event.key());
            return true;
        }
        SettingWidget l = listening();
        if (l != null) {
            l.keyPressed(event.key());
            return true;
        }
        int key = event.key();
        if (event.isEscape()) {
            if (!query.isEmpty()) {
                query = "";
            } else {
                onClose();
            }
            return true;
        }
        if (FerroeClient.modules().clickGui.getKeybind().matches(key) && query.isEmpty()) {
            onClose();
            return true;
        }
        if (key == 259) { // backspace
            if (!query.isEmpty()) {
                query = query.substring(0, query.length() - 1);
            }
            return true;
        }
        if (key == 257 || key == 335) { // enter
            List<Module> mods = visible();
            if (!mods.isEmpty()) {
                Module m = mods.get(0);
                boolean ctrl = (event.modifiers() & 2) != 0;
                if (ctrl && !(m instanceof ClickGuiModule)) {
                    m.toggle();
                } else {
                    openModule(m);
                }
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (stringEditOverlay.isOpen()) {
            stringEditOverlay.charTyped(event.codepoint());
            return true;
        }
        SettingWidget l = listening();
        if (l != null) {
            l.charTyped(event.codepoint());
            return true;
        }
        if (event.codepoint() >= 32 && query.length() < 40) {
            query += new String(Character.toChars(event.codepoint()));
            listScroll = 0;
        }
        return true;
    }
}
