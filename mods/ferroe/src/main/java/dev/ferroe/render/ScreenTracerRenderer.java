package dev.ferroe.render;

import dev.ferroe.render.nanovg.NVGRenderer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

/**
 * Screen-space ESP tracers drawn with NanoVG after world projection is captured.
 */
public final class ScreenTracerRenderer {
   private static final float LINE_WIDTH = 1.25F;
   /** Allocation ceiling so a pathological frame cannot grow without bound. */
   private static final int MAX_LINES = 20000;
   private static final List<Queued> QUEUE = new ArrayList<>(4096);

   private ScreenTracerRenderer() {
   }

   public static void clear() {
      QUEUE.clear();
   }

   public static boolean hasQueued() {
      return !QUEUE.isEmpty();
   }

   public static void queue(double wx, double wy, double wz, int argb) {
      if (QUEUE.size() >= MAX_LINES) {
         return;
      }
      QUEUE.add(new Queued(wx, wy, wz, argb));
   }

   public static void render(NVGRenderer vg, float centerX, float centerY) {
      if (QUEUE.isEmpty() || !WorldProjection.isValid()) {
         return;
      }
      Map<Integer, List<float[]>> byColor = new HashMap<>();
      for (Queued q : QUEUE) {
         float[] end = WorldProjection.projectTracer(q.x, q.y, q.z);
         if (end == null) {
            continue;
         }
         byColor.computeIfAbsent(q.color, k -> new ArrayList<>(64))
               .add(new float[]{centerX, centerY, end[0], end[1]});
      }
      for (Map.Entry<Integer, List<float[]>> entry : byColor.entrySet()) {
         vg.strokeLines(entry.getValue(), LINE_WIDTH, entry.getKey());
      }
   }

   private record Queued(double x, double y, double z, int color) {
   }
}
