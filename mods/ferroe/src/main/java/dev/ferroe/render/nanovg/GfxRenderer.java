package dev.ferroe.render.nanovg;

import dev.ferroe.util.Colors;
import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

/**
 * Fallback renderer used when NanoVG's native library cannot load (Android / Zalith, where
 * lwjgl-nanovg has no bionic build). It draws the same API through vanilla {@link GuiGraphics},
 * so every menu and the HUD still work — just without anti-aliased curves, glow or images.
 */
public final class GfxRenderer extends NVGRenderer {
    private GuiGraphics g;
    private Matrix3x2fStack pose;
    private float alpha = 1.0F;
    private final ArrayDeque<float[]> saved = new ArrayDeque<>(); // {alpha, scissorsPushed}
    private int scissors;

    GfxRenderer() {
        super(true);
    }

    public void bind(GuiGraphics graphics) {
        this.g = graphics;
        this.pose = graphics.pose();
        this.alpha = 1.0F;
        this.saved.clear();
        this.scissors = 0;
    }

    public void unbind() {
        while (scissors > 0 && g != null) {
            g.disableScissor();
            scissors--;
        }
        while (!saved.isEmpty()) {
            saved.pop();
            pose.popMatrix();
        }
        g = null;
        pose = null;
    }

    private boolean ready() {
        return g != null;
    }

    private int col(int argb) {
        int a = Math.round(Colors.alpha(argb) * alpha);
        return (Math.clamp(a, 0, 255) << 24) | (argb & 0xFFFFFF);
    }

    private static boolean invisible(int c) {
        return (c >>> 24) < 4;
    }

    // ---- state ----
    @Override public boolean hasFont() { return true; }
    @Override public void setFontMode(String mode) { }
    @Override public void beginFrame(float width, float height, float pixelRatio) { }
    @Override public void endFrame() { }

    @Override
    public void save() {
        if (!ready()) return;
        pose.pushMatrix();
        saved.push(new float[] {alpha, scissors});
    }

    @Override
    public void restore() {
        if (!ready() || saved.isEmpty()) return;
        float[] s = saved.pop();
        alpha = s[0];
        while (scissors > (int) s[1]) {
            g.disableScissor();
            scissors--;
        }
        pose.popMatrix();
    }

    @Override public void scale(float s) { if (ready()) pose.scale(s, s); }
    @Override public void translate(float x, float y) { if (ready()) pose.translate(x, y); }
    @Override public void rotate(float radians) { if (ready()) pose.rotate(radians); }
    @Override public void transform(float a, float b, float c, float d, float e, float f) {
        if (ready()) pose.mul(new Matrix3x2f(a, b, c, d, e, f));
    }

    @Override
    public void alpha(float a) {
        alpha *= Math.clamp(a, 0.0F, 1.0F);
    }

    @Override
    public void scissor(float x, float y, float w, float h) {
        if (!ready()) return;
        g.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
        scissors++;
    }

    // ---- primitives ----
    private void quad(float x, float y, float w, float h, int c) {
        if (w <= 0 || h <= 0 || invisible(c)) return;
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(w, h);
        g.fill(0, 0, 1, 1, c);
        pose.popMatrix();
    }

    private void vquad(float x, float y, float w, float h, int from, int to) {
        if (w <= 0 || h <= 0) return;
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(w, h);
        g.fillGradient(0, 0, 1, 1, from, to);
        pose.popMatrix();
    }

    private static float inset(float d, float r) {
        if (d >= r) return 0.0F;
        float k = r - d;
        return r - (float) Math.sqrt(Math.max(0.0F, r * r - k * k));
    }

    private void rounded(float x, float y, float w, float h, float r, int from, int to, boolean vertical) {
        if (!ready() || w <= 0 || h <= 0) return;
        float rad = Math.min(Math.min(r, 12.0F), Math.min(w, h) / 2.0F);
        int c0 = col(from);
        int c1 = col(to);
        if (invisible(c0) && invisible(c1)) return;
        boolean flat = c0 == c1;
        if (rad < 1.5F) {
            if (flat) quad(x, y, w, h, c0);
            else if (vertical) vquad(x, y, w, h, c0, c1);
            else strips(x, y, w, h, c0, c1, false);
            return;
        }
        float len = vertical ? h : w;
        float step = Math.max(1.0F, len / 56.0F);
        float p = 0;
        while (p < len) {
            float d = Math.min(p, len - p);
            float s = (p < rad || p > len - rad) ? 1.0F : step;
            s = Math.min(s, len - p);
            float mid = p + s / 2.0F;
            float dm = Math.min(mid, len - mid);
            int c = flat ? c0 : Colors.lerp(c0, c1, mid / len);
            float in = inset(dm, rad);
            if (vertical) quad(x + in, y + p, w - 2 * in, s, c);
            else quad(x + p, y + in, s, h - 2 * in, c);
            p += s;
        }
    }

    private void strips(float x, float y, float w, float h, int c0, int c1, boolean vertical) {
        int n = (int) Math.max(1, Math.min(48, vertical ? h : w));
        for (int i = 0; i < n; i++) {
            int c = Colors.lerp(c0, c1, (i + 0.5F) / n);
            if (vertical) quad(x, y + h * i / n, w, h / n + 0.5F, c);
            else quad(x + w * i / n, y, w / n + 0.5F, h, c);
        }
    }

    @Override public void rect(float x, float y, float w, float h, float radius, int argb) {
        rounded(x, y, w, h, radius, argb, argb, true);
    }

    @Override public void rectGradient(float x, float y, float w, float h, float radius, int from, int to, boolean vertical) {
        rounded(x, y, w, h, radius, from, to, vertical);
    }

    @Override public void rectVaryingGradient(float x, float y, float w, float h, float rtl, float rtr, float rbr, float rbl, int from, int to) {
        rounded(x, y, w, h, Math.max(Math.max(rtl, rtr), Math.max(rbr, rbl)), from, to, true);
    }

    @Override public void rectOutline(float x, float y, float w, float h, float radius, float stroke, int argb) {
        if (!ready()) return;
        int c = col(argb);
        float s = Math.max(0.6F, stroke);
        quad(x + radius * 0.5F, y, w - radius, s, c);
        quad(x + radius * 0.5F, y + h - s, w - radius, s, c);
        quad(x, y + radius * 0.5F, s, h - radius, c);
        quad(x + w - s, y + radius * 0.5F, s, h - radius, c);
    }

    @Override public void glow(float x, float y, float w, float h, float radius, float spread, int argb) {
        if (!ready()) return;
        for (int i = 3; i >= 1; i--) {
            float gr = spread * i / 3.0F;
            int c = Colors.withAlpha(argb, Colors.alpha(argb) / 255.0F * 0.10F);
            rounded(x - gr, y - gr, w + gr * 2, h + gr * 2, radius + gr, c, c, true);
        }
    }

    @Override public void circle(float cx, float cy, float r, int argb) {
        if (!ready() || r <= 0) return;
        int c = col(argb);
        int rows = (int) Math.ceil(r * 2);
        float step = Math.max(0.5F, r / 24.0F);
        for (float dy = -r; dy < r; dy += step) {
            float m = dy + step / 2.0F;
            float half = (float) Math.sqrt(Math.max(0.0F, r * r - m * m));
            quad(cx - half, cy + dy, half * 2, step, c);
        }
    }

    @Override public void circleGlow(float cx, float cy, float r, float spread, int argb) {
        if (!ready()) return;
        for (int i = 3; i >= 1; i--) {
            circle(cx, cy, r + spread * i / 3.0F, Colors.withAlpha(argb, Colors.alpha(argb) / 255.0F * 0.08F));
        }
    }

    @Override public void circleOutline(float cx, float cy, float r, float stroke, int argb) {
        if (!ready()) return;
        int n = Math.max(16, Math.min(48, (int) (r * 2)));
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n;
            double a1 = Math.PI * 2 * (i + 1) / n;
            line((float) (cx + Math.cos(a0) * r), (float) (cy + Math.sin(a0) * r),
                    (float) (cx + Math.cos(a1) * r), (float) (cy + Math.sin(a1) * r), stroke, argb);
        }
    }

    @Override public void line(float x1, float y1, float x2, float y2, float width, int argb) {
        if (!ready()) return;
        int c = col(argb);
        if (invisible(c)) return;
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.01F) return;
        float w = Math.max(0.7F, width);
        pose.pushMatrix();
        pose.translate(x1, y1);
        pose.rotate((float) Math.atan2(dy, dx));
        pose.translate(0, -w / 2.0F);
        pose.scale(len, w);
        g.fill(0, 0, 1, 1, c);
        pose.popMatrix();
    }

    @Override public void strokeLines(List<float[]> segments, float width, int argb) {
        for (float[] s : segments) line(s[0], s[1], s[2], s[3], width, argb);
    }

    @Override public void chevron(float cx, float cy, float size, float stroke, int argb, boolean pointDown) {
        if (pointDown) {
            line(cx - size, cy - size / 2, cx, cy + size / 2, stroke, argb);
            line(cx, cy + size / 2, cx + size, cy - size / 2, stroke, argb);
        } else {
            line(cx - size / 2, cy - size, cx + size / 2, cy, stroke, argb);
            line(cx + size / 2, cy, cx - size / 2, cy + size, stroke, argb);
        }
    }

    @Override public void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int argb) {
        if (!ready()) return;
        int c = col(argb);
        float top = Math.min(y0, Math.min(y1, y2));
        float bot = Math.max(y0, Math.max(y1, y2));
        float[][] e = {{x0, y0, x1, y1}, {x1, y1, x2, y2}, {x2, y2, x0, y0}};
        for (float y = top + 0.5F; y < bot; y += 1.0F) {
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;
            for (float[] s : e) {
                if ((y < Math.min(s[1], s[3])) || (y >= Math.max(s[1], s[3])) || s[1] == s[3]) continue;
                float x = s[0] + (y - s[1]) / (s[3] - s[1]) * (s[2] - s[0]);
                lo = Math.min(lo, x);
                hi = Math.max(hi, x);
            }
            if (hi > lo) quad(lo, y - 0.5F, hi - lo, 1.0F, c);
        }
    }

    @Override public void checkmark(float x, float y, float size, float stroke, int argb) {
        line(x + size * 0.22F, y + size * 0.55F, x + size * 0.42F, y + size * 0.74F, stroke, argb);
        line(x + size * 0.42F, y + size * 0.74F, x + size * 0.78F, y + size * 0.3F, stroke, argb);
    }

    // ---- text ----
    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static float k(float size) {
        return size / 10.0F;
    }

    @Override
    public float text(String str, float x, float y, float size, int argb, String fontName) {
        if (str == null || str.isEmpty()) return 0.0F;
        float s = k(size);
        float width = font().width(str) * s;
        if (!ready()) return width;
        int c = col(argb);
        if (invisible(c)) return width;
        pose.pushMatrix();
        pose.translate(x, y - 4.5F * s);
        pose.scale(s, s);
        g.drawString(font(), str, 0, 0, c, false);
        pose.popMatrix();
        return width;
    }

    @Override
    public float textGradient(String str, float x, float y, float size, int top, int bottom) {
        return text(str, x, y, size, Colors.lerp(top, bottom, 0.5F), null);
    }

    @Override
    public void textGlow(String str, float x, float y, float size, int argb) {
        text(str, x, y, size, argb, null);
    }

    @Override
    public float textWidth(String str, float size) {
        return str == null ? 0.0F : font().width(str) * k(size);
    }

    // ---- images are not available without NanoVG ----
    @Override public void imagePattern(int image, float px, float py, float pw, float ph, float x, float y, float w, float h, float a) { }
    @Override public void image(int image, float x, float y, float w, float h, int tint) { }
}
