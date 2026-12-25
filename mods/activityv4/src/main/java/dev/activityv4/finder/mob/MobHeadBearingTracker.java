package dev.activityv4.finder.mob;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class MobHeadBearingTracker {
    private final Map<UUID, TrackedMobHead> trackedMobs = new LinkedHashMap<UUID, TrackedMobHead>();
    private List<MobAttentionCandidate> latestCandidates = List.of();
    private long lastEvaluatedAt;
    private int eligibleRayCount;
    private int selfFacingExcludedCount;

    public void clear() {
        this.trackedMobs.clear();
        this.latestCandidates = List.of();
        this.lastEvaluatedAt = 0L;
        this.selfFacingExcludedCount = 0;
        this.eligibleRayCount = 0;
    }

    public void remove(UUID mobId) {
        this.trackedMobs.remove(mobId);
        this.latestCandidates = List.of();
    }

    public List<MobAttentionCandidate> candidates() {
        return this.latestCandidates;
    }

    public int tracked() {
        return this.trackedMobs.size();
    }

    public List<MobHeadSample> supporters(MobAttentionCandidate candidate) {
        return candidate.sources.stream().map(this.trackedMobs::get).filter(Objects::nonNull).map(supporter -> supporter.sample).toList();
    }

    public void observe(MobHeadSample sample) {
        if (!(sample != null && sample.id != null && MobHeadBearingTracker.valid(sample.x, sample.y, sample.z) && Double.isFinite(sample.yaw) && Double.isFinite(sample.pitch) && sample.at >= sample.headAt)) {
            return;
        }
        TrackedMobHead trackedMob = this.trackedMobs.get(sample.id);
        if (trackedMob != null && sample.sequence <= trackedMob.sample.sequence) {
            return;
        }
        if (trackedMob == null) {
            if (this.trackedMobs.size() >= 256) {
                this.trackedMobs.remove(this.trackedMobs.keySet().iterator().next());
            }
            trackedMob = new TrackedMobHead();
            this.trackedMobs.put(sample.id, trackedMob);
        }
        if (trackedMob.sample == null || sample.at < trackedMob.sample.at || sample.at - trackedMob.sample.at > 3000L || MobHeadBearingTracker.angleDifference(sample.yaw - trackedMob.anchorYaw) > 5.0 || Math.sqrt(MobHeadBearingTracker.square(sample.x - trackedMob.anchorX) + MobHeadBearingTracker.square(sample.y - trackedMob.anchorY) + MobHeadBearingTracker.square(sample.z - trackedMob.anchorZ)) > 3.0 || sample.targetId != trackedMob.sample.targetId) {
            trackedMob.stableSince = sample.at;
            trackedMob.anchorYaw = sample.yaw;
            trackedMob.anchorX = sample.x;
            trackedMob.anchorY = sample.y;
            trackedMob.anchorZ = sample.z;
            trackedMob.observations = 0;
        }
        trackedMob.sample = sample;
        ++trackedMob.observations;
    }

    public List<MobAttentionCandidate> evaluate(long now, double selfX, double selfY, double selfZ, int selfEntityId, MobBearingSettings config) {
        if (!MobHeadBearingTracker.valid(selfX, selfY, selfZ) || config == null) {
            this.latestCandidates = List.of();
            return this.latestCandidates;
        }
        if (this.lastEvaluatedAt > now) {
            this.clear();
            return this.latestCandidates;
        }
        this.lastEvaluatedAt = now;
        this.trackedMobs.values().removeIf(staleMob -> now - staleMob.sample.at > 8000L || staleMob.sample.at > now + 250L);
        ArrayList<MobBearingRay> bearingRays = new ArrayList<MobBearingRay>();
        this.selfFacingExcludedCount = 0;
        for (TrackedMobHead mob : this.trackedMobs.values()) {
            MobHeadSample latest = mob.sample;
            if (now - latest.at > 3000L || now - latest.headAt > 8000L || latest.at > now || latest.headAt > now || now - mob.stableSince < (long)config.holdSeconds * 1000L || mob.observations < 3 || !latest.interested && !config.calmMobs || latest.targetId == selfEntityId && selfEntityId > 0) continue;
            double toSelfX = selfX - latest.x;
            double toSelfZ = selfZ - latest.z;
            double selfDistance = Math.hypot(toSelfX, toSelfZ);
            double yawToSelf = Math.toDegrees(Math.atan2(-toSelfX, toSelfZ));
            double pitchToSelf = -Math.toDegrees(Math.atan2(selfY - latest.y, selfDistance));
            if (selfDistance <= (double)config.range && MobHeadBearingTracker.angleDifference(latest.yaw - yawToSelf) <= 12.0 && Math.abs(latest.pitch - pitchToSelf) <= 25.0) {
                ++this.selfFacingExcludedCount;
                continue;
            }
            if (selfDistance > 256.0) continue;
            double yawRadians = Math.toRadians(latest.yaw);
            bearingRays.add(new MobBearingRay(latest, -Math.sin(yawRadians), Math.cos(yawRadians)));
        }
        bearingRays.sort(Comparator.comparingInt((MobBearingRay interestRay) -> interestRay.sample.interested ? 0 : 1).thenComparingDouble(nearRay -> Math.hypot(nearRay.sample.x - selfX, nearRay.sample.z - selfZ)));
        if (bearingRays.size() > 48) {
            bearingRays.subList(48, bearingRays.size()).clear();
        }
        this.eligibleRayCount = bearingRays.size();
        ArrayList<MobAttentionCandidate> intersections = new ArrayList<MobAttentionCandidate>();
        for (int firstIndex = 0; firstIndex < bearingRays.size(); ++firstIndex) {
            for (int secondIndex = firstIndex + 1; secondIndex < bearingRays.size(); ++secondIndex) {
                MobAttentionCandidate fitted;
                double rayDeterminant;
                MobBearingRay firstRay = bearingRays.get(firstIndex);
                MobBearingRay secondRay = bearingRays.get(secondIndex);
                if (firstRay.sample.targetId > 0 && secondRay.sample.targetId > 0 && firstRay.sample.targetId != secondRay.sample.targetId || Math.abs(rayDeterminant = MobHeadBearingTracker.cross(firstRay.directionX, firstRay.directionZ, secondRay.directionX, secondRay.directionZ)) < 0.342 || Math.hypot(firstRay.sample.x - secondRay.sample.x, firstRay.sample.z - secondRay.sample.z) < 4.0) continue;
                double originOffsetX = secondRay.sample.x - firstRay.sample.x;
                double originOffsetZ = secondRay.sample.z - firstRay.sample.z;
                double firstRayDistance = MobHeadBearingTracker.cross(originOffsetX, originOffsetZ, secondRay.directionX, secondRay.directionZ) / rayDeterminant;
                double secondRayDistance = MobHeadBearingTracker.cross(originOffsetX, originOffsetZ, firstRay.directionX, firstRay.directionZ) / rayDeterminant;
                if (firstRayDistance < 2.0 || secondRayDistance < 2.0 || firstRayDistance > (double)config.range || secondRayDistance > (double)config.range) continue;
                double crossingX = firstRay.sample.x + firstRay.directionX * firstRayDistance;
                double crossingZ = firstRay.sample.z + firstRay.directionZ * firstRayDistance;
                if (intersections.stream().anyMatch(existingCandidate -> Math.hypot(existingCandidate.x - crossingX, existingCandidate.z - crossingZ) < 2.0) || (fitted = this.fit(crossingX, crossingZ, bearingRays, now, config)) == null) continue;
                intersections.add(fitted);
            }
        }
        intersections.sort(Comparator.comparingInt(MobAttentionCandidate::mobs).reversed().thenComparing(Comparator.comparingInt(MobAttentionCandidate::interested).reversed()).thenComparingDouble(MobAttentionCandidate::radius).thenComparingDouble(ranked -> Math.hypot(ranked.x - selfX, ranked.z - selfZ)));
        ArrayList<MobAttentionCandidate> selected = new ArrayList<MobAttentionCandidate>();
        for (MobAttentionCandidate rankedCandidate : intersections) {
            if (selected.stream().anyMatch(chosen -> Math.hypot(chosen.x - rankedCandidate.x, chosen.z - rankedCandidate.z) < Math.max(6.0, Math.min(chosen.radius, rankedCandidate.radius)))) continue;
            selected.add(rankedCandidate);
            if (selected.size() != 4) continue;
            break;
        }
        this.latestCandidates = List.copyOf(selected);
        return this.latestCandidates;
    }

    private MobAttentionCandidate fit(double estimateX, double estimateZ, List<MobBearingRay> rays, long now, MobBearingSettings config) {
        List<MobBearingRay> fittedRays = List.of();
        double conditioning = 0.0;
        for (int iteration = 0; iteration < 3; ++iteration) {
            ArrayList<MobBearingRay> inliers = new ArrayList<MobBearingRay>();
            int sharedTargetId = 0;
            for (MobBearingRay ray : rays) {
                double offsetX = estimateX - ray.sample.x;
                double offsetZ = estimateZ - ray.sample.z;
                double alongDistance = offsetX * ray.directionX + offsetZ * ray.directionZ;
                if (alongDistance < 2.0 || alongDistance > (double)config.range || Math.abs(MobHeadBearingTracker.cross(offsetX, offsetZ, ray.directionX, ray.directionZ)) > 1.5 + alongDistance * Math.tan(Math.toRadians(5.0)) || ray.sample.targetId > 0 && sharedTargetId > 0 && ray.sample.targetId != sharedTargetId || inliers.stream().anyMatch(acceptedRay -> Math.hypot(acceptedRay.sample.x - ray.sample.x, acceptedRay.sample.z - ray.sample.z) < 4.0)) continue;
                inliers.add(ray);
                if (ray.sample.targetId <= 0) continue;
                sharedTargetId = ray.sample.targetId;
            }
            if (inliers.size() < config.minimumMobs) {
                return null;
            }
            double sumXX = 0.0;
            double sumXZ = 0.0;
            double sumZZ = 0.0;
            double sumXResidual = 0.0;
            double sumZResidual = 0.0;
            for (MobBearingRay inlier : inliers) {
                double normalX = -inlier.directionZ;
                double normalZ = inlier.directionX;
                double residual = normalX * (inlier.sample.x - estimateX) + normalZ * (inlier.sample.z - estimateZ);
                sumXX += normalX * normalX;
                sumXZ += normalX * normalZ;
                sumZZ += normalZ * normalZ;
                sumXResidual += normalX * residual;
                sumZResidual += normalZ * residual;
            }
            double determinant = sumXX * sumZZ - sumXZ * sumXZ;
            conditioning = determinant / MobHeadBearingTracker.square(sumXX + sumZZ);
            if (conditioning < 0.025) {
                return null;
            }
            estimateX += (sumXResidual * sumZZ - sumZResidual * sumXZ) / determinant;
            estimateZ += (sumZResidual * sumXX - sumXResidual * sumXZ) / determinant;
            fittedRays = inliers;
        }
        double searchRadius = 6.0;
        int interestedCount = 0;
        long newestPacketAt = 0L;
        for (MobBearingRay member : fittedRays) {
            double memberOffsetX = estimateX - member.sample.x;
            double memberOffsetZ = estimateZ - member.sample.z;
            double memberDistance = memberOffsetX * member.directionX + memberOffsetZ * member.directionZ;
            if (memberDistance < 2.0 || memberDistance > (double)config.range || Math.abs(MobHeadBearingTracker.cross(memberOffsetX, memberOffsetZ, member.directionX, member.directionZ)) > 1.5 + memberDistance * Math.tan(Math.toRadians(5.0))) {
                return null;
            }
            searchRadius = Math.max(searchRadius, (1.5 + memberDistance * Math.tan(Math.toRadians(5.0))) / Math.sqrt(conditioning));
            if (member.sample.interested) {
                ++interestedCount;
            }
            newestPacketAt = Math.max(newestPacketAt, member.sample.at);
        }
        if (!MobHeadBearingTracker.valid(estimateX, 0.0, estimateZ) || searchRadius > (double)config.range) {
            return null;
        }
        return new MobAttentionCandidate(estimateX, estimateZ, searchRadius, fittedRays.size(), interestedCount, newestPacketAt, fittedRays.stream().map(contributor -> contributor.sample.id).toList());
    }

    public String report() {
        StringBuilder text = new StringBuilder("\nMob head bearings (experimental)\nTracked: ").append(this.trackedMobs.size()).append("; eligible: ").append(this.eligibleRayCount).append("; self-facing excluded: ").append(this.selfFacingExcludedCount).append('\n').append("Convergence is mob attention, not proof of a player. Search radius is heuristic; Y unknown.\n");
        for (MobAttentionCandidate found : this.latestCandidates) {
            text.append(String.format(Locale.ROOT, "Search X/Z %.1f, %.1f; radius %.1f blocks; %d independent mobs (%d interested); newest packet %d\n", found.x, found.z, found.radius, found.mobs, found.interested, found.newestAt));
        }
        return text.toString();
    }

    private static double cross(double firstX, double firstZ, double secondX, double secondZ) {
        return firstX * secondZ - firstZ * secondX;
    }

    private static double square(double number) {
        return number * number;
    }

    private static double angleDifference(double degrees) {
        return Math.abs((degrees % 360.0 + 540.0) % 360.0 - 180.0);
    }

    private static boolean valid(double x, double y, double z) {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) && Math.abs(x) <= 3.0E7 && Math.abs(z) <= 3.0E7 && y >= -2048.0 && y <= 2048.0;
    }

    public record MobAttentionCandidate(double x, double z, double radius, int mobs, int interested, long newestAt, List<UUID> sources) {
    }

    public record MobHeadSample(UUID id, long sequence, long at, long headAt, double x, double y, double z, double yaw, double pitch, boolean interested, int targetId) {
    }

    private static final class TrackedMobHead {
        MobHeadSample sample;
        long stableSince;
        double anchorYaw;
        double anchorX;
        double anchorY;
        double anchorZ;
        int observations;

        private TrackedMobHead() {
        }
    }

    public record MobBearingSettings(int minimumMobs, int range, int holdSeconds, boolean calmMobs) {
        public MobBearingSettings(int minimumMobs, int range, int holdSeconds, boolean calmMobs) {
            int clampedMinimumMobs = Math.clamp((long)minimumMobs, 3, 8);
            int clampedRange = Math.clamp((long)range, 12, 96);
            int clampedHoldSeconds = Math.clamp((long)holdSeconds, 2, 8);
            this.minimumMobs = clampedMinimumMobs;
            this.range = clampedRange;
            this.holdSeconds = clampedHoldSeconds;
            this.calmMobs = calmMobs;
        }
    }

    private record MobBearingRay(MobHeadSample sample, double directionX, double directionZ) {
    }
}
