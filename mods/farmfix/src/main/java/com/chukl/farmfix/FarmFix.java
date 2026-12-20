package com.chukl.farmfix;

import com.chukl.farmfix.config.FarmConfig;
import net.minecraft.client.Minecraft;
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

    public static void startFrame() {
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

    /** Called every client tick. Decides if farm mode is on (with a gap so it does not flicker). */
    public static void clientTick(Minecraft mc) {
        FarmConfig c = FarmConfig.get();
        ClientLevel level = mc.level;
        if (level == null || !c.enabled) { active = false; return; }
        soundsThisTick = 0;
        if (++tickCounter % 10 != 0) return;
        int n = level.getEntityCount();
        entityCount = n;
        boolean auto = c.autoMode && (active ? n >= c.autoThreshold * 0.7 : n >= c.autoThreshold);
        active = c.manualOn || auto;
        if (tickCounter % 200 == 0) { particlesDropped = 0; ticksSkipped = 0; blockEntitiesHidden = 0; }
    }

    private FarmFix() { }
}
