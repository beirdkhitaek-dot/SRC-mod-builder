package dev.ferroe.render;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.modules.donut.TunnelBaseFinderModule;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

public final class TunnelBaseFinderRenderer {
   private TunnelBaseFinderRenderer() {
   }

   public static void render(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam) {
      if (FerroeClient.modules() == null || FerroeClient.modules().tunnelBaseFinder == null) {
         return;
      }
      TunnelBaseFinderModule module = FerroeClient.modules().tunnelBaseFinder;
      if (!module.shouldRenderPath()) {
         return;
      }
      Vec3 a = module.pathOrigin();
      Vec3 b = module.pathEnd();
      int color = module.pathColor() | 0xC0000000;
      EspBoxRenderer.segment(bufferSource, poseStack, cam, a.x, a.y + 0.05, a.z, b.x, b.y + 0.05, b.z, color, 2.0F);
      EspBoxRenderer.flush(bufferSource);
   }
}
