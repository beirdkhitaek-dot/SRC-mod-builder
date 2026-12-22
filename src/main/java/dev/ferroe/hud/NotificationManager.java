package dev.ferroe.hud;

import dev.ferroe.module.modules.client.HudModule;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.anim.Easing;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Ferroe notification toasts — body only (no left MODULE / label chip).
 */
public class NotificationManager extends HudComponent {
    private static final float ANCHOR_W = 200.0F;
    private static final float TOAST_H = 24.0F;
    private static final float GAP = 5.0F;
    private static final float PAD = 9.0F;
    private static final float FONT_BODY = 11.0F;
    private static final float MIN_W = 120.0F;
    private static final float MAX_W = 230.0F;

    private final ThemeManager themes;
    private final HudModule hud;
    private final List<Toast> toasts = new ArrayList<>();

    public NotificationManager(ThemeManager themes, HudModule hud) {
        super("notifications", 0.985F, 0.78F,
                () -> hud.isEnabled() && (hud.notifications.get() || hud.moduleToasts.get()));
        this.themes = themes;
        this.hud = hud;
    }

    public void push(String moduleName, boolean enabled) {
        if (!hud.isEnabled() || !hud.notifications.get()) {
            return;
        }
        enqueue(moduleName + (enabled ? " on" : " off"), enabled ? ToastKind.ON : ToastKind.OFF);
    }

    public void pushInfo(String text) {
        if (!hud.isEnabled() || !hud.notifications.get()) {
            return;
        }
        enqueue(text, ToastKind.INFO);
    }

    public void pushModuleAlert(String text) {
        if (!hud.isEnabled() || !hud.moduleToasts.get()) {
            return;
        }
        enqueue(flattenAlert(text), ToastKind.ALERT);
    }

    public void pushModuleAlert(String label, String detail) {
        if (!hud.isEnabled() || !hud.moduleToasts.get()) {
            return;
        }
        if (label == null || label.isBlank()) {
            enqueue(detail == null ? "" : detail, ToastKind.ALERT);
        } else if (detail == null || detail.isBlank()) {
            enqueue(label, ToastKind.ALERT);
        } else {
            enqueue(label + " · " + detail, ToastKind.ALERT);
        }
    }

    /** Weather / oversized ephemeral toast (does not require module-toast toggles alone). */
    public void pushWeather(String text) {
        if (!hud.isEnabled()) {
            return;
        }
        enqueue(text, ToastKind.WEATHER);
    }

    private static String flattenAlert(String text) {
        if (text == null) {
            return "";
        }
        return text.replace('\u00b7', '·').trim();
    }

    private void enqueue(String detail, ToastKind kind) {
        synchronized (toasts) {
            toasts.add(new Toast(detail, kind));
            if (toasts.size() > 6) {
                toasts.removeFirst();
            }
        }
    }

    @Override
    public float measureWidth(NVGRenderer vg) {
        return ANCHOR_W;
    }

    @Override
    public float measureHeight(NVGRenderer vg) {
        return TOAST_H;
    }

    @Override
    public void render(NVGRenderer vg, float x, float y, float w, float h) {
    }

    public void renderToasts(NVGRenderer vg, float uiWidth, float uiHeight) {
        if (!hud.isEnabled() || (!hud.notifications.get() && !hud.moduleToasts.get() && !hasWeatherToast())) {
            return;
        }
        Theme theme = themes.current();
        float life = hud.notifyDuration.getFloat();
        List<Toast> alive;
        synchronized (toasts) {
            Iterator<Toast> it = toasts.iterator();
            alive = new ArrayList<>();
            while (it.hasNext()) {
                Toast toast = it.next();
                float toastLife = toast.kind == ToastKind.WEATHER ? 10.0F : life;
                float lifeNanos = toastLife * 1.0E9F;
                if (System.nanoTime() - toast.bornNanos > lifeNanos + 350_000_000L) {
                    it.remove();
                } else {
                    alive.add(toast);
                }
            }
        }

        boolean editing = HudDragController.isEditing();
        if (alive.isEmpty() && !editing) {
            return;
        }

        float scale = getScale();
        float w = ANCHOR_W * scale;
        float h = TOAST_H * scale;
        float boxX = getFx() * (uiWidth - w);
        float boxY = getFy() * (uiHeight - h);
        vg.save();
        vg.translate(Math.round(boxX), Math.round(boxY));
        vg.scale(scale);
        float rightEdge = ANCHOR_W;
        float yCursor = TOAST_H;

        for (int i = alive.size() - 1; i >= 0; i--) {
            Toast toast = alive.get(i);
            float toastLife = toast.kind == ToastKind.WEATHER ? 10.0F : life;
            float age = (System.nanoTime() - toast.bornNanos) / 1.0E9F;
            float fadeOut = Math.clamp((toastLife + 0.35F - age) / 0.35F, 0.0F, 1.0F);
            float rise = toast.rise.value();
            yCursor -= drawToast(vg, theme, rightEdge, yCursor, rise, fadeOut, toast) + GAP;
        }

        if (alive.isEmpty()) {
            drawToast(vg, theme, rightEdge, yCursor, 1.0F, 0.6F,
                    new Toast("Notifications appear here", ToastKind.INFO));
        }
        vg.restore();
    }

    private boolean hasWeatherToast() {
        synchronized (toasts) {
            for (Toast t : toasts) {
                if (t.kind == ToastKind.WEATHER) {
                    return true;
                }
            }
        }
        return false;
    }

    private float drawToast(NVGRenderer vg, Theme theme, float rightEdge, float bottom, float rise, float fadeOut, Toast toast) {
        boolean weather = toast.kind == ToastKind.WEATHER;
        float height = weather ? TOAST_H * 2.5F : TOAST_H;
        float font = weather ? FONT_BODY * 2.5F : FONT_BODY;
        float pad = weather ? PAD * 2.5F : PAD;
        float minW = weather ? MIN_W * 2.5F : MIN_W;
        float maxW = weather ? Math.min(MAX_W * 2.5F, 420.0F) : MAX_W;

        String detail = toast.detail.isBlank() ? "…" : toast.detail;
        float detailW = Math.min(vg.textWidth(detail, font), maxW - pad * 2.0F);
        float w = Math.clamp(pad + detailW + pad, minW, maxW);
        float x = rightEdge - (weather ? Math.min(w, rightEdge) : w);
        if (weather) {
            // Anchor weather toasts to the right edge of the notification stack.
            x = rightEdge - w;
        }
        float y = bottom - height + (1.0F - rise) * (weather ? 16.0F : 10.0F);
        float cy = y + height * 0.5F;

        vg.save();
        vg.alpha(fadeOut);
        if (weather) {
            HudWash.panel(vg, x, y, w, height, HudWash.CHIP_RADIUS * 1.5F);
        } else {
            HudWash.panel(vg, x, y, w, height);
        }

        int detailColor = switch (toast.kind) {
            case ON -> theme.textPrimary();
            case OFF -> theme.textMuted();
            case INFO -> theme.textPrimary();
            case ALERT -> theme.textPrimary();
            case WEATHER -> theme.textPrimary();
        };
        vg.textTruncated(detail, x + pad, cy, font, detailColor, w - pad * 2.0F);
        vg.restore();
        return height;
    }

    private enum ToastKind {
        ON, OFF, INFO, ALERT, WEATHER
    }

    private static final class Toast {
        final String detail;
        final ToastKind kind;
        final long bornNanos = System.nanoTime();
        final Animation rise = new Animation(240.0F, 0.0F, Easing.EASE_OUT_CUBIC);

        Toast(String detail, ToastKind kind) {
            this.detail = detail == null ? "" : detail;
            this.kind = kind;
            rise.setTarget(1.0F);
        }
    }
}
