package dev.ferroe.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.ferroe.mixin.GameRendererAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector4f;

public final class WorldProjection {
   /** Below this w the perspective divide is numerically useless. */
   private static final float NEAR_PLANE_EPSILON = 0.05F;
   /** Inset used when a tracer is pinned to the screen border. */
   private static final float EDGE_PADDING_PX = 2.0F;

   private static final Matrix4f mvp = new Matrix4f();
   private static final Vector4f scratch = new Vector4f();
   private static final Quaternionf viewRotation = new Quaternionf();
   private static final org.joml.Vector3f viewSpace = new org.joml.Vector3f();
   private static Vec3 camPos;
   private static int fbWidth;
   private static int fbHeight;
   private static float partialTick;
   private static boolean valid;

   private WorldProjection() {
   }

   private static Matrix4f worldProjection(float partialTick) {
      return ((GameRendererAccessor) Minecraft.getInstance().gameRenderer).ferroe$getProjectionMatrixForCulling(partialTick);
   }

   /**
    * Capture using the same camera + projection as the active world render pass.
    * Must be called during level rendering (e.g. translucent ESP pass).
    */
   public static void captureFromRenderState(CameraRenderState cameraState, float partialTick) {
      if (cameraState == null) {
         valid = false;
         return;
      }
      captureFromMatrices(
            worldProjection(partialTick),
            cameraState.pos,
            cameraState.orientation,
            partialTick);
   }

   /** Fallback when render-state capture is unavailable (e.g. overlay-only paths). */
   public static void captureFromCamera(float partialTick) {
      Minecraft mc = Minecraft.getInstance();
      Camera camera = mc.gameRenderer.getMainCamera();
      RenderTarget target = mc.getMainRenderTarget();
      if (camera == null || target == null || mc.level == null) {
         valid = false;
         return;
      }
      captureFromMatrices(
            worldProjection(partialTick),
            camera.position(),
            camera.rotation(),
            partialTick);
   }

   public static void capture(Matrix4f projection, float partialTick) {
      Minecraft mc = Minecraft.getInstance();
      Camera camera = mc.gameRenderer.getMainCamera();
      if (camera == null) {
         valid = false;
      } else {
         captureFromMatrices(projection, camera.position(), camera.rotation(), partialTick);
      }
   }

   private static void captureFromMatrices(Matrix4f projection, Vec3 pos, Quaternionfc orientation, float tick) {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget target = mc.getMainRenderTarget();
      if (projection == null || pos == null || orientation == null || target == null || mc.level == null) {
         valid = false;
         return;
      }
      Quaternionf view = new Quaternionf(orientation).conjugate();
      mvp.set(projection).rotate(view);
      viewRotation.set(view);
      camPos = pos;
      fbWidth = target.width;
      fbHeight = target.height;
      partialTick = tick;
      valid = true;
   }

   public static void invalidate() {
      valid = false;
   }

   public static boolean isValid() {
      return valid;
   }

   public static float partialTick() {
      return partialTick;
   }

   public static float[] project(double wx, double wy, double wz) {
      float[] px = projectRaw(wx, wy, wz);
      if (px == null) {
         return null;
      }
      float scale = OverlayRenderer.uiScale();
      return new float[]{px[0] / scale, px[1] / scale};
   }

   /**
    * Projects a tracer endpoint. On-screen targets project normally; off-screen
    * and behind-camera ones pin to the screen border using view-space direction.
    */
   public static float[] projectTracer(double wx, double wy, double wz) {
      if (!valid) {
         return null;
      }
      float rx = (float) (wx - camPos.x);
      float ry = (float) (wy - camPos.y);
      float rz = (float) (wz - camPos.z);
      float scale = OverlayRenderer.uiScale();

      // Direction always comes from view space. For a symmetric perspective
      // matrix this is exactly the on-screen direction from the crosshair, and
      // unlike the projected point it stays continuous straight through w = 0.
      // +X is screen-right, +Y is screen-up, so flip Y for pixel space.
      viewSpace.set(rx, ry, rz);
      viewRotation.transform(viewSpace);
      float dirX = viewSpace.x;
      float dirY = -viewSpace.y;
      float dirLen = (float) Math.sqrt(dirX * dirX + dirY * dirY);
      if (dirLen < 1.0E-4F) {
         dirX = 0.0F;
         dirY = 1.0F;
      } else {
         dirX /= dirLen;
         dirY /= dirLen;
      }

      float cx = fbWidth * 0.5F;
      float cy = fbHeight * 0.5F;

      scratch.set(rx, ry, rz, 1.0F);
      mvp.transform(scratch);
      float w = scratch.w;

      if (w > NEAR_PLANE_EPSILON) {
         float px = (scratch.x / w * 0.5F + 0.5F) * (float) fbWidth;
         float py = (1.0F - (scratch.y / w * 0.5F + 0.5F)) * (float) fbHeight;
         // Anything actually on screen keeps its exact projected point. An
         // earlier attempt capped the distance from the crosshair to a fixed
         // fraction of the viewport, which dragged tracers off targets sitting
         // near the screen edges — they visibly stopped pointing at the block.
         if (px >= 0.0F && px <= fbWidth && py >= 0.0F && py <= fbHeight) {
            return new float[]{px / scale, py / scale};
         }
         // In front but off screen: run out along the real projected direction
         // and stop at the border. Continuous, because a target leaving the
         // view crosses the border at exactly this point.
         return edgePoint(cx, cy, px - cx, py - cy, scale);
      }

      // At or behind the camera plane the perspective divide is unusable, so
      // steer by the view-space direction, which stays continuous through w = 0.
      return edgePoint(cx, cy, dirX, dirY, scale);
   }

   /** Walk from the screen centre along {@code (dx, dy)} until the border. */
   private static float[] edgePoint(float cx, float cy, float dx, float dy, float scale) {
      if (Math.abs(dx) < 1.0E-5F && Math.abs(dy) < 1.0E-5F) {
         return new float[]{cx / scale, cy / scale};
      }
      float pad = EDGE_PADDING_PX;
      float t = Float.POSITIVE_INFINITY;
      if (dx > 0.0F) {
         t = Math.min(t, (fbWidth - pad - cx) / dx);
      } else if (dx < 0.0F) {
         t = Math.min(t, (pad - cx) / dx);
      }
      if (dy > 0.0F) {
         t = Math.min(t, (fbHeight - pad - cy) / dy);
      } else if (dy < 0.0F) {
         t = Math.min(t, (pad - cy) / dy);
      }
      t = Math.max(0.0F, t);
      return new float[]{(cx + dx * t) / scale, (cy + dy * t) / scale};
   }

   public static float[] projectRaw(double wx, double wy, double wz) {
      if (!valid) {
         return null;
      }
      scratch.set((float) (wx - camPos.x), (float) (wy - camPos.y), (float) (wz - camPos.z), 1.0F);
      mvp.transform(scratch);
      if (scratch.w <= 1.0E-4F) {
         return null;
      }
      float ndcX = scratch.x / scratch.w;
      float ndcY = scratch.y / scratch.w;
      if (ndcX < -1.4F || ndcX > 1.4F || ndcY < -1.4F || ndcY > 1.4F) {
         return null;
      }
      float px = (ndcX * 0.5F + 0.5F) * (float) fbWidth;
      float py = (1.0F - (ndcY * 0.5F + 0.5F)) * (float) fbHeight;
      return new float[]{px, py};
   }
}
