package dev.ferroe.module.modules.donut;

import dev.ferroe.render.ChunkFinderRenderer;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.SliderSetting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

public class ChunkFinderModule extends Module {
    private static final int CHUNKS_PER_TICK_BASE = 2;
    private static final int CHUNKS_PER_TICK_MAX = 6;

    private static int scanRadius() {
        Minecraft mc = Minecraft.getInstance();
        int view = mc.options == null ? 8 : mc.options.getEffectiveRenderDistance();
        return Math.min(Math.max(2, view), 8);
    }

    public final SliderSetting opacity = addSetting(new SliderSetting(
            "Opacity", "Highlight strength", 220.0, 40.0, 255.0, 5.0));

    private static final int ACTIVITY_MIN_SCORE = 9;

    private static final int POWERED_REPEATERS = 3;
    private static final int ANY_REPEATERS = 3;
    private static final int DEEPSLATE = 50;
    private static final int DEEPSLATE_MAX_Y = 20;
    private static final int VINES = 150;
    private static final int VINE_MAX_Y = 60;
    private static final int DEEP_CHESTS = 10;
    private static final int DEEP_CHEST_MAX_Y = 0;
    private static final int ROTATED_DEEPSLATE = 3;
    private static final int ROTATED_MIN_Y = 0;
    private static final int ROTATED_MAX_Y = 16;
    private static final int TRIAL_CHAMBER_PALETTE = 50;
    private static final int LIGHT_PULSE_THRESHOLD = 5;
    private static final long LIGHT_CONFIRM_DELAY_MS = 1000L;
    private static final double LIGHT_MIN_PLAYER_Y = 30.0;
    private static final int LIGHT_SUPPRESS_RADIUS = 3;
    private static final Set<Block> TRIAL_CHAMBER_BLOCKS = Set.of(
            Blocks.TUFF_BRICKS,
            Blocks.CHISELED_TUFF_BRICKS,
            Blocks.POLISHED_TUFF,
            Blocks.WAXED_COPPER_BLOCK,
            Blocks.WAXED_CUT_COPPER,
            Blocks.WAXED_OXIDIZED_COPPER,
            Blocks.WAXED_OXIDIZED_CUT_COPPER,
            Blocks.OXIDIZED_COPPER,
            Blocks.OXIDIZED_CUT_COPPER,
            Blocks.WAXED_COPPER_BULB);

    private static final Predicate<BlockState> POWERED_REPEATER = state ->
            state.is(Blocks.REPEATER)
                    && state.hasProperty(BlockStateProperties.POWERED)
                    && state.getValue(BlockStateProperties.POWERED);
    private static final Predicate<BlockState> ANY_REPEATER = state -> state.is(Blocks.REPEATER);
    private static final Predicate<BlockState> COBBLED_DEEPSLATE = state -> state.is(Blocks.COBBLED_DEEPSLATE);
    private static final Predicate<BlockState> CAVE_VINE = state ->
            state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT);
    private static final Predicate<BlockState> TRIAL_PALETTE = state -> TRIAL_CHAMBER_BLOCKS.contains(state.getBlock());
    private static final Predicate<BlockState> ROTATED_DEEPSLATE_STATE = state ->
            state.is(Blocks.DEEPSLATE)
                    && state.hasProperty(BlockStateProperties.AXIS)
                    && state.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y;

    private static final long REPEATER_SCAN_INTERVAL_MS = 200L;
    private static final long COOLDOWN_MS = 15_000L;
    private static final int KEEP_RADIUS_CHUNKS = 320;

    private final Map<Long, Reason> finds = new ConcurrentHashMap<>();
    private final Set<Long> scanned = ConcurrentHashMap.newKeySet();
    private final Set<Long> queued = ConcurrentHashMap.newKeySet();
    private final ArrayDeque<Long> scanQueue = new ArrayDeque<>();
    private final Map<Long, Integer> lightPulses = new ConcurrentHashMap<>();
    private final Map<Long, Long> lightPending = new ConcurrentHashMap<>();
    private final Set<Long> lightSuppress = ConcurrentHashMap.newKeySet();
    private long lastWeakMarkAt;
    private long lastFastScanAt;
    private String worldKey = "";

    public ChunkFinderModule() {
        super("Chunk Finder", "Marks base candidates from redstone, mining, farms, light activity and hives", Category.DONUT);
    }

    public Map<Long, Reason> finds() {
        return this.finds;
    }

    @Override
    protected void onEnable() {
        softResetScanState();
        enqueueAroundPlayer();
    }

    @Override
    protected void onDisable() {
        softResetScanState();
        ChunkFinderRenderer.reset();
    }

    public void clear() {
        this.finds.clear();
        softResetScanState();
        this.lightPulses.clear();
        this.lightPending.clear();
        this.lightSuppress.clear();
        this.worldKey = "";
    }

    public void softReset() {
        softResetScanState();
        this.lightPulses.clear();
        this.lightPending.clear();
    }

    private void softResetScanState() {
        this.scanned.clear();
        this.queued.clear();
        this.scanQueue.clear();
        this.lastWeakMarkAt = 0L;
        this.lastFastScanAt = 0L;
    }

    public void onLightUpdate(int chunkX, int chunkZ) {
        if (!isEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getY() <= LIGHT_MIN_PLAYER_Y) {
            return;
        }
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (this.finds.containsKey(key) || this.lightSuppress.contains(key)) {
            return;
        }
        int n = this.lightPulses.merge(key, 1, Integer::sum);
        if (n >= LIGHT_PULSE_THRESHOLD) {
            this.lightPending.putIfAbsent(key, System.currentTimeMillis());
        }
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        String key = worldKeyOf(mc);
        if (!key.isEmpty() && !key.equals(this.worldKey)) {
            clear();
            this.worldKey = key;
        } else if (!key.isEmpty()) {
            this.worldKey = key;
        }
        long now = System.currentTimeMillis();
        cleanUpFarFinds(mc);
        confirmLightHits(mc, now);
        enqueueChunks(mc);

        Set<Long> busy = busyChunks(mc);
        int budget = chunksPerTick(mc);
        int attempts = 0;
        int attemptLimit = Math.max(budget * 8, 12);
        while (budget > 0 && attempts < attemptLimit) {
            ++attempts;
            Long next = this.scanQueue.pollFirst();
            if (next == null) {
                break;
            }
            if (this.finds.containsKey(next)) {
                this.queued.remove(next);
                this.scanned.add(next);
                continue;
            }
            int cx = ChunkPos.getX(next);
            int cz = ChunkPos.getZ(next);
            LevelChunk chunk = mc.level.getChunkSource().getChunk(cx, cz, false);
            if (chunk == null || chunk.isEmpty()) {
                this.scanQueue.offerLast(next);
                continue;
            }
            this.queued.remove(next);
            if (busy.contains(next)) {
                this.scanned.add(next);
                --budget;
                continue;
            }
            if (!this.scanned.add(next)) {
                continue;
            }
            --budget;
            scanChunk(mc, chunk, next);
        }

        if (now - this.lastFastScanAt >= REPEATER_SCAN_INTERVAL_MS) {
            this.lastFastScanAt = now;
            fastRepeaterScan(mc, busy);
        }
    }

    private void enqueueAroundPlayer() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        enqueueChunks(mc);
    }

    private void confirmLightHits(Minecraft mc, long now) {
        if (mc.player.getY() <= LIGHT_MIN_PLAYER_Y || this.lightPending.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<Long, Long>> it = this.lightPending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Long> e = it.next();
            if (now - e.getValue() < LIGHT_CONFIRM_DELAY_MS) {
                continue;
            }
            it.remove();
            long key = e.getKey();
            if (this.finds.containsKey(key) || this.lightSuppress.contains(key)) {
                continue;
            }
            mark(key, Reason.LIGHT_ACTIVITY, true);
            suppressLightAround(key);
        }
    }

    private void suppressLightAround(long key) {
        int cx = ChunkPos.getX(key);
        int cz = ChunkPos.getZ(key);
        for (int dx = -LIGHT_SUPPRESS_RADIUS; dx <= LIGHT_SUPPRESS_RADIUS; ++dx) {
            for (int dz = -LIGHT_SUPPRESS_RADIUS; dz <= LIGHT_SUPPRESS_RADIUS; ++dz) {
                long n = ChunkPos.asLong(cx + dx, cz + dz);
                this.lightSuppress.add(n);
                this.lightPulses.remove(n);
                this.lightPending.remove(n);
            }
        }
    }

    private static int chunksPerTick(Minecraft mc) {
        if (mc.player == null) {
            return CHUNKS_PER_TICK_BASE;
        }
        double vx = mc.player.getDeltaMovement().x;
        double vz = mc.player.getDeltaMovement().z;
        double speed = Math.sqrt(vx * vx + vz * vz);
        if (speed >= 1.4) {
            return CHUNKS_PER_TICK_MAX;
        }
        if (speed >= 0.85) {
            return 5;
        }
        if (speed >= 0.45) {
            return 4;
        }
        return CHUNKS_PER_TICK_BASE;
    }

    private void enqueueChunks(Minecraft mc) {
        int radius = scanRadius();
        ChunkPos center = mc.player.chunkPosition();
        for (int dx = -radius; dx <= radius; ++dx) {
            for (int dz = -radius; dz <= radius; ++dz) {
                long key = ChunkPos.asLong(center.x + dx, center.z + dz);
                if (this.scanned.contains(key) || this.finds.containsKey(key) || !this.queued.add(key)) {
                    continue;
                }
                this.scanQueue.addLast(key);
            }
        }
    }

    private void scanChunk(Minecraft mc, LevelChunk chunk, long key) {
        Reason strong = classifyStrong(chunk);
        if (strong != null) {
            mark(key, strong, true);
            return;
        }
        Reason weak = classifyWeak(chunk);
        if (weak != null) {
            mark(key, weak, false);
            return;
        }
        ActivityHit hit = classifyActivity(chunk, key);
        if (hit != null) {
            mark(key, hit.reason(), true);
        }
    }

    private void fastRepeaterScan(Minecraft mc, Set<Long> busy) {
        int radius = scanRadius();
        ChunkPos center = mc.player.chunkPosition();
        for (int dx = -radius; dx <= radius; ++dx) {
            for (int dz = -radius; dz <= radius; ++dz) {
                int cx = center.x + dx;
                int cz = center.z + dz;
                long key = ChunkPos.asLong(cx, cz);
                if (this.finds.containsKey(key) || busy.contains(key)) {
                    continue;
                }
                LevelChunk chunk = mc.level.getChunkSource().getChunk(cx, cz, false);
                if (chunk == null || chunk.isEmpty()) {
                    continue;
                }
                if (count(chunk, POWERED_REPEATER, Integer.MIN_VALUE, Integer.MAX_VALUE,
                        POWERED_REPEATERS) >= POWERED_REPEATERS) {
                    mark(key, Reason.REPEATER, true);
                }
            }
        }
    }

    private void cleanUpFarFinds(Minecraft mc) {
        ChunkPos center = mc.player.chunkPosition();
        int keep = KEEP_RADIUS_CHUNKS;
        this.finds.keySet().removeIf(key ->
                Math.abs(ChunkPos.getX(key) - center.x) > keep
                        || Math.abs(ChunkPos.getZ(key) - center.z) > keep);
        this.scanned.removeIf(key ->
                Math.abs(ChunkPos.getX(key) - center.x) > keep + 2
                        || Math.abs(ChunkPos.getZ(key) - center.z) > keep + 2);
        this.queued.removeIf(key ->
                Math.abs(ChunkPos.getX(key) - center.x) > keep + 2
                        || Math.abs(ChunkPos.getZ(key) - center.z) > keep + 2);
        this.scanQueue.removeIf(key ->
                Math.abs(ChunkPos.getX(key) - center.x) > keep + 2
                        || Math.abs(ChunkPos.getZ(key) - center.z) > keep + 2);
        this.lightPulses.keySet().removeIf(key ->
                Math.abs(ChunkPos.getX(key) - center.x) > keep + 2
                        || Math.abs(ChunkPos.getZ(key) - center.z) > keep + 2);
        this.lightPending.keySet().removeIf(key ->
                Math.abs(ChunkPos.getX(key) - center.x) > keep + 2
                        || Math.abs(ChunkPos.getZ(key) - center.z) > keep + 2);
        this.lightSuppress.removeIf(key ->
                Math.abs(ChunkPos.getX(key) - center.x) > keep + 2
                        || Math.abs(ChunkPos.getZ(key) - center.z) > keep + 2);
    }

    private static String worldKeyOf(Minecraft mc) {
        if (mc.level == null) {
            return "";
        }
        String dim = mc.level.dimension().identifier().toString();
        if (mc.getCurrentServer() != null && mc.getCurrentServer().ip != null) {
            return mc.getCurrentServer().ip + "|" + dim;
        }
        if (mc.hasSingleplayerServer()) {
            return "local|" + dim;
        }
        return "unknown|" + dim;
    }

    private record ActivityHit(Reason reason, boolean strong) {}

    private static Reason classifyStrong(LevelChunk chunk) {
        if (count(chunk, ROTATED_DEEPSLATE_STATE, ROTATED_MIN_Y, ROTATED_MAX_Y,
                ROTATED_DEEPSLATE) >= ROTATED_DEEPSLATE) {
            return Reason.PLACED_DEEPSLATE;
        }

        int chests = 0;
        boolean crafted = false;
        for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
            BlockEntity be = e.getValue();
            if (be instanceof ChestBlockEntity || be instanceof TrappedChestBlockEntity) {
                if (e.getKey().getY() < DEEP_CHEST_MAX_Y) {
                    ++chests;
                }
            } else if (be instanceof BeehiveBlockEntity hive && !hive.isEmpty()
                    && chunk.getBlockState(e.getKey()).is(Blocks.BEEHIVE)) {
                crafted = true;
            }
        }
        if (chests >= DEEP_CHESTS && !isTrialChamber(chunk)) {
            return Reason.STASH;
        }
        if (crafted) {
            return Reason.APIARY;
        }
        if (count(chunk, POWERED_REPEATER, Integer.MIN_VALUE, Integer.MAX_VALUE,
                POWERED_REPEATERS) >= POWERED_REPEATERS) {
            return Reason.REPEATER;
        }
        return null;
    }

    private static Reason classifyWeak(LevelChunk chunk) {
        if (count(chunk, COBBLED_DEEPSLATE, 0, DEEPSLATE_MAX_Y, DEEPSLATE) >= DEEPSLATE) {
            return Reason.MINING;
        }
        if (count(chunk, CAVE_VINE, Integer.MIN_VALUE, VINE_MAX_Y, VINES) >= VINES) {
            return Reason.VINE_FARM;
        }
        if (count(chunk, ANY_REPEATER, Integer.MIN_VALUE, Integer.MAX_VALUE, ANY_REPEATERS) >= ANY_REPEATERS) {
            return Reason.REPEATER;
        }
        return null;
    }

    private static ActivityHit classifyActivity(LevelChunk chunk, long chunkKey) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        ChunkPos pos = new ChunkPos(chunkKey);
        int originX = pos.getMinBlockX();
        int originZ = pos.getMinBlockZ();
        int minY = mc.level.getMinY();
        int maxY = mc.level.getMaxY();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        int cobbleLines = 0;
        int deepslate = 0;
        int obsidian = 0;
        int pistons = 0;
        int dripstone = 0;
        int airPocket = 0;
        int stairs = 0;
        int diamond = 0;
        int debris = 0;
        int hiddenOre = 0;
        int needles = 0;
        int[][] oreColumns = new int[16][16];

        for (int x = 0; x < 16; ++x) {
            for (int z = 0; z < 16; ++z) {
                int worldX = originX + x;
                int worldZ = originZ + z;
                int airRun = 0;
                int longestAir = 0;
                for (int y = minY; y <= maxY; ++y) {
                    cursor.set(worldX, y, worldZ);
                    Block block = chunk.getBlockState(cursor).getBlock();
                    if (block == Blocks.AIR || block == Blocks.CAVE_AIR) {
                        if (++airRun > longestAir) {
                            longestAir = airRun;
                        }
                    } else {
                        if (longestAir >= 12 && y < 20) {
                            airPocket += longestAir / 4;
                        }
                        airRun = 0;
                        longestAir = 0;
                    }
                    if (y < 0 && (block == Blocks.COBBLESTONE || block == Blocks.COBBLED_DEEPSLATE
                            || block == Blocks.MOSSY_COBBLESTONE)
                            && chunk.getBlockState(cursor.relative(Direction.EAST)).getBlock() == block) {
                        ++cobbleLines;
                    }
                    if (y < 0 && (block == Blocks.POLISHED_DEEPSLATE || block == Blocks.DEEPSLATE_BRICKS
                            || block == Blocks.DEEPSLATE_TILES || block == Blocks.CHISELED_DEEPSLATE)) {
                        ++deepslate;
                    }
                    if (y < 20 && block == Blocks.OBSIDIAN) {
                        ++obsidian;
                    }
                    if (y < 20 && isPiston(block)) {
                        ++pistons;
                    }
                    if (y < 0 && (block == Blocks.POINTED_DRIPSTONE || block == Blocks.DRIPSTONE_BLOCK)) {
                        ++dripstone;
                    }
                    if (y < 0 && isStairBlock(block)) {
                        ++stairs;
                    }
                    if (!isOre(block)) {
                        oreColumns[x][z] = 0;
                        continue;
                    }
                    ++oreColumns[x][z];
                    if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) {
                        ++diamond;
                    }
                    if (block == Blocks.ANCIENT_DEBRIS) {
                        ++debris;
                    }
                    if (isHiddenOre(mc, cursor)) {
                        hiddenOre += 2;
                    }
                }
            }
        }

        for (int x = 0; x < 16; ++x) {
            for (int z = 0; z < 16; ++z) {
                int airRun = 0;
                for (int y = minY; y < 0; ++y) {
                    cursor.set(originX + x, y, originZ + z);
                    Block block = chunk.getBlockState(cursor).getBlock();
                    if (block == Blocks.AIR || block == Blocks.CAVE_AIR) {
                        ++airRun;
                    } else {
                        airRun = 0;
                    }
                }
                if (airRun >= 10) {
                    ++needles;
                }
            }
        }

        int vertVeins = 0;
        for (int x = 0; x < 16; ++x) {
            for (int z = 0; z < 16; ++z) {
                if (oreColumns[x][z] >= 4) {
                    ++vertVeins;
                }
            }
        }

        int mobCluster = 0;
        int droppedItems = 0;
        int polarBears = 0;
        int mobs = 0;
        AABB entityBox = new AABB(originX, minY, originZ, originX + 16, maxY, originZ + 16);
        for (Entity entity : mc.level.getEntities((Entity) null, entityBox, e -> true)) {
            if (entity == mc.player) {
                continue;
            }
            if (entity instanceof ItemEntity && entity.getY() < 0.0) {
                ++droppedItems;
            }
            if (entity instanceof PolarBear) {
                polarBears += 3;
            }
            if (entity instanceof Player) {
                continue;
            }
            ++mobs;
        }
        if (mobs > 20) {
            mobCluster = mobs / 5;
        }

        int storage = 0;
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            if (blockEntity instanceof ChestBlockEntity || blockEntity instanceof HopperBlockEntity) {
                ++storage;
            }
        }

        int score = 0;
        if (cobbleLines >= 3) {
            score += Math.min(cobbleLines, 6);
        }
        if (deepslate >= 4) {
            score += Math.min(deepslate / 2, 5);
        }
        if (obsidian >= 3) {
            score += Math.min(obsidian, 6);
        }
        if (diamond + debris >= 1 && storage >= 1) {
            score += 4;
        }
        if (vertVeins >= 2) {
            score += vertVeins;
        }
        if (needles >= 2) {
            score += needles * 2;
        }
        if (hiddenOre >= 2) {
            score += hiddenOre;
        }
        if (pistons >= 3) {
            score += Math.min(pistons, 8);
        }
        if (dripstone >= 6) {
            score += dripstone / 3;
        }
        if (mobCluster >= 2) {
            score += mobCluster;
        }
        if (droppedItems >= 2) {
            score += droppedItems * 2;
        }
        if (airPocket >= 5) {
            score += airPocket / 3;
        }
        if (stairs >= 5) {
            score += stairs / 3;
        }
        if (polarBears > 0) {
            score += polarBears;
        }
        if (storage >= 3) {
            score += storage;
        }

        if (score < ACTIVITY_MIN_SCORE) {
            return null;
        }
        if (needles >= 2) {
            return new ActivityHit(Reason.NEEDLE, true);
        }
        if (hiddenOre >= 2) {
            return new ActivityHit(Reason.HIDDEN_ORE, true);
        }
        if (pistons >= 3) {
            return new ActivityHit(Reason.PISTON, true);
        }
        return null;
    }

    private static boolean isPiston(Block block) {
        return block == Blocks.PISTON || block == Blocks.STICKY_PISTON
                || block == Blocks.PISTON_HEAD || block == Blocks.MOVING_PISTON;
    }

    private static boolean isOre(Block block) {
        return block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE
                || block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE
                || block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE
                || block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE
                || block == Blocks.LAPIS_ORE || block == Blocks.DEEPSLATE_LAPIS_ORE
                || block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE
                || block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE
                || block == Blocks.COPPER_ORE || block == Blocks.DEEPSLATE_COPPER_ORE
                || block == Blocks.ANCIENT_DEBRIS;
    }

    private static boolean isStairBlock(Block block) {
        return block == Blocks.STONE_STAIRS || block == Blocks.COBBLESTONE_STAIRS
                || block == Blocks.DEEPSLATE_BRICK_STAIRS || block == Blocks.POLISHED_DEEPSLATE_STAIRS
                || block == Blocks.OAK_STAIRS || block == Blocks.SPRUCE_STAIRS
                || block == Blocks.DARK_OAK_STAIRS || block == Blocks.COBBLED_DEEPSLATE_STAIRS;
    }

    private static boolean isHiddenOre(Minecraft mc, BlockPos.MutableBlockPos pos) {
        int enclosed = 0;
        for (Direction direction : Direction.values()) {
            Block neighbour = mc.level.getBlockState(pos.relative(direction)).getBlock();
            if (neighbour != Blocks.COBBLESTONE && neighbour != Blocks.COBBLED_DEEPSLATE
                    && neighbour != Blocks.STONE && neighbour != Blocks.DEEPSLATE
                    && neighbour != Blocks.OBSIDIAN && neighbour != Blocks.NETHERRACK) {
                continue;
            }
            ++enclosed;
        }
        return enclosed >= 5;
    }

    private static boolean isTrialChamber(LevelChunk chunk) {
        return count(chunk, TRIAL_PALETTE, Integer.MIN_VALUE, DEEP_CHEST_MAX_Y, TRIAL_CHAMBER_PALETTE)
                >= TRIAL_CHAMBER_PALETTE;
    }

    private static int count(LevelChunk chunk, Predicate<BlockState> test, int minY, int maxY, int target) {
        int found = 0;
        LevelChunkSection[] sections = chunk.getSections();
        int minSectionY = chunk.getMinSectionY();
        for (int s = 0; s < sections.length; ++s) {
            int baseY = (minSectionY + s) << 4;
            if (baseY > maxY) {
                break;
            }
            if (baseY + 15 < minY) {
                continue;
            }
            LevelChunkSection section = sections[s];
            if (section == null || section.hasOnlyAir() || !section.getStates().maybeHas(test)) {
                continue;
            }
            for (int y = 0; y < 16; ++y) {
                int worldY = baseY + y;
                if (worldY < minY || worldY > maxY) {
                    continue;
                }
                for (int z = 0; z < 16; ++z) {
                    for (int x = 0; x < 16; ++x) {
                        if (test.test(section.getBlockState(x, y, z)) && ++found >= target) {
                            return found;
                        }
                    }
                }
            }
        }
        return found;
    }

    private void mark(long key, Reason reason, boolean strong) {
        if (!strong) {
            if (System.currentTimeMillis() - this.lastWeakMarkAt < COOLDOWN_MS) {
                return;
            }
            this.lastWeakMarkAt = System.currentTimeMillis();
        }
        this.finds.put(key, reason);
    }

    private static final int MAX_LOOSE_ENTITIES = 3;

    private static Set<Long> busyChunks(Minecraft mc) {
        int radius = scanRadius();
        ChunkPos center = mc.player.chunkPosition();
        int minX = (center.x - radius) << 4;
        int maxX = (center.x + radius + 1) << 4;
        int minZ = (center.z - radius) << 4;
        int maxZ = (center.z + radius + 1) << 4;
        AABB box = new AABB(minX, mc.level.getMinY(), minZ, maxX, mc.level.getMaxY(), maxZ);
        Map<Long, Integer> counts = new HashMap<>();
        for (Entity entity : mc.level.getEntities((Entity) null, box,
                e -> e instanceof ItemEntity || e instanceof ExperienceOrb)) {
            counts.merge(entity.chunkPosition().toLong(), 1, Integer::sum);
        }
        Set<Long> busy = new HashSet<>();
        counts.forEach((key, n) -> {
            if (n > MAX_LOOSE_ENTITIES) {
                busy.add(key);
            }
        });
        return busy;
    }

    public enum Reason {
        PLACED_DEEPSLATE("Rotated deepslate"),
        STASH("Deep chest stash"),
        REPEATER("Redstone repeaters"),
        APIARY("Crafted beehive"),
        MINING("Mining debris"),
        VINE_FARM("Cave vine farm"),
        DENSE_GRASS("Dense grass"),
        ACTIVITY("Underground activity"),
        PISTON("Piston array"),
        NEEDLE("Needle shaft"),
        HIDDEN_ORE("Hidden ore"),
        LIGHT_ACTIVITY("Light activity");

        private final String label;

        Reason(String label) {
            this.label = label;
        }

        public String label() {
            return this.label;
        }
    }
}
