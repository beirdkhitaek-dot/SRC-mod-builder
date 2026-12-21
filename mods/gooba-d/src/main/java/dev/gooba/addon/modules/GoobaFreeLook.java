package dev.gooba.addon.modules;

import dev.gooba.addon.GoobaDAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;

/** Gooba Free Look: the mouse turns the camera around you while your body keeps facing and walking the same way. */
public class GoobaFreeLook extends Module {
    private static GoobaFreeLook INSTANCE;

    private final SettingGroup sg = settings.getDefaultGroup();

    private final Setting<Boolean> thirdPerson = sg.add(new BoolSetting.Builder()
        .name("third-person").description("Switch to third person while looking around, and back when you turn it off.")
        .defaultValue(true).build());

    private final Setting<Boolean> throughWalls = sg.add(new BoolSetting.Builder()
        .name("camera-through-walls").description("The camera does not get pushed in by walls behind you.")
        .defaultValue(false).build());

    private float camYaw, camPitch;
    private Perspective saved;

    public GoobaFreeLook() {
        super(GoobaDAddon.CATEGORY, "gooba-free-look", "Look around without changing where you face or walk.");
        INSTANCE = this;
    }

    public static GoobaFreeLook get() { return INSTANCE; }

    public boolean looking() { return isActive() && mc.player != null; }

    public boolean wallsIgnored() { return looking() && throughWalls.get(); }

    public float camYaw() { return camYaw; }
    public float camPitch() { return camPitch; }

    public void turn(double dx, double dy) {
        camYaw += (float) dx * 0.15f;
        camPitch = MathHelper.clamp(camPitch + (float) dy * 0.15f, -90f, 90f);
    }

    @Override
    public void onActivate() {
        if (mc.player == null) return;
        camYaw = mc.player.getYaw();
        camPitch = mc.player.getPitch();
        saved = mc.options.getPerspective();
        if (thirdPerson.get() && saved.isFirstPerson()) mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
    }

    @Override
    public void onDeactivate() {
        if (saved != null && mc.options != null) mc.options.setPerspective(saved);
        saved = null;
    }

    @EventHandler
    private void onTick(TickEvent.Post e) { /* keeps the module registered for events */ }
}
