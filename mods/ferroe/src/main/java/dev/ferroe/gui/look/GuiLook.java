package dev.ferroe.gui.look;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.modules.client.ClickGuiModule;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.util.Colors;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryUtil;

/** NeverSkid look: gradient / solid / glass fills and the custom photo or frame-sequence background. */
public final class GuiLook {
    private static final int MAX_FRAMES = 90;
    private static final Map<Path, Integer> HANDLES = new HashMap<>();
    private static final List<Path> FRAMES = new ArrayList<>();
    private static String framesFolder = "";
    private static final int[] IW = new int[1];
    private static final int[] IH = new int[1];

    private GuiLook() {
    }

    private static ClickGuiModule m() {
        return FerroeClient.modules() == null ? null : FerroeClient.modules().clickGui;
    }

    public static int colorA() {
        ClickGuiModule m = m();
        return m == null ? 0xFF0A0A0C : m.colorA.get() | 0xFF000000;
    }

    public static int colorB() {
        ClickGuiModule m = m();
        return m == null ? 0xFF4B4B52 : m.colorB.get() | 0xFF000000;
    }

    /** Opacity of panels/cards: solid is opaque, the others let the backdrop show through. */
    public static float surfaceAlpha() {
        ClickGuiModule m = m();
        if (m == null) {
            return 0.99F;
        }
        return m.fillStyle.is("Solid") ? 0.99F : 0.86F;
    }

    public static Path folder() {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("neverskid").resolve("backgrounds");
        try {
            Files.createDirectories(dir);
        } catch (Exception ignored) {
        }
        return dir;
    }

    /** Fills a card/window using the chosen fill style. */
    public static void fillCard(NVGRenderer vg, float x, float y, float w, float h, float r, float alpha) {
        ClickGuiModule m = m();
        String s = m == null ? "Gradient" : m.fillStyle.get();
        int a = colorA();
        int b = colorB();
        switch (s) {
            case "Solid" -> vg.rect(x, y, w, h, r, Colors.withAlpha(a, 0.97F * alpha));
            case "Glass" -> {
                vg.rect(x, y, w, h, r, Colors.withAlpha(Colors.lerp(a, b, 0.25F), 0.55F * alpha));
                vg.rectGradient(x, y, w, h, r, Colors.withAlpha(0xFFFFFFFF, 0.14F * alpha),
                        Colors.withAlpha(0xFFFFFFFF, 0.03F * alpha), true);
            }
            case "Aurora" -> {
                vg.rectGradient(x, y, w, h, r, Colors.withAlpha(a, 0.95F * alpha), Colors.withAlpha(b, 0.95F * alpha), true);
                vg.save();
                vg.scissor(x, y, w, h);
                vg.circleGlow(x + w * 0.85F, y + h * 0.12F, Math.min(w, h) * 0.25F, Math.min(w, h) * 0.45F,
                        Colors.withAlpha(0xFFFFFFFF, 0.10F * alpha));
                vg.circleGlow(x + w * 0.1F, y + h * 0.95F, Math.min(w, h) * 0.2F, Math.min(w, h) * 0.4F,
                        Colors.withAlpha(b, 0.35F * alpha));
                vg.restore();
            }
            default -> vg.rectGradient(x, y, w, h, r, Colors.withAlpha(a, 0.96F * alpha), Colors.withAlpha(b, 0.96F * alpha), true);
        }
        vg.rectOutline(x, y, w, h, r, 0.8F, Colors.withAlpha(0xFFFFFFFF, 0.16F * alpha));
    }

    /** Full-screen backdrop: custom photo/frames if chosen, plus a soft gradient wash. */
    public static void drawBackdrop(NVGRenderer vg, float w, float h, float alpha) {
        ClickGuiModule m = m();
        if (m == null) {
            return;
        }
        int handle = (vg.ctx() == 0L || LowEnd.on()) ? -1 : backgroundHandle(vg, m);
        if (handle > 0) {
            vg.rect(0, 0, w, h, 0, Colors.withAlpha(colorA(), alpha));
            IW[0] = 1;
            IH[0] = 1;
            NanoVG.nvgImageSize(vg.ctx(), handle, IW, IH);
            float iw = Math.max(1, IW[0]);
            float ih = Math.max(1, IH[0]);
            String fit = m.bgFit.get();
            float s = switch (fit) {
                case "Contain" -> Math.min(w / iw, h / ih);
                case "Stretch" -> -1.0F;
                default -> Math.max(w / iw, h / ih);
            };
            float pw = s < 0 ? w : iw * s;
            float ph = s < 0 ? h : ih * s;
            float px = (w - pw) / 2.0F;
            float py = (h - ph) / 2.0F;
            float dx = Math.max(0, px);
            float dy = Math.max(0, py);
            float dw = Math.min(w, pw);
            float dh = Math.min(h, ph);
            vg.imagePattern(handle, px, py, pw, ph, dx, dy, dw, dh, alpha);
            vg.rect(0, 0, w, h, 0, Colors.withAlpha(0xFF000000, m.bgDim.getFloat() / 100.0F * alpha));
        } else if (!m.fillStyle.is("Solid")) {
            vg.rectGradient(0, 0, w, h, 0, Colors.withAlpha(colorA(), 0.55F * alpha),
                    Colors.withAlpha(colorB(), 0.55F * alpha), true);
        }
    }

    private static int backgroundHandle(NVGRenderer vg, ClickGuiModule m) {
        String mode = m.bgMode.get();
        if ("None".equals(mode)) {
            return -1;
        }
        String name = m.bgFile.get();
        if (name == null || name.isBlank()) {
            return -1;
        }
        Path leaf = Path.of(name.trim()).getFileName();
        if (leaf == null) {
            return -1;
        }
        Path p = folder().resolve(leaf.toString());
        if ("Image".equals(mode)) {
            return load(vg, p);
        }
        // Frames: a folder of numbered pictures (e.g. cut from a video with ffmpeg), played at "FPS".
        if (!framesFolder.equals(p.toString())) {
            framesFolder = p.toString();
            for (int h : HANDLES.values()) {
                NanoVG.nvgDeleteImage(vg.ctx(), h);
            }
            HANDLES.clear();
            FRAMES.clear();
            if (Files.isDirectory(p)) {
                try (Stream<Path> s = Files.list(p)) {
                    s.filter(f -> {
                        String n = f.getFileName().toString().toLowerCase();
                        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg");
                    }).sorted().limit(MAX_FRAMES).forEach(FRAMES::add);
                } catch (Exception ignored) {
                }
            }
        }
        if (FRAMES.isEmpty()) {
            return -1;
        }
        int idx = (int) ((System.currentTimeMillis() * Math.max(1, m.bgFps.getFloat()) / 1000L) % FRAMES.size());
        return load(vg, FRAMES.get(idx));
    }

    private static int load(NVGRenderer vg, Path p) {
        Integer cached = HANDLES.get(p);
        if (cached != null) {
            return cached;
        }
        int handle = -1;
        try {
            if (Files.isRegularFile(p) && Files.size(p) < 40_000_000L) {
                byte[] bytes = Files.readAllBytes(p);
                ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
                try {
                    buf.put(bytes).flip();
                    handle = NanoVG.nvgCreateImageMem(vg.ctx(), 0, buf);
                } finally {
                    MemoryUtil.memFree(buf);
                }
            }
        } catch (Throwable ignored) {
        }
        HANDLES.put(p, handle);
        return handle;
    }

    /** Forget cached pictures so a changed file is picked up. */
    public static void reload(NVGRenderer vg) {
        for (int h : HANDLES.values()) {
            if (h > 0) {
                NanoVG.nvgDeleteImage(vg.ctx(), h);
            }
        }
        HANDLES.clear();
        FRAMES.clear();
        framesFolder = "";
    }
}
