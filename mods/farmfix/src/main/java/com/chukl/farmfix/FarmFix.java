package com.chukl.farmfix;

import com.chukl.farmfix.config.FarmConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

/** Shared state and the rules for what gets hidden. Everything here must be cheap: it runs per entity per frame. */
public final class FarmFix {
    /** Farm mode is on right now. */
    public static volatile boolean active;
    public static volatile int entityCount;
    /** Counters for the on-screen status (reset every frame / second). */
    public static int hiddenThisFrame, hiddenLastFrame, spamBudgetLeft, particlesDropped, ticksSkipped, blockEntitiesHidden;
    private static int tickCounter;

    public static void startFrame() {
        hiddenLastFrame = hiddenThisFrame;
        hiddenThisFrame = 0;
        spamBudgetLeft = FarmConfig.get().strength.entityBudget;
    }

    public static boolean isSpam(Entity e) {
        return e instanceof ItemEntity || e instanceof PrimedTnt || e instanceof FallingBlockEntity
            || e instanceof ExperienceOrb || e instanceof Projectile;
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
        if (!active || !FarmConfig.get().skipFarTicks || !isSpam(e) || e.isPassenger()) return false;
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
        if (dx * dx + dy * dy + dz * dz > r * r) { blockEntitiesHidden++; return true; }
        return false;
    }

    /** Called every client tick. Decides if farm mode is on (with a gap so it does not flicker). */
    public static void clientTick(Minecraft mc) {
        FarmConfig c = FarmConfig.get();
        ClientLevel level = mc.level;
        if (level == null || !c.enabled) { active = false; return; }
        if (++tickCounter % 10 != 0) return;
        int n = level.getEntityCount();
        entityCount = n;
        boolean auto = c.autoMode && (active ? n >= c.autoThreshold * 0.7 : n >= c.autoThreshold);
        active = c.manualOn || auto;
        if (tickCounter % 200 == 0) { particlesDropped = 0; ticksSkipped = 0; blockEntitiesHidden = 0; }
    }

    private FarmFix() { }
}
