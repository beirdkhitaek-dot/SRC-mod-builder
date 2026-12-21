package dev.gooba.addon.modules;

import dev.gooba.addon.GoobaDAddon;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gooba Sus Chunk V2 – suspicious chunks + optional simulation-distance area overlay.
 */
public class GoobaSusChunkV2 extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Integer> sensitivity = sgGeneral.add(new IntSetting.Builder()
        .name("sensitivity")
        .description("Detection sensitivity (1 = strict, 5 = loose).")
        .defaultValue(3)
        .min(1)
        .max(5)
        .sliderRange(1, 5)
        .build()
    );

    private final Setting<Boolean> growthDetection = sgGeneral.add(new BoolSetting.Builder()
        .name("growth-detection")
        .description("Use plant growth evidence.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> lightSources = sgGeneral.add(new BoolSetting.Builder()
        .name("light-sources")
        .description("Flag unusual artificial light clusters.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> simulationArea = sgGeneral.add(new BoolSetting.Builder()
        .name("simulation-area")
        .description("Draw simulation-distance area around detections.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> simulationRadius = sgGeneral.add(new IntSetting.Builder()
        .name("simulation-distance")
        .description("Radius (chunks) for simulation area.")
        .defaultValue(4)
        .min(2)
        .max(16)
        .sliderRange(2, 16)
        .visible(simulationArea::get)
        .build()
    );

    private final Setting<Boolean> chatAlert = sgGeneral.add(new BoolSetting.Builder()
        .name("chat-alert")
        .description("Chat alert on new detection.")
        .defaultValue(true)
        .build()
    );

    private final Setting<SettingColor> detectedColor = sgRender.add(new ColorSetting.Builder()
        .name("detected-color")
        .description("Colour of detected chunks.")
        .defaultValue(new SettingColor(255, 60, 60, 100))
        .build()
    );

    private final Setting<SettingColor> areaColor = sgRender.add(new ColorSetting.Builder()
        .name("area-color")
        .description("Colour of simulation area.")
        .defaultValue(new SettingColor(255, 200, 50, 40))
        .visible(simulationArea::get)
        .build()
    );

    private final Setting<Double> markerY = sgRender.add(new DoubleSetting.Builder()
        .name("marker-y")
        .defaultValue(63)
        .min(-64)
        .max(320)
        .sliderRange(-64, 320)
        .build()
    );

    private final Setting<Boolean> tracers = sgRender.add(new BoolSetting.Builder()
        .name("tracers")
        .defaultValue(false)
        .build()
    );

    private static final Set<Block> LIGHT_BLOCKS = Set.of(
        Blocks.TORCH, Blocks.WALL_TORCH, Blocks.SOUL_TORCH, Blocks.SOUL_WALL_TORCH,
        Blocks.LANTERN, Blocks.SOUL_LANTERN, Blocks.GLOWSTONE, Blocks.SHROOMLIGHT,
        Blocks.SEA_LANTERN, Blocks.JACK_O_LANTERN, Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE,
        Blocks.REDSTONE_LAMP, Blocks.END_ROD, Blocks.OCHRE_FROGLIGHT,
        Blocks.VERDANT_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT
    );

    private final Map<Long, Detected> marked = new ConcurrentHashMap<>();
    private final Set<Long> alerted = ConcurrentHashMap.newKeySet();
    private int ticks;

    public GoobaSusChunkV2() {
        super(GoobaDAddon.CATEGORY, "gooba-sus-chunk-v2", "Gooba Sus Chunk V2 – suspicious chunks and simulation area.");
    }

    @Override
    public void onActivate() {
        marked.clear();
        alerted.clear();
        ticks = 0;
    }

    @Override
    public void onDeactivate() {
        marked.clear();
        alerted.clear();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) return;
        ticks++;
        if (ticks % 40 != 0) return;

        ChunkPos center = mc.player.getChunkPos();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                ChunkPos cp = new ChunkPos(center.x + dx, center.z + dz);
                WorldChunk chunk = mc.world.getChunk(cp.x, cp.z);
                if (chunk == null || chunk.isEmpty()) continue;
                int score = scoreChunk(cp, chunk);
                int need = 12 + (5 - sensitivity.get()) * 4;
                if (score >= need) {
                    long key = cp.toLong();
                    marked.put(key, new Detected(cp, score));
                    if (chatAlert.get() && alerted.add(key)) {
                        info("Sus V2 chunk @ %d %d (score %d)".formatted(cp.x * 16 + 8, cp.z * 16 + 8, score));
                    }
                }
            }
        }
    }

    private int scoreChunk(ChunkPos cp, WorldChunk chunk) {
        int score = 0;
        BlockPos.Mutable mut = new BlockPos.Mutable();
        int minY = Math.max(chunk.getBottomY(), -64);
        int maxY = Math.min(chunk.getBottomY() + chunk.countVerticalSections() * 16, 96);

        for (int x = 0; x < 16; x += 2) {
            for (int z = 0; z < 16; z += 2) {
                for (int y = minY; y < maxY; y += 3) {
                    mut.set(cp.getStartX() + x, y, cp.getStartZ() + z);
                    BlockState st = chunk.getBlockState(mut);
                    Block b = st.getBlock();

                    if (growthDetection.get()) {
                        if (b == Blocks.AMETHYST_CLUSTER || b == Blocks.BUDDING_AMETHYST) score += 4;
                        if (b == Blocks.KELP || b == Blocks.KELP_PLANT) score += 1;
                        if (b == Blocks.CAVE_VINES || b == Blocks.CAVE_VINES_PLANT) score += 2;
                        if (b == Blocks.BAMBOO) score += 1;
                        if (b == Blocks.BEE_NEST || b == Blocks.BEEHIVE) score += 10;
                    }
                    if (lightSources.get() && LIGHT_BLOCKS.contains(b)) {
                        score += 2;
                    }
                    // Player-ish blocks
                    if (b == Blocks.CRAFTING_TABLE || b == Blocks.FURNACE || b == Blocks.CHEST
                        || b == Blocks.BARREL || b == Blocks.HOPPER || b == Blocks.SHULKER_BOX) {
                        score += 6;
                    }
                }
            }
        }
        return score;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;
        Color detSide = new Color(detectedColor.get());
        Color detLine = new Color(detectedColor.get());
        detLine.a = Math.min(255, detLine.a + 60);
        Color areaSide = new Color(areaColor.get());
        Color areaLine = new Color(areaColor.get());

        double y = markerY.get();

        Set<Long> areaKeys = new HashSet<>();
        for (Detected d : marked.values()) {
            ChunkPos cp = d.pos;
            Box box = new Box(cp.getStartX(), y, cp.getStartZ(), cp.getStartX() + 16, y + 6, cp.getStartZ() + 16);
            event.renderer.box(box, detSide, detLine, ShapeMode.Both, 0);

            if (tracers.get()) {
                event.renderer.line(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                    cp.getStartX() + 8, y + 3, cp.getStartZ() + 8, detLine);
            }

            if (simulationArea.get()) {
                int r = simulationRadius.get();
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        long ak = ChunkPos.toLong(cp.x + dx, cp.z + dz);
                        areaKeys.add(ak);
                    }
                }
            }
        }

        if (simulationArea.get()) {
            for (long ak : areaKeys) {
                if (marked.containsKey(ak)) continue;
                int cx = (int) ak;
                int cz = (int) (ak >> 32);
                // ChunkPos.toLong packs differently - use ChunkPos methods
            }
            // Safer: iterate from marked centers
            for (Detected d : marked.values()) {
                int r = simulationRadius.get();
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        ChunkPos ap = new ChunkPos(d.pos.x + dx, d.pos.z + dz);
                        if (marked.containsKey(ap.toLong())) continue;
                        Box ab = new Box(ap.getStartX(), y, ap.getStartZ(),
                            ap.getStartX() + 16, y + 2, ap.getStartZ() + 16);
                        event.renderer.box(ab, areaSide, areaLine, ShapeMode.Lines, 0);
                    }
                }
            }
        }
    }

    @Override
    public String getInfoString() {
        return Integer.toString(marked.size());
    }

    private record Detected(ChunkPos pos, int score) {}
}
