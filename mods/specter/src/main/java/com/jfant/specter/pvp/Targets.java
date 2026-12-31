package com.jfant.specter.pvp;

import com.jfant.specter.modules.CombatSettings;
import meteordevelopment.meteorclient.systems.friends.Friends;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Who counts as a target. The policy (players, mobs, invisible, armourless, priority) is the Combat module's. Ported from
 * Specter's {@code pvp.Targets}, on Meteor's friends list.
 */
public final class Targets {
    private static final long LAST_HIT_MS = 5000L;
    private static int lastHitId = -1;
    private static long lastHitAt;
    // current() is asked for by several macros each frame; one answer per tick and range
    private static int cachedTick = -1;
    private static double cachedRange;
    private static Player cached;

    private Targets() {
    }

    /** A real enemy player: not you, alive, not creative or spectating, not on your friends list. */
    public static boolean enemy(Entity entity) {
        if (!(entity instanceof Player player) || player == Minecraft.getInstance().player) {
            return false;
        }
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && !Friends.get().isFriend(player);
    }

    /** The Combat module's rules: players / mobs, invisible and armourless allowed or not. */
    public static boolean fightable(Entity entity) {
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
            return false;
        }
        if (entity.isInvisible() && !CombatSettings.invisible()) {
            return false;
        }
        if (CombatSettings.players() && enemy(entity)) {
            return CombatSettings.armourless() || armoured(living);
        }
        return CombatSettings.hostiles() && entity instanceof Enemy;
    }

    public static boolean fightable(Entity entity, boolean players, boolean hostiles) {
        if (players && enemy(entity)) {
            return true;
        }
        return hostiles && entity instanceof Enemy && entity instanceof LivingEntity living && living.isAlive();
    }

    public static boolean armoured(LivingEntity entity) {
        return !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
            || !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
            || !entity.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
            || !entity.getItemBySlot(EquipmentSlot.FEET).isEmpty();
    }

    /** Armour points worn (lower = easier to hurt). */
    public static double armourPoints(LivingEntity entity) {
        return entity.getArmorValue();
    }

    /**
     * Sort key under the Combat module's priority mode, lower is better. {@code angle} is the angle off the crosshair in
     * degrees, {@code distance} the distance in blocks.
     */
    public static double rank(LivingEntity entity, double angle, double distance) {
        return switch (CombatSettings.priority()) {
            case Crosshair -> angle;
            case Closest -> distance;
            case LowestHealth -> health(entity);
            case LowestArmour -> armourPoints(entity) * 100.0 + angle;
        };
    }

    public static void hit(Entity entity) {
        if (enemy(entity)) {
            lastHitId = entity.getId();
            lastHitAt = System.currentTimeMillis();
            CombatState.dealt(entity);
        }
    }

    /** The player you last hit (for a few seconds) if still in range, otherwise the nearest enemy in range. */
    @Nullable
    public static Player current(Vec3 around, double range) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return null;
        }
        int tick = mc.player.tickCount;
        if (tick == cachedTick && range == cachedRange) {
            return cached;
        }
        Player found = System.currentTimeMillis() - lastHitAt < LAST_HIT_MS
            && mc.level.getEntity(lastHitId) instanceof Player last
            && enemy(last)
            && last.position().distanceTo(around) <= range
            ? last
            : nearest(around, range);
        cachedTick = tick;
        cachedRange = range;
        cached = found;
        return found;
    }

    @Nullable
    public static Player nearest(Vec3 around, double range) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        Player best = null;
        double bestDistance = range * range;
        for (Player player : mc.level.players()) {
            if (enemy(player)) {
                double distance = player.position().distanceToSqr(around);
                if (distance <= bestDistance) {
                    best = player;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    public static float health(LivingEntity entity) {
        return entity.getHealth() + entity.getAbsorptionAmount();
    }

    public static void reset() {
        lastHitId = -1;
        lastHitAt = 0L;
        cachedTick = -1;
        cached = null;
        CombatState.reset();
        AimArbiter.reset();
    }
}
