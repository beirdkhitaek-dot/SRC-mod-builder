package dev.activityv4.finder.chunk;

import dev.activityv4.render.marker.MarkerStyleOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

public final class ChunkClueScanner
extends ChunkClueRules {
    private static final List<ScanChunk> order = new ArrayList<ScanChunk>();
    private final Map<ScanChunk, Integer> lastScannedTick = new HashMap<ScanChunk, Integer>();
    private final Map<ScanChunk, Integer> flaggedBlocks = new LinkedHashMap<ScanChunk, Integer>();
    private final Map<ScanChunk, Long> visited = new HashMap<ScanChunk, Long>();
    private final BlockPos.Mutable pos = new BlockPos.Mutable();
    private ScanChunk selected;
    private ScanChunk scanningChunk;
    private int mode;
    private int sweepCursor;
    private int nearCursor;
    private int tickCount;
    private int lastPlayerChunkX;
    private int lastPlayerChunkZ;
    private int range;
    private boolean requireNoHoles;
    private boolean enhancedMode;
    private boolean missingNeighbour;
    private int reason;
    private final Map<ScanChunk, Integer> flagReasons = new HashMap<ScanChunk, Integer>();
    private final int[] clueXs = new int[192];
    private final int[] clueYs = new int[192];
    private final int[] clueZs = new int[192];
    private final int[] clueCategories = new int[192];
    private int clueCount;
    private ClientWorld world;
    private WorldChunk chunk;
    private int bottomY;
    private int top;
    private int section;
    private int blockCursor;
    private int holeCursor;
    private int packedDigSpot;

    private void collect(WorldChunk sourceChunk) {
        if (sourceChunk == null) {
            return;
        }
        for (Map.Entry<BlockPos, BlockEntity> blockEntityEntry : sourceChunk.getBlockEntities().entrySet()) {
            int category;
            if (this.clueCount == this.clueCategories.length) break;
            Identifier typeId = BlockEntityType.getId(blockEntityEntry.getValue().getType());
            if (typeId == null || (category = ChunkClueScanner.category(typeId.getPath())) == 0) continue;
            BlockPos blockPos = blockEntityEntry.getKey();
            this.clueXs[this.clueCount] = blockPos.getX();
            this.clueYs[this.clueCount] = blockPos.getY();
            this.clueZs[this.clueCount] = blockPos.getZ();
            this.clueCategories[this.clueCount++] = category;
        }
    }

    private void storage() {
        this.clueCount = 0;
        this.collect(this.chunk);
        int ownCount = this.clueCount;
        boolean nearWestEdge = false;
        boolean nearEastEdge = false;
        boolean nearNorthEdge = false;
        boolean nearSouthEdge = false;
        for (int index = 0; index < ownCount; ++index) {
            if (this.clueCategories[index] == 2) continue;
            int localX = this.clueXs[index] & 0xF;
            int localZ = this.clueZs[index] & 0xF;
            nearWestEdge |= localX < 5;
            nearEastEdge |= localX >= 11;
            nearNorthEdge |= localZ < 5;
            nearSouthEdge |= localZ >= 11;
        }
        for (int offsetX = nearWestEdge ? -1 : 0; offsetX <= (nearEastEdge ? 1 : 0); ++offsetX) {
            for (int offsetZ = nearNorthEdge ? -1 : 0; offsetZ <= (nearSouthEdge ? 1 : 0); ++offsetZ) {
                if (offsetX == 0 && offsetZ == 0) continue;
                WorldChunk neighbour = this.loaded(this.scanningChunk.x + offsetX, this.scanningChunk.z + offsetZ);
                if (neighbour == null) {
                    this.missingNeighbour = true;
                    continue;
                }
                this.collect(neighbour);
            }
        }
        for (int centerIndex = 0; centerIndex < ownCount; ++centerIndex) {
            if (this.clueCategories[centerIndex] == 2 || !ChunkClueScanner.group(centerIndex, this.clueCount, this.clueXs, this.clueYs, this.clueZs, this.clueCategories, this.mode)) continue;
            this.packedDigSpot = this.clueYs[centerIndex] << 8 | (this.clueZs[centerIndex] & 0xF) << 4 | this.clueXs[centerIndex] & 0xF;
            this.reason = 3;
            return;
        }
    }

    private static int type(BlockState blockState) {
        Block block = blockState.getBlock();
        if (block == Blocks.DEEPSLATE) {
            return -1;
        }
        if (block == Blocks.STONE) {
            return 1;
        }
        if (block == Blocks.DIORITE) {
            return 2;
        }
        if (block == Blocks.ANDESITE) {
            return 3;
        }
        if (block == Blocks.GRAVEL) {
            return 4;
        }
        if (block == Blocks.SAND) {
            return 5;
        }
        return 0;
    }

    private WorldChunk loaded(int chunkX, int chunkZ) {
        return this.world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
    }

    private BlockState state(int x, int y, int z) {
        WorldChunk owningChunk;
        if (y < this.bottomY || y >= this.top) {
            return null;
        }
        WorldChunk worldChunk = owningChunk = x >> 4 == this.scanningChunk.x && z >> 4 == this.scanningChunk.z ? this.chunk : this.loaded(x >> 4, z >> 4);
        if (owningChunk == null) {
            this.missingNeighbour = true;
            return null;
        }
        return owningChunk.getSectionArray()[y - this.bottomY >> 4].getBlockState(x & 0xF, y & 0xF, z & 0xF);
    }

    @Override
    int block(int x, int y, int z) {
        BlockState blockState = this.state(x, y, z);
        return blockState == null ? 0 : ChunkClueScanner.type(blockState);
    }

    @Override
    boolean desert(int x, int y, int z) {
        return this.world.getBiome(this.pos.set(x, y, z)).matchesKey(BiomeKeys.DESERT);
    }

    @Override
    boolean passable(int x, int y, int z) {
        BlockState blockState = this.state(x, y, z);
        if (blockState == null || blockState.isAir()) {
            return true;
        }
        if (ChunkClueScanner.type(blockState) != 0) {
            return false;
        }
        return !VoxelShapes.fullCube().equals(blockState.getCollisionShape(this.world, this.pos.set(x, y, z)));
    }

    private void beginChunkScan(ScanChunk chunkPos, WorldChunk loadedChunk) {
        this.scanningChunk = chunkPos;
        this.chunk = loadedChunk;
        this.section = loadedChunk.getSectionArray().length - 1;
        this.reason = 0;
        this.holeCursor = 0;
        this.blockCursor = 0;
        this.packedDigSpot = Integer.MIN_VALUE;
        this.missingNeighbour = false;
        if (this.enhancedMode) {
        }
    }

    private boolean advance(long startNanos) {
        int originX = this.scanningChunk.x * 16;
        int originZ = this.scanningChunk.z * 16;
        while (this.packedDigSpot == Integer.MIN_VALUE && this.section >= 0) {
            if (System.nanoTime() - startNanos >= 2000000L) {
                return false;
            }
            ChunkSection chunkSection = this.chunk.getSectionArray()[this.section];
            if (this.blockCursor == 0 && (chunkSection.isEmpty() || !chunkSection.hasAny(blockState -> ChunkClueScanner.type(blockState) >= 2))) {
                --this.section;
                continue;
            }
            while (this.blockCursor < 4096) {
                if ((this.blockCursor & 0x3F) == 0 && System.nanoTime() - startNanos >= 2000000L) {
                    return false;
                }
                int blockIndex = this.blockCursor++;
                int localX = blockIndex & 0xF;
                int localY = 15 - (blockIndex >> 8);
                int localZ = blockIndex >> 4 & 0xF;
                int rockType = ChunkClueScanner.type(chunkSection.getBlockState(localX, localY, localZ));
                if (rockType < 2) continue;
                int worldY = this.bottomY + 16 * this.section + localY;
                this.reason = this.vein(originX + localX, worldY, originZ + localZ, rockType, this.mode + 2, this.enhancedMode);
                if (this.reason <= 0) continue;
                this.packedDigSpot = worldY << 8 | localZ << 4 | localX;
                break;
            }
            this.blockCursor = 0;
            --this.section;
        }
        if (!this.requireNoHoles || this.packedDigSpot == Integer.MIN_VALUE) {
            return true;
        }
        while (this.holeCursor < (this.top - this.bottomY - 3) * 256) {
            if ((this.holeCursor & 0xF) == 0 && System.nanoTime() - startNanos >= 2000000L) {
                return false;
            }
            int columnIndex = this.holeCursor++;
            if (!this.fourDeep(originX + (columnIndex & 0xF), this.bottomY + (columnIndex >> 8), originZ + (columnIndex >> 4 & 0xF))) continue;
            this.packedDigSpot = Integer.MIN_VALUE;
            return true;
        }
        return true;
    }

    public void tick(double playerX, double playerZ) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            return;
        }
        ++this.tickCount;
        if (this.world != client.world || this.enhancedMode != (MarkerStyleOption.ENHANCED.get() != 0) || this.mode != MarkerStyleOption.MODE.get() || this.requireNoHoles != (MarkerStyleOption.NOHOLES.get() != 0)) {
            if (this.world != client.world) {
                this.visited.clear();
            }
            this.world = client.world;
            this.mode = MarkerStyleOption.MODE.get();
            this.requireNoHoles = MarkerStyleOption.NOHOLES.get() != 0;
            this.enhancedMode = MarkerStyleOption.ENHANCED.get() != 0;
            this.flagReasons.clear();
            this.flaggedBlocks.clear();
            this.lastScannedTick.clear();
            this.chunk = null;
            this.selected = null;
            this.nearCursor = 0;
            this.sweepCursor = 0;
            this.bottomY = this.world.getBottomY();
            this.top = this.world.getTopYInclusive() + 1;
        }
        this.range = Math.clamp((long)(client.options.getViewDistance().getValue() + 1), 32, 33);
        int playerChunkX = (int)Math.floor(playerX / 16.0);
        int playerChunkZ = (int)Math.floor(playerZ / 16.0);
        if (playerChunkX != this.lastPlayerChunkX || playerChunkZ != this.lastPlayerChunkZ || this.tickCount % 20 == 0) {
            if (this.lastPlayerChunkX != playerChunkX || this.lastPlayerChunkZ != playerChunkZ) {
                this.nearCursor = 0;
            }
            this.lastPlayerChunkX = playerChunkX;
            this.lastPlayerChunkZ = playerChunkZ;
            this.lastScannedTick.keySet().removeIf(scannedPos -> scannedPos.range(this.lastPlayerChunkX, this.lastPlayerChunkZ) > this.range);
            this.flaggedBlocks.keySet().removeIf(flaggedPos -> {
                if (flaggedPos.range(this.lastPlayerChunkX, this.lastPlayerChunkZ) <= this.range && this.loaded(flaggedPos.x, flaggedPos.z) != null) {
                    return false;
                }
                this.lastScannedTick.remove(flaggedPos);
                this.flagReasons.remove(flaggedPos);
                return true;
            });
        }
        if (this.chunk != null && (this.scanningChunk.range(this.lastPlayerChunkX, this.lastPlayerChunkZ) > this.range || this.loaded(this.scanningChunk.x, this.scanningChunk.z) != this.chunk)) {
            this.chunk = null;
        }
        long frameStartNanos = System.nanoTime();
        int finishedCount = 0;
        for (int attempt = 0; attempt < 512 && finishedCount < 64 && System.nanoTime() - frameStartNanos < 2000000L; ++attempt) {
            if (this.chunk == null) {
                WorldChunk candidateChunk;
                ScanChunk candidatePos;
                int ticksSinceScan;
                int nextCursor;
                if (this.nearCursor < 81 && (attempt & 1) == 0) {
                    int nearIndex = this.nearCursor;
                    nextCursor = nearIndex;
                    this.nearCursor = nearIndex + 1;
                } else {
                    int sweepIndex = this.sweepCursor;
                    nextCursor = sweepIndex;
                    this.sweepCursor = sweepIndex + 1;
                }
                ScanChunk spiralOffset = order.get(nextCursor);
                if (this.sweepCursor == order.size()) {
                    this.sweepCursor = 0;
                }
                if (spiralOffset.range(0, 0) > this.range || (ticksSinceScan = this.tickCount - this.lastScannedTick.getOrDefault(candidatePos = new ScanChunk(this.lastPlayerChunkX + spiralOffset.x, this.lastPlayerChunkZ + spiralOffset.z), -200)) < (this.flaggedBlocks.containsKey(candidatePos) ? 100 : 200) || (candidateChunk = this.loaded(candidatePos.x, candidatePos.z)) == null) continue;
                this.beginChunkScan(candidatePos, candidateChunk);
            }
            if (!this.advance(frameStartNanos)) {
                return;
            }
            this.lastScannedTick.put(this.scanningChunk, this.missingNeighbour && this.packedDigSpot == Integer.MIN_VALUE ? this.tickCount - 160 : this.tickCount);
            if (this.packedDigSpot != Integer.MIN_VALUE) {
                this.flaggedBlocks.put(this.scanningChunk, this.packedDigSpot);
                this.flagReasons.put(this.scanningChunk, this.reason);
            } else {
                this.flaggedBlocks.remove(this.scanningChunk);
                this.flagReasons.remove(this.scanningChunk);
            }
            this.chunk = null;
            ++finishedCount;
        }
    }

    public void visit(long now) {
        if (this.selected != null) {
            this.visited.put(this.selected, now);
            if (this.flagReasons.getOrDefault(this.selected, 0) == 3) {
                int selectedBlock = this.flaggedBlocks.get(this.selected);
                for (Map.Entry<ScanChunk, Integer> flaggedEntry : this.flaggedBlocks.entrySet()) {
                    int otherBlock;
                    ScanChunk otherPos = flaggedEntry.getKey();
                    if (this.flagReasons.getOrDefault(otherPos, 0) != 3 || otherPos.range(this.selected.x, this.selected.z) != 1 || !ChunkClueScanner.near((this.selected.x - otherPos.x) * 16 + (selectedBlock & 0xF) - ((otherBlock = flaggedEntry.getValue().intValue()) & 0xF), (selectedBlock >> 8) - (otherBlock >> 8), (this.selected.z - otherPos.z) * 16 + (selectedBlock >> 4 & 0xF) - (otherBlock >> 4 & 0xF))) continue;
                    this.visited.put(otherPos, now);
                }
            }
        }
        this.selected = null;
    }

    public ScanChunk choose(double playerX, double playerZ, long now) {
        if (this.selected != null && this.flaggedBlocks.containsKey(this.selected)) {
            return this.selected;
        }
        this.visited.values().removeIf(visitedAt -> now - visitedAt >= 300000000000L);
        this.selected = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (ScanChunk candidate : this.flaggedBlocks.keySet()) {
            if (this.visited.containsKey(candidate)) continue;
            double distance = Math.hypot((double)candidate.centerX() - playerX, (double)candidate.centerZ() - playerZ);
            if (this.flagReasons.getOrDefault(candidate, 0) == 3) {
                distance -= 32.0;
            }
            if (!(distance < bestDistance)) continue;
            bestDistance = distance;
            this.selected = candidate;
        }
        return this.selected;
    }

    public void notifyPlayer() {
        String reasonLabel;
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null || this.selected == null) {
            return;
        }
        int packedBlock = this.flaggedBlocks.get(this.selected);
        int blockZ = this.selected.z * 16 + (packedBlock >> 4 & 0xF);
        int blockY = packedBlock >> 8;
        int blockX = this.selected.x * 16 + (packedBlock & 0xF);
        String coordinates = blockX + ", " + blockY + ", " + blockZ;
        switch (this.flagReasons.getOrDefault(this.selected, 1)) {
            case 3: {
                reasonLabel = "Storage cluster";
                break;
            }
            case 2: {
                reasonLabel = "Deep column";
                break;
            }
            default: {
                reasonLabel = "Stone column";
            }
        }
        if (MarkerStyleOption.CHAT.get() != 0) {
            String chatCoordinates = coordinates;
            String chatLabel = reasonLabel;
            player.sendMessage(Text.literal("[Activity V4] " + chatLabel + " at " + chatCoordinates), false);
        }
        if (MarkerStyleOption.TOAST.get() != 0) {
            String toastCoordinates = coordinates;
            player.sendMessage(Text.literal("Activity V4  \u2022  Chunk found  " + toastCoordinates), true);
        }
    }

    static {
        for (int offsetX = -33; offsetX <= 33; ++offsetX) {
            for (int offsetZ = -33; offsetZ <= 33; ++offsetZ) {
                order.add(new ScanChunk(offsetX, offsetZ));
            }
        }
        order.sort(Comparator.comparingInt(offset -> offset.range(0, 0)));
    }

    public record ScanChunk(int x, int z) {
        public int centerX() {
            return this.x * 16 + 8;
        }

        public int centerZ() {
            return this.z * 16 + 8;
        }

        int range(int otherX, int otherZ) {
            return Math.max(Math.abs(this.x - otherX), Math.abs(this.z - otherZ));
        }
    }
}
