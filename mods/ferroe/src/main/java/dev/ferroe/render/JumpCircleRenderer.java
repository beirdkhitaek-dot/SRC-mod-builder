package dev.ferroe.render;

import dev.ferroe.module.modules.render.JumpCirclesModule;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.util.Colors;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Fixed-size flat ground double-ring with exactly three evenly-spaced Ferroe Client labels.
 */
public final class JumpCircleRenderer {
   private static final String LEGEND = "Ferroe Client";
   private static final int LEGEND_COPIES = 3;
   private static final float LIFE_SEC = 1.55F;
   private static final long LIFE_NS = (long) (LIFE_SEC * 1_000_000_000L);
   private static final int RING_SEGS = 96;
   private static final float FONT = 16.0F;
   private static final List<Circle> CIRCLES = new ArrayList<>();
   private static boolean wasOnGround = true;

   private JumpCircleRenderer() {
   }

   public static void clear() {
      CIRCLES.clear();
      wasOnGround = true;
   }

   public static void tick(JumpCirclesModule module) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null) {
         return;
      }
      boolean onGround = player.onGround();
      if (wasOnGround && !onGround && player.getDeltaMovement().y > 0.08) {
         Vec3 pos = player.position();
         CIRCLES.add(new Circle(pos.x, pos.y, pos.z, System.nanoTime()));
      }
      wasOnGround = onGround;

      long now = System.nanoTime();
      CIRCLES.removeIf(c -> now - c.bornNs > LIFE_NS);
   }

   public static void render(NVGRenderer vg, Theme theme, JumpCirclesModule module) {
      if (CIRCLES.isEmpty() || !WorldProjection.isValid()) {
         return;
      }
      long now = System.nanoTime();
      float radius = module.maxRadius.get().floatValue();
      float alphaMul = (float) (module.opacity.get() / 100.0);
      float spinMul = module.spinSpeed.get().floatValue();
      int accent = theme.accent();
      int bright = theme.accentBright();

      for (Circle c : CIRCLES) {
         float age = (now - c.bornNs) / 1_000_000_000.0F;
         float t = Math.clamp(age / LIFE_SEC, 0.0F, 1.0F);
         float fade = (1.0F - t) * (1.0F - t);
         float a = fade * alphaMul;
         if (a < 0.02F) {
            continue;
         }

         float outerR = radius;
         float innerR = radius * 0.76F;
         float midR = (innerR + outerR) * 0.5F;
         float spin = (age * spinMul * 1.15F) % ((float) (Math.PI * 2.0));

         double y = c.y + 0.02;
         float screenR = avgScreenRadius(c.x, y, c.z, midR);
         if (screenR < 4.0F) {
            continue;
         }

         int outerCol = Colors.withAlpha(bright, a * 0.95F);
         int innerCol = Colors.withAlpha(accent, a * 0.92F);
         int softCol = Colors.withAlpha(bright, a * 0.30F);
         drawFlatRing(vg, c.x, y, c.z, outerR, 2.2F, softCol);
         drawFlatRing(vg, c.x, y, c.z, outerR, 1.2F, outerCol);
         drawFlatRing(vg, c.x, y, c.z, innerR, 1.8F, softCol);
         drawFlatRing(vg, c.x, y, c.z, innerR, 1.0F, innerCol);

         drawFlatLegend(vg, c.x, y, c.z, midR, spin, screenR,
               Colors.withAlpha(bright, a), Colors.withAlpha(-1, a * 0.98F));
      }
   }

   private static float avgScreenRadius(double cx, double cy, double cz, float worldR) {
      float[] center = WorldProjection.project(cx, cy, cz);
      if (center == null) {
         return 0.0F;
      }
      float sum = 0.0F;
      int n = 0;
      for (int i = 0; i < 8; ++i) {
         double ang = i * (Math.PI * 0.25);
         float[] p = WorldProjection.project(
               cx + Math.cos(ang) * worldR, cy, cz + Math.sin(ang) * worldR);
         if (p == null) {
            continue;
         }
         sum += (float) Math.hypot(p[0] - center[0], p[1] - center[1]);
         ++n;
      }
      return n == 0 ? 0.0F : sum / n;
   }

   private static void drawFlatRing(NVGRenderer vg, double cx, double cy, double cz, float radius,
                                    float stroke, int argb) {
      float[] prev = null;
      float[] first = null;
      for (int i = 0; i <= RING_SEGS; ++i) {
         double ang = (i % RING_SEGS) * (Math.PI * 2.0) / RING_SEGS;
         float[] p = WorldProjection.project(
               cx + Math.cos(ang) * radius, cy, cz + Math.sin(ang) * radius);
         if (p == null) {
            prev = null;
            continue;
         }
         if (first == null) {
            first = p;
         }
         if (prev != null) {
            vg.line(prev[0], prev[1], p[0], p[1], stroke, argb);
         }
         prev = p;
      }
      if (prev != null && first != null) {
         vg.line(prev[0], prev[1], first[0], first[1], stroke, argb);
      }
   }

   private static void drawFlatLegend(NVGRenderer vg, double cx, double cy, double cz,
                                      float midR, float spin, float screenR,
                                      int accent, int textCol) {
      int n = LEGEND.length();
      if (n == 0 || midR < 0.15F) {
         return;
      }

      float[] widths = new float[n];
      float totalLocal = 0.0F;
      for (int i = 0; i < n; ++i) {
         widths[i] = Math.max(vg.textWidth(String.valueOf(LEGEND.charAt(i)), FONT), 3.0F);
         totalLocal += widths[i];
      }

      float circ = (float) (Math.PI * 2.0 * midR);
      float segmentArc = circ / LEGEND_COPIES;
      float targetWorldW = segmentArc * 0.88F;
      float phraseLocal = totalLocal;
      float glyphH = Math.clamp((targetWorldW / Math.max(phraseLocal, 1.0F)) * FONT, 0.04F, 0.14F);
      float drawFont = FONT * Math.clamp(screenR / 42.0F, 0.65F, 1.35F);

      float segmentAngle = (float) (Math.PI * 2.0 / LEGEND_COPIES);
      for (int copy = 0; copy < LEGEND_COPIES; ++copy) {
         float phraseWorld = (phraseLocal / FONT) * glyphH;
         float startAngle = spin + copy * segmentAngle + (segmentArc - phraseWorld) * 0.5F / midR;
         float angle = startAngle;

         for (int i = 0; i < n; ++i) {
            float worldW = (widths[i] / FONT) * glyphH;
            float mid = angle + (worldW * 0.5F) / midR;
            double cos = Math.cos(mid);
            double sin = Math.sin(mid);
            double tX = -sin;
            double tZ = cos;
            double iX = -cos;
            double iZ = -sin;

            double px = cx + cos * midR;
            double pz = cz + sin * midR;
            float[] o = WorldProjection.project(px, cy, pz);
            float[] along = WorldProjection.project(px + tX * glyphH, cy, pz + tZ * glyphH);
            float[] inward = WorldProjection.project(px + iX * glyphH, cy, pz + iZ * glyphH);
            if (o == null || along == null || inward == null) {
               angle += worldW / midR;
               continue;
            }

            float ax = along[0] - o[0];
            float ay = along[1] - o[1];
            float bx = inward[0] - o[0];
            float by = inward[1] - o[1];
            float sx = ax / drawFont;
            float sy = ay / drawFont;
            float ux = bx / drawFont;
            float uy = by / drawFont;
            char ch = LEGEND.charAt(i);
            String s = String.valueOf(ch);
            float tw = widths[i] * (drawFont / FONT);
            int col = ch == ' ' ? accent : textCol;

            vg.save();
            vg.transform(sx, sy, ux, uy, o[0], o[1]);
            vg.textGlow(s, -tw * 0.5F, 0.0F, drawFont, Colors.withAlpha(col, 0.55F));
            vg.text(s, -tw * 0.5F, 0.0F, drawFont, col);
            vg.restore();

            angle += worldW / midR;
         }
      }
   }

   private record Circle(double x, double y, double z, long bornNs) {
   }
}
