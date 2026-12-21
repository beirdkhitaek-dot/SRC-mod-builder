package dev.gooba.addon.modules;

import dev.gooba.addon.GoobaDAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;

/**
 * Gooba Free Look: the mouse turns the camera around you while your body keeps facing and walking the same way.
 * Features: third person, scroll zoom, zoom animation, smooth look, ease back, hold key, camera clip.
 */
public class GoobaFreeLook extends Module {
    private static GoobaFreeLook INSTANCE;

    private enum Phase { IDLE, LOOKING, RETURNING }

    private final SettingGroup sg = settings.getDefaultGroup();

    private final Setting<Boolean> cameraClip = sg.add(new BoolSetting.Builder()
        .name("camera-clip").description("On = walls push the camera in (normal). Off = the camera goes through walls.")
        .defaultValue(true).build());
    private final Setting<Boolean> thirdPerson = sg.add(new BoolSetting.Builder()
        .name("third-person").description("Switch to third person while looking around, and back after.")
        .defaultValue(true).build());
    private final Setting<Boolean> scrollZoom = sg.add(new BoolSetting.Builder()
        .name("scroll-zoom").description("Mouse wheel moves the camera closer or further while looking (third person).")
        .defaultValue(true).build());
    private final Setting<Boolean> zoomAnimation = sg.add(new BoolSetting.Builder()
        .name("zoom-animation").description("The camera glides out from first person instead of jumping.")
        .defaultValue(true).build());
    private final Setting<Boolean> smoothLook = sg.add(new BoolSetting.Builder()
        .name("smooth-look").description("Softens camera movement.").defaultValue(false).build());
    private final Setting<Double> smoothness = sg.add(new DoubleSetting.Builder()
        .name("smoothness").description("Lower = snappier, higher = softer.")
        .defaultValue(0.05).min(0.02).max(0.3).sliderRange(0.02, 0.3).visible(smoothLook::get).build());
    private final Setting<Boolean> easeBack = sg.add(new BoolSetting.Builder()
        .name("ease-back").description("The camera swings smoothly back behind you when you turn it off.")
        .defaultValue(true).build());
    private final Setting<Double> easeBackTime = sg.add(new DoubleSetting.Builder()
        .name("ease-back-time").description("Seconds the swing back takes.")
        .defaultValue(0.25).min(0.05).max(1.0).sliderRange(0.05, 1.0).visible(easeBack::get).build());
    private final Setting<Boolean> holdKey = sg.add(new BoolSetting.Builder()
        .name("hold-key").description("Only look while the module's keybind is held down. Set a keybind for this module first.")
        .defaultValue(false).build());

    private Phase phase = Phase.IDLE;
    private float aimYaw, aimPitch, shownYaw, shownPitch;
    private float zoom = 1f, zoomTarget = 1f;
    private long lastFrame, returnStart;
    private boolean returnPrimed;
    private float retFromYaw, retFromPitch, retOffYaw, retOffPitch, retZoomFrom, retZoomTo;
    private Perspective saved, retPerspective;

    public GoobaFreeLook() {
        super(GoobaDAddon.CATEGORY, "gooba-free-look", "Look around without changing where you face or walk.");
        INSTANCE = this;
    }

    public static GoobaFreeLook get() { return INSTANCE; }

    /** True while the mouse should turn the camera instead of the player. */
    public boolean capturesMouse() { return phase == Phase.LOOKING && mc.player != null; }
    public boolean controlsCamera() { return phase != Phase.IDLE; }
    public boolean clipsWalls() { return cameraClip.get(); }
    public float zoom() { return phase == Phase.IDLE ? 1f : zoom; }

    public boolean wantsScroll() {
        return capturesMouse() && scrollZoom.get() && mc.options != null && !mc.options.getPerspective().isFirstPerson();
    }

    public void onScroll(double amount) {
        zoomTarget = MathHelper.clamp(zoomTarget * (float) Math.pow(0.88, amount), 0.3f, 8f);
    }

    public void addMouse(double dx, double dy) {
        aimYaw += (float) dx * 0.15f;
        aimPitch = MathHelper.clamp(aimPitch + (float) dy * 0.15f, -90f, 90f);
    }

    @Override
    public void onActivate() {
        if (mc.player == null || mc.options == null) return;
        Perspective now = mc.options.getPerspective();
        float yaw, pitch;
        if (phase == Phase.RETURNING) {
            yaw = shownYaw; pitch = shownPitch;
            saved = retPerspective;
            if (now.isFirstPerson()) zoom = zoomAnimation.get() ? 0.05f : 1f;
        } else {
            yaw = mc.player.getYaw(); pitch = mc.player.getPitch();
            saved = now;
            zoom = zoomAnimation.get() && now.isFirstPerson() ? 0.05f : 1f;
        }
        retPerspective = null;
        aimYaw = yaw;
        aimPitch = MathHelper.clamp(pitch, -90f, 90f);
        shownYaw = aimYaw;
        shownPitch = aimPitch;
        zoomTarget = 1f;
        lastFrame = 0;
        phase = Phase.LOOKING;
        if (thirdPerson.get()) mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
    }

    @Override
    public void onDeactivate() {
        if (phase != Phase.LOOKING) return;
        Perspective back = saved == null ? Perspective.FIRST_PERSON : saved;
        saved = null;
        if (easeBack.get() && mc.player != null && mc.options != null) {
            phase = Phase.RETURNING;
            returnStart = System.nanoTime();
            returnPrimed = false;
            retFromYaw = shownYaw;
            retFromPitch = shownPitch;
            retZoomFrom = zoom;
            retZoomTo = back.isFirstPerson() ? 0f : 1f;
            retPerspective = back;
            if (!back.isFirstPerson()) restore(back);
        } else {
            phase = Phase.IDLE;
            restore(back);
        }
    }

    private void restore(Perspective p) {
        if (p != null && mc.options != null && mc.options.getPerspective() != p) mc.options.setPerspective(p);
    }

    @EventHandler
    private void onTick(TickEvent.Post e) {
        if (mc.player == null || mc.options == null) return;
        if (phase == Phase.LOOKING) {
            if (holdKey.get() && keybind.isSet() && !keybind.isPressed()) { toggle(); return; }
            if (thirdPerson.get() && mc.options.getPerspective().isFirstPerson()) mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
    }

    /** Called every frame by the camera. Returns {yaw, pitch} to show, or null to use the normal camera. */
    public float[] frame(float baseYaw, float basePitch) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0f : Math.max(0f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;

        if (phase == Phase.LOOKING) {
            if (mc.player == null) { phase = Phase.IDLE; restore(saved); saved = null; return null; }
            if (smoothLook.get()) {
                float k = 1f - (float) Math.exp(-dt * 0.6f / smoothness.get().floatValue());
                shownYaw += (aimYaw - shownYaw) * k;
                shownPitch += (aimPitch - shownPitch) * k;
            } else { shownYaw = aimYaw; shownPitch = aimPitch; }
            zoom += (zoomTarget - zoom) * (1f - (float) Math.exp(-12f * dt));
            return new float[]{shownYaw, shownPitch};
        }
        if (phase != Phase.RETURNING) return null;

        if (!returnPrimed) {
            retOffYaw = MathHelper.wrapDegrees(retFromYaw - baseYaw);
            retOffPitch = retFromPitch - basePitch;
            returnPrimed = true;
        }
        float dur = easeBackTime.get().floatValue();
        float k = (now - returnStart) / 1.0e9f / dur;
        if (k >= 1f) {
            phase = Phase.IDLE;
            restore(retPerspective);
            retPerspective = null;
            return null;
        }
        float e = k <= 0 ? 0 : k * k * (3f - 2f * k);
        zoom = retZoomFrom + (retZoomTo - retZoomFrom) * e;
        if (retPerspective != null && retPerspective.isFirstPerson() && zoom < 0.08f) {
            phase = Phase.IDLE;
            restore(retPerspective);
            retPerspective = null;
            return null;
        }
        shownYaw = baseYaw + retOffYaw * (1f - e);
        shownPitch = MathHelper.clamp(basePitch + retOffPitch * (1f - e), -90f, 90f);
        return new float[]{shownYaw, shownPitch};
    }
}
