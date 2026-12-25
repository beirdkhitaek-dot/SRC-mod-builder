package dev.activityv4.finder.entityage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeMap;

public final class AgeClusterSelector {
    private static final Comparator<EntityAgePinpointer.EntitySighting> ORDER = Comparator.comparingInt(EntityAgePinpointer.EntitySighting::id).thenComparingInt(EntityAgePinpointer.EntitySighting::chunkX).thenComparingInt(EntityAgePinpointer.EntitySighting::chunkZ);

    public static List<EntityAgePinpointer.EntitySighting> select(List<EntityAgePinpointer.EntitySighting> sightings) {
        if (sightings.size() < 8 || sightings.size() > 8192) {
            return sightings;
        }
        ArrayList<EntityAgePinpointer.EntitySighting> sorted = new ArrayList<EntityAgePinpointer.EntitySighting>(sightings);
        sorted.sort(ORDER);
        ClusterFit bestFit = null;
        int fitBudget = 12;
        ArrayList<List<EntityAgePinpointer.EntitySighting>> clusters = new ArrayList<List<EntityAgePinpointer.EntitySighting>>();
        int start = 0;
        while (start < sorted.size()) {
            int end;
            LinkedHashMap<ChunkCell, EntityAgePinpointer.EntitySighting> uniqueByChunk = new LinkedHashMap<ChunkCell, EntityAgePinpointer.EntitySighting>();
            for (end = start; end < sorted.size(); ++end) {
                EntityAgePinpointer.EntitySighting sighting = sorted.get(end);
                if (end > start && (long)sighting.id() - (long)sorted.get(end - 1).id() >= 5000L) break;
                if (end > start && sighting.id() == sorted.get(end - 1).id()) continue;
                uniqueByChunk.putIfAbsent(new ChunkCell(sighting.chunkX(), sighting.chunkZ()), sighting);
            }
            if (uniqueByChunk.size() >= 8) {
                clusters.add(new ArrayList<EntityAgePinpointer.EntitySighting>(uniqueByChunk.values()));
            }
            start = end;
        }
        clusters.sort(Comparator.comparingInt((List<EntityAgePinpointer.EntitySighting> clusterToRank) -> clusterToRank.size()).reversed());
        if (clusters.size() == 1 && ((List)clusters.get(0)).size() >= 13 && ((List)clusters.get(0)).size() <= 128) {
            List<EntityAgePinpointer.EntitySighting> onlyCluster = clusters.get(0);
            int[] ids = new int[onlyCluster.size()];
            int[] xCoords = new int[onlyCluster.size()];
            int[] zCoords = new int[onlyCluster.size()];
            for (int index = 0; index < onlyCluster.size(); ++index) {
                EntityAgePinpointer.EntitySighting clusterEntry = onlyCluster.get(index);
                ids[index] = clusterEntry.id();
                xCoords[index] = clusterEntry.chunkX();
                zCoords[index] = clusterEntry.chunkZ();
            }
            EntityAgeEstimator.AgeEstimate estimate = EntityAgeEstimator.refineAgeClusters(ids, xCoords, zCoords, ids.length);
            if (estimate != null && estimate.pinpointed && estimate.rankCorrelation >= 0.9) {
                return onlyCluster;
            }
        }
        for (List<EntityAgePinpointer.EntitySighting> cluster : clusters) {
            if (fitBudget <= 0) break;
            TreeMap<ChunkCell, Integer> cellCounts = new TreeMap<ChunkCell, Integer>(Comparator.comparingInt(ChunkCell::x).thenComparingInt(ChunkCell::z));
            for (EntityAgePinpointer.EntitySighting member : cluster) {
                cellCounts.merge(new ChunkCell(Math.floorDiv(member.chunkX(), 6), Math.floorDiv(member.chunkZ(), 6)), 1, Integer::sum);
            }
            ArrayList<ChunkCell> cells = new ArrayList<ChunkCell>(cellCounts.keySet());
            cells.sort(Comparator.comparingInt(cell -> cellCounts.get(cell)).reversed());
            HashSet<ArrayList<EntityAgePinpointer.EntitySighting>> triedSubsets = new HashSet<ArrayList<EntityAgePinpointer.EntitySighting>>();
            for (int cellIndex = -1; cellIndex < Math.min(6, cells.size()) && fitBudget > 0; ++cellIndex) {
                if (Thread.currentThread().isInterrupted()) {
                    return sightings;
                }
                ArrayList<EntityAgePinpointer.EntitySighting> subset = new ArrayList<EntityAgePinpointer.EntitySighting>();
                for (EntityAgePinpointer.EntitySighting candidate : cluster) {
                    if (cellIndex >= 0 && (Math.abs((long)candidate.chunkX() - 6L * (long)cells.get(cellIndex).x - 3L) > 7L || Math.abs((long)candidate.chunkZ() - 6L * (long)cells.get(cellIndex).z - 3L) > 7L)) continue;
                    subset.add(candidate);
                }
                if (subset.size() < 8 || !triedSubsets.add(subset)) continue;
                --fitBudget;
                ClusterFit fit = AgeClusterSelector.fit(subset);
                if (fit == null || bestFit != null && !(fit.score > bestFit.score)) continue;
                bestFit = fit;
            }
        }
        if (bestFit != null) {
            return bestFit.points;
        }
        if (clusters.size() == 1 && ((List)clusters.get(0)).size() <= 1024) {
            return (List)clusters.get(0);
        }
        return sightings;
    }

    private static ClusterFit fit(List<EntityAgePinpointer.EntitySighting> clusterSightings) {
        int sampleCount = Math.min(64, clusterSightings.size());
        EntityAgePinpointer.EntitySighting[] samples = new EntityAgePinpointer.EntitySighting[sampleCount];
        int[] sortedX = new int[sampleCount];
        int[] sortedZ = new int[sampleCount];
        int[] distancesSquared = new int[sampleCount];
        int[] inversionCounts = new int[sampleCount];
        for (int index = 0; index < sampleCount; ++index) {
            samples[index] = clusterSightings.get(index * clusterSightings.size() / sampleCount);
            sortedX[index] = samples[index].chunkX();
            sortedZ[index] = samples[index].chunkZ();
        }
        Arrays.sort(sortedX);
        Arrays.sort(sortedZ);
        if ((long)sortedX[sampleCount - 1] - (long)sortedX[0] > 32L || (long)sortedZ[sampleCount - 1] - (long)sortedZ[0] > 32L) {
            return null;
        }
        ClusterFit best = null;
        for (int offsetX = -5; offsetX <= 5; ++offsetX) {
            for (int offsetZ = -5; offsetZ <= 5; ++offsetZ) {
                int centreX = sortedX[sampleCount / 2] + offsetX;
                int centreZ = sortedZ[sampleCount / 2] + offsetZ;
                if (centreX <= sortedX[0] || centreX >= sortedX[sampleCount - 1] || centreZ <= sortedZ[0] || centreZ >= sortedZ[sampleCount - 1]) continue;
                Arrays.fill(inversionCounts, 0);
                int inversions = 0;
                int comparablePairs = 0;
                for (int sampleIndex = 0; sampleIndex < sampleCount; ++sampleIndex) {
                    int chunkOffsetX = samples[sampleIndex].chunkX() - centreX;
                    int chunkOffsetZ = samples[sampleIndex].chunkZ() - centreZ;
                    distancesSquared[sampleIndex] = chunkOffsetX * chunkOffsetX + chunkOffsetZ * chunkOffsetZ;
                    for (int earlier = 0; earlier < sampleIndex; ++earlier) {
                        if (distancesSquared[sampleIndex] == distancesSquared[earlier]) continue;
                        ++comparablePairs;
                        if (distancesSquared[earlier] <= distancesSquared[sampleIndex]) continue;
                        int sampleSlot = sampleIndex;
                        inversionCounts[sampleSlot] = inversionCounts[sampleSlot] + 1;
                        int earlierSlot = earlier;
                        inversionCounts[earlierSlot] = inversionCounts[earlierSlot] + 1;
                        ++inversions;
                    }
                }
                if (comparablePairs < sampleCount * (sampleCount - 1) / 3 || (double)inversions > (double)comparablePairs * 0.27) continue;
                int removedCount = 0;
                while (sampleCount >= 12 && removedCount < sampleCount / 5) {
                    int worstIndex = 0;
                    for (int candidateIndex = 1; candidateIndex < sampleCount; ++candidateIndex) {
                        if (inversionCounts[candidateIndex] <= inversionCounts[worstIndex]) continue;
                        worstIndex = candidateIndex;
                    }
                    if ((double)inversionCounts[worstIndex] < (double)(sampleCount - removedCount) * 0.32) break;
                    inversions -= inversionCounts[worstIndex];
                    inversionCounts[worstIndex] = -1;
                    ++removedCount;
                    for (int other = 0; other < sampleCount; ++other) {
                        if (inversionCounts[other] < 0 || distancesSquared[other] == distancesSquared[worstIndex]) continue;
                        --comparablePairs;
                        if (other < worstIndex != distancesSquared[other] > distancesSquared[worstIndex]) continue;
                        int otherSlot = other;
                        inversionCounts[otherSlot] = inversionCounts[otherSlot] - 1;
                    }
                }
                if (comparablePairs <= 0) continue;
                double agreement = 1.0 - (double)inversions / (double)comparablePairs;
                if (agreement < (sampleCount < 12 ? 0.94 : (sampleCount < 18 ? 0.9 : 0.85))) continue;
                double score = agreement - 0.32 * (double)removedCount / (double)sampleCount + 0.07 * Math.log(sampleCount - removedCount);
                if (best != null && score <= best.score) continue;
                ArrayList<EntityAgePinpointer.EntitySighting> inliers = new ArrayList<EntityAgePinpointer.EntitySighting>();
                int octantMask = 0;
                for (int inlierIndex = 0; inlierIndex < sampleCount; ++inlierIndex) {
                    if (inversionCounts[inlierIndex] < 0) continue;
                    inliers.add(samples[inlierIndex]);
                    int relativeX = samples[inlierIndex].chunkX() - centreX;
                    int relativeZ = samples[inlierIndex].chunkZ() - centreZ;
                    if (relativeX == 0 && relativeZ == 0) continue;
                    octantMask |= 1 << (int)Math.floor(4.0 * Math.atan2(relativeZ, relativeX) / Math.PI + 8.5) % 8;
                }
                if (Integer.bitCount(octantMask) < 4) continue;
                best = new ClusterFit(clusterSightings.size() > sampleCount ? clusterSightings : inliers, score);
            }
        }
        return best;
    }

    public static EntityAgeEstimator.AgeEstimate validate(int[] entityIds, int[] chunkXs, int[] chunkZs, int count) {
        EntityAgeEstimator.AgeEstimate estimate = EntityAgeEstimator.refineAgeClusters(entityIds, chunkXs, chunkZs, count);
        if (estimate == null || estimate.uniqueChunkCount < 8) {
            return estimate;
        }
        if (count == estimate.uniqueChunkCount && count <= 64 && !estimate.peakAtBoundary) {
            int bestX = 0;
            int bestZ = 0;
            double lowestDiscordance = 1.0;
            double[] distances = new double[count];
            for (int pass = 0; pass < 2; ++pass) {
                int baseZ;
                int baseX = pass == 0 ? estimate.centreChunkX : estimate.secondaryChunkX;
                baseZ = pass == 0 ? estimate.centreChunkZ : estimate.secondaryChunkZ;
                if (pass == 1 && baseX == estimate.centreChunkX && baseZ == estimate.centreChunkZ) break;
                for (int step = 0; step < 25; ++step) {
                    double discordance;
                    int gridIndex = (step + 12) % 25;
                    int candidateX = baseX + gridIndex % 5 - 2;
                    int candidateZ = baseZ + gridIndex / 5 - 2;
                    int pairCount = 0;
                    int discordantCount = 0;
                    int quadrantMask = 0;
                    for (int index = 0; index < count; ++index) {
                        double deltaX = (double)chunkXs[index] - (double)candidateX;
                        double deltaZ = (double)chunkZs[index] - (double)candidateZ;
                        quadrantMask |= (deltaX < 0.0 ? 1 : (deltaX > 0.0 ? 2 : 0)) | (deltaZ < 0.0 ? 4 : (deltaZ > 0.0 ? 8 : 0));
                        distances[index] = deltaX * deltaX + deltaZ * deltaZ;
                        for (int earlierIndex = 0; earlierIndex < index; ++earlierIndex) {
                            if (distances[earlierIndex] == distances[index] || entityIds[earlierIndex] == entityIds[index]) continue;
                            ++pairCount;
                            if (distances[earlierIndex] < distances[index] == entityIds[earlierIndex] < entityIds[index]) continue;
                            ++discordantCount;
                        }
                    }
                    if (quadrantMask != 15 || pairCount < count * (count - 1) / 3 || !((discordance = (double)discordantCount / (double)pairCount) < lowestDiscordance)) continue;
                    lowestDiscordance = discordance;
                    bestX = candidateX;
                    bestZ = candidateZ;
                }
            }
            int xPairs = 0;
            int zPairs = 0;
            int xDiscordant = 0;
            int zDiscordant = 0;
            for (int first = 0; first < count; ++first) {
                for (int second = 0; second < first; ++second) {
                    if (entityIds[first] == entityIds[second]) continue;
                    if (chunkXs[first] != chunkXs[second]) {
                        ++xPairs;
                        if (chunkXs[first] < chunkXs[second] != entityIds[first] < entityIds[second]) {
                            ++xDiscordant;
                        }
                    }
                    if (chunkZs[first] == chunkZs[second]) continue;
                    ++zPairs;
                    if (chunkZs[first] < chunkZs[second] == entityIds[first] < entityIds[second]) continue;
                    ++zDiscordant;
                }
            }
            if (xPairs > 0 && Math.min(xDiscordant, xPairs - xDiscordant) * 50 <= xPairs || zPairs > 0 && Math.min(zDiscordant, zPairs - zDiscordant) * 50 <= zPairs) {
                estimate.pinpointed = false;
                return estimate;
            }
            double allowedDiscordance = count < 12 ? 0.025 : (count < 16 ? 0.048 : 0.075);
            if (lowestDiscordance <= allowedDiscordance) {
                estimate.secondaryChunkX = estimate.centreChunkX = bestX;
                estimate.secondaryChunkZ = estimate.centreChunkZ = bestZ;
                estimate.pinpointed = true;
                estimate.broadMatch = false;
                return estimate;
            }
        }
        if (!estimate.pinpointed) {
            return estimate;
        }
        double requiredCorrelation = estimate.uniqueChunkCount <= 9 ? 0.96 : (estimate.uniqueChunkCount <= 12 ? 0.93 : 0.82);
        if (estimate.rankCorrelation < requiredCorrelation || estimate.centreChunkX <= estimate.minChunkX || estimate.centreChunkX >= estimate.maxChunkX || estimate.centreChunkZ <= estimate.minChunkZ || estimate.centreChunkZ >= estimate.maxChunkZ) {
            estimate.pinpointed = false;
            estimate.broadMatch = true;
        }
        return estimate;
    }

    private record ChunkCell(int x, int z) {
    }

    private record ClusterFit(List<EntityAgePinpointer.EntitySighting> points, double score) {
    }
}
