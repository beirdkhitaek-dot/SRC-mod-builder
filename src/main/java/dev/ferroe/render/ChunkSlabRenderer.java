package dev.ferroe.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

/** Chunk Finder: adjacent flagged chunks merge into one green search area. */
public final class ChunkSlabRenderer {

    private ChunkSlabRenderer() {
    }

    public static void render(MultiBufferSource.BufferSource bufferSource,
                            PoseStack poseStack,
                            Vec3 camera,
                            Iterable<Long> chunkKeys,
                            int rgb,
                            int opacity255,
                            double y) {
        if (opacity255 <= 0) {
            return;
        }
        Set<Long> keys = new HashSet<>();
        for (Long key : chunkKeys) {
            if (key != null) {
                keys.add(key);
            }
        }
        if (keys.isEmpty()) {
            return;
        }
        for (ChunkAreaOverlay.Area area : ChunkAreaOverlay.mergeAreas(keys, ChunkAreaOverlay.MERGE_RADIUS_CHUNKS)) {
            ChunkAreaOverlay.draw(bufferSource, poseStack, camera,
                    area.minX(), area.minZ(), area.maxX(), area.maxZ(), y,
                    rgb, opacity255, 1.0F);
        }
        FlatOverlay.flush(bufferSource);
    }
}
