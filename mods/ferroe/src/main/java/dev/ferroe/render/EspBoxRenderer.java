package dev.ferroe.render;

import dev.ferroe.util.Colors;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class EspBoxRenderer {
   private static final float TRACER_START = 0.55F;
   private static final float TRACER_NEAR = 0.1F;
   /** Reference distance (blocks) where base line width looks correct. */
   private static final float WIDTH_REF_DIST = 12.0F;
   /** Inset: 0.1 on X/Z, 0.05 off the floor, 0.15 off the ceiling. */
   private static final double INSET_XZ = 0.1;
   private static final double INSET_BOTTOM = 0.05;
   private static final double INSET_TOP = 0.15;

   private EspBoxRenderer() {
   }

   /**
    * Scales pixel line width by distance so far ESP/tracers don't look thicker than near ones.
    * Vertices are already camera-relative.
    */
   public static float distanceAwareWidth(float baseWidth, float x, float y, float z) {
      float dist = (float) Math.sqrt(x * x + y * y + z * z);
      float scaled = baseWidth * (WIDTH_REF_DIST / Math.max(dist, WIDTH_REF_DIST * 0.35F));
      return Math.clamp(scaled, baseWidth * 0.35F, baseWidth);
   }

   public static float distanceAwareWidth(float baseWidth, float x1, float y1, float z1, float x2, float y2, float z2) {
      return distanceAwareWidth(baseWidth, (x1 + x2) * 0.5F, (y1 + y2) * 0.5F, (z1 + z2) * 0.5F);
   }

   /**
    * Standard Ferroe ESP box: visible border + soft translucent fill.
    * Color may include alpha; fill uses a fraction of it, outline stays strong.
    */
   public static void box(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                          double x0, double y0, double z0, double x1, double y1, double z1, int color, float lineWidth) {
      box(bufferSource, poseStack, cam, x0, y0, z0, x1, y1, z1, color, lineWidth, true);
   }

   public static void box(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                          double x0, double y0, double z0, double x1, double y1, double z1, int color, float lineWidth,
                          boolean withFill) {
      int rgb = color & 0xFFFFFF;
      int srcA = color >>> 24 & 255;
      float baseA = srcA == 0 ? 0.6F : srcA / 255.0F;
      int tone = Colors.lighten(rgb | 0xFF000000, 0.10F) & 0xFFFFFF;
      int edge = Colors.lighten(tone | 0xFF000000, 0.10F) & 0xFFFFFF;
      float outlineA = Math.clamp(baseA * 0.76F, 0.42F, 0.82F);
      int outline = Colors.withAlpha(edge, outlineA);
      if (withFill) {
         float fillA = Math.clamp(baseA * 0.46F, 0.22F, 0.52F);
         int fill = Colors.withAlpha(tone, fillA);
         fill(bufferSource, poseStack, cam, x0, y0, z0, x1, y1, z1, fill);
      }
      outline(bufferSource, poseStack, cam, x0, y0, z0, x1, y1, z1, outline, lineWidth);
   }

   /**
    * Solid box ESP: one flat fill, no outline, inset inside the block
    * so it reads as a marker sitting in the cube rather than a wireframe on it.
    * The colour is used exactly as given — no lightening, no distance falloff —
    * so a container looks identical up close and across the render distance.
    */
   public static void solidBox(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                               double x, double y, double z, int color) {
      solidBounds(bufferSource, poseStack, cam,
            x + INSET_XZ, y + INSET_BOTTOM, z + INSET_XZ,
            x + 1.0 - INSET_XZ, y + 1.0 - INSET_TOP, z + 1.0 - INSET_XZ,
            color);
   }

   /** Same solid style for an arbitrary box, used for entities. */
   public static void solidBounds(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                                  double x0, double y0, double z0, double x1, double y1, double z1, int color) {
      VertexConsumer buf = bufferSource.getBuffer(FlatOverlay.ESP_QUADS);
      PoseStack.Pose pose = poseStack.last();
      float ax = (float) (x0 - cam.x);
      float ay = (float) (y0 - cam.y);
      float az = (float) (z0 - cam.z);
      float bx = (float) (x1 - cam.x);
      float by = (float) (y1 - cam.y);
      float bz = (float) (z1 - cam.z);
      quad(buf, pose, color, ax, ay, az, ax, by, az, ax, by, bz, ax, ay, bz);
      quad(buf, pose, color, bx, ay, az, bx, ay, bz, bx, by, bz, bx, by, az);
      quad(buf, pose, color, ax, ay, az, ax, ay, bz, bx, ay, bz, bx, ay, az);
      quad(buf, pose, color, ax, by, az, bx, by, az, bx, by, bz, ax, by, bz);
      quad(buf, pose, color, ax, ay, az, bx, ay, az, bx, by, az, ax, by, az);
      quad(buf, pose, color, ax, ay, bz, ax, by, bz, bx, by, bz, bx, ay, bz);
   }

   /** Brighter fill + outline for storage containers (readable at distance). */
   public static void storageBox(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                                   double x0, double y0, double z0, double x1, double y1, double z1, int color, float lineWidth) {
      int rgb = color & 0xFFFFFF;
      int srcA = color >>> 24 & 255;
      float baseA = srcA == 0 ? 0.6F : srcA / 255.0F;
      int tone = Colors.lighten(rgb | 0xFF000000, 0.06F) & 0xFFFFFF;
      float fillA = Math.clamp(baseA * 0.50F, 0.24F, 0.56F);
      float outlineA = Math.clamp(baseA * 0.74F, 0.40F, 0.80F);
      int fill = Colors.withAlpha(tone, fillA);
      int outline = Colors.withAlpha(tone, outlineA);
      fill(bufferSource, poseStack, cam, x0, y0, z0, x1, y1, z1, fill);
      outline(bufferSource, poseStack, cam, x0, y0, z0, x1, y1, z1, outline, lineWidth);
   }

   public static void box(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                          double x0, double y0, double z0, double x1, double y1, double z1, int color) {
      box(bufferSource, poseStack, cam, x0, y0, z0, x1, y1, z1, color, 1.6F);
   }

   public static void outline(net.minecraft.client.renderer.MultiBufferSource.BufferSource bufferSource, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.world.phys.Vec3 cam, double x0, double y0, double z0, double x1, double y1, double z1, int color, float width) {
      com.mojang.blaze3d.vertex.VertexConsumer buf = bufferSource.getBuffer(FlatOverlay.LINES);
      com.mojang.blaze3d.vertex.PoseStack.Pose pose = poseStack.last();
      float ax = (float)(x0 - cam.x);
      float ay = (float)(y0 - cam.y);
      float az = (float)(z0 - cam.z);
      float bx = (float)(x1 - cam.x);
      float by = (float)(y1 - cam.y);
      float bz = (float)(z1 - cam.z);
      line(buf, pose, ax, ay, az, bx, ay, az, color, width);
      line(buf, pose, bx, ay, az, bx, ay, bz, color, width);
      line(buf, pose, bx, ay, bz, ax, ay, bz, color, width);
      line(buf, pose, ax, ay, bz, ax, ay, az, color, width);
      line(buf, pose, ax, by, az, bx, by, az, color, width);
      line(buf, pose, bx, by, az, bx, by, bz, color, width);
      line(buf, pose, bx, by, bz, ax, by, bz, color, width);
      line(buf, pose, ax, by, bz, ax, by, az, color, width);
      line(buf, pose, ax, ay, az, ax, by, az, color, width);
      line(buf, pose, bx, ay, az, bx, by, az, color, width);
      line(buf, pose, bx, ay, bz, bx, by, bz, color, width);
      line(buf, pose, ax, ay, bz, ax, by, bz, color, width);
   }

   public static void fill(net.minecraft.client.renderer.MultiBufferSource.BufferSource bufferSource, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.world.phys.Vec3 cam, double x0, double y0, double z0, double x1, double y1, double z1, int color) {
      com.mojang.blaze3d.vertex.VertexConsumer buf = bufferSource.getBuffer(FlatOverlay.FILL);
      com.mojang.blaze3d.vertex.PoseStack.Pose pose = poseStack.last();
      float ax = (float)(x0 - cam.x);
      float ay = (float)(y0 - cam.y);
      float az = (float)(z0 - cam.z);
      float bx = (float)(x1 - cam.x);
      float by = (float)(y1 - cam.y);
      float bz = (float)(z1 - cam.z);
      quad(buf, pose, color, ax, ay, az, bx, ay, az, bx, ay, bz, ax, ay, bz);
      quad(buf, pose, color, ax, by, az, ax, by, bz, bx, by, bz, bx, by, az);
      quad(buf, pose, color, ax, ay, az, ax, by, az, bx, by, az, bx, ay, az);
      quad(buf, pose, color, ax, ay, bz, bx, ay, bz, bx, by, bz, ax, by, bz);
      quad(buf, pose, color, ax, ay, az, ax, ay, bz, ax, by, bz, ax, by, az);
      quad(buf, pose, color, bx, ay, az, bx, by, az, bx, by, bz, bx, ay, bz);
   }

   /**
    * One continuous tracer segment from just in front of the camera to the target.
    * Exactly two vertices — no multi-pass glow (that caused pixel clusters near the crosshair).
    */
   public static void tracer(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                             Vector3fc forward, double tx, double ty, double tz, int color, float width) {
      queueScreenTracer(tx, ty, tz, color);
   }

   /** Queue a screen-space tracer (drawn in the overlay pass). */
   public static void tracerLine(VertexConsumer buf, PoseStack.Pose pose, Vec3 cam, Vector3fc forward,
                                 double tx, double ty, double tz, int color, float width) {
      queueScreenTracer(tx, ty, tz, color);
   }

   private static void queueScreenTracer(double tx, double ty, double tz, int color) {
      float a = Colors.alpha(color) / 255.0F;
      if (a <= 0.0F) {
         a = 0.78F;
      }
      ScreenTracerRenderer.queue(tx, ty, tz, Colors.withAlpha(color, a));
   }

   private static TracerSegment tracerSegment(Vec3 cam, Vector3fc forward, double tx, double ty, double tz) {
      float fx = forward.x();
      float fy = forward.y();
      float fz = forward.z();
      float flen = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
      if (flen > 1.0E-6F) {
         fx /= flen;
         fy /= flen;
         fz /= flen;
      }

      float sx = fx * TRACER_START;
      float sy = fy * TRACER_START;
      float sz = fz * TRACER_START;
      float ex = (float) (tx - cam.x);
      float ey = (float) (ty - cam.y);
      float ez = (float) (tz - cam.z);

      float endDot = ex * fx + ey * fy + ez * fz;
      if (endDot < TRACER_NEAR) {
         float t = -0.25F / (endDot - TRACER_START);
         ex = sx + (ex - sx) * t;
         ey = sy + (ey - sy) * t;
         ez = sz + (ez - sz) * t;
      }

      Vector3f n = new Vector3f(ex - sx, ey - sy, ez - sz);
      if (n.lengthSquared() > 1.0E-9F) {
         n.normalize();
      } else {
         n.set(0.0F, 1.0F, 0.0F);
      }
      return new TracerSegment(sx, sy, sz, ex, ey, ez, n);
   }

   private record TracerSegment(float sx, float sy, float sz, float ex, float ey, float ez, Vector3f normal) {
   }

   public static void ring(net.minecraft.client.renderer.MultiBufferSource.BufferSource bufferSource, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.world.phys.Vec3 cam, double cx, double cy, double cz, double radius, int segments, int color, float width) {
      com.mojang.blaze3d.vertex.VertexConsumer buf = bufferSource.getBuffer(FlatOverlay.LINES);
      com.mojang.blaze3d.vertex.PoseStack.Pose pose = poseStack.last();
      float fy = (float)(cy - cam.y);
      double prevX = cx + radius;
      double prevZ = cz;

      for(int i = 1; i <= segments; ++i) {
         double a = (Math.PI * 2D) * (double)i / (double)segments;
         double x = cx + Math.cos(a) * radius;
         double z = cz + Math.sin(a) * radius;
         line(buf, pose, (float)(prevX - cam.x), fy, (float)(prevZ - cam.z), (float)(x - cam.x), fy, (float)(z - cam.z), color, width);
         prevX = x;
         prevZ = z;
      }

   }

   public static void flush(net.minecraft.client.renderer.MultiBufferSource.BufferSource bufferSource) {
      FlatOverlay.flush(bufferSource);
   }

   /** World-space line segment for guides / tunnel headings. */
   public static void segment(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                              double x1, double y1, double z1, double x2, double y2, double z2, int color, float width) {
      line(bufferSource.getBuffer(FlatOverlay.LINES), poseStack.last(),
            (float) (x1 - cam.x), (float) (y1 - cam.y), (float) (z1 - cam.z),
            (float) (x2 - cam.x), (float) (y2 - cam.y), (float) (z2 - cam.z),
            color, width);
   }

   private static void line(com.mojang.blaze3d.vertex.VertexConsumer buf, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2, int color, float width) {
      Vector3f n = new Vector3f(x2 - x1, y2 - y1, z2 - z1);
      if (n.lengthSquared() > 1.0E-9F) {
         n.normalize();
      } else {
         n.set(0.0F, 1.0F, 0.0F);
      }

      // Box outlines keep mild distance scaling; never go below ~55% so edges stay solid.
      float w = distanceAwareWidth(width, x1, y1, z1, x2, y2, z2);
      w = Math.max(w, width * 0.55F);
      float a = Colors.alpha(color) / 255.0F;
      if (a <= 0.0F) {
         a = 1.0F;
      }
      emitLine(buf, pose, n, x1, y1, z1, x2, y2, z2, Colors.withAlpha(color, a), w);
   }

   private static void emitLine(VertexConsumer buf, PoseStack.Pose pose, Vector3f n,
                                float x1, float y1, float z1, float x2, float y2, float z2, int color, float width) {
      buf.addVertex(pose, x1, y1, z1).setColor(color).setNormal(pose, n).setLineWidth(width);
      buf.addVertex(pose, x2, y2, z2).setColor(color).setNormal(pose, n).setLineWidth(width);
   }

   private static void quad(com.mojang.blaze3d.vertex.VertexConsumer buf, com.mojang.blaze3d.vertex.PoseStack.Pose pose, int color, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
      buf.addVertex(pose, ax, ay, az).setColor(color);
      buf.addVertex(pose, bx, by, bz).setColor(color);
      buf.addVertex(pose, cx, cy, cz).setColor(color);
      buf.addVertex(pose, dx, dy, dz).setColor(color);
   }
}
