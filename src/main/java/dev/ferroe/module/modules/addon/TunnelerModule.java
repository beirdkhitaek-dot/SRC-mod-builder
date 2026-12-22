package dev.ferroe.module.modules.addon;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.settings.SliderSetting;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Tunneler (from the Gooba addon): plans strip-mining routes in the Y -50..-44 band to load
 * underground chunks, scans for base evidence, and never repeats a route. It plans and shows
 * the route; you dig it (or let a digging module follow it).
 */
public class TunnelerModule extends Module {
    public final BooleanSetting chatLog = addSetting(new BooleanSetting("Chat Log", "Tell me when routes change or a base is found", true));
    public final SliderSetting layerMin = addSetting(new SliderSetting("Layer Min Y", "Bottom of the dig band", -50, -64, 0, 1));
    public final SliderSetting layerMax = addSetting(new SliderSetting("Layer Max Y", "Top of the dig band", -44, -64, 0, 1));
    public final SliderSetting spineY = addSetting(new SliderSetting("Tunnel Y", "Preferred tunnel floor inside the band", -47, -64, 0, 1));
    public final SliderSetting legLength = addSetting(new SliderSetting("Leg Length", "Blocks per straight route", 64, 16, 256, 8));
    public final SliderSetting legWidth = addSetting(new SliderSetting("Leg Width", "Tunnel width (1 or 3 work best)", 1, 1, 5, 1));
    public final SliderSetting maxLegs = addSetting(new SliderSetting("Max Legs", "Routes before the layer counts as searched", 12, 2, 32, 1));
    public final SliderSetting stepDeg = addSetting(new SliderSetting("Turn Step", "Degrees between new routes", 45, 15, 90, 15));
    public final BooleanSetting cardinals = addSetting(new BooleanSetting("Cardinals First", "Try N/E/S/W before diagonals", true));
    public final SliderSetting minScore = addSetting(new SliderSetting("Base Score", "Score a chunk needs to count as a base", 10, 3, 40, 1));
    public final SliderSetting detectRadius = addSetting(new SliderSetting("Scan Radius", "Chunks around you to scan", 4, 1, 8, 1));
    public final ColorSetting routeColor = addSetting(new ColorSetting("Route Color", "Active route", 0xFF32DCFF));
    public final ColorSetting doneColor = addSetting(new ColorSetting("Done Color", "Finished routes", 0xFF808080));
    public final ColorSetting findColor = addSetting(new ColorSetting("Find Color", "Base-like chunks", 0xFFFF3232));
    public final ColorSetting branchColor = addSetting(new ColorSetting("Branch Color", "Where new routes start", 0xFFFFC828));

    private enum Phase { SEEK_LAYER, PLAN_LEG, DIG_LEG, EVALUATE, BACKTRACK, FOUND, EXHAUSTED }

    private Phase phase = Phase.SEEK_LAYER;
    private BlockPos branchOrigin;
    private BlockPos legStart;
    private int legIndex;
    private int legsRun;
    private final List<BlockPos> activeLeg = new ArrayList<>();
    private final List<List<BlockPos>> completedLegs = new ArrayList<>();
    private final Set<Integer> usedBearings = new LinkedHashSet<>();
    private final Set<Long> findChunks = new LinkedHashSet<>();
    private final Map<Long, Long> lastScan = new HashMap<>();
    private String status = "off";

    public TunnelerModule() {
        super("Tunneler", "Plans non-repeating strip routes at the base-hunting layer and scans for bases", Category.ADDON);
    }

    @Override
    protected void onEnable() {
        phase = Phase.SEEK_LAYER;
        branchOrigin = null;
        legStart = null;
        legIndex = 0;
        legsRun = 0;
        activeLeg.clear();
        completedLegs.clear();
        usedBearings.clear();
        findChunks.clear();
        lastScan.clear();
        status = "dig down to the layer";
    }

    public String status() { return status; }
    public List<BlockPos> active() { return activeLeg; }
    public int index() { return legIndex; }
    public List<List<BlockPos>> done() { return completedLegs; }
    public Set<Long> finds() { return findChunks; }
    public BlockPos origin() { return branchOrigin; }

    private void say(String s) {
        Minecraft mc = Minecraft.getInstance();
        if (chatLog.get() && mc.player != null) {
            mc.player.displayClientMessage(Component.literal("[Tunneler] " + s), false);
        }
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        scan(mc);
        switch (phase) {
            case SEEK_LAYER -> {
                int y = mc.player.getBlockY();
                if (y >= lo() && y <= hi()) {
                    branchOrigin = mc.player.blockPosition().atY(clampSpine());
                    legStart = branchOrigin;
                    phase = Phase.PLAN_LEG;
                    say("In the layer - planning the first route.");
                } else {
                    status = "dig down to Y " + lo() + ".." + hi() + " (now " + y + ")";
                }
            }
            case PLAN_LEG -> planLeg();
            case DIG_LEG -> {
                while (legIndex < activeLeg.size()
                        && mc.player.blockPosition().distSqr(activeLeg.get(legIndex)) <= 9.0) {
                    legIndex++;
                }
                if (legIndex >= activeLeg.size()) {
                    phase = Phase.EVALUATE;
                } else {
                    status = "leg " + legIndex + "/" + activeLeg.size();
                }
            }
            case EVALUATE -> {
                completedLegs.add(new ArrayList<>(activeLeg));
                if (!findChunks.isEmpty()) {
                    phase = Phase.FOUND;
                    status = "BASE FOUND (" + findChunks.size() + " chunks)";
                    say("Base evidence in " + findChunks.size() + " chunk(s).");
                } else {
                    phase = Phase.BACKTRACK;
                    say("Route #" + legsRun + " was empty - go back to the branch.");
                }
            }
            case BACKTRACK -> {
                if (mc.player.blockPosition().distSqr(branchOrigin) <= 64.0) {
                    legStart = branchOrigin;
                    activeLeg.clear();
                    legIndex = 0;
                    phase = Phase.PLAN_LEG;
                } else {
                    status = "return to branch " + branchOrigin.toShortString();
                }
            }
            default -> { }
        }
    }

    @Override
    public String toString() {
        return status;
    }

    private int lo() { return (int) Math.min(layerMin.get(), layerMax.get()); }
    private int hi() { return (int) Math.max(layerMin.get(), layerMax.get()); }
    private int clampSpine() { return Mth.clamp(spineY.getInt(), lo(), hi()); }

    private void planLeg() {
        if (legsRun >= maxLegs.getInt()) {
            phase = Phase.EXHAUSTED;
            status = "layer searched - no base found";
            say("All routes used, no base found.");
            return;
        }
        List<BlockPos> cand = new ArrayList<>();
        int bearing;
        while (true) {
            bearing = nextBearing();
            if (bearing < 0) break;
            usedBearings.add(bearing);
            cand.clear();
            buildLeg(legStart, bearing, legLength.getInt(), cand);
            if (!overlapsDone(cand)) break;
            bearing = -1;
        }
        if (bearing < 0) {
            phase = Phase.EXHAUSTED;
            status = "no new routes left";
            say("No new route left that does not repeat an old one.");
            return;
        }
        activeLeg.clear();
        activeLeg.addAll(cand);
        legIndex = 0;
        legsRun++;
        phase = Phase.DIG_LEG;
        status = "dig route #" + legsRun + " (" + bearing + " deg)";
        say("Route #" + legsRun + " at " + bearing + " degrees, " + activeLeg.size() + " blocks.");
    }

    private int nextBearing() {
        int step = stepDeg.getInt();
        List<Integer> order = new ArrayList<>();
        if (cardinals.get()) {
            for (int b : new int[] {0, 90, 180, 270}) order.add(b);
            for (int b = 0; b < 360; b += step) if (b % 90 != 0) order.add(b);
        } else {
            for (int b = 0; b < 360; b += step) order.add(b);
        }
        order.sort(Comparator.comparingDouble(this::penalty));
        for (int b : order) {
            int q = (((b % 360) + 360) % 360 / step) * step;
            if (!usedBearings.contains(q)) return q;
        }
        return -1;
    }

    private double penalty(int bearing) {
        double ax = 0, az = 0;
        int n = 0;
        for (List<BlockPos> leg : completedLegs) {
            if (leg.size() < 2) continue;
            BlockPos a = leg.get(0), b = leg.get(leg.size() - 1);
            ax += b.getX() - a.getX();
            az += b.getZ() - a.getZ();
            n++;
        }
        if (n == 0) return 0;
        double ang = Math.toDegrees(Math.atan2(-ax / n, az / n));
        return -Math.abs(Mth.wrapDegrees(bearing - (float) ang));
    }

    private void buildLeg(BlockPos start, int bearing, int length, List<BlockPos> out) {
        int y = clampSpine();
        double rad = Math.toRadians(bearing);
        double dx = -Math.sin(rad), dz = Math.cos(rad);
        int half = Math.max(0, (legWidth.getInt() - 1) / 2);
        Set<Long> seen = new HashSet<>();
        for (int i = 1; i <= length; i++) {
            int x = start.getX() + (int) Math.round(dx * i);
            int z = start.getZ() + (int) Math.round(dz * i);
            for (int w = -half; w <= half; w++) {
                BlockPos p = new BlockPos(x + (int) Math.round(-dz * w), y, z + (int) Math.round(dx * w));
                if (seen.add(p.asLong())) out.add(p);
            }
        }
    }

    private boolean overlapsDone(List<BlockPos> leg) {
        if (completedLegs.isEmpty() && activeLeg.isEmpty()) return false;
        Set<Long> old = new HashSet<>();
        for (List<BlockPos> l : completedLegs) for (BlockPos p : l) old.add(p.asLong());
        for (BlockPos p : activeLeg) old.add(p.asLong());
        int same = 0;
        for (BlockPos p : leg) if (old.contains(p.asLong())) same++;
        return same > leg.size() * 0.25;
    }

    /** Scans at most a couple of nearby chunks per tick so it never stutters. */
    private void scan(Minecraft mc) {
        int r = detectRadius.getInt();
        int pcx = mc.player.blockPosition().getX() >> 4;
        int pcz = mc.player.blockPosition().getZ() >> 4;
        long now = System.currentTimeMillis();
        long deadline = System.nanoTime() + 3_000_000L;
        List<int[]> ring = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) ring.add(new int[] {dx, dz});
        ring.sort(Comparator.comparingInt(a -> a[0] * a[0] + a[1] * a[1]));
        for (int[] d : ring) {
            if (System.nanoTime() > deadline) return;
            ChunkPos cp = new ChunkPos(pcx + d[0], pcz + d[1]);
            Long last = lastScan.get(cp.toLong());
            if (last != null && now - last < 3000) continue;
            LevelChunk chunk = mc.level.getChunkSource().getChunkNow(cp.x, cp.z);
            if (chunk == null) continue;
            lastScan.put(cp.toLong(), now);
            if (score(cp, chunk) >= minScore.getInt() && findChunks.add(cp.toLong())) {
                say("Base-like chunk at " + (cp.getMinBlockX() + 8) + " " + (cp.getMinBlockZ() + 8));
            }
        }
    }

    private int score(ChunkPos cp, LevelChunk chunk) {
        int s = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int minY = Math.max(chunk.getMinY(), -64);
        int maxY = Math.min(chunk.getMaxY(), 48);
        for (int x = 0; x < 16; x += 2) for (int z = 0; z < 16; z += 2) for (int y = minY; y < maxY; y += 2) {
            m.set(cp.getMinBlockX() + x, y, cp.getMinBlockZ() + z);
            Block b = chunk.getBlockState(m).getBlock();
            if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL) s += 5;
            else if (b == Blocks.ENDER_CHEST) s += 8;
            else if (b == Blocks.HOPPER) s += 4;
            else if (b == Blocks.BEACON) s += 15;
            else if (b == Blocks.CRAFTING_TABLE || b == Blocks.FURNACE || b == Blocks.BLAST_FURNACE) s += 3;
            else if (b == Blocks.ENCHANTING_TABLE) s += 6;
            else if (b == Blocks.ANVIL || b == Blocks.CHIPPED_ANVIL || b == Blocks.DAMAGED_ANVIL) s += 4;
            else if (b == Blocks.BREWING_STAND) s += 5;
            else if (b == Blocks.RESPAWN_ANCHOR) s += 8;
            else if (b == Blocks.LODESTONE) s += 7;
            else if (b == Blocks.OBSIDIAN) s += 1;
            else if (b.getDescriptionId().contains("shulker_box")) s += 10;
        }
        return s;
    }
}
