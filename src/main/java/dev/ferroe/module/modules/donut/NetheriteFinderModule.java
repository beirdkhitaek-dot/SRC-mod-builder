package dev.ferroe.module.modules.donut;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.settings.SliderSetting;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

public class NetheriteFinderModule extends Module {
    public final SliderSetting radius = addSetting(new SliderSetting(
            "Radius", "Chunk radius to scan", 8.0, 2.0, 16.0, 1.0, " ch"));
    public final SliderSetting scanPerTick = addSetting(new SliderSetting(
            "Scan Speed", "Sections scanned per tick", 12.0, 2.0, 48.0, 2.0));
    public final ModeSetting notify = addSetting(new ModeSetting(
            "Notify", "How to announce new debris finds", "Toast", "Toast", "Chat", "Off"));
    public final BooleanSetting tracers = addSetting(new BooleanSetting(
            "Tracers", "Draw tracers to found debris", true));
    public final ColorSetting color = addSetting(new ColorSetting(
            "Color", "ESP color for ancient debris", 0xFFAA44));

    private final Set<Long> found = ConcurrentHashMap.newKeySet();
    private int chunkIndex;
    private int sectionIndex;

    public NetheriteFinderModule() {
        super("Netherite Finder", "Scan loaded chunks for ancient debris", Category.DONUT);
    }

    public Set<Long> foundPositions() {
        return Collections.unmodifiableSet(found);
    }

    public void clearFinds() {
        found.clear();
        chunkIndex = 0;
        sectionIndex = 0;
    }

    @Override
    protected void onDisable() {
        clearFinds();
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        int cx = mc.player.chunkPosition().x;
        int cz = mc.player.chunkPosition().z;
        int r = radius.getInt();
        int budget = scanPerTick.getInt();
        for (int n = 0; n < budget; n++) {
            if (!scanNext(mc, cx, cz, r)) {
                chunkIndex = 0;
                sectionIndex = 0;
            }
        }
        // Drop finds outside radius
        int side = r + 2;
        found.removeIf(key -> {
            BlockPos pos = BlockPos.of(key);
            int dx = (pos.getX() >> 4) - cx;
            int dz = (pos.getZ() >> 4) - cz;
            return Math.abs(dx) > side || Math.abs(dz) > side;
        });
    }

    private boolean scanNext(Minecraft mc, int cx, int cz, int r) {
        int side = r * 2 + 1;
        int total = side * side;
        if (chunkIndex >= total) {
            return false;
        }
        int ox = (chunkIndex % side) - r;
        int oz = (chunkIndex / side) - r;
        LevelChunk chunk = mc.level.getChunk(cx + ox, cz + oz);
        if (chunk.isEmpty()) {
            advanceChunk(total);
            return true;
        }
        LevelChunkSection[] sections = chunk.getSections();
        if (sectionIndex >= sections.length) {
            advanceChunk(total);
            return true;
        }
        int sectionIdx = sectionIndex++;
        LevelChunkSection section = sections[sectionIdx];
        if (section == null || section.hasOnlyAir()) {
            return true;
        }
        int baseY = (chunk.getMinSectionY() + sectionIdx) << 4;
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    BlockState state = section.getBlockState(x, y, z);
                    if (state.is(Blocks.ANCIENT_DEBRIS)) {
                        BlockPos pos = new BlockPos(baseX + x, baseY + y, baseZ + z);
                        if (found.add(pos.asLong())) {
                            String label = "Debris @ " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
                            if (notify.is("Chat") || notify.is("Toast")) {
                                if (notify.is("Chat") && mc.player != null) {
                                    mc.player.displayClientMessage(Component.literal(
                                            "Ancient debris at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()), false);
                                }
                                if (notify.is("Toast") && FerroeClient.notifications() != null) {
                                    FerroeClient.notifications().pushModuleAlert(label);
                                }
                            }
                        }
                    }
                }
            }
        }
        return true;
    }

    private void advanceChunk(int total) {
        chunkIndex++;
        sectionIndex = 0;
        if (chunkIndex >= total) {
            chunkIndex = 0;
        }
    }
}
