package com.chukl.farmfix;

import com.chukl.farmfix.config.FarmConfig;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Shared state and the rules for what gets hidden. Everything here must be cheap: it runs per entity per frame. */
public final class FarmFix {
    /** Farm mode is on right now. */
    public static volatile boolean active;
    public static volatile int entityCount;
    /** Counters for the on-screen status (reset every frame / second). */
    public static int hiddenThisFrame, hiddenLastFrame, spamBudgetLeft, particlesDropped, ticksSkipped, blockEntitiesHidden, beBudgetLeft, soundsThisTick, soundsDropped;
    private static int tickCounter;
    public static long gameTick;
    public static boolean flushing;
    public static int fpsNow, sectionsDelayed, loweredFrom;
    private static int frames, calm, cooldown;
    private static long fpsStamp;
    private static final Long2LongOpenHashMap lastBuilt = new Long2LongOpenHashMap();
    private static final LongOpenHashSet pending = new LongOpenHashSet();
    private static long lastDrainTick = -1;

    public static void startFrame() {
        frames++;
        long now = System.nanoTime();
        if (now - fpsStamp >= 1_000_000_000L) { fpsNow = frames; frames = 0; fpsStamp = now; }
        hiddenLastFrame = hiddenThisFrame;
        hiddenThisFrame = 0;
        spamBudgetLeft = FarmConfig.get().strength.entityBudget;
        beBudgetLeft = FarmConfig.get().strength.blockEntityBudget;
    }

    public static boolean isSpam(Entity e) {
        // everything that is not a living thing: items, TNT, falling blocks, XP, arrows, minecarts, boats, item frames...
        return !(e instanceof LivingEntity);
    }

    /** True if this entity should not be drawn this frame. camX/Y/Z is the camera position. */
    public static boolean hideEntity(Entity e, double camX, double camY, double camZ) {
        if (!active || e instanceof Player) return false;
        FarmConfig c = FarmConfig.get();
        double dx = e.getX() - camX, dy = e.getY() - camY, dz = e.getZ() - camZ;
        double d2 = dx * dx + dy * dy + dz * dz;
        double r = c.strength.entityRange;
        if (isSpam(e)) {
            if (d2 > r * r) { hiddenThisFrame++; return true; }
            if (d2 > 36.0) {                         // closer than 6 blocks is always drawn
                if (spamBudgetLeft <= 0) { hiddenThisFrame++; return true; }
                spamBudgetLeft--;
            }
            return false;
        }
        if (c.hideFarMobs) {
            double mr = r * 1.6;
            if (d2 > mr * mr) { hiddenThisFrame++; return true; }
        }
        return false;
    }

    /** Client-side physics for far items/TNT/orbs is wasted work: skip it. */
    public static boolean skipTick(Entity e) {
        FarmConfig c = FarmConfig.get();
        if (!active || !c.skipFarTicks || e instanceof Player || e.isPassenger()) return false;
        if (!isSpam(e) && !c.hideFarMobs) return false;
        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        if (cam == null) return false;
        double r = FarmConfig.get().strength.entityRange * 1.25;
        if (e.distanceToSqr(cam) > r * r) { ticksSkipped++; return true; }
        return false;
    }

    public static boolean hideBlockEntityAt(double x, double y, double z) {
        if (!active || !FarmConfig.get().hideFarBlockEntities) return false;
        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        if (cam == null) return false;
        double r = FarmConfig.get().strength.blockEntityRange;
        double dx = x - cam.getX(), dy = y - cam.getY(), dz = z - cam.getZ();
        double d2 = dx * dx + dy * dy + dz * dz;
        if (d2 > r * r) { blockEntitiesHidden++; return true; }
        if (d2 > 64.0) {                        // moving pistons, spawners, chests... limit how many are drawn per frame
            if (beBudgetLeft <= 0) { blockEntitiesHidden++; return true; }
            beBudgetLeft--;
        }
        return false;
    }

    /** World sounds (pistons, hoppers, droppers, explosions). Far ones are dropped and busy ticks are rate limited. */
    public static boolean dropSound(double x, double y, double z) {
        FarmConfig c = FarmConfig.get();
        if (!active || !c.limitSounds) return false;
        Entity cam = Minecraft.getInstance().getCameraEntity();
        if (cam == null) return false;
        double dx = x - cam.getX(), dy = y - cam.getY(), dz = z - cam.getZ();
        double d2 = dx * dx + dy * dy + dz * dz;
        if (d2 < 100.0) return false;           // closer than 10 blocks is always heard
        double r = c.strength.entityRange * 1.5;
        if (d2 > r * r || ++soundsThisTick > c.strength.soundsPerTick) { soundsDropped++; return true; }
        return false;
    }

    /**
     * Chunk sections far from you: a block change would rebuild the mesh at once. Redstone farms change blocks every
     * tick, so instead each far section may rebuild at most once per interval; extra requests wait in a queue.
     */
    public static boolean delaySection(int sx, int sy, int sz) {
        if (flushing || !active) return false;
        FarmConfig c = FarmConfig.get();
        if (!c.slowFarChunks) return false;
        Entity cam = Minecraft.getInstance().getCameraEntity();
        if (cam == null) return false;
        double dx = sx * 16 + 8 - cam.getX(), dy = sy * 16 + 8 - cam.getY(), dz = sz * 16 + 8 - cam.getZ();
        double near = c.strength.chunkNear;
        if (dx * dx + dy * dy + dz * dz <= near * near) return false;
        long key = SectionPos.asLong(sx, sy, sz);
        long last = lastBuilt.getOrDefault(key, Long.MIN_VALUE / 2);
        if (gameTick - last >= c.strength.rebuildTicks) { lastBuilt.put(key, gameTick); return false; }
        pending.add(key);
        sectionsDelayed++;
        return true;
    }

    /** Sections whose waiting time is over (all of them when farm mode is off, so nothing stays out of date). */
    public static long[] drainDue(int max) {
        if (pending.isEmpty() || lastDrainTick == gameTick) return null;
        lastDrainTick = gameTick;
        int interval = FarmConfig.get().strength.rebuildTicks;
        long[] out = new long[Math.min(max, pending.size())];
        int n = 0;
        LongIterator it = pending.iterator();
        while (it.hasNext() && n < out.length) {
            long k = it.nextLong();
            if (!active || gameTick - lastBuilt.getOrDefault(k, Long.MIN_VALUE / 2) >= interval) {
                it.remove();
                lastBuilt.put(k, gameTick);
                out[n++] = k;
            }
        }
        if (lastBuilt.size() > 30000) lastBuilt.clear();
        if (n == 0) return null;
        return n == out.length ? out : java.util.Arrays.copyOf(out, n);
    }

    private static void renderDistanceLogic(Minecraft mc, FarmConfig c) {
        if (mc.options == null) return;
        int cur = mc.options.renderDistance().get();
        if (loweredFrom == 0 && c.savedRenderDistance > 0 && mc.level != null) {      // game was closed while lowered
            mc.options.renderDistance().set(c.savedRenderDistance);
            c.savedRenderDistance = 0; c.save();
            return;
        }
        if (cooldown > 0) cooldown--;
        if (!active || !c.enabled) {
            if (loweredFrom > 0 && ++calm > 10) {                                         // about 5 s away from the farm
                mc.options.renderDistance().set(loweredFrom);
                loweredFrom = 0; c.savedRenderDistance = 0; calm = 0; c.save();
            }
            return;
        }
        calm = 0;
        if (!c.autoRenderDistance || cooldown > 0 || fpsNow <= 0 || fpsNow >= c.targetFps || cur <= 6) return;
        if (loweredFrom == 0) { loweredFrom = cur; c.savedRenderDistance = cur; c.save(); }
        mc.options.renderDistance().set(Math.max(6, cur - 2));
        cooldown = 8;                                                                      // wait about 4 s before lowering again
    }

    /** Called every client tick. Decides if farm mode is on (with a gap so it does not flicker). */
    public static void clientTick(Minecraft mc) {
        FarmConfig c = FarmConfig.get();
        ClientLevel level = mc.level;
        gameTick++;
        if (level == null) {
            active = false;
            if (loweredFrom > 0 && mc.options != null) { mc.options.renderDistance().set(loweredFrom); loweredFrom = 0; c.savedRenderDistance = 0; c.save(); }
            return;
        }
        if (!c.enabled) { active = false; return; }
        soundsThisTick = 0;
        if (++tickCounter % 10 != 0) return;
        int n = level.getEntityCount();
        entityCount = n;
        boolean auto = c.autoMode && (active ? n >= c.autoThreshold * 0.7 : n >= c.autoThreshold);
        active = c.manualOn || auto;
        renderDistanceLogic(mc, c);
        if (tickCounter % 200 == 0) { particlesDropped = 0; ticksSkipped = 0; blockEntitiesHidden = 0; sectionsDelayed = 0; soundsDropped = 0; }
    }

    private FarmFix() { }
}
