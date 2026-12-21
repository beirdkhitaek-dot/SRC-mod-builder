package dev.ferroe.render;

import dev.ferroe.module.modules.donut.NetheriteFinderModule;
import dev.ferroe.util.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

public final class NetheriteFinderRenderer {
    private NetheriteFinderRenderer() {
    }

    public static void render(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 camera,
                              NetheriteFinderModule module) {
        int color = Colors.withAlpha(module.color.get(), 0.9F);
        Minecraft mc = Minecraft.getInstance();
        for (long key : module.foundPositions()) {
            BlockPos pos = BlockPos.of(key);
            double x0 = pos.getX();
            double y0 = pos.getY();
            double z0 = pos.getZ();
            EspBoxRenderer.box(bufferSource, poseStack, camera,
                    x0, y0, z0, x0 + 1.0, y0 + 1.0, z0 + 1.0, color, 1.5F);
            if (module.tracers.get() && mc.gameRenderer != null) {
                EspBoxRenderer.tracer(bufferSource, poseStack, camera,
                        mc.gameRenderer.getMainCamera().forwardVector(),
                        x0 + 0.5, y0 + 0.5, z0 + 0.5, color, 1.1F);
            }
        }
        EspBoxRenderer.flush(bufferSource);
    }
}
