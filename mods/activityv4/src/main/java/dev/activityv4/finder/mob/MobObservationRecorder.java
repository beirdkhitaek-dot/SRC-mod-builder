package dev.activityv4.finder.mob;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.ints.IntListIterator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TrackedPosition;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionSyncS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySetHeadYawS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class MobObservationRecorder {
    private final Map<Integer, TrackedMob> trackedMobs = new LinkedHashMap<Integer, TrackedMob>();
    private final ArrayDeque<String> recording = new ArrayDeque();
    private final MobHeadBearingTracker bearings = new MobHeadBearingTracker();
    private int packets;
    private int unresolvedTargetCount;
    private int overwrittenEventCount;
    private long session;
    private MobHeadBearingTracker.MobBearingSettings settings = new MobHeadBearingTracker.MobBearingSettings(3, 48, 2, false);

    public void settings(MobHeadBearingTracker.MobBearingSettings newSettings) {
        if (!this.settings.equals(newSettings)) {
            this.clear();
            this.settings = newSettings;
        }
    }

    public MobHeadBearingTracker bearings() {
        return this.bearings;
    }

    public void clear() {
        this.trackedMobs.clear();
        this.recording.clear();
        this.bearings.clear();
        this.overwrittenEventCount = 0;
        this.unresolvedTargetCount = 0;
        this.packets = 0;
        ++this.session;
    }

    public static boolean candidate(Packet<?> packet) {
        return packet instanceof EntitySpawnS2CPacket || packet instanceof EntityS2CPacket || packet instanceof EntitySetHeadYawS2CPacket || packet instanceof EntityPositionSyncS2CPacket || packet instanceof EntityTrackerUpdateS2CPacket || packet instanceof EntitiesDestroyS2CPacket;
    }

    public void accept(Packet<?> packet, World world, PlayerEntity observer, long receivedAt, boolean recordEvents) {
        GuardianEntity guardian;
        Vec3d networkPos;
        String eventKind;
        MobEntity mob;
        Entity entity;
        validMob: {
            ignoredEntity: {
                TameableEntity tameable;
                if (world == null || observer == null) {
                    return;
                }
                if (packet instanceof EntitiesDestroyS2CPacket) {
                    EntitiesDestroyS2CPacket destroyPacket = (EntitiesDestroyS2CPacket)packet;
                    IntListIterator idIterator = destroyPacket.getEntityIds().iterator();
                    while (idIterator.hasNext()) {
                        int removedId = idIterator.next();
                        TrackedMob removedMob = this.trackedMobs.remove(removedId);
                        if (removedMob == null) continue;
                        this.bearings.remove(removedMob.id);
                        if (!recordEvents) continue;
                        this.log(receivedAt, removedId, removedMob.id, "remove", new JsonObject());
                    }
                    return;
                }
                entity = null;
                if (packet instanceof EntitySpawnS2CPacket) {
                    EntitySpawnS2CPacket spawnPacket = (EntitySpawnS2CPacket)packet;
                    entity = world.getEntityById(spawnPacket.getEntityId());
                } else if (packet instanceof EntityS2CPacket) {
                    EntityS2CPacket movePacket = (EntityS2CPacket)packet;
                    entity = movePacket.getEntity(world);
                } else if (packet instanceof EntitySetHeadYawS2CPacket) {
                    EntitySetHeadYawS2CPacket headYawPacket = (EntitySetHeadYawS2CPacket)packet;
                    entity = headYawPacket.getEntity(world);
                } else if (packet instanceof EntityPositionSyncS2CPacket) {
                    EntityPositionSyncS2CPacket syncPacket = (EntityPositionSyncS2CPacket)packet;
                    entity = world.getEntityById(syncPacket.id());
                } else if (packet instanceof EntityTrackerUpdateS2CPacket) {
                    EntityTrackerUpdateS2CPacket trackerPacket = (EntityTrackerUpdateS2CPacket)packet;
                    entity = world.getEntityById(trackerPacket.id());
                }
                if (!(entity instanceof MobEntity)) break ignoredEntity;
                mob = (MobEntity)entity;
                if (!entity.isRemoved() && entity.isAlive() && (!(mob instanceof TameableEntity) || !(tameable = (TameableEntity)mob).isTamed())) break validMob;
            }
            return;
        }
        TrackedMob tracked = this.trackedMobs.get(entity.getId());
        if (tracked == null || !Objects.equals(tracked.id, entity.getUuid())) {
            if (tracked != null) {
                this.bearings.remove(tracked.id);
            }
            if (this.trackedMobs.size() >= 256) {
                int oldestId = this.trackedMobs.keySet().iterator().next();
                this.bearings.remove(this.trackedMobs.remove((Object)Integer.valueOf(oldestId)).id);
            }
            tracked = new TrackedMob();
            tracked.id = entity.getUuid();
            this.trackedMobs.put(entity.getId(), tracked);
        }
        JsonObject event = new JsonObject();
        event.addProperty("species", String.valueOf(Registries.ENTITY_TYPE.getId(entity.getType())));
        if (packet instanceof EntitySpawnS2CPacket) {
            EntitySpawnS2CPacket spawn = (EntitySpawnS2CPacket)packet;
            eventKind = "spawn";
            tracked.headYaw = spawn.getHeadYaw();
            tracked.pitch = spawn.getPitch();
            tracked.headAt = receivedAt;
            event.addProperty("spawnX", (Number)spawn.getX());
            event.addProperty("spawnY", (Number)spawn.getY());
            event.addProperty("spawnZ", (Number)spawn.getZ());
        } else if (packet instanceof EntitySetHeadYawS2CPacket) {
            EntitySetHeadYawS2CPacket headUpdate = (EntitySetHeadYawS2CPacket)packet;
            eventKind = "head";
            tracked.headYaw = headUpdate.getHeadYaw();
            tracked.headAt = receivedAt;
        } else if (packet instanceof EntityS2CPacket) {
            EntityS2CPacket relativeMove = (EntityS2CPacket)packet;
            eventKind = "move";
            if (relativeMove.hasRotation()) {
                tracked.pitch = relativeMove.getPitch();
            }
            if (relativeMove.isPositionChanged()) {
                event.addProperty("deltaX", (Number)relativeMove.getDeltaX());
                event.addProperty("deltaY", (Number)relativeMove.getDeltaY());
                event.addProperty("deltaZ", (Number)relativeMove.getDeltaZ());
            }
        } else if (packet instanceof EntityPositionSyncS2CPacket) {
            EntityPositionSyncS2CPacket positionSync = (EntityPositionSyncS2CPacket)packet;
            eventKind = "position";
            tracked.pitch = positionSync.values().pitch();
            event.addProperty("positionX", (Number)positionSync.values().position().x);
            event.addProperty("positionY", (Number)positionSync.values().position().y);
            event.addProperty("positionZ", (Number)positionSync.values().position().z);
        } else if (packet instanceof EntityTrackerUpdateS2CPacket) {
            EntityTrackerUpdateS2CPacket metadataUpdate = (EntityTrackerUpdateS2CPacket)packet;
            eventKind = "metadata";
            JsonObject metadata = new JsonObject();
            for (DataTracker.SerializedEntry<?> trackedEntry : metadataUpdate.trackedValues()) {
                Number number;
                if (metadata.size() >= 24) break;
                Object entryValue = trackedEntry.value();
                String entryKey = Integer.toString(trackedEntry.id());
                if (entryValue instanceof Number && Double.isFinite((number = (Number)entryValue).doubleValue())) {
                    metadata.addProperty(entryKey, number);
                    continue;
                }
                if (entryValue instanceof Boolean) {
                    Boolean flag = (Boolean)entryValue;
                    metadata.addProperty(entryKey, flag);
                    continue;
                }
                if (!(entryValue instanceof String)) continue;
                String textValue = (String)entryValue;
                metadata.addProperty(entryKey, textValue.substring(0, Math.min(80, textValue.length())));
            }
            event.add("trackedValues", (JsonElement)metadata);
        } else {
            return;
        }
        TrackedPosition trackedPosition = entity.getTrackedPosition();
        Vec3d reportedPos = networkPos = trackedPosition == null ? null : trackedPosition.getPos();
        if (!(networkPos != null && Double.isFinite(networkPos.x) && Double.isFinite(networkPos.y) && Double.isFinite(networkPos.z))) {
            return;
        }
        int targetId = -1;
        boolean interested = mob.isAttacking();
        if (mob instanceof GuardianEntity && (guardian = (GuardianEntity)mob).hasBeamTarget()) {
            interested = true;
            LivingEntity beamTarget = guardian.getBeamTarget();
            if (beamTarget != null) {
                targetId = beamTarget.getId();
            } else {
                ++this.unresolvedTargetCount;
                event.addProperty("unresolvedGuardianTarget", Boolean.valueOf(true));
            }
        } else if (mob instanceof WitherEntity) {
            WitherEntity wither = (WitherEntity)mob;
            JsonArray witherTargets = new JsonArray();
            for (int headIndex = 0; headIndex < 3; ++headIndex) {
                int headTargetId = wither.getTrackedEntityId(headIndex);
                witherTargets.add((Number)headTargetId);
                if (headTargetId <= 0 || targetId >= 0) continue;
                targetId = headTargetId;
            }
            event.add("witherTargetIds", (JsonElement)witherTargets);
            interested |= targetId > 0;
        }
        Entity targetEntity = targetId > 0 ? world.getEntityById(targetId) : null;
        boolean ineligible = targetEntity != null && !(targetEntity instanceof PlayerEntity) || mob instanceof WitherEntity;
        ++tracked.sequence;
        ++this.packets;
        event.addProperty("networkX", (Number)networkPos.x);
        event.addProperty("networkY", (Number)networkPos.y);
        event.addProperty("networkZ", (Number)networkPos.z);
        double eyeY = networkPos.y + (double)mob.getStandingEyeHeight();
        event.addProperty("eyeY", (Number)eyeY);
        event.addProperty("headYaw", (Number)Float.valueOf(tracked.headYaw));
        event.addProperty("pitch", (Number)Float.valueOf(tracked.pitch));
        event.addProperty("headReceivedAt", (Number)tracked.headAt);
        event.addProperty("interested", Boolean.valueOf(interested));
        event.addProperty("targetId", (Number)targetId);
        event.addProperty("sequence", (Number)tracked.sequence);
        event.addProperty("eligible", Boolean.valueOf(!ineligible));
        event.addProperty("observerX", (Number)observer.getX());
        event.addProperty("observerY", (Number)observer.getEyeY());
        event.addProperty("observerZ", (Number)observer.getZ());
        event.addProperty("observerId", (Number)observer.getId());
        event.addProperty("dimension", world.getRegistryKey().getValue().toString());
        event.addProperty("snapshotAt", (Number)System.currentTimeMillis());
        if (recordEvents) {
            this.log(receivedAt, entity.getId(), tracked.id, eventKind, event);
        }
        if (ineligible) {
            this.bearings.remove(tracked.id);
            return;
        }
        if (tracked.headAt > 0L) {
            this.bearings.observe(new MobHeadBearingTracker.MobHeadSample(tracked.id, tracked.sequence, receivedAt, tracked.headAt, networkPos.x, eyeY, networkPos.z, tracked.headYaw, tracked.pitch, interested, targetId));
        }
    }

    private void log(long receivedAt, int entityId, UUID mobUuid, String eventKind, JsonObject event) {
        if (this.recording.size() >= 4096) {
            this.recording.removeFirst();
            ++this.overwrittenEventCount;
        }
        event.addProperty("at", (Number)receivedAt);
        event.addProperty("entityId", (Number)entityId);
        event.addProperty("uuid", mobUuid.toString());
        event.addProperty("kind", eventKind);
        event.addProperty("session", (Number)this.session);
        this.recording.addLast(event.toString());
    }

    public String report() {
        String bearingReport = this.bearings.report();
        int unresolved = this.unresolvedTargetCount;
        int overwritten = this.overwrittenEventCount;
        int recordedCount = this.recording.size();
        int trackedCount = this.trackedMobs.size();
        int packetCount = this.packets;
        return "\nMob packets: " + packetCount + "; tracked mobs: " + trackedCount + "; recording events: " + recordedCount + "; overwritten recording events: " + overwritten + "; unresolved target events: " + unresolved + "\nNetwork coordinates are coalesced at client-thread processing; raw move deltas and packet timestamps are retained.\n" + bearingReport;
    }

    public Path save(Path directory) throws IOException {
        if (this.recording.isEmpty()) {
            throw new IOException("No mob observations recorded yet");
        }
        Files.createDirectories(directory);
        try (Stream<Path> fileStream = Files.list(directory);){
            List<Path> oldRecordings = fileStream.filter(file -> file.getFileName().toString().startsWith("mob-observations-") && file.toString().endsWith(".jsonl")).sorted().toList();
            for (int index = 0; index < oldRecordings.size() - 7; ++index) {
                Files.deleteIfExists(oldRecordings.get(index));
            }
        }
        long now = System.currentTimeMillis();
        Path outputFile = directory.resolve("mob-observations-" + now + ".jsonl");
        ArrayList<String> lines = new ArrayList<String>();
        JsonObject header = new JsonObject();
        header.addProperty("format", "activity-v4-mob-observations");
        header.addProperty("coordinates", "received network snapshot");
        header.addProperty("fullServerNbt", Boolean.valueOf(false));
        header.addProperty("minimumMobs", (Number)this.settings.minimumMobs());
        header.addProperty("range", (Number)this.settings.range());
        header.addProperty("holdSeconds", (Number)this.settings.holdSeconds());
        header.addProperty("calmMobs", Boolean.valueOf(this.settings.calmMobs()));
        lines.add(header.toString());
        lines.addAll(this.recording);
        Files.write(outputFile, lines, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        return outputFile;
    }

    private static final class TrackedMob {
        UUID id;
        float headYaw;
        float pitch;
        long headAt;
        long sequence;

        private TrackedMob() {
        }
    }
}
