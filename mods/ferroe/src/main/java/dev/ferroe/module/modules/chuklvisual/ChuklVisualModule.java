package dev.ferroe.module.modules.chuklvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.gui.look.LowEnd;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.render.EspBoxRenderer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** Base for the Chukl Visual modules: spread-out chunk scanning plus small drawing helpers. */
public abstract class ChuklVisualModule extends Module {
    protected ChuklVisualModule(String name, String description) {
        super(name, description, Category.CHUKL_VISUAL);
    }

    /** Called from the world renderer while the module is on. */
    public abstract void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam);

    protected static Minecraft mc() {
        return Minecraft.getInstance();
    }

    protected void chat(String msg) {
        Minecraft mc = mc();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("[" + getName() + "] " + msg), false);
        }
    }

    protected static void box(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam,
                              double x0, double y0, double z0, double x1, double y1, double z1, int argb, float w) {
        EspBoxRenderer.box(b, ps, cam, x0, y0, z0, x1, y1, z1, argb, w);
    }

    protected static void block(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam, BlockPos p, int argb) {
        box(b, ps, cam, p.getX(), p.getY(), p.getZ(), p.getX() + 1.0, p.getY() + 1.0, p.getZ() + 1.0, argb, 1.4F);
    }

    protected static void chunkBox(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam, ChunkPos cp,
                                   double y, double h, int argb) {
        box(b, ps, cam, cp.getMinBlockX(), y, cp.getMinBlockZ(), cp.getMinBlockX() + 16.0, y + h,
                cp.getMinBlockZ() + 16.0, argb, 1.6F);
    }

    protected static void tracerTo(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam, double x, double y, double z, int argb) {
        Minecraft mc = mc();
        if (mc.gameRenderer != null) {
            EspBoxRenderer.tracer(b, ps, cam, mc.gameRenderer.getMainCamera().forwardVector(), x, y, z, argb, 1.1F);
        }
    }

    /**
     * Scans chunks near the player, nearest first, each chunk again only after {@code rescanMs}, and stops
     * for the tick once the time budget is used (smaller on phones).
     */
    protected static int scan(Map<Long, Long> lastScan, int radius, long rescanMs, BiConsumer<ChunkPos, LevelChunk> task) {
        Minecraft mc = mc();
        if (mc.level == null || mc.player == null) return 0;
        boolean low = LowEnd.on();
        int r = low ? Math.min(radius, 5) : radius;
        long every = low ? rescanMs * 2 : rescanMs;
        long budget = low ? 1_200_000L : 3_000_000L;
        int pcx = mc.player.blockPosition().getX() >> 4;
        int pcz = mc.player.blockPosition().getZ() >> 4;
        long now = System.currentTimeMillis();
        long start = System.nanoTime();
        int scanned = 0;
        outer:
        for (int ring = 0; ring <= r; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    ChunkPos cp = new ChunkPos(pcx + dx, pcz + dz);
                    Long t = lastScan.get(cp.toLong());
                    if (t != null && now - t < every) continue;
                    LevelChunk chunk = mc.level.getChunkSource().getChunkNow(cp.x, cp.z);
                    if (chunk == null) continue;
                    if (scanned > 0 && System.nanoTime() - start > budget) break outer;
                    task.accept(cp, chunk);
                    lastScan.put(cp.toLong(), now);
                    scanned++;
                }
            }
        }
        final int fr = r;
        lastScan.keySet().removeIf(k -> {
            ChunkPos p = new ChunkPos(k);
            return Math.abs(p.x - pcx) > fr + 2 || Math.abs(p.z - pcz) > fr + 2;
        });
        return scanned;
    }

    protected static Map<Long, Long> newScanMap() {
        return new HashMap<>();
    }
}
