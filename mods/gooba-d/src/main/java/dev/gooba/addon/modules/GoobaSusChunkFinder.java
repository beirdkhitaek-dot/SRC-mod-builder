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
 * Gooba Sus Chunk Finder – flags chunks with long-term growth / player activity evidence
 * (amethyst, kelp, vines, bamboo, bee nests, sideways deepslate).
 */
public class GoobaSusChunkFinder extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Integer> sensitivity = sgGeneral.add(new IntSetting.Builder()
        .name("sensitivity")
        .description("How easily a chunk is flagged (lower = more sensitive).")
        .defaultValue(5)
        .min(1)
        .max(20)
        .sliderRange(1, 20)
        .build()
    );

    private final Setting<Boolean> amethyst = sgGeneral.add(new BoolSetting.Builder()
        .name("amethyst")
        .description("Count amethyst clusters / buds.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> kelp = sgGeneral.add(new BoolSetting.Builder()
        .name("kelp")
        .description("Count tall kelp.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> vines = sgGeneral.add(new BoolSetting.Builder()
        .name("vines")
        .description("Count vines / cave vines.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> bamboo = sgGeneral.add(new BoolSetting.Builder()
        .name("bamboo")
        .description("Count bamboo.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> beeNests = sgGeneral.add(new BoolSetting.Builder()
        .name("bee-nests")
        .description("Count bee nests / hives.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> rotatedDeepslate = sgGeneral.add(new BoolSetting.Builder()
        .name("rotated-deepslate")
        .description("Flag sideways-placed deepslate (player placement).")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> chatNotify = sgGeneral.add(new BoolSetting.Builder()
        .name("chat-notify")
        .description("Send a chat message when a chunk is flagged.")
        .defaultValue(true)
        .build()
    );

    private final Setting<SettingColor> color = sgRender.add(new ColorSetting.Builder()
        .name("color")
        .description("Highlight colour.")
        .defaultValue(new SettingColor(255, 80, 80, 80))
        .build()
    );

    private final Setting<Boolean> tracers = sgRender.add(new BoolSetting.Builder()
        .name("tracers")
        .description("Draw tracers to flagged chunks.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Double> markerY = sgRender.add(new DoubleSetting.Builder()
        .name("marker-y")
        .description("Y level of the highlight box.")
        .defaultValue(63)
        .min(-64)
        .max(320)
        .sliderRange(-64, 320)
        .build()
    );

    private final Setting<Double> boxHeight = sgRender.add(new DoubleSetting.Builder()
        .name("box-height")
        .description("Height of the highlight box.")
        .defaultValue(8)
        .min(1)
        .max(64)
        .sliderRange(1, 64)
        .build()
    );

    private final Map<Long, FlaggedChunk> flagged = new ConcurrentHashMap<>();
    private final Set<Long> notified = ConcurrentHashMap.newKeySet();
    private int tickCounter;

    public GoobaSusChunkFinder() {
        super(GoobaDAddon.CATEGORY, "gooba-sus-chunk-finder", "Gooba Sus Chunk Finder – growth / player-activity evidence in chunks.");
    }

    @Override
    public void onActivate() {
        flagged.clear();
        notified.clear();
        tickCounter = 0;
    }

    @Override
    public void onDeactivate() {
        flagged.clear();
        notified.clear();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) return;
        tickCounter++;
        if (tickCounter % 20 != 0) return; // scan ~1/s

        ChunkPos center = mc.player.getChunkPos();
        int r = 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                ChunkPos cp = new ChunkPos(center.x + dx, center.z + dz);
                WorldChunk chunk = mc.world.getChunk(cp.x, cp.z);
                if (chunk == null || chunk.isEmpty()) continue;
                scanChunk(cp, chunk);
            }
        }
    }

    private void scanChunk(ChunkPos cp, WorldChunk chunk) {
        long key = cp.toLong();
        int score = 0;
        BlockPos.Mutable mut = new BlockPos.Mutable();

        int minY = Math.max(chunk.getBottomY(), -64);
        int maxY = Math.min(chunk.getBottomY() + chunk.countVerticalSections() * 16, 128);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = minY; y < maxY; y += 2) {
                    mut.set(cp.getStartX() + x, y, cp.getStartZ() + z);
                    BlockState state = chunk.getBlockState(mut);
                    Block b = state.getBlock();

                    if (amethyst.get() && (b == Blocks.AMETHYST_CLUSTER || b == Blocks.LARGE_AMETHYST_BUD
                        || b == Blocks.MEDIUM_AMETHYST_BUD || b == Blocks.SMALL_AMETHYST_BUD
                        || b == Blocks.BUDDING_AMETHYST)) {
                        score += 3;
                    }
                    if (kelp.get() && (b == Blocks.KELP || b == Blocks.KELP_PLANT)) {
                        score += 1;
                    }
                    if (vines.get() && (b == Blocks.VINE || b == Blocks.CAVE_VINES || b == Blocks.CAVE_VINES_PLANT
                        || b == Blocks.TWISTING_VINES || b == Blocks.WEEPING_VINES)) {
                        score += 1;
                    }
                    if (bamboo.get() && (b == Blocks.BAMBOO || b == Blocks.BAMBOO_SAPLING)) {
                        score += 1;
                    }
                    if (beeNests.get() && (b == Blocks.BEE_NEST || b == Blocks.BEEHIVE)) {
                        score += 8;
                    }
                    if (rotatedDeepslate.get() && isSidewaysDeepslate(state)) {
                        score += 4;
                    }
                }
            }
        }

        int threshold = 30 - sensitivity.get() * 2;
        if (score >= threshold) {
            FlaggedChunk prev = flagged.get(key);
            if (prev == null || score > prev.score) {
                flagged.put(key, new FlaggedChunk(cp, score));
                if (chatNotify.get() && notified.add(key)) {
                    info("Sus chunk @ %d, %d (score %d)".formatted(cp.x * 16 + 8, cp.z * 16 + 8, score));
                }
            }
        }
    }

    private boolean isSidewaysDeepslate(BlockState state) {
        Block b = state.getBlock();
        if (b != Blocks.DEEPSLATE && b != Blocks.COBBLED_DEEPSLATE && b != Blocks.POLISHED_DEEPSLATE
            && b != Blocks.DEEPSLATE_BRICKS && b != Blocks.DEEPSLATE_TILES) {
            return false;
        }
        // Axis property – sideways when not Y
        if (state.contains(net.minecraft.state.property.Properties.AXIS)) {
            return state.get(net.minecraft.state.property.Properties.AXIS) != net.minecraft.util.math.Direction.Axis.Y;
        }
        return false;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;
        Color side = new Color(color.get());
        Color line = new Color(color.get());
        line.a = Math.min(255, line.a + 80);

        double y = markerY.get();
        double h = boxHeight.get();

        for (FlaggedChunk fc : flagged.values()) {
            ChunkPos cp = fc.pos;
            Box box = new Box(cp.getStartX(), y, cp.getStartZ(), cp.getStartX() + 16, y + h, cp.getStartZ() + 16);
            event.renderer.box(box, side, line, ShapeMode.Both, 0);

            if (tracers.get()) {
                event.renderer.line(
                    mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                    cp.getStartX() + 8, y + h / 2, cp.getStartZ() + 8,
                    line
                );
            }
        }
    }

    @Override
    public String getInfoString() {
        return Integer.toString(flagged.size());
    }

    private record FlaggedChunk(ChunkPos pos, int score) {}
}
