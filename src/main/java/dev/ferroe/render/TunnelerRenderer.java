package dev.ferroe.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.module.modules.addon.TunnelerModule;
import dev.ferroe.util.Colors;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

public final class TunnelerRenderer {
    private TunnelerRenderer() {
    }

    private static void blk(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam, BlockPos p, int c, float w) {
        EspBoxRenderer.box(b, ps, cam, p.getX(), p.getY(), p.getZ(), p.getX() + 1.0, p.getY() + 1.0, p.getZ() + 1.0, c, w);
    }

    public static void render(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam, TunnelerModule m) {
        int route = Colors.withAlpha(m.routeColor.get(), 0.85F);
        int done = Colors.withAlpha(m.doneColor.get(), 0.45F);
        int find = Colors.withAlpha(m.findColor.get(), 0.9F);
        int branch = Colors.withAlpha(m.branchColor.get(), 0.95F);
        int shown = 0;
        for (List<BlockPos> leg : m.done()) {
            for (BlockPos p : leg) {
                if (shown++ < 1500 && p.distSqr(BlockPos.containing(cam)) < 96 * 96) blk(b, ps, cam, p, done, 1.0F);
            }
        }
        List<BlockPos> active = m.active();
        for (int i = 0; i < active.size(); i++) {
            BlockPos p = active.get(i);
            if (p.distSqr(BlockPos.containing(cam)) > 96 * 96) continue;
            blk(b, ps, cam, p, i < m.index() ? done : route, i < m.index() ? 1.0F : 1.6F);
        }
        if (m.origin() != null) {
            blk(b, ps, cam, m.origin(), branch, 2.2F);
        }
        double y0 = m.spineY.get();
        for (long key : m.finds()) {
            ChunkPos cp = new ChunkPos(key);
            EspBoxRenderer.box(b, ps, cam, cp.getMinBlockX(), y0, cp.getMinBlockZ(),
                    cp.getMinBlockX() + 16.0, y0 + 6.0, cp.getMinBlockZ() + 16.0, find, 1.8F);
        }
        EspBoxRenderer.flush(b);
    }
}
