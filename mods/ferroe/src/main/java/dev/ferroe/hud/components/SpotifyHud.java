package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.module.modules.client.SpotifyHudModule;
import dev.ferroe.render.OverlayRenderer;
import dev.ferroe.render.nanovg.NVGImages;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.spotify.SpotifyService;
import dev.ferroe.spotify.SpotifyState;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

/**
 * Compact Spotify now-playing card: art + meta, centered transport, seek + volume.
 */
public class SpotifyHud extends HudComponent {
   public static final float WIDTH = 398.0F;
   private static final float PAD = 11.0F;
   private static final float ART = 58.0F;
   private static final float GAP = 13.0F;
   private static final float META_X = PAD + ART + GAP;
   private static final float SLIDER_H = 6.0F;
   private static final float KNOB = 7.0F;
   private static final float VOL_W = 98.0F;
   private static final float CTRL_GAP = 30.0F;
   private static final float CTRL_BOX = 26.0F;
   private static final float TIME_FONT = 12.5F;
   private static final float HIT_PAD = 14.0F;
   private static final float CTRL_HIT = 16.0F;
   private static final float HOTBAR_CLEARANCE = 48.0F;

   private final SpotifyHudModule module;
   private final SpotifyService service;
   private final ThemeManager themes;
   private boolean seeking;
   private boolean adjustingVolume;
   private long seekPreviewMs = -1L;
   private int volumePreview = -1;
   private int lastSentVolume = -1;

   public SpotifyHud(SpotifyHudModule module, SpotifyService service, ThemeManager themes) {
      super("spotify", 0.5F, 0.88F, () -> module.isEnabled() && service.state().active());
      this.module = module;
      this.service = service;
      this.themes = themes;
   }

   private SpotifyState state() {
      return this.service.state();
   }

   private boolean showControls() {
      return this.module.controls.get() && this.state().active();
   }

   private float metaW() {
      return WIDTH - META_X - PAD;
   }

   private float seekX() {
      return META_X;
   }

   private float seekW() {
      return metaW();
   }

   private float seekY() {
      // Artist sits at PAD+32; leave clear gap so time labels never overlap meta.
      // With controls, transport sits under meta and seek sits under that.
      return showControls() ? PAD + 68.0F : PAD + 56.0F;
   }

   private float volY() {
      return seekY() + 24.0F;
   }

   private float ctrlY() {
      return PAD + 44.0F;
   }

   private float ctrlCenterX() {
      return META_X + metaW() * 0.5F;
   }

   private int displayVolume(SpotifyState state) {
      if (this.adjustingVolume && this.volumePreview >= 0) {
         return this.volumePreview;
      }
      int v = state.volume();
      return v < 0 ? 100 : v;
   }

   private long displayPosMs(SpotifyState state) {
      if (this.seeking && this.seekPreviewMs >= 0L) {
         return this.seekPreviewMs;
      }
      return state.livePosMs();
   }

   private float[] localMouse(NVGRenderer vg) {
      float scale = getScale();
      float w = measureWidth(vg) * scale;
      float h = measureHeight(vg) * scale;
      float uiW = OverlayRenderer.uiWidth();
      float uiH = OverlayRenderer.uiHeight();
      float x = getFx() * (uiW - w);
      float y = getFy() * (uiH - h);
      float maxY = Math.max(0.0F, uiH - h - HOTBAR_CLEARANCE);
      if (y > maxY) {
         y = maxY;
      }
      float lx = (OverlayRenderer.uiMouseX() - x) / scale;
      float ly = (OverlayRenderer.uiMouseY() - y) / scale;
      return new float[] {lx, ly};
   }

   private int hoverControl(float lx, float ly) {
      if (!showControls() || Math.abs(ly - this.ctrlY()) > CTRL_HIT) {
         return -1;
      }
      float cx = this.ctrlCenterX();
      if (Math.abs(lx - (cx - CTRL_GAP)) <= CTRL_HIT) {
         return 0;
      }
      if (Math.abs(lx - cx) <= CTRL_HIT) {
         return 1;
      }
      if (Math.abs(lx - (cx + CTRL_GAP)) <= CTRL_HIT) {
         return 2;
      }
      return -1;
   }

   @Override
   public float measureWidth(NVGRenderer vg) {
      return WIDTH;
   }

   @Override
   public float measureHeight(NVGRenderer vg) {
      float bottom = showControls() ? volY() + 14.0F : seekY() + 16.0F;
      // Always clear the art column as well.
      return Math.max(PAD + ART + PAD, bottom + PAD);
   }

   @Override
   public void render(NVGRenderer vg, float x, float y, float w, float h) {
      SpotifyState state = this.state();
      if (!state.active()) {
         return;
      }
      Theme theme = this.themes.current();
      HudWash.panel(vg, x, y, w, h);

      float ax = x + PAD;
      float ay = y + PAD;
      int art = NVGImages.fromFile(this.service.artPath(), state.artVersion());
      if (art > 0) {
         this.drawRoundedImage(vg, art, ax, ay, ART, 4.0F);
      } else {
         HudWash.panel(vg, ax, ay, ART, ART, 4.0F);
         vg.text("♪", ax + ART * 0.5F - vg.textWidth("♪", 18.0F) * 0.5F, ay + ART * 0.5F + 1.0F, 18.0F, theme.textMuted());
      }

      float textX = x + META_X;
      float textW = this.metaW();
      String title = state.title().isBlank() ? "Unknown track" : state.title();
      String artist = state.artist().isBlank() ? "Spotify" : state.artist();
      vg.save();
      vg.scissor(textX, ay, textW, showControls() ? 34.0F : 36.0F);
      vg.textMarquee(title, textX, ay + 12.0F, 16.5F, theme.textPrimary(), textW);
      vg.textTruncated(artist, textX, ay + 30.0F, 13.5F, theme.textMuted(), textW);
      vg.restore();

      float[] mouse = this.localMouse(vg);
      int hover = this.hoverControl(mouse[0], mouse[1]);

      if (showControls()) {
         float cx = x + this.ctrlCenterX();
         float cy = y + this.ctrlY();
         this.drawCtrlButton(vg, theme, cx - CTRL_GAP, cy, hover == 0, false, state.playing());
         this.drawCtrlButton(vg, theme, cx, cy, hover == 1, true, state.playing());
         this.drawCtrlButton(vg, theme, cx + CTRL_GAP, cy, hover == 2, false, state.playing());
         this.drawPrev(vg, cx - CTRL_GAP, cy, hover == 0 ? theme.textPrimary() : theme.textMuted());
         this.drawPlayPause(vg, cx, cy, state.playing() ? theme.accentBright() : (hover == 1 ? theme.textPrimary() : theme.textMuted()), state.playing());
         this.drawNext(vg, cx + CTRL_GAP, cy, hover == 2 ? theme.textPrimary() : theme.textMuted());
      }

      long posMs = this.displayPosMs(state);
      long durMs = Math.max(0L, state.durMs());
      float frac = durMs > 0L ? Math.clamp((float) posMs / (float) durMs, 0.0F, 1.0F) : 0.0F;
      float barX = x + this.seekX();
      float barW = this.seekW();
      float barY = y + this.seekY();
      String posLabel = time(posMs);
      String durLabel = durMs > 0L ? time(durMs) : "--:--";
      // Time labels sit just above the bar with dedicated clearance from meta/controls.
      vg.text(posLabel, barX, barY - 10.0F, TIME_FONT, theme.textDisabled());
      vg.text(durLabel, barX + barW - vg.textWidth(durLabel, TIME_FONT), barY - 10.0F, TIME_FONT, theme.textDisabled());
      this.drawSlider(vg, theme, barX, barY, barW, frac);

      if (showControls()) {
         this.drawVolume(vg, theme, x + this.seekX(), y + this.volY(), this.displayVolume(state));
      }
   }

   private void drawCtrlButton(NVGRenderer vg, Theme theme, float cx, float cy, boolean hover, boolean primary, boolean playing) {
      float half = CTRL_BOX * 0.5F;
      int fill = hover
            ? Colors.withAlpha(Colors.rgb(22, 22, 44), 0.72F)
            : Colors.withAlpha(Colors.rgb(14, 14, 30), 0.55F);
      if (primary && playing) {
         fill = Colors.withAlpha(Colors.lerp(Colors.rgb(18, 14, 34), theme.accent(), 0.22F), hover ? 0.78F : 0.62F);
      }
      vg.rect(cx - half, cy - half, CTRL_BOX, CTRL_BOX, 5.0F, fill);
   }

   private void drawSlider(NVGRenderer vg, Theme theme, float x, float y, float width, float t) {
      t = Math.clamp(t, 0.0F, 1.0F);
      float r = SLIDER_H * 0.5F;
      vg.rect(x, y, width, SLIDER_H, r, Colors.withAlpha(theme.textDisabled(), 0.32F));
      float fill = Math.max(t > 0.001F ? SLIDER_H : 0.0F, t * width);
      if (fill > 0.0F) {
         vg.rect(x, y, fill, SLIDER_H, r, theme.accent());
      }
      vg.circle(x + t * width, y + SLIDER_H * 0.5F, KNOB, -1);
      vg.circle(x + t * width, y + SLIDER_H * 0.5F, KNOB - 2.0F, theme.accentBright());
   }

   private void drawVolume(NVGRenderer vg, Theme theme, float x, float cy, int volume) {
      int pct = Math.clamp(volume, 0, 100);
      vg.text("VOL", x, cy + 1.0F, 11.5F, theme.textDisabled());
      float tx = x + 32.0F;
      float barY = cy - SLIDER_H * 0.5F;
      this.drawSlider(vg, theme, tx, barY, VOL_W, pct / 100.0F);
   }

   private static String time(long ms) {
      long s = Math.max(0L, ms) / 1000L;
      return String.format("%d:%02d", s / 60L, s % 60L);
   }

   private void drawRoundedImage(NVGRenderer vg, int image, float x, float y, float size, float radius) {
      if (vg.ctx() == 0L) {
         return;
      }
      try (MemoryStack stack = MemoryStack.stackPush()) {
         long ctx = vg.ctx();
         NVGPaint paint = NVGPaint.malloc(stack);
         NanoVG.nvgImagePattern(ctx, x, y, size, size, 0.0F, image, 1.0F, paint);
         NanoVG.nvgBeginPath(ctx);
         NanoVG.nvgRoundedRect(ctx, x, y, size, size, radius);
         NanoVG.nvgFillPaint(ctx, paint);
         NanoVG.nvgFill(ctx);
      }
   }

   private void drawPrev(NVGRenderer vg, float cx, float cy, int color) {
      this.triangle(vg, cx + 4.0F, cy, -9.0F, color);
      vg.rect(cx - 9.0F, cy - 6.0F, 2.2F, 12.0F, 0.9F, color);
   }

   private void drawNext(NVGRenderer vg, float cx, float cy, int color) {
      this.triangle(vg, cx - 4.0F, cy, 9.0F, color);
      vg.rect(cx + 6.5F, cy - 6.0F, 2.2F, 12.0F, 0.9F, color);
   }

   private void drawPlayPause(NVGRenderer vg, float cx, float cy, int color, boolean playing) {
      if (playing) {
         vg.rect(cx - 4.5F, cy - 7.0F, 2.8F, 14.0F, 0.9F, color);
         vg.rect(cx + 1.6F, cy - 7.0F, 2.8F, 14.0F, 0.9F, color);
      } else {
         this.triangle(vg, cx - 4.0F, cy, 10.0F, color);
      }
   }

   private void triangle(NVGRenderer vg, float x, float cy, float dir, int color) {
      if (vg.ctx() == 0L) {
         vg.triangle(x, cy - 7.0F, x, cy + 7.0F, x + dir, cy, color);
         return;
      }
      try (MemoryStack stack = MemoryStack.stackPush()) {
         long ctx = vg.ctx();
         NanoVG.nvgBeginPath(ctx);
         NanoVG.nvgMoveTo(ctx, x, cy - 7.0F);
         NanoVG.nvgLineTo(ctx, x, cy + 7.0F);
         NanoVG.nvgLineTo(ctx, x + dir, cy);
         NanoVG.nvgClosePath(ctx);
         NanoVG.nvgFillColor(ctx, NanoVG.nvgRGBA(
               (byte) Colors.red(color), (byte) Colors.green(color),
               (byte) Colors.blue(color), (byte) Colors.alpha(color),
               NVGColor.malloc(stack)));
         NanoVG.nvgFill(ctx);
      }
   }

   private boolean hitSlider(float lx, float ly, float x, float y, float w) {
      return lx >= x - 2.0F && lx <= x + w + 2.0F
            && ly >= y - HIT_PAD && ly <= y + SLIDER_H + HIT_PAD;
   }

   @Override
   public boolean onEditPress(float lx, float ly) {
      SpotifyState state = this.state();
      if (!state.active()) {
         return false;
      }
      if (showControls()) {
         int btn = this.hoverControl(lx, ly);
         if (btn == 2) {
            this.service.next();
            return true;
         }
         if (btn == 1) {
            this.service.togglePlay();
            return true;
         }
         if (btn == 0) {
            this.service.previous();
            return true;
         }
         float volBarX = this.seekX() + 32.0F;
         if (this.hitSlider(lx, ly, volBarX, this.volY() - SLIDER_H * 0.5F, VOL_W)) {
            this.adjustingVolume = true;
            this.lastSentVolume = -1;
            this.applyVolume(lx);
            return true;
         }
      }
      if (state.durMs() > 0L && this.hitSlider(lx, ly, this.seekX(), this.seekY(), this.seekW())) {
         this.seeking = true;
         this.applySeek(lx, true);
         return true;
      }
      return false;
   }

   @Override
   public boolean onEditDrag(float lx, float ly) {
      if (this.adjustingVolume) {
         this.applyVolume(lx);
         return true;
      }
      if (this.seeking && this.state().durMs() > 0L) {
         this.applySeek(lx, true);
         return true;
      }
      return false;
   }

   private void applyVolume(float lx) {
      float tx = this.seekX() + 32.0F;
      float t = Math.clamp((lx - tx) / VOL_W, 0.0F, 1.0F);
      int pct = Math.round(t * 100.0F);
      this.volumePreview = pct;
      if (pct == this.lastSentVolume) {
         return;
      }
      this.lastSentVolume = pct;
      this.service.setVolume(pct, true);
   }

   @Override
   public void onEditRelease(float lx, float ly) {
      if (this.adjustingVolume) {
         this.applyVolume(lx);
         this.adjustingVolume = false;
         this.volumePreview = -1;
         this.lastSentVolume = -1;
         return;
      }
      if (!this.seeking) {
         return;
      }
      this.applySeek(lx, true);
      this.seeking = false;
      this.seekPreviewMs = -1L;
   }

   private void applySeek(float lx, boolean forceSend) {
      SpotifyState state = this.state();
      if (state.durMs() <= 0L) {
         return;
      }
      float t = Math.clamp((lx - this.seekX()) / this.seekW(), 0.0F, 1.0F);
      this.seekPreviewMs = (long) (t * (float) state.durMs());
      // Live commit while dragging so the bar/time never desync from the scrub.
      this.service.seekTo(this.seekPreviewMs, forceSend);
   }
}
