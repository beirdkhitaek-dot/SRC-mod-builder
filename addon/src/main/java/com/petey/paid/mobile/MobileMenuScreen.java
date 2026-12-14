package com.petey.paid.mobile;

import com.petey.core.module.ClientModule;
import com.petey.core.module.ModuleCategory;
import com.petey.core.module.ModuleRegistry;
import com.petey.core.module.setting.ActionSetting;
import com.petey.core.module.setting.BlockColorListSetting;
import com.petey.core.module.setting.BooleanSetting;
import com.petey.core.module.setting.ColorSetting;
import com.petey.core.module.setting.KeySetting;
import com.petey.core.module.setting.ModeSetting;
import com.petey.core.module.setting.NumberSetting;
import com.petey.core.module.setting.Setting;
import com.petey.core.module.setting.StringListSetting;
import com.petey.core.module.setting.StringSetting;
import com.petey.core.event.ListenerHandle;
import com.petey.core.event.impl.KeyInputEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Touch menu that uses only Minecraft's own UI (no ImGui).
 *
 * Every button is {@value #ROW_H} px tall or more. There is no keyboard use anywhere and no dragging:
 * lists are moved with the Up / Down buttons (the mouse wheel works too).
 *
 * Pages: categories -> modules of a category -> settings of one module.
 */
public final class MobileMenuScreen extends Screen {
    private static final int ROW_H = 48;
    private static final int GAP = 4;
    private static final int HEADER_H = 30;
    private static final int FOOTER_H = ROW_H + 8;
    private static final int MAX_W = 420;

    private static final int COLOR_TITLE = 0xFFFFFFFF;
    private static final int COLOR_MUTED = 0xFFB0B0B0;
    private static final int COLOR_BG = 0xD0101014;

    private final Screen parent;
    private String category;          // null = category list
    private ClientModule module;      // null = module list
    private int offset;               // first visible row
    private KeySetting capturingKey;  // non-null while waiting for the next key press to bind
    private ListenerHandle<KeyInputEvent> keyListener;

    public MobileMenuScreen(Screen parent) {
        super(Text.literal("Petey Client"));
        this.parent = parent;
    }

    // ---------- data ----------

    private Map<String, List<ClientModule>> groups() {
        Map<String, List<ClientModule>> out = new LinkedHashMap<>();
        for (ModuleCategory c : ModuleCategory.values()) {
            out.put(c.displayName(), new ArrayList<>());
        }
        for (ClientModule m : ModuleRegistry.all()) {
            String key = m.category() == null ? "Other" : m.category().displayName();
            out.computeIfAbsent(key, k -> new ArrayList<>()).add(m);
        }
        out.values().removeIf(List::isEmpty);
        return out;
    }

    private List<Setting> visibleSettings() {
        List<Setting> out = new ArrayList<>();
        if (module != null) {
            for (Setting s : module.settings()) {
                if (s.isVisible()) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    // ---------- layout ----------

    private int contentLeft() {
        return (this.width - Math.min(this.width - 8, MAX_W)) / 2;
    }

    private int contentWidth() {
        return Math.min(this.width - 8, MAX_W);
    }

    private int listTop() {
        return HEADER_H + GAP;
    }

    private int listBottom() {
        return this.height - FOOTER_H - GAP;
    }

    private int visibleRows() {
        return Math.max(1, (listBottom() - listTop() + GAP) / (ROW_H + GAP));
    }

    private int rowY(int visibleIndex) {
        return listTop() + visibleIndex * (ROW_H + GAP);
    }

    @Override
    protected void init() {
        if (keyListener == null) {
            // Key capture goes through the client's own key-input event bus rather than
            // Screen.keyPressed, since that method's signature has changed between Minecraft
            // versions; this event is a stable part of the client's own API and already used
            // by its own screens for the same job.
            keyListener = KeyInputEvent.TYPE.listen(this, event -> {
                if (capturingKey == null || event.action != 1) {
                    return;
                }
                KeySetting target = capturingKey;
                capturingKey = null;
                if (event.key != 256) { // Escape cancels instead of binding, like vanilla's own key-binding screen
                    target.setValue(event.key);
                }
                event.setCancelled(true);
                rebuild();
            });
        }
        rebuild();
    }

    /** Throws away the widgets and builds the current page again. */
    private void rebuild() {
        this.clearChildren();
        try {
            if (module != null) {
                buildSettings();
            } else if (category != null) {
                buildModules();
            } else {
                buildCategories();
            }
        } catch (Throwable t) {
            // a broken module must never close the game; go back to the first page
            category = null;
            module = null;
            offset = 0;
            this.clearChildren();
            buildCategories();
        }
        buildFooter();
    }

    private ButtonWidget add(String label, int x, int y, int w, ButtonWidget.PressAction action) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(label), action).dimensions(x, y, w, ROW_H).build();
        this.addDrawableChild(b);
        return b;
    }

    private void buildCategories() {
        List<Map.Entry<String, List<ClientModule>>> entries = new ArrayList<>(groups().entrySet());
        clampOffset(entries.size());
        int x = contentLeft();
        int w = contentWidth();
        for (int i = 0; i < visibleRows() && offset + i < entries.size(); i++) {
            Map.Entry<String, List<ClientModule>> e = entries.get(offset + i);
            long on = e.getValue().stream().filter(ClientModule::isEnabled).count();
            String name = e.getKey();
            add(name + "  (" + on + "/" + e.getValue().size() + " on)", x, rowY(i), w, b -> {
                category = name;
                offset = 0;
                rebuild();
            });
        }
    }

    private void buildModules() {
        List<ClientModule> list = groups().getOrDefault(category, List.of());
        clampOffset(list.size());
        int x = contentLeft();
        int w = contentWidth();
        int toggleW = Math.max(ROW_H + 24, w / 3);
        int nameW = w - toggleW - GAP;
        for (int i = 0; i < visibleRows() && offset + i < list.size(); i++) {
            ClientModule m = list.get(offset + i);
            int y = rowY(i);
            // tap the name: open the module's settings
            add(m.name(), x, y, nameW, b -> {
                module = m;
                offset = 0;
                rebuild();
            });
            // tap the switch: turn the module on or off (action modules just run)
            String label = m.isAction() ? "Run" : (m.isEnabled() ? "ON" : "OFF");
            add(label, x + nameW + GAP, y, toggleW, b -> {
                try {
                    if (m.isAction()) {
                        m.onClick();
                    } else {
                        m.toggle();
                    }
                } catch (Throwable ignored) {
                    // keep the menu open even if the module refuses
                }
                rebuild();
            });
        }
    }

    private void buildSettings() {
        // row 0 is always the on/off switch, the rest are the settings
        List<Setting> settings = visibleSettings();
        int total = settings.size() + 1;
        clampOffset(total);
        int x = contentLeft();
        int w = contentWidth();
        for (int i = 0; i < visibleRows() && offset + i < total; i++) {
            int index = offset + i;
            int y = rowY(i);
            if (index == 0) {
                ClientModule m = module;
                String label = m.isAction() ? "Run " + m.name()
                        : m.name() + ": " + (m.isEnabled() ? "ON" : "OFF");
                add(label, x, y, w, b -> {
                    try {
                        if (m.isAction()) {
                            m.onClick();
                        } else {
                            m.toggle();
                        }
                    } catch (Throwable ignored) {
                    }
                    rebuild();
                });
            } else {
                addSettingRow(settings.get(index - 1), x, y, w);
            }
        }
    }

    private void addSettingRow(Setting s, int x, int y, int w) {
        if (s instanceof BooleanSetting b) {
            add(b.name() + ": " + (b.get() ? "ON" : "OFF"), x, y, w, btn -> {
                b.set(!b.get());
                rebuild();
            });
        } else if (s instanceof ModeSetting m) {
            add(m.name() + ": " + m.get(), x, y, w, btn -> {
                m.next();
                rebuild();
            });
        } else if (s instanceof ActionSetting a) {
            add(a.name(), x, y, w, btn -> {
                try {
                    a.run();
                } catch (Throwable ignored) {
                }
                rebuild();
            });
        } else if (s instanceof NumberSetting n) {
            int side = ROW_H + 16;
            float step = n.step() > 0 ? n.step() : Math.max(0.01f, (n.max() - n.min()) / 20f);
            add("-", x, y, side, btn -> {
                n.set(Math.max(n.min(), n.get() - step));
                rebuild();
            });
            ButtonWidget mid = add(n.name() + ": " + n.formatted(), x + side + GAP, y, w - 2 * (side + GAP), btn -> { });
            mid.active = false;
            add("+", x + w - side, y, side, btn -> {
                n.set(Math.min(n.max(), n.get() + step));
                rebuild();
            });
        } else if (s instanceof StringSetting str) {
            String preview = str.get().isEmpty() ? "(tap to set)" : str.get();
            add(str.name() + ": " + preview, x, y, w, btn -> this.client.setScreen(
                    new TextInputScreen(this, str.name(), str.get(), 1024, str.presets(), value -> {
                        str.set(value);
                        rebuild();
                    })));
        } else if (s instanceof ColorSetting c) {
            add(c.name() + ": " + ColorSetting.hex(c.argb()), x, y, w, btn -> this.client.setScreen(
                    new ColorPickerScreen(this, c.name(), c::argb, c::setArgb, true)));
        } else if (s instanceof KeySetting k) {
            boolean waiting = capturingKey == k;
            String label = waiting ? k.name() + ": press a key..." : k.name() + ": " + keyName(k.value());
            add(label, x, y, w, btn -> capturingKey = k);
        } else if (s instanceof StringListSetting sl) {
            add(sl.name() + ": " + sl.size() + " entr" + (sl.size() == 1 ? "y" : "ies"), x, y, w,
                    btn -> this.client.setScreen(new StringListEditScreen(this, sl)));
        } else if (s instanceof BlockColorListSetting bl) {
            add(bl.name() + ": " + bl.selected().size() + " " + bl.noun(), x, y, w,
                    btn -> this.client.setScreen(new BlockListScreen(this, bl)));
        } else {
            // anything genuinely new to a future client update: fail safe rather than hide it entirely
            ButtonWidget info = add(s.name() + " (change on PC)", x, y, w, btn -> { });
            info.active = false;
        }
    }

    private static String keyName(int key) {
        if (key < 0) {
            return "unbound";
        }
        try {
            return net.minecraft.client.util.InputUtil.fromKeyCode(key, -1).getLocalizedText().getString();
        } catch (Throwable ignored) {
            return "key " + key;
        }
    }

    private void buildFooter() {
        int x = contentLeft();
        int w = contentWidth();
        int y = this.height - FOOTER_H;
        int third = (w - 2 * GAP) / 3;
        add("Up", x, y, third, b -> scroll(-visibleRows() + 1));
        add("Down", x + third + GAP, y, third, b -> scroll(visibleRows() - 1));
        add(module != null || category != null ? "Back" : "Close", x + 2 * (third + GAP), y, w - 2 * (third + GAP), b -> back());
    }

    // ---------- actions ----------

    private int rowCount() {
        if (module != null) {
            return visibleSettings().size() + 1;
        }
        Map<String, List<ClientModule>> g = groups();
        return category != null ? g.getOrDefault(category, List.of()).size() : g.size();
    }

    private void clampOffset(int total) {
        offset = Math.max(0, Math.min(offset, Math.max(0, total - visibleRows())));
    }

    private void scroll(int rows) {
        offset += rows;
        clampOffset(rowCount());
        rebuild();
    }

    private void back() {
        if (module != null) {
            module = null;
            offset = 0;
            rebuild();
        } else if (category != null) {
            category = null;
            offset = 0;
            rebuild();
        } else {
            close();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) {
            scroll(verticalAmount > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    @Override
    public void removed() {
        // called whenever this screen stops being the active one, whichever way that happens;
        // the right place to drop the key-capture listener so it never outlives the screen
        if (keyListener != null) {
            keyListener.remove();
            keyListener = null;
        }
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------- drawing ----------

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, COLOR_BG);
        String title = module != null ? module.name() : category != null ? category : "Petey Client";
        context.drawTextWithShadow(this.textRenderer, Text.literal(title), contentLeft() + 4, 10, COLOR_TITLE);
        int total = rowCount();
        if (total > visibleRows()) {
            int last = Math.min(total, offset + visibleRows());
            String range = (offset + 1) + "-" + last + " of " + total;
            int tw = this.textRenderer.getWidth(range);
            context.drawTextWithShadow(this.textRenderer, Text.literal(range), contentLeft() + contentWidth() - tw - 4, 10, COLOR_MUTED);
        }
        super.render(context, mouseX, mouseY, delta);
    }
}
