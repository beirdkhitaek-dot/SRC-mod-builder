package com.example.activityfinder.modules;

import com.example.activityfinder.ActivityFinder;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.*;

public class BaseFinderModule extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgAlerts = settings.createGroup("Alerts");

    public final Setting<Integer> simDistance = sgGeneral.add(new IntSetting.Builder()
        .name("simulation-distance")
        .description("Sim distance 1-7. Lower = server leaks more detailed updates; raises clue scores.")
        .defaultValue(4)
        .min(1)
        .sliderMax(7)
        .build()
    );

    public final Setting<Double> sensitivity = sgGeneral.add(new DoubleSetting.Builder()
        .name("sensitivity")
        .description("Clue score multiplier. 1.0 = normal. Lower = only strong evidence.")
        .defaultValue(1.0)
        .min(0.1)
        .sliderMax(3.0)
        .build()
    );

    public final Setting<Integer> maxY = sgGeneral.add(new IntSetting.Builder()
        .name("max-y")
        .description("Ignore updates above this Y (surface noise).")
        .defaultValue(55)
        .min(-64)
        .sliderMax(200)
        .build()
    );

    public final Setting<Boolean> chatAlert = sgAlerts.add(new BoolSetting.Builder()
        .name("chat-alert")
        .description("Send 'Activity @ x,y,z' in chat on new flagged chunk.")
        .defaultValue(true)
        .build()
    );

    public final Setting<Boolean> toastAlert = sgAlerts.add(new BoolSetting.Builder()
        .name("toast-alert")
        .description("Show a toast notification on new flagged chunk.")
        .defaultValue(true)
        .build()
    );

    /** Shared detection state, read by ChunkFinderModule */
    public final Map<Long, ChunkData> flagged = new HashMap<>();

    public static class ChunkData {
        public ChunkPos pos;
        public double score;          // 0..100
        public BlockPos hotspot;      // best dig-down point inside chunk
        public int updateClusters, airUpdates, reveals;
        public long lastUpdate;
    }

    private static class Cluster {
        BlockPos pos;
        int hits;
        long lastUpdate;

        Cluster(BlockPos p, long t) {
            pos = p;
            hits = 1;
            lastUpdate = t;
        }
    }

    private final List<Cluster> clusters = new ArrayList<>();

    private static final Set<Block> NATURAL = Set.of(
        Blocks.STONE, Blocks.DEEPSLATE, Blocks.COBBLESTONE, Blocks.TUFF,
        Blocks.DRIPSTONE_BLOCK, Blocks.GRANITE, Blocks.ANDESITE, Blocks.DIORITE,
        Blocks.DIRT, Blocks.GRAVEL, Blocks.SAND, Blocks.DEEPSLATE_BRICKS,
        Blocks.DEEPSLATE_TILES, Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE,
        Blocks.GOLD_ORE, Blocks.DIAMOND_ORE, Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE
    );

    public BaseFinderModule() {
        super(ActivityFinder.CATEGORY, "base-finder",
            "Detects activity leaking through anti-ESP and scores chunks by clues.");
    }

    @Override
    public void onActivate() {
        clusters.clear();
        flagged.clear();
    }

    @Override
    public void onDeactivate() {
        flagged.clear();
    }

    private void record(BlockPos pos, Block block, boolean air) {
        if (pos.getY() > maxY.get()) return;
        if (!air && NATURAL.contains(block)) return;

        long now = System.currentTimeMillis();
        int r = 6;
        for (Cluster c : clusters) {
            if (Math.abs(c.pos.getX() - pos.getX()) <= r
                && Math.abs(c.pos.getY() - pos.getY()) <= r
                && Math.abs(c.pos.getZ() - pos.getZ()) <= r) {
                c.hits++;
                c.lastUpdate = now;
                return;
            }
        }
        clusters.add(new Cluster(pos.toImmutable(), now));
    }

    @EventHandler
    private void onPacket(PacketEvent.Receive event) {
        if (event.packet instanceof ChunkDeltaUpdateS2CPacket packet) {
            packet.visitUpdates((pos, state) -> record(pos, state.getBlock(), state.isAir()));
        } else if (event.packet instanceof BlockUpdateS2CPacket packet) {
            record(packet.getPos(), packet.getState().getBlock(), packet.getState().isAir());
        }
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null) return;
        long now = System.currentTimeMillis();
        long expire = 300_000;
        clusters.removeIf(c -> now - c.lastUpdate > expire);

        // Recompute chunk scores from all clues
        Map<Long, ChunkData> rebuilt = new HashMap<>();
        double sens = sensitivity.get();
        int sim = simDistance.get();
        double simWeight = 1.0 + (7 - sim) * 0.15; // low sim distance -> updates are more meaningful

        for (Cluster c : clusters) {
            if (c.hits < 3) continue;
            long key = ChunkPos.toLong(c.pos.getX() >> 4, c.pos.getZ() >> 4);
            ChunkData d = rebuilt.computeIfAbsent(key, k -> {
                ChunkData nd = new ChunkData();
                nd.pos = new ChunkPos(ChunkPos.getPackedX(k), ChunkPos.getPackedZ(k));
                return nd;
            });
            d.updateClusters++;
            d.score += Math.min(c.hits, 30) * 0.6 * sens * simWeight;
            d.lastUpdate = now;
            if (d.hotspot == null || c.hits > hitsAt(d.hotspot)) {
                d.hotspot = c.pos;
            }
        }

        // Clamp scores and notify on newly flagged chunks
        for (ChunkData d : rebuilt.values()) {
            d.score = Math.min(d.score, 100);
            long key = ChunkPos.toLong(d.pos.x, d.pos.z);
            if (!flagged.containsKey(key)) {
                notifyNew(d);
            }
        }
        flagged.putAll(rebuilt);
    }

    private int hitsAt(BlockPos p) {
        for (Cluster c : clusters) {
            if (c.pos.equals(p)) return c.hits;
        }
        return 1;
    }

    private void notifyNew(ChunkData d) {
        if (d.hotspot == null) return;
        String msg = String.format("Activity @ %d, %d, %d (score %.0f)",
            d.hotspot.getX(), d.hotspot.getY(), d.hotspot.getZ(), d.score);
        if (chatAlert.get()) {
            ChatUtils.info(msg);
        }
        if (toastAlert.get()) {
            // Simple chat fallback if toast API differs across Meteor versions
            ChatUtils.infoPrefix("Base Finder", msg);
        }
    }
}
