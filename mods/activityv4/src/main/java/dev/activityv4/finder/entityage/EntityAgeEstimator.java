package dev.activityv4.finder.entityage;

import java.util.Arrays;
import java.util.function.LongPredicate;

final class EntityAgeEstimator {
    static final int ID_CLUSTER_GAP = 5000;
    static final int FULL_SIGNAL_CHUNKS = 10;
    static final int MIN_FIT_CHUNKS = 6;
    static final int REGION_PADDING_CHUNKS = 3;
    static final int SEARCH_REACH_CHUNKS = 13;
    static final double BROAD_MIN_CORRELATION = 0.85;
    static final int BROAD_MAX_SPAN_CHUNKS = 13;
    static final double FULL_PROGRESS_CORRELATION = 0.87;
    static final double PEAK_TOLERANCE = 0.02;
    static final int PINPOINT_MAX_PEAK_RADIUS = 1;
    static final int GUIDE_AREA_RADIUS = 10;
    static final int GUIDE_VIEW_RADIUS = 6;
    static final int MIN_UNOBSERVED_CHUNKS = 6;

    private static long packChunk(int chunkX, int chunkZ) {
        return (long)chunkX & 0xFFFFFFFFL | (long)chunkZ << 32;
    }

    private EntityAgeEstimator() {
    }

    static AgeEstimate refineAgeClusters(int[] entityIds, int[] chunkXs, int[] chunkZs, int count) {
        if (count <= 0) {
            return null;
        }
        Integer[] order = new Integer[count];
        for (int index = 0; index < count; ++index) {
            order[index] = index;
        }
        Arrays.sort(order, (leftIndex, rightIndex) -> Integer.compare(entityIds[leftIndex], entityIds[rightIndex]));
        AgeEstimate best = null;
        int start = 0;
        while (start < count) {
            int end;
            for (end = start + 1; end < count && (long)entityIds[order[end]] - (long)entityIds[order[end - 1]] < 5000L; ++end) {
            }
            AgeEstimate candidate = EntityAgeEstimator.estimateCluster(order, start, end, entityIds, chunkXs, chunkZs);
            if (candidate.pinpointed) {
                return candidate;
            }
            if (best == null || candidate.broadMatch && !best.broadMatch || candidate.broadMatch == best.broadMatch && candidate.uniqueChunkCount > best.uniqueChunkCount) {
                best = candidate;
            }
            start = end;
        }
        return best;
    }

    private static AgeEstimate estimateCluster(Integer[] order, int clusterStart, int clusterEnd, int[] entityIds, int[] chunkXs, int[] chunkZs) {
        long[] uniqueKeys = new long[clusterEnd - clusterStart];
        int[] uniqueXs = new int[clusterEnd - clusterStart];
        int[] uniqueZs = new int[clusterEnd - clusterStart];
        int uniqueCount = 0;
        nextMember: for (int memberIndex = clusterStart; memberIndex < clusterEnd; ++memberIndex) {
            int member = order[memberIndex];
            long chunkKey = (long)chunkXs[member] << 32 ^ (long)chunkZs[member] & 0xFFFFFFFFL;
            for (int seenIndex = 0; seenIndex < uniqueCount; ++seenIndex) {
                if (uniqueKeys[seenIndex] == chunkKey) continue nextMember;
            }
            uniqueKeys[uniqueCount] = chunkKey;
            uniqueXs[uniqueCount] = chunkXs[member];
            uniqueZs[uniqueCount] = chunkZs[member];
            ++uniqueCount;
        }
        AgeEstimate estimate = new AgeEstimate();
        estimate.uniqueChunkCount = uniqueCount;
        if (uniqueCount == 0) {
            return estimate;
        }
        estimate.centreChunkX = estimate.secondaryChunkX = uniqueXs[0];
        estimate.centreChunkZ = estimate.secondaryChunkZ = uniqueZs[0];
        if (uniqueCount < 6) {
            return estimate;
        }
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (int uniqueIndex = 0; uniqueIndex < uniqueCount; ++uniqueIndex) {
            minX = Math.min(minX, uniqueXs[uniqueIndex]);
            maxX = Math.max(maxX, uniqueXs[uniqueIndex]);
            minZ = Math.min(minZ, uniqueZs[uniqueIndex]);
            maxZ = Math.max(maxZ, uniqueZs[uniqueIndex]);
        }
        int searchMinX = maxX - 13;
        int searchMaxX = minX + 13;
        int searchMinZ = maxZ - 13;
        int searchMaxZ = minZ + 13;
        if (searchMinX <= searchMaxX && searchMinZ <= searchMaxZ) {
            CorrelationPeak chebyshevPeak = EntityAgeEstimator.findCorrelationPeak(uniqueXs, uniqueZs, uniqueCount, searchMinX, searchMaxX, searchMinZ, searchMaxZ, false);
            if (chebyshevPeak == null) {
                return estimate;
            }
            estimate.centreChunkX = chebyshevPeak.peakChunkX;
            estimate.centreChunkZ = chebyshevPeak.peakChunkZ;
            estimate.rankCorrelation = chebyshevPeak.correlation;
            estimate.peakRadiusChunks = chebyshevPeak.spreadRadius;
            estimate.peakAtBoundary = chebyshevPeak.onSearchEdge;
            estimate.pinpointed = uniqueCount >= 8 && chebyshevPeak.correlation >= 0.82 && chebyshevPeak.spreadRadius <= 1 && !chebyshevPeak.onSearchEdge;
            CorrelationPeak euclideanPeak = EntityAgeEstimator.findCorrelationPeak(uniqueXs, uniqueZs, uniqueCount, searchMinX, searchMaxX, searchMinZ, searchMaxZ, true);
            if (euclideanPeak == null) {
                return estimate;
            }
            estimate.secondaryChunkX = euclideanPeak.peakChunkX;
            estimate.secondaryChunkZ = euclideanPeak.peakChunkZ;
            estimate.minChunkX = euclideanPeak.lowChunkX - 3;
            estimate.maxChunkX = euclideanPeak.highChunkX + 3;
            estimate.minChunkZ = euclideanPeak.lowChunkZ - 3;
            estimate.maxChunkZ = euclideanPeak.highChunkZ + 3;
            estimate.broadMatch = !estimate.pinpointed && euclideanPeak.correlation >= 0.8 && estimate.maxChunkX - estimate.minChunkX + 1 <= 13 && estimate.maxChunkZ - estimate.minChunkZ + 1 <= 13;
            if (estimate.pinpointed) {
                estimate.secondaryChunkX = estimate.centreChunkX;
                estimate.secondaryChunkZ = estimate.centreChunkZ;
            }
            return estimate;
        }
        return estimate;
    }

    private static CorrelationPeak findCorrelationPeak(int[] chunkXs, int[] chunkZs, int count, int minSearchX, int maxSearchX, int minSearchZ, int maxSearchZ, boolean useEuclidean) {
        double[] indexRanks = new double[count];
        for (int index = 0; index < count; ++index) {
            indexRanks[index] = index;
        }
        int searchWidth = maxSearchX - minSearchX + 1;
        int searchDepth = maxSearchZ - minSearchZ + 1;
        double[] scores = new double[searchWidth * searchDepth];
        double bestScore = -2.0;
        int bestX = 0;
        int bestZ = 0;
        double[] distances = new double[count];
        for (int candidateZ = minSearchZ; candidateZ <= maxSearchZ; ++candidateZ) {
            if (Thread.currentThread().isInterrupted()) {
                return null;
            }
            for (int candidateX = minSearchX; candidateX <= maxSearchX; ++candidateX) {
                double score;
                for (int pointIndex = 0; pointIndex < count; ++pointIndex) {
                    int offsetX = chunkXs[pointIndex] - candidateX;
                    int offsetZ = chunkZs[pointIndex] - candidateZ;
                    distances[pointIndex] = useEuclidean ? (double)offsetX * (double)offsetX + (double)offsetZ * (double)offsetZ : (double)Math.max(Math.abs(offsetX), Math.abs(offsetZ));
                }
                scores[candidateX - minSearchX + (candidateZ - minSearchZ) * searchWidth] = score = EntityAgeEstimator.pearsonCorrelation(indexRanks, EntityAgeEstimator.rankValues(distances));
                if (!(score > bestScore)) continue;
                bestScore = score;
                bestX = candidateX;
                bestZ = candidateZ;
            }
        }
        CorrelationPeak peak = new CorrelationPeak();
        double sumX = 0.0;
        double sumZ = 0.0;
        int nearPeakCount = 0;
        peak.lowChunkZ = Integer.MAX_VALUE;
        peak.lowChunkX = Integer.MAX_VALUE;
        peak.highChunkZ = Integer.MIN_VALUE;
        peak.highChunkX = Integer.MIN_VALUE;
        for (int scanZ = minSearchZ; scanZ <= maxSearchZ; ++scanZ) {
            for (int scanX = minSearchX; scanX <= maxSearchX; ++scanX) {
                if (scores[scanX - minSearchX + (scanZ - minSearchZ) * searchWidth] < bestScore - 0.02) continue;
                ++nearPeakCount;
                sumX += (double)scanX;
                sumZ += (double)scanZ;
                peak.spreadRadius = Math.max(peak.spreadRadius, Math.max(Math.abs(scanX - bestX), Math.abs(scanZ - bestZ)));
                peak.lowChunkX = Math.min(peak.lowChunkX, scanX);
                peak.highChunkX = Math.max(peak.highChunkX, scanX);
                peak.lowChunkZ = Math.min(peak.lowChunkZ, scanZ);
                peak.highChunkZ = Math.max(peak.highChunkZ, scanZ);
            }
        }
        peak.peakChunkX = (int)Math.round(sumX / (double)nearPeakCount);
        peak.peakChunkZ = (int)Math.round(sumZ / (double)nearPeakCount);
        peak.correlation = bestScore;
        peak.onSearchEdge = bestX == minSearchX || bestX == maxSearchX || bestZ == minSearchZ || bestZ == maxSearchZ;
        return peak;
    }

    static GuideTarget chooseUnobservedGuideChunk(int centreX, int centreZ, int observerChunkX, int observerChunkZ, LongPredicate isVisited) {
        int gridSize = 21;
        int[][] prefixSums = new int[gridSize + 1][gridSize + 1];
        for (int gridX = 0; gridX < gridSize; ++gridX) {
            for (int gridZ = 0; gridZ < gridSize; ++gridZ) {
                int unvisited = isVisited.test(EntityAgeEstimator.packChunk(centreX - 10 + gridX, centreZ - 10 + gridZ)) ? 0 : 1;
                prefixSums[gridX + 1][gridZ + 1] = prefixSums[gridX][gridZ + 1] + prefixSums[gridX + 1][gridZ] - prefixSums[gridX][gridZ] + unvisited;
            }
        }
        int totalUnvisited = prefixSums[gridSize][gridSize];
        if (totalUnvisited < 6) {
            return null;
        }
        GuideTarget bestTarget = null;
        double bestWeight = -1.0;
        for (int offsetX = 0; offsetX < gridSize; ++offsetX) {
            for (int offsetZ = 0; offsetZ < gridSize; ++offsetZ) {
                int minGridX = Math.max(0, offsetX - 6);
                int maxGridX = Math.min(gridSize, offsetX + 6 + 1);
                int minGridZ = Math.max(0, offsetZ - 6);
                int maxGridZ = Math.min(gridSize, offsetZ + 6 + 1);
                int nearbyUnvisited = prefixSums[maxGridX][maxGridZ] - prefixSums[minGridX][maxGridZ] - prefixSums[maxGridX][minGridZ] + prefixSums[minGridX][minGridZ];
                if (nearbyUnvisited == 0) continue;
                int targetX = centreX - 10 + offsetX;
                int targetZ = centreZ - 10 + offsetZ;
                int travelDistance = Math.max(Math.abs(targetX - observerChunkX), Math.abs(targetZ - observerChunkZ));
                double weight = (double)nearbyUnvisited / (1.0 + (double)travelDistance / 8.0);
                if (!(weight > bestWeight)) continue;
                bestWeight = weight;
                bestTarget = new GuideTarget(targetX, targetZ, nearbyUnvisited, totalUnvisited);
            }
        }
        return bestTarget;
    }

    static int countUnobservedChunks(int centreX, int centreZ, int guideX, int guideZ, LongPredicate isVisited) {
        int unobservedCount = 0;
        for (int scanX = Math.max(centreX - 10, guideX - 6); scanX <= Math.min(centreX + 10, guideX + 6); ++scanX) {
            for (int scanZ = Math.max(centreZ - 10, guideZ - 6); scanZ <= Math.min(centreZ + 10, guideZ + 6); ++scanZ) {
                if (isVisited.test(EntityAgeEstimator.packChunk(scanX, scanZ))) continue;
                ++unobservedCount;
            }
        }
        return unobservedCount;
    }

    private static double[] rankValues(double[] values) {
        int length = values.length;
        Integer[] sortedIndices = new Integer[length];
        for (int index = 0; index < length; ++index) {
            sortedIndices[index] = index;
        }
        Arrays.sort(sortedIndices, (leftIndex, rightIndex) -> Double.compare(values[leftIndex], values[rightIndex]));
        double[] ranks = new double[length];
        int runStart = 0;
        while (runStart < length) {
            int runEnd = runStart;
            while (runEnd + 1 < length && values[sortedIndices[runEnd + 1]] == values[sortedIndices[runStart]]) {
                ++runEnd;
            }
            double averageRank = (double)(runStart + runEnd) / 2.0;
            for (int tieIndex = runStart; tieIndex <= runEnd; ++tieIndex) {
                ranks[sortedIndices[tieIndex].intValue()] = averageRank;
            }
            runStart = runEnd + 1;
        }
        return ranks;
    }

    private static double pearsonCorrelation(double[] firstRanks, double[] secondRanks) {
        int size = firstRanks.length;
        double firstSum = 0.0;
        double secondSum = 0.0;
        for (int index = 0; index < size; ++index) {
            firstSum += firstRanks[index];
            secondSum += secondRanks[index];
        }
        double firstMean = firstSum / (double)size;
        double secondMean = secondSum / (double)size;
        double covariance = 0.0;
        double firstVariance = 0.0;
        double secondVariance = 0.0;
        for (int deviationIndex = 0; deviationIndex < size; ++deviationIndex) {
            covariance += (firstRanks[deviationIndex] - firstMean) * (secondRanks[deviationIndex] - secondMean);
            firstVariance += (firstRanks[deviationIndex] - firstMean) * (firstRanks[deviationIndex] - firstMean);
            secondVariance += (secondRanks[deviationIndex] - secondMean) * (secondRanks[deviationIndex] - secondMean);
        }
        return firstVariance != 0.0 && secondVariance != 0.0 ? covariance / Math.sqrt(firstVariance * secondVariance) : 0.0;
    }

    static final class AgeEstimate {
        int centreChunkX;
        int centreChunkZ;
        int secondaryChunkX;
        int secondaryChunkZ;
        double rankCorrelation;
        int peakRadiusChunks = -1;
        boolean peakAtBoundary;
        int uniqueChunkCount;
        boolean pinpointed;
        boolean broadMatch;
        int minChunkX;
        int minChunkZ;
        int maxChunkX;
        int maxChunkZ;

        AgeEstimate() {
        }

        int heuristicProgressPercent() {
            if (this.pinpointed) {
                return 100;
            }
            if (this.uniqueChunkCount >= 6 && this.peakRadiusChunks >= 0) {
                double countScore = Math.max(0.0, Math.min(1.0, (double)(this.uniqueChunkCount - 6) / 4.0));
                double tightnessScore = Math.max(0.0, Math.min(1.0, (6.0 - (double)this.peakRadiusChunks) / 5.0));
                double correlationScore = Math.max(0.0, Math.min(1.0, (this.rankCorrelation - 0.6) / 0.27));
                double qualityScore = 0.6 * tightnessScore + 0.4 * correlationScore;
                double percent = 30.0 + 69.0 * (0.5 * countScore + 0.5 * qualityScore * Math.min(1.0, 0.3 + countScore));
                if (this.peakAtBoundary) {
                    percent = Math.min(percent, 85.0);
                }
                return (int)Math.min(99L, Math.round(percent));
            }
            return (int)Math.round((double)Math.min(this.uniqueChunkCount, 6) * 30.0 / 6.0);
        }

        String nextEvidenceNeeded() {
            if (this.pinpointed) {
                return null;
            }
            if (this.uniqueChunkCount < 10) {
                return "more signal";
            }
            if (this.peakRadiusChunks < 0) {
                return "a tighter signal";
            }
            if (this.peakAtBoundary) {
                return "the other side of it";
            }
            return this.peakRadiusChunks > 1 ? "one spot to stand out" : "a clearer signal";
        }
    }

    private static final class CorrelationPeak {
        int peakChunkX;
        int peakChunkZ;
        int spreadRadius;
        int lowChunkX;
        int highChunkX;
        int lowChunkZ;
        int highChunkZ;
        double correlation;
        boolean onSearchEdge;

        private CorrelationPeak() {
        }
    }

    record GuideTarget(int chunkX, int chunkZ, int nearbyUnvisited, int totalUnvisited) {
    }
}
