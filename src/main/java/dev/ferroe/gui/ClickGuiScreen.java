package dev.ferroe.gui;

import dev.ferroe.FerroeClient;
import dev.ferroe.gui.config.ConfigPanel;
import dev.ferroe.gui.panel.CategoryPanel;
import dev.ferroe.gui.panel.Panel;
import dev.ferroe.gui.panel.SearchPanel;
import dev.ferroe.module.Category;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.client.ClickGuiModule;
import dev.ferroe.render.BlurHook;
import dev.ferroe.render.NvgDrawable;
import dev.ferroe.render.OverlayRenderer;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class ClickGuiScreen extends Screen implements NvgDrawable {
    private static final ClickGuiState STATE = new ClickGuiState();
    private static final float FIDGET_W = 118.0F;
    private static final float FIDGET_H = 28.0F;

    private final List<Panel> panels = new ArrayList<>();
    private final Animation openAnim = new Animation(180.0F, 0.0F);
    protected final ConfigPanel configPanel = new ConfigPanel();
    protected final StringEditOverlay stringEditOverlay = new StringEditOverlay(FerroeClient.themes());
    private final Screen parent;
    private boolean closing;
    private boolean fidgetHovered;
    private Panel dragging;
    private float dragOffsetX;
    private float dragOffsetY;
    private float pressX;
    private float pressY;
    private boolean dragMoved;
    private Panel pressedContentPanel;

    public ClickGuiScreen() {
        this(null);
    }

    public ClickGuiScreen(Screen parent) {
        super(Component.literal("Ferroe Client"));
        this.parent = parent;
        STATE.ensureDefaultLayout(scaledUiWidth(), scaledUiHeight());
        ModuleManager modules = FerroeClient.modules();
        ThemeManager themes = FerroeClient.themes();
        for (Category category : Category.values()) {
            panels.add(new CategoryPanel(category, modules, themes, STATE));
        }
        panels.add(new SearchPanel(modules, themes, STATE));
        openAnim.setTarget(1.0F);
    }

    @Override
    public void added() {
        super.added();
        STATE.onViewportChanged(scaledUiWidth(), scaledUiHeight());
        STATE.collapseAllModules();
        for (Panel panel : panels) {
            if (panel instanceof CategoryPanel category) {
                category.collapseAllEntries();
            } else if (panel instanceof SearchPanel search) {
                search.collapseAllEntries();
            }
        }
        guiModule().syncFromScreen(true);
        UiSounds.guiOpen();
    }

    public String styleId() {
        return "Dropdown iOS";
    }

    public Screen parentScreen() {
        return parent;
    }

    public static ClickGuiState state() {
        return STATE;
    }

    protected ClickGuiModule guiModule() {
        return FerroeClient.modules().clickGui;
    }

    /** "GUI Scale" setting — multiplies on top of the base auto UI scale, for this menu only. */
    protected float guiScale() {
        return guiModule().guiScale.getFloat();
    }

    protected float scaledUiWidth() {
        return OverlayRenderer.uiWidth() / guiScale();
    }

    protected float scaledUiHeight() {
        return OverlayRenderer.uiHeight() / guiScale();
    }

    /** Close requested by disabling Ferroe+ — avoid toggling the module again. */
    public void closeFromModule() {
        if (!closing) {
            closing = true;
            openAnim.setTarget(0.0F);
            UiSounds.guiClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        // Title/pause menus stay open underneath — they never receive resize while
        // ClickGUI is the active screen, so their buttons keep stale coordinates.
        if (parent != null && parent != this) {
            parent.resize(width, height);
        }
        STATE.onViewportChanged(scaledUiWidth(), scaledUiHeight());
    }

    @Override
    public void onClose() {
        if (!closing) {
            closing = true;
            openAnim.setTarget(0.0F);
            UiSounds.guiClose();
        }
    }

    @Override
    public void removed() {
        BlurHook.clear();
        FerroeClient.config().save();
        guiModule().syncFromScreen(false);
    }

    /** Guards against re-entering {@link #render} when drawing the parent menu. */
    private static boolean renderingParent;

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Keep title / menu buttons visible under the ClickGUI when opened from a menu.
        if (parent != null && parent != this && minecraft != null && minecraft.level == null
                && !renderingParent) {
            renderingParent = true;
            try {
                parent.render(guiGraphics, 0, 0, partialTick);
            } catch (Throwable ignored) {
                // A parent screen that fails to draw must not take the ClickGUI
                // with it — the panels below are the part that matters.
            } finally {
                renderingParent = false;
            }
        }
        int alpha = (int) ((parent != null && minecraft != null && minecraft.level == null ? 48.0F : 68.0F) * openAnim.value());
        guiGraphics.fill(0, 0, width, height, alpha << 24 | 0x0A0910);
        OverlayRenderer.renderScreenFallback(guiGraphics, this, mouseX, mouseY);
        finishCloseIfDone();
    }

    @Override
    public void tick() {
        finishCloseIfDone();
        this.pollPointerDrag();
    }

    /** Keep sliders/widgets updating while LMB is held — menu click routing skips normal drag events. */
    private void pollPointerDrag() {
        if (minecraft == null || configPanel.isOpen() || stringEditOverlay.isOpen()) {
            return;
        }
        if (GLFW.glfwGetMouseButton(minecraft.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS) {
            return;
        }
        if (dragging != null) {
            this.updatePointerDrag(this.pointerX(), this.pointerY());
            return;
        }
        if (pressedContentPanel != null) {
            this.updatePointerDrag(this.pointerX(), this.pointerY());
            return;
        }
        for (Panel panel : panels) {
            if (panel.isDraggingWidget()) {
                panel.mouseDragged(this.pointerX(), this.pointerY());
                return;
            }
        }
    }

    private void updatePointerDrag(float mx, float my) {
        if (configPanel.isOpen() || stringEditOverlay.isOpen()) {
            return;
        }
        if (dragging != null) {
            if (Math.abs(mx - pressX) + Math.abs(my - pressY) > 1.0F) {
                dragMoved = true;
            }
            // Move immediately so the panel tracks the cursor 1:1 (no dead zone stutter).
            dragging.moveTo(mx - dragOffsetX, my - dragOffsetY);
            return;
        }
        if (pressedContentPanel != null) {
            pressedContentPanel.mouseDragged(mx, my);
        }
    }

    private void finishCloseIfDone() {
        if (closing && openAnim.isDone()) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // On menus, parent already drew the real background + buttons — skip panorama/blur wash.
        if (parent != null && minecraft != null && minecraft.level == null) {
            BlurHook.clear();
            return;
        }
        if (minecraft.level == null) {
            renderPanorama(guiGraphics, partialTick);
        }
        if (guiModule().blur.get() && !dev.ferroe.gui.look.LowEnd.on()) {
            BlurHook.set(guiModule().blurStrength.getFloat() * openAnim.value());
            guiGraphics.blurBeforeThisStratum();
        } else {
            BlurHook.clear();
        }
    }

    @Override
    public void renderNvg(NVGRenderer vg, float mouseX, float mouseY, float uiWidth, float uiHeight) {
        vg.setFontMode(guiModule().font.get());
        if (!vg.hasFont()) {
            return;
        }
        // "GUI Scale" — everything below this point lays out and hit-tests in a
        // virtual space divided by it; the vg.scale(s) call re-expands it on screen.
        float s = guiScale();
        mouseX /= s;
        mouseY /= s;
        uiWidth /= s;
        uiHeight /= s;
        // Also per frame, not just in the constructor. Opening the GUI while the
        // window is minimised gives a viewport too small to lay out against, and
        // the constructor is the only chance it used to get — so the panels stayed
        // wherever they were. This picks the layout up on the first real frame.
        STATE.onViewportChanged(uiWidth, uiHeight);
        float t = openAnim.value();
        if (t <= 0.002F && closing) {
            return;
        }
        vg.save();
        vg.scale(s);
        vg.alpha(t);
        dev.ferroe.gui.look.GuiLook.drawBackdrop(vg, uiWidth, uiHeight, 1.0F);
        // Update panel drag every frame (tick is only 20 Hz — that was the lag).
        if (dragging != null && minecraft != null
                && GLFW.glfwGetMouseButton(minecraft.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS) {
            this.updatePointerDrag(this.pointerX(), this.pointerY());
        }
        for (int i = panels.size() - 1; i >= 0; i--) {
            panels.get(i).render(vg, mouseX, mouseY, uiWidth, uiHeight);
        }
        renderFidget(vg, mouseX, mouseY, uiWidth, uiHeight);
        configPanel.render(vg, mouseX, mouseY, uiWidth, uiHeight);
        stringEditOverlay.render(vg, mouseX, mouseY, uiWidth, uiHeight);
        vg.restore();
    }

    private void renderFidget(NVGRenderer vg, float mouseX, float mouseY, float uiWidth, float uiHeight) {
        Theme theme = FerroeClient.themes().current();
        float fx = (uiWidth - FIDGET_W) / 2.0F;
        float fy = uiHeight - FIDGET_H - 14.0F;
        boolean hover = mouseX >= fx && mouseX <= fx + FIDGET_W && mouseY >= fy && mouseY <= fy + FIDGET_H;
        boolean lit = hover || configPanel.isOpen();
        if (lit != fidgetHovered) {
            fidgetHovered = lit;
            if (lit) {
                UiSounds.hover();
            }
        }
        vg.rect(fx, fy, FIDGET_W, FIDGET_H, 6.0F, theme.surfaceHeader());
        vg.rectOutline(fx, fy, FIDGET_W, FIDGET_H, 6.0F, 0.75F,
                Colors.lerp(theme.border(), theme.borderHover(), lit ? 1.0F : 0.0F));
        float gx = fx + 14.0F;
        float gy = fy + 10.0F;
        int icon = lit ? theme.iconColorHover() : theme.iconColor();
        vg.rect(gx, gy, 10.0F, 8.0F, 1.5F, icon);
        vg.line(gx + 2.0F, gy + 3.0F, gx + 8.0F, gy + 3.0F, 1.0F, theme.surfaceHeader());
        vg.text("Configs", fx + 30.0F, fy + 14.0F, 13.0F, lit ? theme.textPrimary() : theme.textMuted());
    }

    private boolean fidgetHit(float mx, float my) {
        float fx = (scaledUiWidth() - FIDGET_W) / 2.0F;
        float fy = scaledUiHeight() - FIDGET_H - 14.0F;
        return mx >= fx && mx <= fx + FIDGET_W && my >= fy && my <= fy + FIDGET_H;
    }

    protected float pointerX() {
        return OverlayRenderer.uiMouseX() / guiScale();
    }

    protected float pointerY() {
        return OverlayRenderer.uiMouseY() / guiScale();
    }

    /**
     * Route mouse presses from {@link dev.ferroe.mixin.MouseHandlerMixin} on title/pause menus
     * where Screen.mouseClicked may not reach NVG hit-tests reliably.
     */
    public boolean dispatchPointerPressFromHandler(int button) {
        float mx = this.pointerX();
        float my = this.pointerY();
        if (this.handlePointerPress(mx, my, button)) {
            return true;
        }
        if (minecraft != null && minecraft.level == null) {
            double guiX = minecraft.mouseHandler.xpos()
                    * (double) minecraft.getWindow().getWidth()
                    / (double) Math.max(1, minecraft.getWindow().getScreenWidth());
            double guiY = minecraft.mouseHandler.ypos()
                    * (double) minecraft.getWindow().getHeight()
                    / (double) Math.max(1, minecraft.getWindow().getScreenHeight());
            return this.handlePointerPress(
                    OverlayRenderer.guiToUi(guiX) / guiScale(), OverlayRenderer.guiToUi(guiY) / guiScale(), button);
        }
        return false;
    }

    public boolean dispatchPointerReleaseFromHandler(int button) {
        return this.handlePointerRelease(button);
    }

    private boolean handlePointerPress(float mx, float my, int button) {
        NVGRenderer vg = NVGRenderer.get();
        float uiWidth = scaledUiWidth();
        float uiHeight = scaledUiHeight();
        for (Panel panel : panels) {
            panel.beginLayout(uiWidth, uiHeight);
        }
        blurSearchUnlessHit(mx, my);
        if (stringEditOverlay.isOpen()) {
            stringEditOverlay.mouseClicked(mx, my, button);
            return true;
        }
        if (configPanel.isOpen()) {
            configPanel.mouseClicked(mx, my, button);
            return true;
        }
        if (fidgetHit(mx, my)) {
            configPanel.open();
            UiSounds.guiOpen();
            return true;
        }
        for (int i = panels.size() - 1; i >= 0; --i) {
            Panel panel = panels.get(i);
            if (panel.headerHit(mx, my)) {
                bringToFront(panel);
                // Collapse: RMB anywhere on the header, or LMB on the −/+ glyph.
                // LMB elsewhere on the header only starts a drag (no toggle on release).
                if (button == 1 || (button == 0 && panel.collapseGlyphHit(mx, my))) {
                    panel.toggleCollapsed();
                    UiSounds.panelCollapse();
                    return true;
                }
                if (button == 0) {
                    dragging = panel;
                    dragOffsetX = mx - panel.rawX();
                    dragOffsetY = my - panel.rawY();
                    pressX = mx;
                    pressY = my;
                    dragMoved = false;
                }
                return true;
            }
            if (panel.bodyHit(vg, mx, my, uiHeight)) {
                bringToFront(panel);
                if (panel.mouseClicked(mx, my, button)) {
                    pressedContentPanel = panel;
                    return true;
                }
            }
        }
        return false;
    }

    private boolean handlePointerRelease(int button) {
        if (configPanel.isOpen() || stringEditOverlay.isOpen()) {
            return true;
        }
        if (dragging == null) {
            if (pressedContentPanel != null) {
                pressedContentPanel.mouseReleased();
                pressedContentPanel = null;
                return true;
            }
            return false;
        }
        if (dragMoved) {
            STATE.markCustomized();
        }
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        float mx = this.pointerX();
        float my = this.pointerY();
        if (this.handlePointerPress(mx, my, event.button())) {
            return true;
        }
        if (minecraft != null && minecraft.level == null) {
            mx = OverlayRenderer.guiToUi(event.x()) / guiScale();
            my = OverlayRenderer.guiToUi(event.y()) / guiScale();
            if (this.handlePointerPress(mx, my, event.button())) {
                return true;
            }
        }
        return true;
    }

    private void blurSearchUnlessHit(float mx, float my) {
        for (Panel panel : panels) {
            if (panel instanceof SearchPanel search) {
                search.blurIfClickOutside(mx, my);
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (configPanel.isOpen()) {
            return true;
        }
        this.updatePointerDrag(this.pointerX(), this.pointerY());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.handlePointerRelease(event.button());
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        float mx = this.pointerX();
        float my = this.pointerY();
        if (configPanel.isOpen()) {
            configPanel.mouseScrolled(mx, my, scrollY);
            return true;
        }
        if (stringEditOverlay.isOpen()) {
            return true;
        }
        NVGRenderer vg = NVGRenderer.get();
        float uiHeight = scaledUiHeight();
        for (Panel panel : panels) {
            if (panel.bodyHit(vg, mx, my, uiHeight) || panel.headerHit(mx, my)) {
                panel.onScroll(scrollY);
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (stringEditOverlay.isOpen()) {
            stringEditOverlay.keyPressed(event.key());
            return true;
        }
        if (configPanel.isOpen()) {
            configPanel.keyPressed(event.key());
            return true;
        }
        for (Panel panel : panels) {
            if (panel.isListening()) {
                panel.keyPressed(event.key());
                return true;
            }
        }
        if (event.isEscape() || guiModule().getKeybind().matches(event.key())) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (stringEditOverlay.isOpen()) {
            stringEditOverlay.charTyped(event.codepoint());
            return true;
        }
        if (configPanel.isOpen()) {
            configPanel.charTyped(event.codepoint());
            return true;
        }
        for (Panel panel : panels) {
            if (panel.isListening()) {
                panel.charTyped(event.codepoint());
                return true;
            }
        }
        return super.charTyped(event);
    }

    private void bringToFront(Panel panel) {
        if (panels.remove(panel)) {
            panels.addFirst(panel);
        }
    }

    public void openStringEdit(dev.ferroe.settings.StringSetting setting) {
        stringEditOverlay.open(setting);
    }

    public void openBlockPicker(dev.ferroe.settings.BlockListSetting setting) {
        dev.ferroe.gui.picker.BlockGridModel model = new dev.ferroe.gui.picker.BlockGridModel(setting, () -> {
            var blockEsp = FerroeClient.modules().blockEsp;
            return blockEsp != null ? blockEsp.lineColor.get() : Colors.FERROE_ACCENT;
        }, "Pick Block");
        minecraft.setScreen(new IconPickerScreen(this, model, FerroeClient.themes()));
    }

    public void openIconPicker(dev.ferroe.settings.IconListSetting setting) {
        dev.ferroe.gui.picker.IconListGridModel model = new dev.ferroe.gui.picker.IconListGridModel(setting);
        minecraft.setScreen(new IconPickerScreen(this, model, FerroeClient.themes()));
    }
}
