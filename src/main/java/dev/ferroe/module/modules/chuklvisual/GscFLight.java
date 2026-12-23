package dev.ferroe.module.modules.chuklvisual;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.chunk.DataLayer;

/** Block-light reader that remembers the last light section (port of V3 LightCache). */
final class GscFLight {
    private final LayerLightEventListener view;
    private long key = Long.MIN_VALUE;
    private DataLayer section;

    GscFLight(Level world) {
        this.view = world.getLightEngine().getLayerListener(LightLayer.BLOCK);
    }

    int get(BlockPos pos) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        long k = SectionPos.asLong(x >> 4, y >> 4, z >> 4);
        if (k != key) {
            key = k;
            section = view.getDataLayerData(SectionPos.of(k));
        }
        return section == null ? 0 : section.get(x & 15, y & 15, z & 15);
    }
}
