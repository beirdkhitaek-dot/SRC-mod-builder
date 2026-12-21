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
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;

/**
 * Tunneler — planned strip / branch mining at the hidden-layer band (Y -50 .. -44)
 * to load underground chunks and hunt bases.
 *
 * Behaviour:
 *  1. Descend / lock working Y in [-50, -44] (default spine Y = -47).
 *  2. Build a primary ROUTE (strip along heading) that maximises new chunk touches.
 *  3. While digging the route, continuously scan loaded chunks for base evidence.
 *  4. If a route leg finishes with 0 finds → BACKTRACK to branch origin,
 *     rotate heading, spawn a NEW route leg (never repeats exhausted bearings).
 *  5. Continues until a base is found or the search budget is exhausted.
 *  6. HUD / info string shows layer progress % per route and overall coverage.
 */
public class Tunneler extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgLayer = settings.createGroup("Layer");
    private final SettingGroup sgRoute = settings.createGroup("Route");
    private final SettingGroup sgDetect = settings.createGroup("Detection");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Boolean> autoPlan = sgGeneral.add(new BoolSetting.Builder()
        .name("auto-plan")
        .description("Automatically plan and advance routes when you are in the layer band.")
        .defaultValue(true).build());

    private final Setting<Boolean> chatLog = sgGeneral.add(new BoolSetting.Builder()
        .name("chat-log")
        .description("Log route state changes and finds.")
        .defaultValue(true).build());

    // Layer band Y -50 .. -44
    private final Setting<Integer> layerMinY = sgLayer.add(new IntSetting.Builder()
        .name("layer-min-y").description("Bottom of target dig band.")
        .defaultValue(-50).min(-64).max(0).sliderRange(-64, 0).build());

    private final Setting<Integer> layerMaxY = sgLayer.add(new IntSetting.Builder()
        .name("layer-max-y").description("Top of target dig band.")
        .defaultValue(-44).min(-64).max(0).sliderRange(-64, 0).build());

    private final Setting<Integer> spineY = sgLayer.add(new IntSetting.Builder()
        .name("spine-y").description("Preferred tunnel floor Y inside the band.")
        .defaultValue(-47).min(-64).max(0).sliderRange(-64, 0).build());

    private final Setting<Integer> legLength = sgRoute.add(new IntSetting.Builder()
        .name("leg-length")
        .description("Blocks to dig on each straight leg before evaluate / branch.")
        .defaultValue(64).min(16).max(256).sliderRange(16, 256).build());

    private final Setting<Integer> legWidth = sgRoute.add(new IntSetting.Builder()
        .name("leg-width")
        .description("Tunnel width (odd numbers work best: 1 or 3).")
        .defaultValue(1).min(1).max(5).sliderRange(1, 5).build());

    private final Setting<Integer> maxLegs = sgRoute.add(new IntSetting.Builder()
        .name("max-legs")
        .description("Maximum route legs before declaring layer exhausted.")
        .defaultValue(12).min(2).max(32).sliderRange(2, 32).build());

    private final Setting<Integer> branchStepDeg = sgRoute.add(new IntSetting.Builder()
        .name("branch-step-deg")
        .description("Degrees to rotate when starting a new leg after a dry route.")
        .defaultValue(45).min(15).max(90).sliderRange(15, 90).build());

    private final Setting<Boolean> preferCardinals = sgRoute.add(new BoolSetting.Builder()
        .name("prefer-cardinals")
        .description("Prefer N/E/S/W first (best chunk-row loading), then diagonals.")
        .defaultValue(true).build());

    private final Setting<Integer> minBaseScore = sgDetect.add(new IntSetting.Builder()
        .name("min-base-score")
        .description("Score needed in a chunk to count as a base find.")
        .defaultValue(10).min(3).max(40).sliderRange(3, 40).build());

    private final Setting<Integer> detectRadiusChunks = sgDetect.add(new IntSetting.Builder()
        .name("detect-radius")
        .description("Chunk radius to scan for bases while tunnelling.")
        .defaultValue(4).min(1).max(8).sliderRange(1, 8).build());

    private final Setting<SettingColor> routeColor = sgRender.add(new ColorSetting.Builder()
        .name("route-color").defaultValue(new SettingColor(50, 220, 255, 180)).build());

    private final Setting<SettingColor> doneColor = sgRender.add(new ColorSetting.Builder()
        .name("done-color").defaultValue(new SettingColor(80, 80, 80, 100)).build());

    private final Setting<SettingColor> findColor = sgRender.add(new ColorSetting.Builder()
        .name("find-color").defaultValue(new SettingColor(255, 50, 50, 160)).build());

    private final Setting<SettingColor> branchColor = sgRender.add(new ColorSetting.Builder()
        .name("branch-color").defaultValue(new SettingColor(255, 200, 40, 200)).build());

    private final Setting<Boolean> showPercentHud = sgRender.add(new BoolSetting.Builder()
        .name("show-percent")
        .description("Include route/layer % in module info string.")
        .defaultValue(true).build());

    // ---- runtime state machine ----
    private enum Phase {
        IDLE,
        SEEK_LAYER,   // player not yet in Y band
        PLAN_LEG,     // compute next waypoints
        DIG_LEG,      // following active leg
        EVALUATE,     // leg finished — check finds
        BACKTRACK,    // return toward branch origin
        FOUND,        // base found — hold route
        EXHAUSTED     // all bearings used
    }

    private Phase phase = Phase.IDLE;
    private BlockPos branchOrigin = null;       // where current search tree started in-layer
    private BlockPos legStart = null;
    private Direction legDir = Direction.NORTH;
    private int legIndex = 0;                   // waypoint progress along active leg
    private final List<BlockPos> activeLeg = new ArrayList<>();
    private final List<List<BlockPos>> completedLegs = new ArrayList<>();
    private final Set<Integer> usedBearings = new LinkedHashSet<>(); // degrees 0..359 quantised
    private final Map<Long, Integer> chunkScores = new HashMap<>();
    private final Set<Long> findChunks = new LinkedHashSet<>();
    private int legsRun = 0;
    private int totalPlannedBlocks = 0;
    private int totalVisitedBlocks = 0;
    private double layerCoveragePct = 0;
    private double routePct = 0;
    private String status = "idle";

    public Tunneler() {
        super(GoobaDAddon.CATEGORY, "tunneler",
            "Plans tunnel routes at Y -50..-44 to load hidden layers; branches on dry legs until bases are found.");
    }

    @Override
    public void onActivate() {
        resetAll();
        phase = Phase.SEEK_LAYER;
        status = "seek layer";
        if (chatLog.get()) info("Tunneler armed — enter Y %d..%d to begin.".formatted(layerMinY.get(), layerMaxY.get()));
    }

    @Override
    public void onDeactivate() {
        resetAll();
        phase = Phase.IDLE;
        status = "off";
    }

    private void resetAll() {
        branchOrigin = null;
        legStart = null;
        legDir = Direction.NORTH;
        legIndex = 0;
        activeLeg.clear();
        completedLegs.clear();
        usedBearings.clear();
        chunkScores.clear();
        lastBaseScan.clear();
        findChunks.clear();
        legsRun = 0;
        totalPlannedBlocks = 0;
        totalVisitedBlocks = 0;
        layerCoveragePct = 0;
        routePct = 0;
    }

    // -------------------------------------------------------------------------
    // Tick
    // -------------------------------------------------------------------------
    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null) return;
        if (!autoPlan.get()) return;

        scanForBases();

        switch (phase) {
            case SEEK_LAYER -> tickSeekLayer();
            case PLAN_LEG -> tickPlanLeg();
            case DIG_LEG -> tickDigLeg();
            case EVALUATE -> tickEvaluate();
            case BACKTRACK -> tickBacktrack();
            case FOUND, EXHAUSTED, IDLE -> { /* hold */ }
        }

        updatePercents();
    }

    private void tickSeekLayer() {
        int y = mc.player.getBlockY();
        if (y >= layerMinY.get() && y <= layerMaxY.get()) {
            branchOrigin = mc.player.getBlockPos().withY(clampSpine(y));
            legStart = branchOrigin;
            phase = Phase.PLAN_LEG;
            status = "plan leg #1";
            if (chatLog.get()) info("In layer at %s — planning first route.".formatted(fmt(branchOrigin)));
        } else {
            status = "dig down to Y %d..%d (now %d)".formatted(layerMinY.get(), layerMaxY.get(), y);
        }
    }

    private void tickPlanLeg() {
        if (branchOrigin == null) {
            phase = Phase.SEEK_LAYER;
            return;
        }
        if (legsRun >= maxLegs.get()) {
            phase = Phase.EXHAUSTED;
            status = "layer exhausted";
            if (chatLog.get()) warning("All route legs used with no base — layer search exhausted.");
            return;
        }

        BlockPos start = (legStart != null) ? legStart : branchOrigin;
        int bearing = -1;
        List<BlockPos> candidate = new ArrayList<>();
        while (true) {
            bearing = pickNextBearing();
            if (bearing < 0) break;
            usedBearings.add(bearing); // a bearing is never tried twice
            candidate.clear();
            buildBearingLeg(start, bearing, legLength.get(), candidate);
            if (!overlapsDone(candidate)) break; // new ground
            if (chatLog.get()) info("Bearing %d° repeats an old route - skipped.".formatted(bearing));
            bearing = -1;
        }
        if (bearing < 0) {
            phase = Phase.EXHAUSTED;
            status = "no new routes left";
            if (chatLog.get()) warning("No new route left that does not repeat an old one.");
            return;
        }

        legDir = directionFromBearing(bearing);
        activeLeg.clear();
        activeLeg.addAll(candidate);
        legIndex = 0;
        legsRun++;
        totalPlannedBlocks += activeLeg.size();
        phase = Phase.DIG_LEG;
        status = "dig leg #%d (%d°)".formatted(legsRun, bearing);
        if (chatLog.get()) info("Route leg #%d at %d° for %d blocks.".formatted(legsRun, bearing, activeLeg.size()));
    }

    private void tickDigLeg() {
        if (activeLeg.isEmpty()) {
            phase = Phase.EVALUATE;
            return;
        }

        // Advance index based on player proximity to next waypoints (manual dig assist)
        while (legIndex < activeLeg.size()) {
            BlockPos wp = activeLeg.get(legIndex);
            double dist = mc.player.getBlockPos().getSquaredDistance(wp);
            if (dist <= 9.0) { // within 3 blocks
                legIndex++;
                totalVisitedBlocks++;
            } else break;
        }

        if (legIndex >= activeLeg.size()) {
            phase = Phase.EVALUATE;
            status = "evaluate leg #" + legsRun;
        } else {
            BlockPos next = activeLeg.get(legIndex);
            status = "leg %d/%d → %s".formatted(legIndex, activeLeg.size(), fmt(next));
        }
    }

    private void tickEvaluate() {
        // Snapshot finds discovered during this leg window
        int finds = findChunks.size();
        completedLegs.add(new ArrayList<>(activeLeg));

        if (finds > 0) {
            phase = Phase.FOUND;
            status = "BASE FOUND (%d chunks)".formatted(finds);
            if (chatLog.get()) info("Base evidence in %d chunk(s) — holding route.".formatted(finds));
            return;
        }

        // Dry leg → backtrack then new route from origin / last junction
        if (chatLog.get()) info("Leg #%d dry — backtracking to branch and planning new route.".formatted(legsRun));
        phase = Phase.BACKTRACK;
        status = "backtrack";
    }

    private void tickBacktrack() {
        // Soft backtrack: set next leg start to branch origin (player should return)
        // If player is already near origin, plan immediately
        if (branchOrigin == null) {
            phase = Phase.SEEK_LAYER;
            return;
        }
        double d = mc.player.getBlockPos().getSquaredDistance(branchOrigin);
        if (d <= 64.0) { // within 8 blocks of origin
            legStart = branchOrigin;
            activeLeg.clear();
            legIndex = 0;
            phase = Phase.PLAN_LEG;
            status = "plan next leg";
        } else {
            status = "return to branch %s".formatted(fmt(branchOrigin));
        }
    }

    // -------------------------------------------------------------------------
    // Route geometry
    // -------------------------------------------------------------------------

    /** Build a straight 1–N wide tunnel spine along dir for `length` blocks. */
    private void buildStraightLeg(BlockPos start, Direction dir, int length, List<BlockPos> out) {
        int y = clampSpine(start.getY());
        int half = Math.max(0, (legWidth.get() - 1) / 2);
        Direction left = dir.rotateYCounterclockwise();

        for (int i = 1; i <= length; i++) {
            BlockPos spine = start.offset(dir, i).withY(y);
            out.add(spine);
            for (int w = 1; w <= half; w++) {
                out.add(spine.offset(left, w));
                out.add(spine.offset(left, -w));
            }
        }
    }

    /**
     * Bearing picker: cardinals first (chunk-aligned loading is best),
     * then diagonals, skipping already used quantised angles.
     */
    private int pickNextBearing() {
        List<Integer> order = new ArrayList<>();
        int step = branchStepDeg.get();
        if (preferCardinals.get()) {
            for (int b : new int[]{0, 90, 180, 270}) order.add(b);
            for (int b = 0; b < 360; b += step) {
                if (b % 90 != 0) order.add(b);
            }
        } else {
            for (int b = 0; b < 360; b += step) order.add(b);
        }
        // Prefer bearings farthest from the average direction of completed legs
        order.sort(Comparator.comparingDouble(this::bearingPenalty));

        for (int b : order) {
            int q = quantise(b, step);
            if (!usedBearings.contains(q)) return q;
        }
        return -1;
    }

    /** Lower penalty = better. Prefers large angular separation from completed legs. */
    private double bearingPenalty(int bearing) {
        if (completedLegs.isEmpty()) return 0;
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
        double diff = Math.abs(MathHelper.wrapDegrees(bearing - ang));
        return -diff; // more separation → lower penalty
    }

    private int quantise(int deg, int step) {
        int d = ((deg % 360) + 360) % 360;
        return (d / step) * step;
    }

    /** Straight tunnel along any bearing (diagonals too), each block listed once. */
    private void buildBearingLeg(BlockPos start, int bearing, int length, List<BlockPos> out) {
        int y = clampSpine(start.getY());
        double rad = Math.toRadians(bearing);
        double dx = -Math.sin(rad), dz = Math.cos(rad);
        int half = Math.max(0, (legWidth.get() - 1) / 2);
        Set<Long> seen = new HashSet<>();
        for (int i = 1; i <= length; i++) {
            int x = start.getX() + (int) Math.round(dx * i);
            int z = start.getZ() + (int) Math.round(dz * i);
            for (int w = -half; w <= half; w++) {
                // sideways offset is perpendicular to the bearing
                int sx = x + (int) Math.round(-dz * w);
                int sz = z + (int) Math.round(dx * w);
                BlockPos p = new BlockPos(sx, y, sz);
                if (seen.add(p.asLong())) out.add(p);
            }
        }
    }

    /** True when a planned leg mostly runs over blocks of routes already planned or finished. */
    private boolean overlapsDone(List<BlockPos> leg) {
        if (completedLegs.isEmpty() && activeLeg.isEmpty()) return false;
        Set<Long> old = new HashSet<>();
        for (List<BlockPos> l : completedLegs) for (BlockPos p : l) old.add(p.asLong());
        for (BlockPos p : activeLeg) old.add(p.asLong());
        int same = 0;
        for (BlockPos p : leg) if (old.contains(p.asLong())) same++;
        return same > leg.size() * 0.25;
    }

    private Direction directionFromBearing(int deg) {
        int d = ((deg % 360) + 360) % 360;
        if (d >= 315 || d < 45) return Direction.SOUTH;
        if (d < 135) return Direction.WEST;
        if (d < 225) return Direction.NORTH;
        return Direction.EAST;
    }

    private int clampSpine(int y) {
        int lo = Math.min(layerMinY.get(), layerMaxY.get());
        int hi = Math.max(layerMinY.get(), layerMaxY.get());
        int pref = spineY.get();
        if (pref < lo) pref = lo;
        if (pref > hi) pref = hi;
        if (y < lo || y > hi) return pref;
        // snap toward preferred spine while staying in band
        return MathHelper.clamp(pref, lo, hi);
    }

    // -------------------------------------------------------------------------
    // Base detection while routes run
    // -------------------------------------------------------------------------
    private final Map<Long, Long> lastBaseScan = new HashMap<>();

    private void scanForBases() {
        if (mc.world == null || mc.player == null) return;
        dev.gooba.addon.util.ScanBudget.run("tunneler", lastBaseScan, detectRadiusChunks.get(), 2000, (cp, chunk) -> {
            int score = scoreChunk(cp, chunk);
            long key = cp.toLong();
            if (score >= minBaseScore.get()) {
                chunkScores.put(key, score);
                if (findChunks.add(key) && chatLog.get()) {
                    info("Base-like chunk @ %d %d (score %d)".formatted(cp.getStartX() + 8, cp.getStartZ() + 8, score));
                }
            }
        });
    }

    private int scoreChunk(ChunkPos cp, WorldChunk chunk) {
        int s = 0;
        BlockPos.Mutable mut = new BlockPos.Mutable();
        int minY = Math.max(chunk.getBottomY(), -64);
        int maxY = Math.min(chunk.getBottomY() + chunk.countVerticalSections() * 16, 48);

        for (int x = 0; x < 16; x += 2) {
            for (int z = 0; z < 16; z += 2) {
                for (int y = minY; y < maxY; y += 2) {
                    mut.set(cp.getStartX() + x, y, cp.getStartZ() + z);
                    BlockState st = chunk.getBlockState(mut);
                    Block b = st.getBlock();
                    if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL) s += 5;
                    if (b == Blocks.ENDER_CHEST) s += 8;
                    if (b == Blocks.HOPPER) s += 4;
                    if (b == Blocks.SHULKER_BOX || isShulker(b)) s += 10;
                    if (b == Blocks.BEACON) s += 15;
                    if (b == Blocks.CRAFTING_TABLE || b == Blocks.FURNACE || b == Blocks.BLAST_FURNACE) s += 3;
                    if (b == Blocks.ENCHANTING_TABLE) s += 6;
                    if (b == Blocks.ANVIL || b == Blocks.CHIPPED_ANVIL || b == Blocks.DAMAGED_ANVIL) s += 4;
                    if (b == Blocks.BREWING_STAND) s += 5;
                    if (b == Blocks.RESPAWN_ANCHOR) s += 8;
                    if (b == Blocks.LODESTONE) s += 7;
                    if (b == Blocks.OBSIDIAN) s += 1;
                }
            }
        }
        return s;
    }

    private boolean isShulker(Block b) {
        String n = b.getTranslationKey();
        return n != null && n.contains("shulker_box");
    }

    // -------------------------------------------------------------------------
    // Percents
    // -------------------------------------------------------------------------
    private void updatePercents() {
        // Current route progress
        if (!activeLeg.isEmpty()) {
            routePct = 100.0 * legIndex / (double) activeLeg.size();
        } else if (phase == Phase.FOUND || phase == Phase.EVALUATE) {
            routePct = 100.0;
        } else {
            routePct = 0;
        }

        // Layer coverage: legs used / max + unique chunk footprint heuristic
        double legPct = 100.0 * legsRun / (double) Math.max(1, maxLegs.get());
        int uniqueChunks = estimateUniqueChunksTouched();
        // theoretical max: each leg length/16 chunks * maxLegs (rough)
        double theory = Math.max(1, (legLength.get() / 16.0) * maxLegs.get());
        double chunkPct = Math.min(100.0, 100.0 * uniqueChunks / theory);
        layerCoveragePct = 0.55 * legPct + 0.45 * chunkPct;
    }

    private int estimateUniqueChunksTouched() {
        Set<Long> set = new HashSet<>();
        for (List<BlockPos> leg : completedLegs) {
            for (BlockPos p : leg) set.add(ChunkPos.toLong(p.getX() >> 4, p.getZ() >> 4));
        }
        for (BlockPos p : activeLeg) set.add(ChunkPos.toLong(p.getX() >> 4, p.getZ() >> 4));
        return set.size();
    }

    // -------------------------------------------------------------------------
    // Render
    // -------------------------------------------------------------------------
    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;

        Color routeSide = new Color(routeColor.get());
        Color routeLine = new Color(routeColor.get());
        routeLine.a = Math.min(255, routeLine.a + 50);

        Color doneSide = new Color(doneColor.get());
        Color doneLine = new Color(doneColor.get());

        Color findSide = new Color(findColor.get());
        Color findLine = new Color(findColor.get());
        findLine.a = Math.min(255, findLine.a + 40);

        Color branchSide = new Color(branchColor.get());
        Color branchLine = new Color(branchColor.get());

        // Completed legs
        for (List<BlockPos> leg : completedLegs) {
            for (BlockPos p : leg) {
                event.renderer.box(p, doneSide, doneLine, ShapeMode.Lines, 0);
            }
        }

        // Active leg — fade by progress
        for (int i = 0; i < activeLeg.size(); i++) {
            BlockPos p = activeLeg.get(i);
            if (i < legIndex) {
                event.renderer.box(p, doneSide, doneLine, ShapeMode.Lines, 0);
            } else {
                event.renderer.box(p, routeSide, routeLine, ShapeMode.Both, 0);
            }
        }

        // Next waypoint marker
        if (legIndex < activeLeg.size()) {
            BlockPos next = activeLeg.get(legIndex);
            Box big = new Box(next).expand(0.15);
            event.renderer.box(big, routeSide, routeLine, ShapeMode.Both, 0);
            event.renderer.line(
                mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                next.getX() + 0.5, next.getY() + 0.5, next.getZ() + 0.5,
                routeLine
            );
        }

        // Branch origin
        if (branchOrigin != null) {
            Box b = new Box(branchOrigin).expand(0.2);
            event.renderer.box(b, branchSide, branchLine, ShapeMode.Both, 0);
        }

        // Base finds
        for (long key : findChunks) {
            int cx = (int) key; // ChunkPos packing: use ChunkPos
            ChunkPos cp = new ChunkPos(key);
            double y0 = spineY.get();
            Box box = new Box(cp.getStartX(), y0, cp.getStartZ(),
                cp.getStartX() + 16, y0 + 6, cp.getStartZ() + 16);
            event.renderer.box(box, findSide, findLine, ShapeMode.Both, 0);
        }
    }

    @Override
    public String getInfoString() {
        if (!showPercentHud.get()) return status;
        return "%s | route %.0f%% | layer %.0f%% | finds %d".formatted(
            status, routePct, layerCoveragePct, findChunks.size());
    }

    private static String fmt(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }
}
