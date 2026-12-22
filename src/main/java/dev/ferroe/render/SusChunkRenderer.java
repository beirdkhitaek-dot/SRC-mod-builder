package dev.ferroe.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.modules.donut.SusChunkFinderModule;
import dev.ferroe.module.modules.donut.SusChunkFinderModule.SusChunkScanner;
import dev.ferroe.util.Colors;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** Sus Chunk Finder: adjacent flagged chunks merge into one probable search area. */
public final class SusChunkRenderer {
    private static final float FADE_IN_SECONDS = 0.35F;
    private static final float FADE_OUT_SECONDS = 1.25F;
    private static final long HOLD_MILLIS = 12_000L;
    private static final int CHUNK_RGB = Colors.rgb(181, 36, 36);

    private static final Map<Long, ChunkFade> chunkFades = new HashMap<>();
    private static long lastFrameNanos;

    private SusChunkRenderer() {
    }

    public static void reset() {
        chunkFades.clear();
        lastFrameNanos = 0L;
    }

    public static void render(MultiBufferSource.BufferSource bufferSource,
                              PoseStack poseStack,
                              Vec3 camera,
                              SusChunkFinderModule module) {
        SusChunkScanner scanner = module.scanner;
        double y = SusChunkFinderModule.RENDER_Y;
        float opacity = module.opacity.getFloat();
        updateTargets(scanner);
        float dt = frameDelta();

        Set<Long> visible = new HashSet<>();
        Iterator<Map.Entry<Long, ChunkFade>> chunks = chunkFades.entrySet().iterator();
        while (chunks.hasNext()) {
            Map.Entry<Long, ChunkFade> entry = chunks.next();
            ChunkFade fade = entry.getValue();
            fade.alpha += fade.flagged ? dt / FADE_IN_SECONDS : -dt / FADE_OUT_SECONDS;
            fade.alpha = Math.clamp(fade.alpha, 0.0F, 1.0F);
            if (!fade.flagged && fade.alpha <= 0.0F) {
                chunks.remove();
                continue;
            }
            if (fade.alpha > 0.004F) {
                visible.add(entry.getKey());
            }
        }

        Set<Long> takenMacros = chunkFinderCoverage();
        visible.removeIf(key -> takenMacros.contains(MacroChunkOverlay.macroKey(key)));

        for (ChunkAreaOverlay.Area area : ChunkAreaOverlay.mergeAreas(visible, ChunkAreaOverlay.MERGE_RADIUS_CHUNKS)) {
            float clusterAlpha = clusterAlpha(area);
            ChunkAreaOverlay.draw(bufferSource, poseStack, camera,
                    area.minX(), area.minZ(), area.maxX(), area.maxZ(), y,
                    CHUNK_RGB, opacity, clusterAlpha);
        }

        FlatOverlay.flush(bufferSource);
    }

    private static float clusterAlpha(ChunkAreaOverlay.Area area) {
        float max = 0.0F;
        int minCx = (int) (area.minX() / 16.0);
        int minCz = (int) (area.minZ() / 16.0);
        int maxCx = (int) Math.ceil(area.maxX() / 16.0) - 1;
        int maxCz = (int) Math.ceil(area.maxZ() / 16.0) - 1;
        for (int cx = minCx; cx <= maxCx; ++cx) {
            for (int cz = minCz; cz <= maxCz; ++cz) {
                ChunkFade fade = chunkFades.get(ChunkPos.asLong(cx, cz));
                if (fade != null) {
                    max = Math.max(max, fade.alpha);
                }
            }
        }
        return max > 0.004F ? max : 1.0F;
    }

    private static void updateTargets(SusChunkScanner scanner) {
        for (ChunkFade fade : chunkFades.values()) {
            fade.flagged = false;
        }

        long now = System.currentTimeMillis();
        for (ChunkPos pos : scanner.hits.keySet()) {
            long key = pos.toLong();
            ChunkFade fade = chunkFades.computeIfAbsent(key, k -> new ChunkFade());
            fade.flagged = true;
            fade.lastSeen = now;
        }

        Minecraft mc = Minecraft.getInstance();
        int view = mc.options == null ? 8 : mc.options.getEffectiveRenderDistance();
        int keepChunks = view + 12;
        ChunkPos playerChunk = mc.player == null ? ChunkPos.ZERO : mc.player.chunkPosition();

        for (Map.Entry<Long, ChunkFade> entry : chunkFades.entrySet()) {
            ChunkFade fade = entry.getValue();
            if (fade.flagged) {
                continue;
            }
            if (now - fade.lastSeen < HOLD_MILLIS) {
                fade.flagged = true;
                continue;
            }
            int cx = ChunkPos.getX(entry.getKey());
            int cz = ChunkPos.getZ(entry.getKey());
            if (Math.abs(cx - playerChunk.x) <= keepChunks && Math.abs(cz - playerChunk.z) <= keepChunks) {
                fade.flagged = true;
                fade.lastSeen = now;
            }
        }
    }

    private static Set<Long> chunkFinderCoverage() {
        dev.ferroe.module.ModuleManager modules = FerroeClient.modules();
        if (modules == null || modules.chunkFinder == null || !modules.chunkFinder.isEnabled()) {
            return Set.of();
        }
        Set<Long> out = new HashSet<>();
        for (Long key : modules.chunkFinder.finds().keySet()) {
            ChunkFinderRenderer.addCoverage(key, out);
        }
        return out;
    }

    private static float frameDelta() {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.016F : (float) (now - lastFrameNanos) / 1.0E9F;
        lastFrameNanos = now;
        return Math.min(dt, 0.1F);
    }

    private static final class ChunkFade {
        float alpha;
        boolean flagged;
        long lastSeen;
    }
}
