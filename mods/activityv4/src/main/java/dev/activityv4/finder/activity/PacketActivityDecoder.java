package dev.activityv4.finder.activity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEventS2CPacket;
import net.minecraft.network.packet.s2c.play.DamageTiltS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.world.World;

public final class PacketActivityDecoder {
    private PacketActivityDecoder() {
    }

    private static SoundActivity sound(String soundId) {
        String interactionName = ActivityTracker.interactionSound(soundId);
        if (interactionName != null) {
            return new SoundActivity(ActivityTracker.ClueCategory.INTERACTION, interactionName);
        }
        String workstationName = ActivityTracker.workstationSound(soundId);
        if (workstationName != null) {
            return new SoundActivity(ActivityTracker.ClueCategory.WORKSTATION, workstationName);
        }
        String movementName = ActivityTracker.movementSound(soundId);
        return movementName == null ? null : new SoundActivity(ActivityTracker.ClueCategory.MOVEMENT, movementName);
    }

    public static boolean candidate(Packet<?> packet) {
        return PacketActivityDecoder.method(packet) != null;
    }

    public static ActivityTracker.ClueCategory method(Packet<?> packet) {
        SoundActivity soundMatch = null;
        if (packet instanceof PlaySoundS2CPacket) {
            PlaySoundS2CPacket soundPacket = (PlaySoundS2CPacket)packet;
            soundMatch = PacketActivityDecoder.sound(String.valueOf(Registries.SOUND_EVENT.getId(soundPacket.getSound().value())));
        } else if (packet instanceof PlaySoundFromEntityS2CPacket) {
            PlaySoundFromEntityS2CPacket entitySoundPacket = (PlaySoundFromEntityS2CPacket)packet;
            soundMatch = PacketActivityDecoder.sound(String.valueOf(Registries.SOUND_EVENT.getId(entitySoundPacket.getSound().value())));
        }
        if (soundMatch != null) {
            return soundMatch.method;
        }
        if (packet instanceof BlockBreakingProgressS2CPacket) {
            BlockBreakingProgressS2CPacket breakingPacket = (BlockBreakingProgressS2CPacket)packet;
            return breakingPacket.getProgress() >= 0 && breakingPacket.getProgress() <= 9 ? ActivityTracker.ClueCategory.INTERACTION : null;
        }
        if (packet instanceof EntitySpawnS2CPacket) {
            EntitySpawnS2CPacket spawnPacket = (EntitySpawnS2CPacket)packet;
            return ActivityTracker.projectile(String.valueOf(Registries.ENTITY_TYPE.getId(spawnPacket.getEntityType()))) != null ? ActivityTracker.ClueCategory.PROJECTILE : null;
        }
        if (packet instanceof BlockEventS2CPacket) {
            BlockEventS2CPacket blockEventPacket = (BlockEventS2CPacket)packet;
            return ActivityTracker.storageEvent(String.valueOf(Registries.BLOCK.getId(blockEventPacket.getBlock())), blockEventPacket.getType(), blockEventPacket.getData()) != null ? ActivityTracker.ClueCategory.STORAGE : null;
        }
        if (packet instanceof EntityStatusS2CPacket) {
            EntityStatusS2CPacket statusPacket = (EntityStatusS2CPacket)packet;
            return PacketActivityDecoder.playerStatusLabel(statusPacket.getStatus()) != null ? ActivityTracker.ClueCategory.PLAYER_EFFECT : null;
        }
        return packet instanceof DamageTiltS2CPacket ? ActivityTracker.ClueCategory.PLAYER_EFFECT : null;
    }

    public static PacketActivity decode(Packet<?> packet, World world, PlayerEntity self) {
        if (packet instanceof PlaySoundS2CPacket) {
            PlaySoundS2CPacket soundPacket = (PlaySoundS2CPacket)packet;
            SoundActivity soundMatch = PacketActivityDecoder.sound(String.valueOf(Registries.SOUND_EVENT.getId(soundPacket.getSound().value())));
            return soundMatch == null ? null : new PacketActivity(soundMatch.method, soundMatch.source, soundPacket.getX(), soundPacket.getY(), soundPacket.getZ(), "Sound location; actor unconfirmed");
        }
        if (packet instanceof PlaySoundFromEntityS2CPacket) {
            Entity soundEmitter;
            PlaySoundFromEntityS2CPacket entitySoundPacket = (PlaySoundFromEntityS2CPacket)packet;
            SoundActivity entitySoundMatch = PacketActivityDecoder.sound(String.valueOf(Registries.SOUND_EVENT.getId(entitySoundPacket.getSound().value())));
            Entity entity = soundEmitter = world == null ? null : world.getEntityById(entitySoundPacket.getEntityId());
            if (entitySoundMatch == null || soundEmitter == null || PacketActivityDecoder.isOwnPlayer(soundEmitter, self)) {
                return null;
            }
            return new PacketActivity(entitySoundMatch.method, entitySoundMatch.source, soundEmitter.getX(), soundEmitter.getY(), soundEmitter.getZ(), soundEmitter instanceof PlayerEntity ? "Entity sound at received player position" : "Entity sound; player unconfirmed");
        }
        if (packet instanceof BlockBreakingProgressS2CPacket) {
            String computedBreakingLabel;
            Entity breaker;
            BlockBreakingProgressS2CPacket breakingPacket = (BlockBreakingProgressS2CPacket)packet;
            if (breakingPacket.getProgress() < 0 || breakingPacket.getProgress() > 9 || self != null && breakingPacket.getEntityId() == self.getId()) {
                return null;
            }
            Entity entity = breaker = world == null ? null : world.getEntityById(breakingPacket.getEntityId());
            if (breaker instanceof PlayerEntity) {
                String breakerName = breaker.getName().getString();
                computedBreakingLabel = "Block breaking \u00b7 " + breakerName;
            } else {
                computedBreakingLabel = "Block-breaking event";
            }
            String breakingLabel = computedBreakingLabel;
            return new PacketActivity(ActivityTracker.ClueCategory.INTERACTION, breakingLabel, (double)breakingPacket.getPos().getX() + 0.5, breakingPacket.getPos().getY(), (double)breakingPacket.getPos().getZ() + 0.5, breaker instanceof PlayerEntity ? "Breaking block; received player ID" : "Breaking block; actor unconfirmed");
        }
        if (packet instanceof EntitySpawnS2CPacket) {
            Entity thrower;
            EntitySpawnS2CPacket spawnPacket = (EntitySpawnS2CPacket)packet;
            String projectileLabel = ActivityTracker.projectile(String.valueOf(Registries.ENTITY_TYPE.getId(spawnPacket.getEntityType())));
            if (projectileLabel == null || self != null && spawnPacket.getEntityData() != 0 && spawnPacket.getEntityData() == self.getId()) {
                return null;
            }
            Entity entity = thrower = world == null || spawnPacket.getEntityData() == 0 ? null : world.getEntityById(spawnPacket.getEntityData());
            if (thrower instanceof PlayerEntity) {
                String throwerName = thrower.getName().getString();
                String projectileName = projectileLabel;
                projectileLabel = projectileName + " \u00b7 " + throwerName;
            }
            return new PacketActivity(ActivityTracker.ClueCategory.PROJECTILE, projectileLabel, spawnPacket.getX(), spawnPacket.getY(), spawnPacket.getZ(), thrower instanceof PlayerEntity ? "Projectile point; received owner ID" : "Projectile point; thrower unconfirmed");
        }
        if (packet instanceof BlockEventS2CPacket) {
            BlockEventS2CPacket blockEventPacket = (BlockEventS2CPacket)packet;
            String storageLabel = ActivityTracker.storageEvent(String.valueOf(Registries.BLOCK.getId(blockEventPacket.getBlock())), blockEventPacket.getType(), blockEventPacket.getData());
            return storageLabel == null ? null : new PacketActivity(ActivityTracker.ClueCategory.STORAGE, storageLabel, (double)blockEventPacket.getPos().getX() + 0.5, blockEventPacket.getPos().getY(), (double)blockEventPacket.getPos().getZ() + 0.5, "Storage viewer update; actor unconfirmed");
        }
        if (packet instanceof EntityStatusS2CPacket) {
            EntityStatusS2CPacket statusPacket = (EntityStatusS2CPacket)packet;
            String statusLabel = PacketActivityDecoder.playerStatusLabel(statusPacket.getStatus());
            Entity statusEntity = world == null ? null : statusPacket.getEntity(world);
            return statusLabel == null ? null : PacketActivityDecoder.player(statusLabel, statusEntity, self);
        }
        if (packet instanceof DamageTiltS2CPacket) {
            DamageTiltS2CPacket damagePacket = (DamageTiltS2CPacket)packet;
            return PacketActivityDecoder.player("Player hurt", world == null ? null : world.getEntityById(damagePacket.id()), self);
        }
        return null;
    }

    private static boolean isOwnPlayer(Entity entity, PlayerEntity self) {
        return self != null && (entity == self || entity.getId() == self.getId());
    }

    private static PacketActivity player(String eventName, Entity entity, PlayerEntity self) {
        if (!(entity instanceof PlayerEntity) || PacketActivityDecoder.isOwnPlayer(entity, self)) {
            return null;
        }
        String playerName = entity.getName().getString();
        String eventLabel = eventName;
        return new PacketActivity(ActivityTracker.ClueCategory.PLAYER_EFFECT, eventLabel + " \u00b7 " + playerName, entity.getX(), entity.getY(), entity.getZ(), "Player event at received player position");
    }

    private static String playerStatusLabel(byte statusCode) {
        return switch (statusCode) {
            case 35 -> "Totem use";
            case 3 -> "Player death";
            case 9 -> "Finished using item";
            case 47, 48, 49, 50, 51, 52 -> "Equipment break";
            default -> null;
        };
    }

    private record SoundActivity(ActivityTracker.ClueCategory method, String source) {
    }

    public record PacketActivity(ActivityTracker.ClueCategory method, String source, double x, double y, double z, String evidence) {
    }
}
