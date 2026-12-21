package dev.ferroe.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.util.Colors;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Merges adjacent flagged chunks into one bounding rectangle and draws a flat
 * fill with a thin border. Opacity 255 is fully solid; lower values fade both
 * fill and border together.
 */
public final class ChunkAreaOverlay {
    /** Chebyshev distance for merging — bridges one-chunk gaps into one probable area. */
    public static final int MERGE_RADIUS_CHUNKS = 2;
    /** Screen pixels at close range; world width capped so far views stay thin. */
    private static final float BORDER_PIXELS = 1.0F;
    private static final double BORDER_MAX_WORLD = 0.07;
    private static final float FILL_DARKEN = 0.07F;
    private static final float BORDER_LIGHTEN = 0.05F;

    private ChunkAreaOverlay() {
    }

    public record Area(double minX, double minZ, double maxX, double maxZ) {
    }

    public static List<Area> mergeAreas(Set<Long> chunkKeys, int mergeRadiusChunks) {
        if (chunkKeys.isEmpty()) {
            return List.of();
        }
        Set<Long> visited = new HashSet<>();
        List<Area> built = new ArrayList<>();
        for (Long seed : chunkKeys) {
            if (!visited.add(seed)) {
                continue;
            }
            int minCx = ChunkPos.getX(seed);
            int maxCx = minCx;
            int minCz = ChunkPos.getZ(seed);
            int maxCz = minCz;
            Deque<Long> frontier = new ArrayDeque<>();
            frontier.add(seed);
            while (!frontier.isEmpty()) {
                long current = frontier.poll();
                int cx = ChunkPos.getX(current);
                int cz = ChunkPos.getZ(current);
                minCx = Math.min(minCx, cx);
                maxCx = Math.max(maxCx, cx);
                minCz = Math.min(minCz, cz);
                maxCz = Math.max(maxCz, cz);
                for (int dx = -mergeRadiusChunks; dx <= mergeRadiusChunks; ++dx) {
                    for (int dz = -mergeRadiusChunks; dz <= mergeRadiusChunks; ++dz) {
                        if (dx == 0 && dz == 0) {
                            continue;
                        }
                        if (Math.max(Math.abs(dx), Math.abs(dz)) > mergeRadiusChunks) {
                            continue;
                        }
                        long neighbour = ChunkPos.asLong(cx + dx, cz + dz);
                        if (chunkKeys.contains(neighbour) && visited.add(neighbour)) {
                            frontier.add(neighbour);
                        }
                    }
                }
            }
            built.add(new Area(minCx * 16.0, minCz * 16.0, (maxCx + 1) * 16.0, (maxCz + 1) * 16.0));
        }
        return built;
    }

    public static void draw(MultiBufferSource.BufferSource bufferSource,
                            PoseStack poseStack,
                            Vec3 camera,
                            double x0,
                            double z0,
                            double x1,
                            double z1,
                            double y,
                            int baseRgb,
                            float opacity255,
                            float fadeAlpha) {
        float master = Math.clamp(opacity255 / 255.0F, 0.0F, 1.0F) * Math.clamp(fadeAlpha, 0.0F, 1.0F);
        if (master <= 0.004F) {
            return;
        }
        int fillRgb = Colors.darken(baseRgb, FILL_DARKEN);
        int borderRgb = Colors.lighten(baseRgb, BORDER_LIGHTEN);
        int fillColor = Colors.withAlpha(fillRgb, master);
        FlatOverlay.fillQuad(bufferSource, poseStack, camera, x0, z0, x1, z1, y, fillColor);
        int borderColor = Colors.withAlpha(borderRgb, master);
        FlatOverlay.edgeFlatCapped(bufferSource, poseStack, camera, x0, z0, x1, z0, y, borderColor, BORDER_PIXELS, BORDER_MAX_WORLD);
        FlatOverlay.edgeFlatCapped(bufferSource, poseStack, camera, x0, z1, x1, z1, y, borderColor, BORDER_PIXELS, BORDER_MAX_WORLD);
        FlatOverlay.edgeFlatCapped(bufferSource, poseStack, camera, x0, z0, x0, z1, y, borderColor, BORDER_PIXELS, BORDER_MAX_WORLD);
        FlatOverlay.edgeFlatCapped(bufferSource, poseStack, camera, x1, z0, x1, z1, y, borderColor, BORDER_PIXELS, BORDER_MAX_WORLD);
    }
}
