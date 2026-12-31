package com.jfant.specter.pvp;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * What the current fight looks like, kept in one place for the macros: who you are fighting, the damage trail on them,
 * totem pops per player, damage you dealt and took, hits and time in combat. A fight ends after {@link #QUIET_MS} without
 * a hit either way; the next hit starts a new session with clean counts. Ported from Specter's {@code pvp.CombatState},
 * subscribed on Meteor's event bus.
 */
public final class CombatState {
    public static final long QUIET_MS = 15000L;
    public static final int TRAIL = 5;

    private static boolean subscribed;
    private static int session;
    private static long startedAt;
    private static long lastActivity;
    private static final Map<UUID, Integer> POPS = new HashMap<>();
    private static final float[] trailAmount = new float[TRAIL];
    private static final long[] trailAt = new long[TRAIL];
    private static int trailHead;
    private static int version;
    private static int trailId = -1;
    private static float trailHealth = Float.NaN;
    private static float myHealth = Float.NaN;
    private static float dealt;
    private static float taken;
    private static int hits;
    private static int swings;

    private CombatState() {
    }

    /** Starts listening; safe to call from several modules. */
    public static synchronized void ensure() {
        if (!subscribed) {
            subscribed = true;
            MeteorClient.EVENT_BUS.subscribe(CombatState.class);
        }
    }

    /** Changes whenever the damage trail or the session changes. */
    public static int version() {
        return version * 31 + session;
    }

    public static int session() {
        return session;
    }

    public static boolean inCombat() {
        return lastActivity != 0L && System.currentTimeMillis() - lastActivity < QUIET_MS;
    }

    public static long seconds() {
        return startedAt == 0L ? 0L : (System.currentTimeMillis() - startedAt) / 1000L;
    }

    public static float damageDealt() {
        return dealt;
    }

    public static float damageTaken() {
        return taken;
    }

    public static int hits() {
        return hits;
    }

    public static int pops(Player player) {
        return POPS.getOrDefault(player.getUUID(), 0);
    }

    /** Number of recent damage ticks on the tracked target (newest first through {@link #trailAmount(int)}). */
    public static int trailSize() {
        int n = 0;
        long now = System.currentTimeMillis();
        for (int i = 0; i < TRAIL; i++) {
            if (trailAmount[i] > 0.0F && now - trailAt[i] < 6000L) {
                n++;
            }
        }
        return n;
    }

    /** i-th newest damage amount still fresh, or 0. */
    public static float trailAmount(int i) {
        int index = Math.floorMod(trailHead - 1 - i, TRAIL);
        return System.currentTimeMillis() - trailAt[index] < 6000L ? trailAmount[index] : 0.0F;
    }

    /** 1 right after the damage, down to 0 as it ages out. */
    public static float trailFresh(int i) {
        int index = Math.floorMod(trailHead - 1 - i, TRAIL);
        long age = System.currentTimeMillis() - trailAt[index];
        return trailAmount[index] <= 0.0F ? 0.0F : Math.max(0.0F, 1.0F - age / 6000.0F);
    }

    public static void dealt(Entity target) {
        activity();
        swings++;
        if (target.getId() != trailId) {
            trackTrail(target);
        }
    }

    private static void trackTrail(Entity target) {
        trailId = target.getId();
        trailHealth = target instanceof LivingEntity living ? Targets.health(living) : Float.NaN;
        Arrays.fill(trailAmount, 0.0F);
    }

    private static void activity() {
        long now = System.currentTimeMillis();
        if (lastActivity == 0L || now - lastActivity >= QUIET_MS) {
            session++;
            startedAt = now;
            POPS.clear();
            dealt = taken = 0.0F;
            hits = swings = 0;
            Arrays.fill(trailAmount, 0.0F);
        }
        lastActivity = now;
    }

    @EventHandler
    private static void onTick(TickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) {
            return;
        }
        float mine = Targets.health(me);
        if (!Float.isNaN(myHealth) && mine < myHealth - 0.01F) {
            activity();
            taken += myHealth - mine;
        }
        myHealth = mine;

        if (trailId != -1 && mc.level.getEntity(trailId) instanceof LivingEntity target && target.isAlive()) {
            float now = Targets.health(target);
            if (!Float.isNaN(trailHealth) && now < trailHealth - 0.01F && System.currentTimeMillis() - lastActivity < 2000L) {
                float amount = trailHealth - now;
                trailAmount[trailHead] = amount;
                trailAt[trailHead] = System.currentTimeMillis();
                trailHead = (trailHead + 1) % TRAIL;
                version++;
                dealt += amount;
                hits++;
            }
            trailHealth = now;
        }
    }

    @EventHandler
    private static void onPacket(PacketEvent.Receive event) {
        if (event.packet instanceof ClientboundEntityEventPacket packet) {
            byte status = packet.getEventId();
            if (status == 35 || status == 3) {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> {
                    if (mc.level != null && packet.getEntity(mc.level) instanceof Player player) {
                        if (status == 35) {
                            // 35 = totem of undying used
                            POPS.merge(player.getUUID(), 1, Integer::sum);
                            if (player != mc.player) {
                                activity();
                            }
                        } else {
                            // 3 = death
                            POPS.remove(player.getUUID());
                            if (player.getId() == trailId) {
                                trailId = -1;
                            }
                        }
                    }
                });
            }
        }
    }

    public static void reset() {
        session = 0;
        startedAt = lastActivity = 0L;
        POPS.clear();
        Arrays.fill(trailAmount, 0.0F);
        trailId = -1;
        trailHealth = myHealth = Float.NaN;
        dealt = taken = 0.0F;
        hits = swings = 0;
    }
}
