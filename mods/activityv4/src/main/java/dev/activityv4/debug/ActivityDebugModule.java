package dev.activityv4.debug;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

public class ActivityDebugModule
extends DebugBase {
    private static final int RECENTER_DISTANCE = 6;
    private static final int PATCH_RADIUS_SQ = 49;
    private static final int PATCH_HEIGHT = 4;
    private static final int MAX_GRASS_CANDIDATES = 512;
    private static final int MAX_MARKS = 256;
    private static final int MAX_PACKET_UPDATES_PER_TICK = 8192;
    private static final long NOTIFY_COOLDOWN_MS = 3000L;
    private static final double FLAT_Y = 64.0;
    private final Long2ObjectOpenHashMap<BlockState> observedStates = new Long2ObjectOpenHashMap();
    private final ConcurrentLinkedQueue<IncomingUpdate> incomingUpdates = new ConcurrentLinkedQueue();
    private final ArrayDeque<GrassCandidate> grassCandidates;
    private RegistryKey<World> observedDimension;
    private int scanCenterX;
    private int scanCenterY;
    private int scanCenterZ;
    private int minX;
    private int minY;
    private int minZ;
    private int width;
    private int height;
    private int scanRadius;
    private int scanHeight;
    private int scanIndex;
    private int totalPositions;
    private boolean scanInitialized;

    public ActivityDebugModule() {
        this.marks = new ArrayDeque();
        this.grassCandidates = new ArrayDeque();
        this.scanRadius = -1;
        this.scanHeight = -1;
    }

    @Override
    public void onActivate() {
        this.clearTracking();
        this.observedDimension = null;
    }

    @Override
    public void onDeactivate() {
        this.clearTracking();
        this.observedDimension = null;
    }

    public String getInfoString() {
        return this.marks.size() + " sus chunks";
    }

    @Override
    public void onPacketReceive(Object rawPacket) {
        Packet packet = (Packet)rawPacket;
        if (packet instanceof BlockUpdateS2CPacket) {
            BlockUpdateS2CPacket blockUpdate = (BlockUpdateS2CPacket)packet;
            this.incomingUpdates.add(new IncomingUpdate(blockUpdate.getPos().asLong(), blockUpdate.getState()));
        } else if (packet instanceof ChunkDeltaUpdateS2CPacket) {
            ChunkDeltaUpdateS2CPacket deltaUpdate = (ChunkDeltaUpdateS2CPacket)packet;
            deltaUpdate.visitUpdates((updatedPos, updatedState) -> this.incomingUpdates.add(new IncomingUpdate(updatedPos.asLong(), updatedState)));
        }
    }

    @Override
    public void onPacketSend(Object rawPacket) {
        LocalBreaks.sent(rawPacket);
    }

    @Override
    public void onTick(Object tickEvent) {
        boolean rangeChanged;
        worldReady: {
            worldMissing: {
                if (MinecraftClient.getInstance().world == null) break worldMissing;
                if (MinecraftClient.getInstance().player != null) break worldReady;
            }
            this.observedStates.clear();
            this.incomingUpdates.clear();
            this.marks.clear();
            this.grassCandidates.clear();
            this.scanInitialized = false;
            this.observedDimension = null;
            return;
        }
        RegistryKey<World> dimension = MinecraftClient.getInstance().world.getRegistryKey();
        boolean dimensionChanged = this.observedDimension != null && !this.observedDimension.equals(dimension);
        rangeChanged = this.scanRadius != this.horizontalRange.get() || this.scanHeight != this.verticalRange.get();
        if (dimensionChanged || rangeChanged) {
            this.clearTracking();
            this.scanInitialized = false;
        }
        this.observedDimension = dimension;
        BlockPos playerPos = MinecraftClient.getInstance().player.getBlockPos();
        if (!this.scanInitialized) {
            this.initializeSweep(playerPos, true);
        } else if (this.movedFromScanCenter(playerPos)) {
            this.initializeSweep(playerPos, false);
        }
        this.drainPacketUpdates();
        this.scanLoadedBlocks();
        long now = System.currentTimeMillis();
        this.expireMarks(now);
        this.expireGrassCandidates(now);
    }

    private boolean movedFromScanCenter(BlockPos playerPos) {
        return Math.abs(playerPos.getX() - this.scanCenterX) > 6 || Math.abs(playerPos.getY() - this.scanCenterY) > 6 || Math.abs(playerPos.getZ() - this.scanCenterZ) > 6;
    }

    private void initializeSweep(BlockPos center, boolean restartSweep) {
        this.scanCenterX = center.getX();
        this.scanCenterY = center.getY();
        this.scanCenterZ = center.getZ();
        this.scanRadius = this.horizontalRange.get();
        this.scanHeight = this.verticalRange.get();
        this.minX = this.scanCenterX - this.scanRadius;
        this.minY = Math.max(MinecraftClient.getInstance().world.getBottomY(), this.scanCenterY - this.scanHeight);
        this.minZ = this.scanCenterZ - this.scanRadius;
        this.width = this.scanRadius * 2 + 1;
        this.height = Math.max(1, Math.min(MinecraftClient.getInstance().world.getTopYInclusive(), this.scanCenterY + this.scanHeight) - this.minY + 1);
        this.totalPositions = this.width * this.width * this.height;
        if (restartSweep || this.scanIndex >= this.totalPositions) {
            this.scanIndex = 0;
        }
        this.scanInitialized = true;
        this.pruneOutsideSweep();
    }

    private void pruneOutsideSweep() {
        LongIterator positionIterator = this.observedStates.keySet().iterator();
        while (positionIterator.hasNext()) {
            if (this.insideSweep(BlockPos.fromLong(positionIterator.nextLong()))) continue;
            positionIterator.remove();
        }
    }

    private boolean insideSweep(BlockPos pos) {
        return pos.getX() >= this.minX && pos.getX() < this.minX + this.width && pos.getY() >= this.minY && pos.getY() < this.minY + this.height && pos.getZ() >= this.minZ && pos.getZ() < this.minZ + this.width;
    }

    private void drainPacketUpdates() {
        IncomingUpdate update;
        int processedCount = 0;
        while (processedCount++ < 8192 && (update = this.incomingUpdates.poll()) != null) {
            BlockPos updatePos = BlockPos.fromLong(update.position());
            if (!this.insideSweep(updatePos)) continue;
            BlockState previousState = this.observedStates.get(update.position());
            if (previousState != null && !previousState.equals(update.state())) {
                this.recordChange(updatePos, previousState, update.state());
            }
            this.observedStates.put(update.position(), update.state());
        }
    }

    private void scanLoadedBlocks() {
        ClientChunkManager chunkManager = MinecraftClient.getInstance().world.getChunkManager();
        int remainingBudget = this.scanBudget.get();
        int cachedChunkX = Integer.MIN_VALUE;
        int cachedChunkZ = Integer.MIN_VALUE;
        WorldChunk cachedChunk = null;
        while (remainingBudget-- > 0) {
            if (this.scanIndex >= this.totalPositions) {
                this.scanIndex = 0;
            }
            int sweepOffset = this.scanIndex++;
            int blockY = this.minY + sweepOffset % this.height;
            int blockX = this.minX + sweepOffset / this.height % this.width;
            int blockZ = this.minZ + sweepOffset / (this.height * this.width);
            int chunkX = blockX >> 4;
            int chunkZ = blockZ >> 4;
            if (chunkX != cachedChunkX || chunkZ != cachedChunkZ) {
                cachedChunk = chunkManager.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
                cachedChunkX = chunkX;
                cachedChunkZ = chunkZ;
            }
            BlockPos scanPos = new BlockPos(blockX, blockY, blockZ);
            long packedPos = scanPos.asLong();
            if (cachedChunk == null) {
                this.observedStates.remove(packedPos);
                continue;
            }
            BlockState currentState = cachedChunk.getBlockState(scanPos);
            BlockState previousState = this.observedStates.get(packedPos);
            if (previousState != null && !previousState.equals(currentState)) {
                this.recordChange(scanPos, previousState, currentState);
            }
            this.observedStates.put(packedPos, currentState);
        }
    }

    private void recordChange(BlockPos pos, BlockState oldState, BlockState newState) {
        boolean grassAppeared;
        if (LocalBreaks.ignore(pos) || this.isIgnoredBiome(pos)) {
            return;
        }
        grassAppeared = !this.isGrassPlant(oldState) && this.isGrassPlant(newState);
        if (this.detectGrass.get().booleanValue() && (grassAppeared || newState.isOf(Blocks.GRASS_BLOCK))) {
            this.addGrassCandidate(pos);
        }
        if (this.detectKelp.get().booleanValue() && this.isKelpRelated(pos, oldState, newState)) {
            this.flag(pos, true);
        }
    }

    private boolean isIgnoredBiome(BlockPos pos) {
        try {
            RegistryEntry<Biome> biome = MinecraftClient.getInstance().world.getBiome(pos);
            if (biome == null) {
                return false;
            }
            return biome.getKey().map(biomeKey -> {
                String biomeId = biomeKey.getValue().toString();
                return biomeId.endsWith("lush_caves") || biomeId.endsWith("deep_dark");
            }).orElse(false);
        }
        catch (RuntimeException ignored) {
            return false;
        }
    }

    private boolean isGrassPlant(BlockState state) {
        return state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.TALL_GRASS);
    }

    private boolean isKelp(BlockState state) {
        return state.isOf(Blocks.KELP) || state.isOf(Blocks.KELP_PLANT);
    }

    private boolean isKelpRelated(BlockPos pos, BlockState oldState, BlockState newState) {
        if (this.isKelp(oldState) || this.isKelp(newState)) {
            return true;
        }
        BlockState stateBelow = MinecraftClient.getInstance().world.getBlockState(pos.down());
        return this.isKelp(stateBelow) && (oldState.isAir() || newState.isAir());
    }

    private void addGrassCandidate(BlockPos pos) {
        if (MinecraftClient.getInstance().world.getBlockState(pos).isOf(Blocks.TALL_GRASS)) {
            if (!MinecraftClient.getInstance().world.getBlockState(pos.up()).isOf(Blocks.TALL_GRASS)) {
                return;
            }
        }
        long now = System.currentTimeMillis();
        this.expireGrassCandidates(now);
        long packedPos = pos.asLong();
        for (GrassCandidate existing : this.grassCandidates) {
            if (existing.packed() != packedPos) continue;
            return;
        }
        int blockX = pos.getX();
        int blockY = pos.getY();
        int blockZ = pos.getZ();
        this.grassCandidates.addLast(new GrassCandidate(blockX, blockY, blockZ, packedPos, now));
        while (this.grassCandidates.size() > 512) {
            this.grassCandidates.removeFirst();
        }
        int nearbyCount = 0;
        for (GrassCandidate other : this.grassCandidates) {
            if (!ActivityDebugModule.isNear(other, blockX, blockY, blockZ)) continue;
            ++nearbyCount;
        }
        if (nearbyCount >= this.grassPatchSize.get()) {
            this.flag(pos, false);
            this.grassCandidates.removeIf(clustered -> ActivityDebugModule.isNear(clustered, blockX, blockY, blockZ));
        }
    }

    private static boolean isNear(GrassCandidate candidate, int centerX, int centerY, int centerZ) {
        int deltaZ;
        int deltaX = candidate.x() - centerX;
        return deltaX * deltaX + (deltaZ = candidate.z() - centerZ) * deltaZ <= 49 && Math.abs(candidate.y() - centerY) <= 4;
    }

    private void expireGrassCandidates(long now) {
        long cutoff = now - (long)this.grassPatchWindow.get().intValue() * 1000L;
        while (!this.grassCandidates.isEmpty() && this.grassCandidates.peekFirst().createdAt() < cutoff) {
            this.grassCandidates.removeFirst();
        }
    }

    private void flag(BlockPos pos, boolean fromKelp) {
        if (fromKelp && !KelpEvidence.confirm(pos)) {
            return;
        }
        this.addMark(pos, fromKelp ? "Kelp state changed" : "grass plant", false);
    }

    private void addMark(BlockPos pos, String reason, boolean manual) {
        boolean shouldNotify;
        long now = System.currentTimeMillis();
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        ActivityMark previousMark = null;
        Iterator markIterator = this.marks.iterator();
        while (markIterator.hasNext()) {
            ActivityMark mark = (ActivityMark)markIterator.next();
            if (mark.chunkX() != chunkX || mark.chunkZ() != chunkZ) continue;
            previousMark = mark;
            markIterator.remove();
            break;
        }
        shouldNotify = manual || this.notify.get() != false && (previousMark == null || now - previousMark.lastNotifiedAt() >= 3000L);
        long notifiedAt = shouldNotify ? now : (previousMark == null ? 0L : previousMark.lastNotifiedAt());
        int hitCount = previousMark == null ? 1 : Math.min(previousMark.hits() + 1, 99);
        double blockCenterX = (double)pos.getX() + 0.5;
        double blockCenterZ = (double)pos.getZ() + 0.5;
        double averageX = previousMark == null ? blockCenterX : (previousMark.x() * (double)previousMark.hits() + blockCenterX) / (double)(previousMark.hits() + 1);
        double averageZ = previousMark == null ? blockCenterZ : (previousMark.z() * (double)previousMark.hits() + blockCenterZ) / (double)(previousMark.hits() + 1);
        this.marks.addLast(new ActivityMark(chunkX, chunkZ, now, notifiedAt, hitCount, averageX, averageZ));
        while (this.marks.size() > 256) {
            this.marks.removeFirst();
        }
        if (!shouldNotify) {
            return;
        }
        if (manual) {
            this.info("Manually marked sus chunk %d, %d at block %d, %d, %d", chunkX, chunkZ, pos.getX(), pos.getY(), pos.getZ());
        } else {
            this.info("%s flagged sus chunk %d, %d at block %d, %d, %d (potential activity)", reason, chunkX, chunkZ, pos.getX(), pos.getY(), pos.getZ());
        }
    }

    private void expireMarks(long now) {
        long cutoff = now - (long)this.alertLifetime.get().intValue() * 1000L;
        while (!this.marks.isEmpty() && ((ActivityMark)this.marks.peekFirst()).createdAt() < cutoff) {
            this.marks.removeFirst();
        }
    }

    private void clearTracking() {
        this.observedStates.clear();
        this.incomingUpdates.clear();
        this.marks.clear();
        this.grassCandidates.clear();
        this.scanIndex = 0;
    }

    public static enum MarkerShape {
        Pillar,
        Flat;

    }

    public static enum ChunkStyle {
        Normal,
        Admin;

    }

    private record IncomingUpdate(long position, BlockState state) {
    }

    record ActivityMark(int chunkX, int chunkZ, long createdAt, long lastNotifiedAt, int hits, double x, double z) implements DebugBase.Point
    {
    }

    private record GrassCandidate(int x, int y, int z, long packed, long createdAt) {
    }
}
