package dev.ferroe.render.nanovg;

import dev.ferroe.FerroeClient;
import dev.ferroe.util.Colors;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL3;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public class NVGRenderer {
   public static final String FONT_CUSTOM = "custom";
   public static final String FONT_SOFT = "soft";
   private static NVGRenderer instance;
   private final long ctx;
   private static Boolean nativeOk;
   private boolean customLoaded;
   private boolean softLoaded;
   private final List retainedFontData = new ArrayList<>();
   private String activeFont = FONT_CUSTOM;
   private final ArrayDeque alphaStack = new ArrayDeque();
   private float appliedAlpha = 1.0F;

   /** Fallback constructor: no NanoVG context (see GfxRenderer). */
   protected NVGRenderer(boolean fallback) {
      this.ctx = 0L;
   }

   private NVGRenderer() {
      this.ctx = NanoVGGL3.nvgCreate(1);
      if (this.ctx == 0L) {
         throw new IllegalStateException("Failed to create NanoVG context");
      } else {
         this.customLoaded = this.loadFont(FONT_CUSTOM, "assets/ferroclient/fonts/Ferroe-Custom.ttf");
         this.softLoaded = this.loadFont(FONT_SOFT, "assets/ferroclient/fonts/Rubik-Regular.ttf");
         if (this.customLoaded && this.softLoaded) {
            NanoVG.nvgAddFallbackFont(this.ctx, (CharSequence)FONT_CUSTOM, (CharSequence)FONT_SOFT);
         }

      }
   }

   public static NVGRenderer get() {
      if (instance == null) {
         try {
            instance = new NVGRenderer();
            nativeOk = Boolean.TRUE;
         } catch (Throwable t) {
            // Android / Zalith: lwjgl-nanovg natives are not available.
            nativeOk = Boolean.FALSE;
            FerroeClient.LOGGER.warn("NanoVG unavailable ({}); using the compatible vanilla renderer", t.toString());
            instance = new GfxRenderer();
         }
      }

      return instance;
   }

   /** True when real NanoVG works; false means the vanilla (GuiGraphics) fallback is in use. */
   public static boolean nativeOk() {
      if (nativeOk == null) {
         get();
      }
      return nativeOk;
   }

   public long ctx() {
      return this.ctx;
   }

   private boolean loadFont(String name, String resourcePath) {
      try {
         InputStream in = NVGRenderer.class.getClassLoader().getResourceAsStream(resourcePath);

         boolean var11;
         label61: {
            boolean var12;
            label62: {
               try {
                  if (in == null) {
                     FerroeClient.LOGGER.warn("Font resource missing: {}", resourcePath);
                     var11 = false;
                     break label61;
                  }

                  byte[] bytes = in.readAllBytes();
                  ByteBuffer buffer = MemoryUtil.memAlloc(bytes.length);
                  buffer.put(bytes).flip();
                  int handle = NanoVG.nvgCreateFontMem(this.ctx, (CharSequence)name, buffer, false);
                  if (handle == -1) {
                     MemoryUtil.memFree(buffer);
                     FerroeClient.LOGGER.warn("NanoVG rejected font {}", resourcePath);
                     var12 = false;
                     break label62;
                  }

                  this.retainedFontData.add(buffer);
                  var12 = true;
               } catch (Throwable var9) {
                  if (in != null) {
                     try {
                        in.close();
                     } catch (Throwable var8) {
                        var9.addSuppressed(var8);
                     }
                  }

                  throw var9;
               }

               if (in != null) {
                  in.close();
               }

               return var12;
            }

            if (in != null) {
               in.close();
            }

            return var12;
         }

         if (in != null) {
            in.close();
         }

         return var11;
      } catch (IOException e) {
         FerroeClient.LOGGER.error("Failed to load font {}", resourcePath, e);
         return false;
      }
   }

   public void setFontMode(String mode) {
      if ("Custom".equals(mode) && this.customLoaded) {
         this.activeFont = FONT_CUSTOM;
      } else if ("Soft".equals(mode) && this.softLoaded) {
         this.activeFont = FONT_SOFT;
      } else if ("Custom".equals(mode) && this.softLoaded) {
         FerroeClient.LOGGER.warn("Custom font unavailable; using Soft");
         this.activeFont = FONT_SOFT;
      } else if (this.customLoaded) {
         this.activeFont = FONT_CUSTOM;
      } else if (this.softLoaded) {
         this.activeFont = FONT_SOFT;
      } else {
         this.activeFont = null;
      }
   }

   public boolean hasFont() {
      return this.activeFont != null;
   }

   public void beginFrame(float width, float height, float pixelRatio) {
      this.alphaStack.clear();
      this.appliedAlpha = 1.0F;
      NanoVG.nvgBeginFrame(this.ctx, width, height, pixelRatio);
   }

   public void endFrame() {
      NanoVG.nvgEndFrame(this.ctx);
   }

   public void save() {
      this.alphaStack.push(this.appliedAlpha);
      NanoVG.nvgSave(this.ctx);
   }

   public void restore() {
      if (!this.alphaStack.isEmpty()) {
         this.appliedAlpha = (Float)this.alphaStack.pop();
      }

      NanoVG.nvgRestore(this.ctx);
   }

   public void scale(float s) {
      NanoVG.nvgScale(this.ctx, s, s);
   }

   public void translate(float x, float y) {
      NanoVG.nvgTranslate(this.ctx, x, y);
   }

   public void alpha(float a) {
      this.appliedAlpha *= Math.clamp(a, 0.0F, 1.0F);
      NanoVG.nvgGlobalAlpha(this.ctx, this.appliedAlpha);
   }

   public void scissor(float x, float y, float w, float h) {
      NanoVG.nvgIntersectScissor(this.ctx, x, y, w, h);
   }

   public void rect(float x, float y, float w, float h, float radius, int argb) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgRoundedRect(this.ctx, x, y, w, h, radius);
         NanoVG.nvgFillColor(this.ctx, color(stack, argb));
         NanoVG.nvgFill(this.ctx);
      } catch (Throwable var11) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var10) {
               var11.addSuppressed(var10);
            }
         }

         throw var11;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void rectGradient(float x, float y, float w, float h, float radius, int from, int to, boolean vertical) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NVGPaint paint = NVGPaint.malloc(stack);
         float ex = vertical ? x : x + w;
         float ey = vertical ? y + h : y;
         NanoVG.nvgLinearGradient(this.ctx, x, y, ex, ey, color(stack, from), color(stack, to), paint);
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgRoundedRect(this.ctx, x, y, w, h, radius);
         NanoVG.nvgFillPaint(this.ctx, paint);
         NanoVG.nvgFill(this.ctx);
      } catch (Throwable var14) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var13) {
               var14.addSuppressed(var13);
            }
         }

         throw var14;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void rectVaryingGradient(float x, float y, float w, float h, float rtl, float rtr, float rbr, float rbl, int from, int to) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NVGPaint paint = NVGPaint.malloc(stack);
         NanoVG.nvgLinearGradient(this.ctx, x, y, x, y + h, color(stack, from), color(stack, to), paint);
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgRoundedRectVarying(this.ctx, x, y, w, h, rtl, rtr, rbr, rbl);
         NanoVG.nvgFillPaint(this.ctx, paint);
         NanoVG.nvgFill(this.ctx);
      } catch (Throwable var15) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var14) {
               var15.addSuppressed(var14);
            }
         }

         throw var15;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void chevron(float cx, float cy, float size, float stroke, int argb, boolean pointDown) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NanoVG.nvgBeginPath(this.ctx);
         if (pointDown) {
            NanoVG.nvgMoveTo(this.ctx, cx - size, cy - size / 2.0F);
            NanoVG.nvgLineTo(this.ctx, cx, cy + size / 2.0F);
            NanoVG.nvgLineTo(this.ctx, cx + size, cy - size / 2.0F);
         } else {
            NanoVG.nvgMoveTo(this.ctx, cx - size / 2.0F, cy - size);
            NanoVG.nvgLineTo(this.ctx, cx + size / 2.0F, cy);
            NanoVG.nvgLineTo(this.ctx, cx - size / 2.0F, cy + size);
         }

         NanoVG.nvgStrokeColor(this.ctx, color(stack, argb));
         NanoVG.nvgStrokeWidth(this.ctx, stroke);
         NanoVG.nvgLineCap(this.ctx, 1);
         NanoVG.nvgLineJoin(this.ctx, 1);
         NanoVG.nvgStroke(this.ctx);
      } catch (Throwable var11) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var10) {
               var11.addSuppressed(var10);
            }
         }

         throw var11;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int argb) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgMoveTo(this.ctx, x0, y0);
         NanoVG.nvgLineTo(this.ctx, x1, y1);
         NanoVG.nvgLineTo(this.ctx, x2, y2);
         NanoVG.nvgClosePath(this.ctx);
         NanoVG.nvgFillColor(this.ctx, color(stack, argb));
         NanoVG.nvgFill(this.ctx);
      } catch (Throwable var12) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var11) {
               var12.addSuppressed(var11);
            }
         }

         throw var12;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void rectOutline(float x, float y, float w, float h, float radius, float stroke, int argb) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgRoundedRect(this.ctx, x + stroke / 2.0F, y + stroke / 2.0F, w - stroke, h - stroke, radius);
         NanoVG.nvgStrokeColor(this.ctx, color(stack, argb));
         NanoVG.nvgStrokeWidth(this.ctx, stroke);
         NanoVG.nvgStroke(this.ctx);
      } catch (Throwable var12) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var11) {
               var12.addSuppressed(var11);
            }
         }

         throw var12;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void glow(float x, float y, float w, float h, float radius, float spread, int argb) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NVGPaint paint = NVGPaint.malloc(stack);
         NanoVG.nvgBoxGradient(this.ctx, x, y, w, h, radius, spread * 2.0F, color(stack, argb), color(stack, Colors.withAlpha(argb, 0)), paint);
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgRoundedRect(this.ctx, x - spread, y - spread, w + spread * 2.0F, h + spread * 2.0F, radius + spread);
         NanoVG.nvgFillPaint(this.ctx, paint);
         NanoVG.nvgFill(this.ctx);
      } catch (Throwable var12) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var11) {
               var12.addSuppressed(var11);
            }
         }

         throw var12;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void circle(float cx, float cy, float r, int argb) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgCircle(this.ctx, cx, cy, r);
         NanoVG.nvgFillColor(this.ctx, color(stack, argb));
         NanoVG.nvgFill(this.ctx);
      } catch (Throwable var9) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var8) {
               var9.addSuppressed(var8);
            }
         }

         throw var9;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void circleGlow(float cx, float cy, float r, float spread, int argb) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NVGPaint paint = NVGPaint.malloc(stack);
         NanoVG.nvgRadialGradient(this.ctx, cx, cy, r * 0.25F, r + spread, color(stack, argb), color(stack, Colors.withAlpha(argb, 0)), paint);
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgCircle(this.ctx, cx, cy, r + spread);
         NanoVG.nvgFillPaint(this.ctx, paint);
         NanoVG.nvgFill(this.ctx);
      } catch (Throwable var10) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var9) {
               var10.addSuppressed(var9);
            }
         }

         throw var10;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void line(float x1, float y1, float x2, float y2, float width, int argb) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgMoveTo(this.ctx, x1, y1);
         NanoVG.nvgLineTo(this.ctx, x2, y2);
         NanoVG.nvgStrokeColor(this.ctx, color(stack, argb));
         NanoVG.nvgStrokeWidth(this.ctx, width);
         NanoVG.nvgLineCap(this.ctx, 1);
         NanoVG.nvgStroke(this.ctx);
      } catch (Throwable var11) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var10) {
               var11.addSuppressed(var10);
            }
         }

         throw var11;
      }

      if (stack != null) {
         stack.close();
      }

   }

   /** Batched tracer/line strokes — one GPU stroke per color bucket. segments: [x1,y1,x2,y2,...] */
   public void strokeLines(List<float[]> segments, float width, int argb) {
      if (segments.isEmpty()) {
         return;
      }
      MemoryStack stack = MemoryStack.stackPush();
      try {
         NanoVG.nvgBeginPath(this.ctx);
         for (float[] seg : segments) {
            NanoVG.nvgMoveTo(this.ctx, seg[0], seg[1]);
            NanoVG.nvgLineTo(this.ctx, seg[2], seg[3]);
         }
         NanoVG.nvgStrokeColor(this.ctx, color(stack, argb));
         NanoVG.nvgStrokeWidth(this.ctx, width);
         NanoVG.nvgLineCap(this.ctx, 1);
         NanoVG.nvgStroke(this.ctx);
      } catch (Throwable t) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable suppressed) {
               t.addSuppressed(suppressed);
            }
         }
         throw t;
      }
      if (stack != null) {
         stack.close();
      }
   }

   public void checkmark(float x, float y, float size, float stroke, int argb) {
      float x1 = x + size * 0.22F;
      float y1 = y + size * 0.55F;
      float x2 = x + size * 0.42F;
      float y2 = y + size * 0.74F;
      float x3 = x + size * 0.78F;
      float y3 = y + size * 0.3F;
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgMoveTo(this.ctx, x1, y1);
         NanoVG.nvgLineTo(this.ctx, x2, y2);
         NanoVG.nvgLineTo(this.ctx, x3, y3);
         NanoVG.nvgStrokeColor(this.ctx, color(stack, argb));
         NanoVG.nvgStrokeWidth(this.ctx, stroke);
         NanoVG.nvgLineCap(this.ctx, 1);
         NanoVG.nvgLineJoin(this.ctx, 1);
         NanoVG.nvgStroke(this.ctx);
      } catch (Throwable var16) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var15) {
               var16.addSuppressed(var15);
            }
         }

         throw var16;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void cross(float x, float y, float size, float stroke, int argb) {
      float pad = size * 0.3F;
      this.line(x + pad, y + pad, x + size - pad, y + size - pad, stroke, argb);
      this.line(x + size - pad, y + pad, x + pad, y + size - pad, stroke, argb);
   }

   public float text(String str, float x, float y, float size, int argb) {
      return this.text(str, x, y, size, argb, this.activeFont);
   }

   public float text(String str, float x, float y, float size, int argb, String font) {
      if (font == null) {
         return 0.0F;
      } else {
         MemoryStack stack = MemoryStack.stackPush();

         float var8;
         try {
            NanoVG.nvgFontFace(this.ctx, (CharSequence)font);
            NanoVG.nvgFontSize(this.ctx, size);
            NanoVG.nvgTextAlign(this.ctx, 17);
            NanoVG.nvgFillColor(this.ctx, color(stack, argb));
            var8 = NanoVG.nvgText(this.ctx, x, y, (CharSequence)str) - x;
         } catch (Throwable var11) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var10) {
                  var11.addSuppressed(var10);
               }
            }

            throw var11;
         }

         if (stack != null) {
            stack.close();
         }

         return var8;
      }
   }

   public float textGradient(String str, float x, float y, float size, int top, int bottom) {
      if (this.activeFont == null) {
         return 0.0F;
      } else {
         MemoryStack stack = MemoryStack.stackPush();

         float var9;
         try {
            NVGPaint paint = NVGPaint.malloc(stack);
            NanoVG.nvgLinearGradient(this.ctx, x, y - size / 2.0F, x, y + size / 2.0F, color(stack, top), color(stack, bottom), paint);
            NanoVG.nvgFontFace(this.ctx, (CharSequence)this.activeFont);
            NanoVG.nvgFontSize(this.ctx, size);
            NanoVG.nvgTextAlign(this.ctx, 17);
            NanoVG.nvgFillPaint(this.ctx, paint);
            var9 = NanoVG.nvgText(this.ctx, x, y, (CharSequence)str) - x;
         } catch (Throwable var11) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var10) {
                  var11.addSuppressed(var10);
               }
            }

            throw var11;
         }

         if (stack != null) {
            stack.close();
         }

         return var9;
      }
   }

   public void textGlow(String str, float x, float y, float size, int argb) {
      if (this.activeFont != null) {
         MemoryStack stack = MemoryStack.stackPush();

         try {
            NanoVG.nvgFontFace(this.ctx, (CharSequence)this.activeFont);
            NanoVG.nvgFontSize(this.ctx, size);
            NanoVG.nvgTextAlign(this.ctx, 17);
            NanoVG.nvgFontBlur(this.ctx, 4.0F);
            NanoVG.nvgFillColor(this.ctx, color(stack, argb));
            NanoVG.nvgText(this.ctx, x, y, (CharSequence)str);
            NanoVG.nvgFontBlur(this.ctx, 0.0F);
         } catch (Throwable var10) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var9) {
                  var10.addSuppressed(var9);
               }
            }

            throw var10;
         }

         if (stack != null) {
            stack.close();
         }

      }
   }

   public float textTruncated(String str, float x, float y, float size, int argb, float maxWidth) {
      if (this.textWidth(str, size) <= maxWidth) {
         return this.text(str, x, y, size, argb);
      } else {
         String cut;
         for(cut = str; cut.length() > 1 && this.textWidth(cut + "…", size) > maxWidth; cut = cut.substring(0, cut.length() - 1)) {
         }

         return this.text(cut + "…", x, y, size, argb);
      }
   }

   /**
    * Long-title marquee: pause at start, scroll to reveal the end, pause, then
    * crossfade back to the start (phone Spotify style — no trailing gap loop).
    */
   public void textMarquee(String str, float x, float y, float size, int argb, float maxWidth) {
      if (str == null || str.isEmpty() || maxWidth <= 1.0F) {
         return;
      }
      float tw = this.textWidth(str, size);
      if (tw <= maxWidth) {
         this.text(str, x, y, size, argb);
         return;
      }

      float overflow = tw - maxWidth;
      float speed = 30.0F;
      float pauseStart = 1.25F;
      float pauseEnd = 1.0F;
      float fadeDur = 0.38F;
      float scrollTime = overflow / speed;
      float period = pauseStart + scrollTime + pauseEnd + fadeDur;
      float t = (float) ((System.nanoTime() / 1_000_000_000.0) % (double) period);

      float scY = y - size * 0.85F;
      float scH = size * 1.7F;
      this.save();
      this.scissor(x, scY, maxWidth, scH);

      if (t < pauseStart) {
         this.text(str, x, y, size, argb);
      } else if (t < pauseStart + scrollTime) {
         float offset = ((t - pauseStart) / scrollTime) * overflow;
         this.text(str, x - offset, y, size, argb);
      } else if (t < pauseStart + scrollTime + pauseEnd) {
         this.text(str, x - overflow, y, size, argb);
      } else {
         float fadeT = (t - pauseStart - scrollTime - pauseEnd) / fadeDur;
         fadeT = fadeT * fadeT * (3.0F - 2.0F * fadeT);
         this.save();
         this.alpha(1.0F - fadeT);
         this.text(str, x - overflow, y, size, argb);
         this.restore();
         this.save();
         this.alpha(fadeT);
         this.text(str, x, y, size, argb);
         this.restore();
      }

      this.restore();
   }

   public float textWidth(String str, float size) {
      if (this.activeFont == null) {
         return 0.0F;
      } else {
         NanoVG.nvgFontFace(this.ctx, (CharSequence)this.activeFont);
         NanoVG.nvgFontSize(this.ctx, size);
         NanoVG.nvgTextAlign(this.ctx, 17);
         return NanoVG.nvgTextBounds(this.ctx, 0.0F, 0.0F, (CharSequence)str, (FloatBuffer)((FloatBuffer)null));
      }
   }

   public void rotate(float radians) {
      NanoVG.nvgRotate(this.ctx, radians);
   }

   /** Affine: {@code x' = a*x + c*y + e}, {@code y' = b*x + d*y + f}. */
   public void transform(float a, float b, float c, float d, float e, float f) {
      NanoVG.nvgTransform(this.ctx, a, b, c, d, e, f);
   }

   public void imagePattern(int image, float patternX, float patternY, float patternW, float patternH, float x, float y, float w, float h, float alphaMul) {
      if (image > 0) {
         MemoryStack stack = MemoryStack.stackPush();

         try {
            NVGPaint paint = NVGPaint.malloc(stack);
            NanoVG.nvgImagePattern(this.ctx, patternX, patternY, patternW, patternH, 0.0F, image, alphaMul, paint);
            NanoVG.nvgBeginPath(this.ctx);
            NanoVG.nvgRect(this.ctx, x, y, w, h);
            NanoVG.nvgFillPaint(this.ctx, paint);
            NanoVG.nvgFill(this.ctx);
         } catch (Throwable var15) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var14) {
                  var15.addSuppressed(var14);
               }
            }

            throw var15;
         }

         if (stack != null) {
            stack.close();
         }

      }
   }

   public void circleOutline(float cx, float cy, float r, float stroke, int argb) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         NanoVG.nvgBeginPath(this.ctx);
         NanoVG.nvgCircle(this.ctx, cx, cy, r);
         NanoVG.nvgStrokeColor(this.ctx, color(stack, argb));
         NanoVG.nvgStrokeWidth(this.ctx, stroke);
         NanoVG.nvgStroke(this.ctx);
      } catch (Throwable var10) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var9) {
               var10.addSuppressed(var9);
            }
         }

         throw var10;
      }

      if (stack != null) {
         stack.close();
      }

   }

   public void image(int image, float x, float y, float w, float h, int tint) {
      if (image > 0) {
         MemoryStack stack = MemoryStack.stackPush();

         try {
            NVGPaint paint = NVGPaint.malloc(stack);
            NanoVG.nvgImagePattern(this.ctx, x, y, w, h, 0.0F, image, 1.0F, paint);
            paint.innerColor(color(stack, tint));
            NanoVG.nvgBeginPath(this.ctx);
            NanoVG.nvgRect(this.ctx, x, y, w, h);
            NanoVG.nvgFillPaint(this.ctx, paint);
            NanoVG.nvgFill(this.ctx);
         } catch (Throwable var11) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var10) {
                  var11.addSuppressed(var10);
               }
            }

            throw var11;
         }

         if (stack != null) {
            stack.close();
         }

      }
   }

   private static NVGColor color(MemoryStack stack, int argb) {
      return NanoVG.nvgRGBA((byte)Colors.red(argb), (byte)Colors.green(argb), (byte)Colors.blue(argb), (byte)Colors.alpha(argb), NVGColor.malloc(stack));
   }
}
