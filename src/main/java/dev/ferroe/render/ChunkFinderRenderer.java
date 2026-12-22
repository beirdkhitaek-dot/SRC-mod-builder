package dev.ferroe.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.module.modules.donut.ChunkFinderModule;
import dev.ferroe.module.modules.donut.SusChunkFinderModule;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

public final class ChunkFinderRenderer {

    private static final int GREEN = 0x44FF44;

    private ChunkFinderRenderer() {
    }

    public static void reset() {
    }

    public static void render(MultiBufferSource.BufferSource bufferSource,
                              PoseStack poseStack,
                              Vec3 camera,
                              ChunkFinderModule module) {
        if (module == null || !module.isEnabled()) {
            return;
        }
        int opacity = module.opacity.getInt();
        if (opacity <= 0 || module.finds().isEmpty()) {
            return;
        }
        ChunkSlabRenderer.render(bufferSource, poseStack, camera, module.finds().keySet(),
                GREEN, opacity, SusChunkFinderModule.RENDER_Y);
    }

    /** Macro cells Chunk Finder covers — Sus keeps clear of these. */
    public static void addCoverage(long chunkKey, java.util.Set<Long> out) {
        out.add(MacroChunkOverlay.macroKey(chunkKey));
    }
}
