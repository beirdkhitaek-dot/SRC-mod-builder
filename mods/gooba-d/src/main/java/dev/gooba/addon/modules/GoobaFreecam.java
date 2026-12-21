package dev.gooba.addon.modules;

import dev.gooba.addon.GoobaDAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Gooba Freecam: a detached camera you fly with WASD / Space / Shift while your body stands still.
 * Mouse wheel changes the fly speed.
 */
public class GoobaFreecam extends Module {
    private static GoobaFreecam INSTANCE;

    private final SettingGroup sg = settings.getDefaultGroup();

    private final Setting<Double> speed = sg.add(new DoubleSetting.Builder()
        .name("speed").description("Fly speed. The mouse wheel changes it too.")
        .defaultValue(2.0).min(0.1).max(1000).sliderRange(0.1, 20).build());
    private final Setting<Double> verticalSpeed = sg.add(new DoubleSetting.Builder()
        .name("vertical-speed").description("Up/down speed compared to normal speed.")
        .defaultValue(1.0).min(0.2).max(5).sliderRange(0.2, 5).build());
    private final Setting<Boolean> smoothing = sg.add(new BoolSetting.Builder()
        .name("smoothing").description("Gentle start and stop when flying.").defaultValue(true).build());
    private final Setting<Boolean> showOwnBody = sg.add(new BoolSetting.Builder()
        .name("show-own-body").description("See your own character while the camera is away.").defaultValue(true).build());
    private final Setting<Boolean> showHands = sg.add(new BoolSetting.Builder()
        .name("show-hands").description("Keep your hand and held item on screen.").defaultValue(true).build());
    private final Setting<Double> lookSensitivity = sg.add(new DoubleSetting.Builder()
        .name("look-sensitivity").description("Mouse speed for the free camera.")
        .defaultValue(0.5).min(0.1).max(2).sliderRange(0.1, 2).build());
    private final Setting<Double> lookSmoothing = sg.add(new DoubleSetting.Builder()
        .name("look-smoothing").description("0 = instant. Higher = softer camera turning.")
        .defaultValue(0.06).min(0).max(0.4).sliderRange(0, 0.4).build());
    private final Setting<Double> scrollStep = sg.add(new DoubleSetting.Builder()
        .name("scroll-step").description("How much each mouse wheel click changes the speed (0.15 = 15%).")
        .defaultValue(0.15).min(0.05).max(0.5).sliderRange(0.05, 0.5).build());

    private boolean detached;
    private double x, y, z, px, py, pz, vx, vy, vz;
    private float yaw, pitch, pyaw, ppitch, tYaw, tPitch;
    private boolean savedCulling;

    public GoobaFreecam() {
        super(GoobaDAddon.CATEGORY, "gooba-freecam", "Fly a camera around while your body stays put. Mouse wheel = speed.");
        INSTANCE = this;
    }

    public static GoobaFreecam get() { return INSTANCE; }
    public boolean detached() { return isActive() && detached; }
    public boolean showBody() { return showOwnBody.get(); }
    public boolean showHands() { return showHands.get(); }

    @Override
    public void onActivate() {
        if (mc.player == null) { detached = false; return; }
        Vec3d eye = mc.player.getEyePos();
        x = px = eye.x; y = py = eye.y; z = pz = eye.z;
        yaw = pyaw = tYaw = mc.player.getYaw();
        pitch = ppitch = tPitch = mc.player.getPitch();
        vx = vy = vz = 0;
        savedCulling = mc.chunkCullingEnabled;
        mc.chunkCullingEnabled = false; // chunks behind walls stay drawn while the camera moves
        detached = true;
    }

    @Override
    public void onDeactivate() {
        detached = false;
        mc.chunkCullingEnabled = savedCulling;
        if (mc.worldRenderer != null) mc.worldRenderer.scheduleTerrainUpdate();
    }

    public void turn(double dx, double dy, double sens) {
        tYaw += (float) (dx * sens * lookSensitivity.get() * 0.15);
        tPitch = MathHelper.clamp(tPitch + (float) (dy * sens * lookSensitivity.get() * 0.15), -90f, 90f);
    }

    public boolean scroll(double amount) {
        if (!detached() || amount == 0) return false;
        double f = 1.0 + scrollStep.get();
        speed.set(MathHelper.clamp(amount > 0 ? speed.get() * f : speed.get() / f, 0.1, 1000));
        return true;
    }

    @EventHandler
    private void onTick(TickEvent.Pre e) {
        if (!detached || mc.player == null) return;
        px = x; py = y; pz = z; pyaw = yaw; ppitch = pitch;

        double k = lookSmoothing.get() <= 0 ? 1.0 : Math.min(1.0, 0.05 / lookSmoothing.get());
        yaw += (float) ((tYaw - yaw) * k);
        pitch += (float) ((tPitch - pitch) * k);

        double fw = 0, sd = 0, vt = 0;
        if (mc.currentScreen == null) {
            GameOptions o = mc.options;
            fw = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
            sd = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
            vt = (o.jumpKey.isPressed() ? 1 : 0) - (o.sneakKey.isPressed() ? 1 : 0);
        }
        double sprint = mc.options.sprintKey.isPressed() ? 1.25 : 1.0;
        double s = speed.get() * sprint * (smoothing.get() ? 0.5 : 1.0);
        double r = Math.toRadians(yaw);
        double tx = (-Math.sin(r) * fw + Math.cos(r) * sd) * s;
        double ty = vt * s * verticalSpeed.get();
        double tz = (Math.cos(r) * fw + Math.sin(r) * sd) * s;
        boolean moving = fw != 0 || sd != 0 || vt != 0;
        double ease = smoothing.get() ? (moving ? 0.45 : 0.28) : 1.0;
        vx += (tx - vx) * ease; vy += (ty - vy) * ease; vz += (tz - vz) * ease;
        if (!moving && Math.abs(vx) + Math.abs(vy) + Math.abs(vz) < 1.0E-4) vx = vy = vz = 0;
        x += vx; y += vy; z += vz;
    }

    public Vec3d pos(float t) {
        return new Vec3d(MathHelper.lerp((double) t, px, x), MathHelper.lerp((double) t, py, y), MathHelper.lerp((double) t, pz, z));
    }
    public float yaw(float t) { return MathHelper.lerp(t, pyaw, yaw); }
    public float pitch(float t) { return MathHelper.lerp(t, ppitch, pitch); }
}
