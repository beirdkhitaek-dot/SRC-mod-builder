package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class AimAssistModule extends Module {
    public final SliderSetting range = addSetting(new SliderSetting(
            "Range", "Assist any target within this distance", 4.0, 1.0, 8.0, 0.5, "m"));
    public final SliderSetting speed = addSetting(new SliderSetting(
            "Speed", "How fast the aim is pulled (higher = snappier)", 4.0, 1.0, 10.0, 1.0));
    public final SliderSetting smoothness = addSetting(new SliderSetting(
            "Smoothness", "How eased / human the pull is (higher = smoother)", 6.0, 1.0, 10.0, 1.0));
    public final ModeSetting targetPart = addSetting(new ModeSetting(
            "Target", "Which part of the target to aim at", "Body", "Head", "Body", "Feet", "Nearest"));
    public final SliderSetting fov = addSetting(new SliderSetting(
            "FOV", "Only assist within this facing cone (180 = all around)", 180.0, 10.0, 180.0, 5.0, "°"));
    public final BooleanSetting vertical = addSetting(new BooleanSetting(
            "Vertical", "Also correct pitch (up/down), not just yaw", true));
    public final BooleanSetting players = addSetting(new BooleanSetting("Players", "Target other players", true));
    public final BooleanSetting hostiles = addSetting(new BooleanSetting("Hostiles", "Target hostile mobs", false));
    public final BooleanSetting passive = addSetting(new BooleanSetting("Passive", "Target passive mobs", false));
    public final BooleanSetting invisibles = addSetting(new BooleanSetting(
            "Invisibles", "Also target invisible entities", false));
    public final BooleanSetting wallCheck = addSetting(new BooleanSetting(
            "Wall Check", "Only assist targets you can actually see", false));
    public final BooleanSetting alwaysActive = addSetting(new BooleanSetting(
            "Always Active", "Assist all the time — off = only while attacking (holding left-click)", true));
    public final BooleanSetting sticky = addSetting(new BooleanSetting(
            "Sticky Target", "Keep one target until it leaves range", true));

    private final Logic logic = new Logic();

    public AimAssistModule() {
        super("Aim Assist", "Legit aim assist — smoothly pulls toward targets in range", Category.COMBAT);
    }

    @Override
    protected void onDisable() {
        logic.reset();
    }

    public double[] computePixels(double dt, double userDX, double userDY) {
        return logic.computePixels(this, dt, userDX, userDY);
    }

    /** Aim math kept with the module (formerly AimAssistLogic / AimAssistCompute). */
    private static final class Logic {
        private double residualX;
        private double residualY;
        private LivingEntity currentTarget;
        private final Random random = new Random();

        void reset() {
            residualX = 0.0;
            residualY = 0.0;
            currentTarget = null;
        }

        double[] computePixels(AimAssistModule m, double dt, double userDX, double userDY) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null) {
                currentTarget = null;
                return null;
            }
            if (!m.alwaysActive.get() && !mc.options.keyAttack.isDown()) {
                currentTarget = null;
                return null;
            }

            Vec3 eye = mc.player.getEyePosition();
            LivingEntity target = selectTarget(m, mc, eye);
            if (target == null) {
                currentTarget = null;
                return null;
            }

            currentTarget = target;
            float[] rot = rotationsTo(eye, aimPoint(m, target, eye));
            double yawDiff = Mth.wrapDegrees(rot[0] - mc.player.getYRot());
            double pitchDiff = m.vertical.get() ? rot[1] - mc.player.getXRot() : 0.0;
            if (Math.abs(yawDiff) < 0.35 && Math.abs(pitchDiff) < 0.35) {
                return null;
            }

            double rate = (11.0 - m.smoothness.get()) * 3.0;
            double frac = 1.0 - Math.exp(-rate * dt);
            double maxStep = (40.0 + m.speed.get() * 80.0) * dt;
            double applyYaw = clampStep(yawDiff * frac * jitter(), maxStep);
            double applyPitch = clampStep(pitchDiff * frac * 0.85 * jitter(), maxStep);
            double userMag = Math.abs(userDX) + Math.abs(userDY);
            double yield = 1.0 / (1.0 + userMag * 0.02);
            applyYaw *= yield;
            applyPitch *= yield;
            double e = mc.options.sensitivity().get() * 0.6 + 0.2;
            double degPerPixel = e * e * e * 1.2;
            if (degPerPixel <= 1.0E-6) {
                return null;
            }

            double pxX = applyYaw / degPerPixel;
            double pxY = applyPitch / degPerPixel;
            if (mc.options.invertMouseX().get()) {
                pxX = -pxX;
            }
            if (mc.options.invertMouseY().get()) {
                pxY = -pxY;
            }

            residualX += pxX;
            residualY += pxY;
            long stepX = (long) residualX;
            long stepY = (long) residualY;
            residualX -= stepX;
            residualY -= stepY;
            return stepX == 0L && stepY == 0L ? null : new double[] {stepX, stepY};
        }

        private double jitter() {
            return 0.9 + random.nextDouble() * 0.2;
        }

        private static double clampStep(double v, double max) {
            return Math.max(-max, Math.min(max, v));
        }

        private LivingEntity selectTarget(AimAssistModule m, Minecraft mc, Vec3 eye) {
            float maxRange = m.range.getFloat();
            if (m.sticky.get() && currentTarget != null && isValid(m, mc, currentTarget, maxRange, eye)) {
                return currentTarget;
            }

            LivingEntity best = null;
            double bestDistSq = (double) maxRange * maxRange;
            AABB area = mc.player.getBoundingBox().inflate(maxRange);

            for (LivingEntity entity : mc.level.getEntitiesOfClass(LivingEntity.class, area)) {
                if (isValid(m, mc, entity, maxRange, eye)) {
                    double distSq = eye.distanceToSqr(entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0));
                    if (distSq <= bestDistSq) {
                        bestDistSq = distSq;
                        best = entity;
                    }
                }
            }

            return best;
        }

        private boolean isValid(AimAssistModule m, Minecraft mc, LivingEntity entity, float maxRange, Vec3 eye) {
            if (entity == mc.player || !entity.isAlive() || entity.isRemoved()) {
                return false;
            }
            if (entity instanceof ArmorStand) {
                return false;
            }
            if (!m.invisibles.get() && entity.isInvisible()) {
                return false;
            }
            if (!matchesFilter(m, entity)) {
                return false;
            }
            if (mc.player.distanceTo(entity) > maxRange) {
                return false;
            }
            if (m.fov.getFloat() < 180.0F && angleTo(m, mc, eye, entity) > m.fov.getFloat() * 0.5F) {
                return false;
            }
            return !m.wallCheck.get() || hasLineOfSight(mc, entity);
        }

        private boolean matchesFilter(AimAssistModule m, Entity entity) {
            if (entity instanceof Player) {
                return m.players.get();
            }
            if (entity instanceof Monster) {
                return m.hostiles.get();
            }
            return entity instanceof Animal && m.passive.get();
        }

        private float angleTo(AimAssistModule m, Minecraft mc, Vec3 eye, LivingEntity entity) {
            float[] r = rotationsTo(eye, aimPoint(m, entity, eye));
            float dy = Math.abs(Mth.wrapDegrees(r[0] - mc.player.getYRot()));
            float dp = Math.abs(r[1] - mc.player.getXRot());
            return (float) Math.sqrt(dy * dy + dp * dp);
        }

        private static boolean hasLineOfSight(Minecraft mc, LivingEntity entity) {
            Vec3 from = mc.player.getEyePosition();
            Vec3 to = entity.getEyePosition();
            return mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player))
                    .getType() == HitResult.Type.MISS;
        }

        private Vec3 aimPoint(AimAssistModule m, LivingEntity target, Vec3 eye) {
            return switch (m.targetPart.get()) {
                case "Head" -> target.getEyePosition();
                case "Feet" -> target.position();
                case "Nearest" -> {
                    AABB box = target.getBoundingBox();
                    yield new Vec3(
                            Mth.clamp(eye.x, box.minX, box.maxX),
                            Mth.clamp(eye.y, box.minY, box.maxY),
                            Mth.clamp(eye.z, box.minZ, box.maxZ));
                }
                default -> target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            };
        }

        private static float[] rotationsTo(Vec3 from, Vec3 to) {
            double dx = to.x - from.x;
            double dy = to.y - from.y;
            double dz = to.z - from.z;
            double dist = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
            float pitch = (float) (-Math.toDegrees(Math.atan2(dy, dist)));
            return new float[] {yaw, pitch};
        }
    }
}
