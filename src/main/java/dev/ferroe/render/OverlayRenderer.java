package dev.ferroe.render;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.ferroe.FerroeClient;
import dev.ferroe.hud.HudDragController;
import dev.ferroe.hud.HudManager;
import dev.ferroe.hud.NotificationManager;
import dev.ferroe.render.nanovg.GlStateSnapshot;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.util.Colors;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL33C;

/**
 * NanoVG HUD / ClickGUI overlay. Drawn once per frame from {@code GameRenderer.render} TAIL
 * so vanilla GUI and deferred passes do not paint over our layer.
 */
public final class OverlayRenderer {
    private static HudManager hudManager;
    private static NotificationManager notifications;
    private static int fbo = -1;

    private OverlayRenderer() {}

    public static void init(HudManager hud, NotificationManager toasts) {
        hudManager = hud;
        notifications = toasts;
    }

    public static float uiScale() {
        Minecraft mc = Minecraft.getInstance();
        if (!NVGRenderer.nativeOk()) {
            return Math.max(1.0F, (float) mc.getWindow().getGuiScale());
        }
        // Scale off the smaller of width/height vs a 1920x1080 reference, so a very tall
        // phone screen or a very small/large desktop window can't blow the HUD/GUI up to
        // huge or shrink it to unreadable — clamp to a sane, still-responsive range.
        float h = (float) mc.getWindow().getHeight();
        float w = (float) mc.getWindow().getWidth();
        float scale = Math.min(h / 1080.0F, (w / 1920.0F) * 1.35F);
        if (scale < 0.65F) scale = 0.65F;
        if (scale > 2.0F) scale = 2.0F;
        return scale;
    }

    /**
     * In-world HUD layer (watermark, arraylist, tracers, crosshair). Hidden for pause menu,
     * inventory, and other screens — only shown in gameplay and chat HUD-edit mode.
     */
    public static boolean worldHudVisible(Minecraft mc) {
        if (mc.level == null || mc.options.hideGui) {
            return false;
        }
        Screen screen = mc.screen;
        if (screen == null) {
            return true;
        }
        if (screen instanceof ChatScreen) {
            return true;
        }
        if (screen instanceof NvgDrawable) {
            return false;
        }
        return false;
    }

    /**
     * World ESP pass (boxes and chunk overlays drawn inside the level renderer).
     * <p>
     * Deliberately not the same rule as {@link #worldHudVisible}. This pass runs
     * while the world is being drawn, which happens on every frame including
     * frames where a screen is open — so leaving it on means the pause menu's
     * blur and its buttons composite over the top, and the marks stay visible
     * behind them instead of vanishing the moment you hit escape.
     * <p>
     * Screen-space parts — tracers, the HUD — still follow
     * {@link #worldHudVisible}, so they never draw over a menu.
     */
    public static boolean worldUnderlayVisible(Minecraft mc) {
        return mc.level != null && !mc.options.hideGui;
    }

    public static void render() {
        if (hudManager == null || !NVGRenderer.nativeOk()) {
            return;
        }
        var modules = FerroeClient.modules();
        if (modules == null || modules.clickGui == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RenderTarget target = mc.getMainRenderTarget();
        if (target == null) {
            return;
        }
        GpuTexture gpu = target.getColorTexture();
        if (!(gpu instanceof GlTexture colorTexture)) {
            return;
        }

        boolean nvgScreen = mc.screen instanceof NvgDrawable;
        boolean chatEditing = mc.screen instanceof ChatScreen;
        boolean drawHud = worldHudVisible(mc) && !nvgScreen;
        boolean drawToasts = worldHudVisible(mc) && notifications != null;
        if (!drawHud) {
            ScreenTracerRenderer.clear();
        }
        if (!nvgScreen && !drawHud && !drawToasts) {
            return;
        }

        try {
            GlStateSnapshot state = GlStateSnapshot.capture();
            try {
                if (!bindOverlayFbo(colorTexture, target.width, target.height)) {
                    return;
                }
                NVGRenderer vg = NVGRenderer.get();
                vg.setFontMode(modules.clickGui.font.get());
                if (!vg.hasFont()) {
                    return;
                }
                float scale = uiScale();
                float uiWidth = target.width / scale;
                float uiHeight = target.height / scale;
                vg.beginFrame(target.width, target.height, 1.0F);
                vg.save();
                vg.scale(scale);

                if (drawHud) {
                    safe(() -> {
                        long window = mc.getWindow().handle();
                        boolean lmb = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                        if (HudDragController.isDragging() || (lmb && (chatEditing || HudDragController.isInteractOnly()))) {
                            HudDragController.updateDrag(vg);
                        }
                        hudManager.render(vg, uiWidth, uiHeight);
                        Theme theme = FerroeClient.themes() != null ? FerroeClient.themes().current() : null;
                        if (theme != null) {
                            if (modules.jumpCircles != null && modules.jumpCircles.isEnabled()) {
                                JumpCircleRenderer.render(vg, theme, modules.jumpCircles);
                            }
                            if (modules.nameTags != null && modules.nameTags.isEnabled()) {
                                NameTagsRenderer.render(vg, theme, modules.nameTags);
                            }
                        }
                        // Tracers are not drawn here — see renderTracers(), which
                        // runs before vanilla's HUD so the hotbar sits over them.
                        if (chatEditing) {
                            renderChatEditOverlay(vg, uiWidth, uiHeight);
                        }
                    });
                }
                if (drawToasts) {
                    safe(() -> notifications.renderToasts(vg, uiWidth, uiHeight));
                }
                if (nvgScreen) {
                    safe(() -> ((NvgDrawable) mc.screen).renderNvg(vg, uiMouseX(), uiMouseY(), uiWidth, uiHeight));
                }
                vg.restore();
                vg.endFrame();
            } finally {
                state.restore();
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * The pass that runs <em>before</em> vanilla draws, from the head of
     * {@code Gui.render}.
     * <p>
     * Two things want to be underneath rather than on top, for different reasons.
     * <p>
     * Tracers run from the crosshair out to targets in every direction, so drawn
     * last they lie straight across the hotbar and the health bar. Here the hotbar
     * composites over them instead, and they still reach past it in whatever
     * direction they were heading.
     * <p>
     * The HUD only wants this while a screen is open. During play it belongs on
     * top, which is what the tail pass gives it; but the moment you open the pause
     * menu it should sit behind the blur the way the chunk overlays do, rather
     * than vanishing or floating over the buttons. Since {@code Gui.render} still
     * runs with a screen up, drawing it here puts it on the right side of the
     * screen render. The tail pass leaves it alone in that case, so it is never
     * drawn twice.
     */
    public static void renderBelowScreen() {
        if (!NVGRenderer.nativeOk()) {
            return;
        }
        var modules = FerroeClient.modules();
        if (modules == null || modules.clickGui == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // Our own NanoVG screens draw the HUD themselves; anything else is a
        // vanilla screen we want to sit behind.
        if (mc.level == null || mc.options.hideGui || mc.screen instanceof NvgDrawable) {
            return;
        }
        boolean tracers = ScreenTracerRenderer.hasQueued() && WorldProjection.isValid()
                && worldHudVisible(mc);
        boolean hudUnderScreen = hudManager != null && mc.screen != null
                && !(mc.screen instanceof ChatScreen);
        if (!tracers && !hudUnderScreen) {
            return;
        }
        RenderTarget target = mc.getMainRenderTarget();
        if (target == null || !(target.getColorTexture() instanceof GlTexture colorTexture)) {
            return;
        }
        try {
            GlStateSnapshot state = GlStateSnapshot.capture();
            try {
                if (!bindOverlayFbo(colorTexture, target.width, target.height)) {
                    return;
                }
                NVGRenderer vg = NVGRenderer.get();
                vg.setFontMode(modules.clickGui.font.get());
                if (!vg.hasFont()) {
                    return;
                }
                float scale = uiScale();
                float uiWidth = target.width / scale;
                float uiHeight = target.height / scale;
                vg.beginFrame(target.width, target.height, 1.0F);
                vg.save();
                vg.scale(scale);
                if (hudUnderScreen) {
                    safe(() -> hudManager.render(vg, uiWidth, uiHeight));
                }
                if (tracers) {
                    safe(() -> ScreenTracerRenderer.render(vg, uiWidth / 2.0F, uiHeight / 2.0F));
                }
                vg.restore();
                vg.endFrame();
            } finally {
                state.restore();
            }
        } catch (Throwable ignored) {
        }
        if (tracers) {
            ScreenTracerRenderer.clear();
        }
    }

    private static boolean fallbackLogged;

    /** Android / no-NanoVG path: draws the HUD with vanilla GuiGraphics at the tail of Gui.render. */
    public static void renderFallbackHud(net.minecraft.client.gui.GuiGraphics gg) {
        if (hudManager == null || NVGRenderer.nativeOk()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        var modules = FerroeClient.modules();
        if (modules == null || modules.clickGui == null || !worldHudVisible(mc) || mc.screen instanceof NvgDrawable) {
            return;
        }
        boolean chatEditing = mc.screen instanceof ChatScreen;
        dev.ferroe.render.nanovg.GfxRenderer vg = (dev.ferroe.render.nanovg.GfxRenderer) NVGRenderer.get();
        vg.bind(gg);
        try {
            float uiWidth = mc.getWindow().getGuiScaledWidth();
            float uiHeight = mc.getWindow().getGuiScaledHeight();
            safe(() -> {
                if (HudDragController.isDragging() || chatEditing || HudDragController.isInteractOnly()) {
                    HudDragController.updateDrag(vg);
                }
                hudManager.render(vg, uiWidth, uiHeight);
                Theme theme = FerroeClient.themes() != null ? FerroeClient.themes().current() : null;
                if (theme != null) {
                    if (modules.jumpCircles != null && modules.jumpCircles.isEnabled()) {
                        JumpCircleRenderer.render(vg, theme, modules.jumpCircles);
                    }
                    if (modules.nameTags != null && modules.nameTags.isEnabled()) {
                        NameTagsRenderer.render(vg, theme, modules.nameTags);
                    }
                }
                if (chatEditing) {
                    renderChatEditOverlay(vg, uiWidth, uiHeight);
                }
                if (notifications != null) {
                    notifications.renderToasts(vg, uiWidth, uiHeight);
                }
                if (ScreenTracerRenderer.hasQueued() && WorldProjection.isValid()) {
                    ScreenTracerRenderer.render(vg, uiWidth / 2.0F, uiHeight / 2.0F);
                }
            });
        } finally {
            vg.unbind();
            ScreenTracerRenderer.clear();
        }
    }

    /** Draws an NvgDrawable screen through the fallback renderer (called from the screen's own render). */
    public static void renderScreenFallback(net.minecraft.client.gui.GuiGraphics gg, NvgDrawable screen, int mouseX, int mouseY) {
        if (NVGRenderer.nativeOk()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        dev.ferroe.render.nanovg.GfxRenderer vg = (dev.ferroe.render.nanovg.GfxRenderer) NVGRenderer.get();
        vg.bind(gg);
        try {
            screen.renderNvg(vg, uiMouseX(), uiMouseY(), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        } catch (Throwable t) {
            if (!fallbackLogged) {
                fallbackLogged = true;
                FerroeClient.LOGGER.warn("Menu draw failed once (skipping): {}", t.toString());
            }
        } finally {
            vg.unbind();
        }
    }

    private static void safe(Runnable task) {
        try {
            task.run();
        } catch (Throwable ignored) {
        }
    }

    private static void renderChatEditOverlay(NVGRenderer vg, float uiWidth, float uiHeight) {
        Theme theme = FerroeClient.themes().current();
        for (HudManager.Placement p : hudManager.layout(vg, uiWidth, uiHeight, true)) {
            boolean hidden = !p.component().visible();
            boolean active = p.contains(uiMouseX(), uiMouseY()) || p.component() == HudDragController.draggedComponent();
            vg.save();
            if (hidden) {
                vg.alpha(0.35F);
            }
            hudManager.renderPlacement(vg, p);
            vg.restore();

            float pad = 3.0F;
            float x0 = p.x() - pad;
            float y0 = p.y() - pad;
            float x1 = p.x() + p.w() + pad;
            float y1 = p.y() + p.h() + pad;
            float arm = Math.min(12.0F, Math.min(p.w(), p.h()) * 0.18F);
            int frame = active
                    ? Colors.withAlpha(0xFFFFFF, 0.82F)
                    : Colors.withAlpha(theme.textMuted(), hidden ? 0.28F : 0.42F);
            float stroke = active ? 1.35F : 0.9F;
            drawHudEditFrame(vg, x0, y0, x1, y1, arm, stroke, frame);

            if (active) {
                String scaleLabel = String.format(java.util.Locale.ROOT, "%.1fx", p.component().getScale());
                float labelW = vg.textWidth(scaleLabel, 10.0F) + 10.0F;
                float bx = p.x() + (p.w() - labelW) / 2.0F;
                float by = p.y() + p.h() + 5.0F;
                vg.rect(bx, by, labelW, 15.0F, 4.0F, Colors.withAlpha(0x000000, 0.62F));
                vg.text(scaleLabel, bx + 5.0F, by + 11.0F, 10.0F, Colors.withAlpha(0xFFFFFF, 0.92F));
            }
        }
    }

    /** Corner arms only — no full bounding box (distinct from reference-style rect outlines). */
    private static void drawHudEditFrame(NVGRenderer vg, float x0, float y0, float x1, float y1,
                                         float arm, float stroke, int color) {
        vg.line(x0, y0, x0 + arm, y0, stroke, color);
        vg.line(x0, y0, x0, y0 + arm, stroke, color);
        vg.line(x1, y0, x1 - arm, y0, stroke, color);
        vg.line(x1, y0, x1, y0 + arm, stroke, color);
        vg.line(x0, y1, x0 + arm, y1, stroke, color);
        vg.line(x0, y1, x0, y1 - arm, stroke, color);
        vg.line(x1, y1, x1 - arm, y1, stroke, color);
        vg.line(x1, y1, x1, y1 - arm, stroke, color);
    }

    private static boolean bindOverlayFbo(GlTexture colorTexture, int width, int height) {
        if (fbo == -1) {
            fbo = GL33C.glGenFramebuffers();
        }
        GL33C.glBindFramebuffer(36160, fbo);
        GL33C.glFramebufferTexture2D(36160, 36064, 3553, colorTexture.glId(), 0);
        if (GL33C.glCheckFramebufferStatus(36160) != 36053) {
            return false;
        }
        GL33C.glViewport(0, 0, width, height);
        GL33C.glDisable(3089);
        return true;
    }

    public static float uiMouseX() {
        Minecraft mc = Minecraft.getInstance();
        return (float) (mc.mouseHandler.xpos()
                * (double) mc.getWindow().getWidth()
                / (double) Math.max(1, mc.getWindow().getScreenWidth())) / uiScale();
    }

    public static float uiMouseY() {
        Minecraft mc = Minecraft.getInstance();
        return (float) (mc.mouseHandler.ypos()
                * (double) mc.getWindow().getHeight()
                / (double) Math.max(1, mc.getWindow().getScreenHeight())) / uiScale();
    }

    public static float guiToUi(double guiCoord) {
        Minecraft mc = Minecraft.getInstance();
        return (float) (guiCoord * mc.getWindow().getGuiScale()) / uiScale();
    }

    public static float uiWidth() {
        return Minecraft.getInstance().getWindow().getWidth() / uiScale();
    }

    public static float uiHeight() {
        return Minecraft.getInstance().getWindow().getHeight() / uiScale();
    }
}
