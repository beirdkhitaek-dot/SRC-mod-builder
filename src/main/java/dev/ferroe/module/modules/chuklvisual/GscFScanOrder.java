package dev.ferroe.module.modules.chuklvisual;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ChunkPos;

/** Chunks around the player, nearest first with a bias toward where you are looking (port of V3 ScanOrder). */
final class GscFScanOrder {
    private GscFScanOrder() {}

    static List<ChunkPos> around(int radius) {
        List<ChunkPos> out = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return out;
        ChunkPos c = mc.player.chunkPosition();
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++) out.add(new ChunkPos(c.x + dx, c.z + dz));
        double yaw = Math.toRadians(mc.player.getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        out.sort(Comparator.comparingDouble(cp -> score(cp, c, fx, fz)));
        return out;
    }

    private static double score(ChunkPos cp, ChunkPos c, double fx, double fz) {
        double dx = cp.x - c.x;
        double dz = cp.z - c.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < 1.5) return dist;
        double facing = (dx * fx + dz * fz) / dist;
        return dist * (1.25 - 0.95 * facing);
    }
}
