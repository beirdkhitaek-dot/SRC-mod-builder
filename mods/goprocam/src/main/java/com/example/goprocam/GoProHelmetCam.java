package com.example.goprocam;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;

/**
 * GoPro helmet cam V2 - combat footage look. Forge 1.20.1, client only.
 * G = toggle. TACZ aware (reflection, no compile dependency).
 */
@Mod("goprocam")
public class GoProHelmetCam {

    static final KeyMapping TOGGLE = new KeyMapping("key.goprocam.toggle",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.goprocam");
    static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    static final Random RND = new Random();

    static boolean enabled = false;
    static boolean aiming = false;

    // helmet lag
    static float lagYaw, lagPitch, prevLagYaw, prevLagPitch;
    // camera state
    static float rollSmooth, moveShake, trauma, kick, prevKick;
    static float lowHealthPulse;
    static int recTicks, prevHurt;
    static boolean prevOnGround = true;
    static double prevVy;

    // TACZ reflection cache
    static Method fromLiving, getAiming;
    static boolean taczFailed = false;

    public GoProHelmetCam() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::onKeys);
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == Dist.CLIENT) {
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    private void onKeys(RegisterKeyMappingsEvent e) {
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == Dist.CLIENT) e.register(TOGGLE);
    }

    static boolean checkTaczAiming(LocalPlayer p) {
        if (taczFailed || !ModList.get().isLoaded("tacz")) return false;
        try {
            if (fromLiving == null) {
                Class<?> c = Class.forName("com.tacz.guns.api.entity.IGunOperator");
                fromLiving = c.getMethod("fromLivingEntity", LivingEntity.class);
                getAiming = c.getMethod("getSynIsAiming");
            }
            Object op = fromLiving.invoke(null, p);
            return (Boolean) getAiming.invoke(op);
        } catch (Throwable t) {
            taczFailed = true; // API differs in this TACZ version; stop trying
            return false;
        }
    }

    static boolean holdingTaczGun(LocalPlayer p) {
        var key = ForgeRegistries.ITEMS.getKey(p.getMainHandItem().getItem());
        return key != null && key.getNamespace().equals("tacz");
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;

        while (TOGGLE.consumeClick()) { enabled = !enabled; recTicks = 0; }
        if (!enabled) return;
        recTicks++;

        aiming = checkTaczAiming(p);

        // helmet lag: heavier trailing while sprinting, steady while aiming
        prevLagYaw = lagYaw;
        prevLagPitch = lagPitch;
        float follow = aiming ? 0.8f : (p.isSprinting() ? 0.25f : 0.35f);
        float dy = Mth.wrapDegrees(p.getYRot() - lagYaw);
        float dp = p.getXRot() - lagPitch;
        lagYaw += dy * follow;
        lagPitch += dp * follow;
        rollSmooth += (Mth.clamp(-dy * 0.18f, -5f, 5f) - rollSmooth) * 0.2f;

        // movement shake level
        boolean moving = p.walkDist != p.walkDistO;
        float target = p.isSprinting() ? 1f : (moving ? 0.4f : 0f);
        if (aiming) target *= 0.3f;
        moveShake += (target - moveShake) * 0.1f;

        // damage hit
        if (p.hurtTime > prevHurt) trauma = Math.min(1f, trauma + 0.6f);
        prevHurt = p.hurtTime;

        // landing impact
        boolean ground = p.onGround();
        if (ground && !prevOnGround && prevVy < -0.5) {
            trauma = Math.min(1f, trauma + Mth.clamp((float) -prevVy * 0.5f, 0.2f, 0.8f));
            kick = 3f;
        }
        prevOnGround = ground;
        prevVy = p.getDeltaMovement().y;

        // gunfire kick (crude: attack held with a TACZ gun)
        prevKick = kick;
        if (holdingTaczGun(p) && mc.options.keyAttack.isDown() && mc.screen == null) {
            trauma = Math.min(0.5f, trauma + 0.1f);
            kick = Math.min(2.5f, kick + 0.6f);
        }
        kick *= 0.75f;
        trauma = Math.max(0f, trauma - 0.04f);

        // low health: heavy breathing sway + red pulse
        if (p.getHealth() <= 6f) lowHealthPulse += 0.25f; else lowHealthPulse = 0f;
    }

    @SubscribeEvent
    public void onCamera(ViewportEvent.ComputeCameraAngles ev) {
        if (!enabled) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !mc.options.getCameraType().isFirstPerson()) return;

        float pt = (float) ev.getPartialTick();
        float t = p.tickCount + pt;

        float yawOff = Mth.wrapDegrees(Mth.lerp(pt, prevLagYaw, lagYaw) - p.getYRot()) * 0.6f;
        float pitchOff = (Mth.lerp(pt, prevLagPitch, lagPitch) - p.getXRot()) * 0.6f;

        float walk = Mth.lerp(pt, p.walkDistO, p.walkDist) * 4.2f;
        float bobPitch = Mth.sin(walk) * 1.0f * moveShake;
        float bobYaw = Mth.cos(walk * 0.5f) * 0.7f * moveShake;
        float bobRoll = Mth.sin(walk * 0.5f) * 1.0f * moveShake;

        // trauma-based handheld shake (squared for punchy hits)
        float s = trauma * trauma;
        float nPitch = (Mth.sin(t * 9.1f) + Mth.sin(t * 17.3f)) * 2.2f * s;
        float nYaw = (Mth.sin(t * 7.7f) + Mth.sin(t * 13.9f)) * 2.2f * s;
        float nRoll = (Mth.sin(t * 11.3f)) * 3.5f * s;

        float vib = (Mth.sin(t * 2.7f) + Mth.sin(t * 4.1f)) * 0.14f * moveShake;
        float breathRate = p.getHealth() <= 6f ? 0.25f : (p.isSprinting() ? 0.18f : 0.07f);
        float breath = Mth.sin(t * breathRate) * (p.getHealth() <= 6f ? 0.6f : 0.15f);

        float k = Mth.lerp(pt, prevKick, kick);

        ev.setPitch(ev.getPitch() + pitchOff + bobPitch + vib + breath + nPitch - k);
        ev.setYaw(ev.getYaw() + yawOff + bobYaw + nYaw);
        ev.setRoll(ev.getRoll() + rollSmooth + bobRoll + nRoll);
    }

    @SubscribeEvent
    public void onFov(ViewportEvent.ComputeFov ev) {
        if (!enabled || aiming) return;
        // wide GoPro lens; narrower hit on sprint for speed feel
        double boost = 25.0 + (moveShake > 0.9f ? 5.0 : 0.0);
        ev.setFOV(Math.min(ev.getFOV() + boost, 110.0));
    }

    @SubscribeEvent
    public void onHud(RenderGuiOverlayEvent.Post ev) {
        if (!enabled) return;
        if (ev.getOverlay() != VanillaGuiOverlay.VIGNETTE.type()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        GuiGraphics g = ev.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();

        // while aiming through a scope keep it clean: only tiny REC dot
        boolean blink = (recTicks / 20) % 2 == 0;
        if (aiming) {
            if (blink) g.fill(8, 8, 13, 13, 0xFFFF2020);
            return;
        }

        // lens vignette
        for (int i = 0; i < 16; i++) {
            int a = (int) (85 * (1f - i / 16f));
            int c = a << 24;
            g.fill(i * 2, i * 2, w - i * 2, i * 2 + 2, c);
            g.fill(i * 2, h - i * 2 - 2, w - i * 2, h - i * 2, c);
            g.fill(i * 2, i * 2, i * 2 + 2, h - i * 2, c);
            g.fill(w - i * 2 - 2, i * 2, w - i * 2, h - i * 2, c);
        }

        // film grain (sparse noise, brighter in the dark)
        for (int i = 0; i < 260; i++) {
            int x = RND.nextInt(w), y = RND.nextInt(h);
            int col = RND.nextBoolean() ? 0xFFFFFF : 0x000000;
            g.fill(x, y, x + 1, y + 1, (14 + RND.nextInt(26)) << 24 | col);
        }

        // slight cool tint like action cam sensor
        g.fill(0, 0, w, h, 0x0A2030FF);

        // low health red pulse
        if (p != null && p.getHealth() <= 6f) {
            int a = (int) (30 + 25 * Mth.sin(lowHealthPulse));
            g.fill(0, 0, w, h, (a << 24) | 0x8A0000);
        }

        // hit flash
        if (trauma > 0.5f) g.fill(0, 0, w, h, ((int) (trauma * 40) << 24) | 0xFFFFFF);

        // REC + timer
        if (blink) g.fill(10, 10, 18, 18, 0xFFFF2020);
        int sec = recTicks / 20;
        g.drawString(mc.font, String.format("REC %02d:%02d", sec / 60, sec % 60), 24, 10, 0xFFFFFFFF, true);
        g.drawString(mc.font, "HERO 4K 60 W", w - 92, 10, 0xFFFFFFFF, true);

        // timestamp burned in bottom-left like body/helmet cam
        g.drawString(mc.font, LocalDateTime.now().format(STAMP), 10, h - 18, 0xFFFFE070, true);

        // battery
        g.fill(w - 40, h - 20, w - 14, h - 12, 0xFFFFFFFF);
        g.fill(w - 38, h - 18, w - 16, h - 14, 0xFF000000);
        g.fill(w - 38, h - 18, w - 24, h - 14, 0xFF30FF30);
    }
}
