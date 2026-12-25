package dev.activityv4.render;

import dev.activityv4.util.PackedChunkPos;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;

public final class ChunkOutlineBuilder {
    private final Long2IntOpenHashMap chunkGroups = new Long2IntOpenHashMap();
    private final LongArrayList horizontalEdges = new LongArrayList();
    private final LongArrayList verticalEdges = new LongArrayList();

    public void clearChunks() {
        this.chunkGroups.clear();
    }

    public void assignChunks(LongArrayList chunkKeys, int groupId) {
        for (int index = 0; index < chunkKeys.size(); ++index) {
            this.chunkGroups.put(chunkKeys.getLong(index), groupId);
        }
    }

    public void rebuildOutline(LongArrayList chunkKeys, IntArrayList outlineSegments) {
        this.clearChunks();
        this.assignChunks(chunkKeys, 0);
        this.traceGroupOutline(0, outlineSegments);
    }

    public void traceGroupOutline(int groupId, IntArrayList segmentsOut) {
        segmentsOut.clear();
        this.horizontalEdges.clear();
        this.verticalEdges.clear();
        for (Long2IntMap.Entry chunkEntry : this.chunkGroups.long2IntEntrySet()) {
            int chunkZ;
            if (chunkEntry.getIntValue() != groupId) continue;
            long chunkKey = chunkEntry.getLongKey();
            int chunkX = PackedChunkPos.unpackX(chunkKey);
            if (!this.chunkGroups.containsKey(PackedChunkPos.pack(chunkX, (chunkZ = PackedChunkPos.unpackZ(chunkKey)) - 1))) {
                this.horizontalEdges.add(ChunkOutlineBuilder.packEdgeKey(chunkZ, chunkX));
            }
            if (!this.chunkGroups.containsKey(PackedChunkPos.pack(chunkX, chunkZ + 1))) {
                this.horizontalEdges.add(ChunkOutlineBuilder.packEdgeKey(chunkZ + 1, chunkX));
            }
            if (!this.chunkGroups.containsKey(PackedChunkPos.pack(chunkX - 1, chunkZ))) {
                this.verticalEdges.add(ChunkOutlineBuilder.packEdgeKey(chunkX, chunkZ));
            }
            if (this.chunkGroups.containsKey(PackedChunkPos.pack(chunkX + 1, chunkZ))) continue;
            this.verticalEdges.add(ChunkOutlineBuilder.packEdgeKey(chunkX + 1, chunkZ));
        }
        ChunkOutlineBuilder.mergeEdgeRuns(this.horizontalEdges, false, segmentsOut);
        ChunkOutlineBuilder.mergeEdgeRuns(this.verticalEdges, true, segmentsOut);
    }

    public static void drawRegion(ThroughWallRenderer buffer, IntArrayList fillRects, IntArrayList borderSegments, double y, int fillColor, int borderColor) {
        if (fillColor >>> 24 != 0) {
            for (int rectOffset = 0; rectOffset < fillRects.size(); rectOffset += 4) {
                SurveyEffectRenderer.tile(buffer, fillRects.getInt(rectOffset) << 4, fillRects.getInt(rectOffset + 1) << 4, fillRects.getInt(rectOffset + 2) + 1 << 4, fillRects.getInt(rectOffset + 3) + 1 << 4, y, fillColor);
            }
        }
        if (borderColor >>> 24 != 0) {
            for (int segmentOffset = 0; segmentOffset < borderSegments.size(); segmentOffset += 4) {
                SurveyEffectRenderer.rim(buffer, borderSegments.getInt(segmentOffset) << 4, y, borderSegments.getInt(segmentOffset + 1) << 4, borderSegments.getInt(segmentOffset + 2) << 4, y, borderSegments.getInt(segmentOffset + 3) << 4, borderColor);
            }
        }
    }

    public static void drawChunkBorder(ThroughWallRenderer buffer, int chunkX, int chunkZ, double y, int color) {
        double minX = chunkX << 4;
        double minZ = chunkZ << 4;
        double maxX = minX + 16.0;
        double maxZ = minZ + 16.0;
        buffer.addEdge(minX, y, minZ, maxX, y, minZ, color);
        buffer.addEdge(maxX, y, minZ, maxX, y, maxZ, color);
        buffer.addEdge(maxX, y, maxZ, minX, y, maxZ, color);
        buffer.addEdge(minX, y, maxZ, minX, y, minZ, color);
    }

    private static long packEdgeKey(int lineCoordinate, int position) {
        return (long)lineCoordinate << 32 | (long)position + 0x80000000L;
    }

    private static void mergeEdgeRuns(LongArrayList edgeKeys, boolean vertical, IntArrayList segments) {
        if (!edgeKeys.isEmpty()) {
            LongArrays.quickSort(edgeKeys.elements(), 0, edgeKeys.size());
            int runStart = 0;
            while (runStart < edgeKeys.size()) {
                int runEnd;
                long firstKey = edgeKeys.getLong(runStart);
                for (runEnd = runStart + 1; runEnd < edgeKeys.size() && edgeKeys.getLong(runEnd) == firstKey + (long)(runEnd - runStart); ++runEnd) {
                }
                int line = (int)(firstKey >> 32);
                int startCoordinate = (int)((firstKey & 0xFFFFFFFFL) - 0x80000000L);
                int endCoordinate = startCoordinate + (runEnd - runStart);
                if (vertical) {
                    segments.addElements(segments.size(), new int[]{line, startCoordinate, line, endCoordinate});
                } else {
                    segments.addElements(segments.size(), new int[]{startCoordinate, line, endCoordinate, line});
                }
                runStart = runEnd;
            }
        }
    }
}
