package dev.ferroe.module.modules.misc;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public class WeatherNotifierModule extends Module {
    /** Ticks to wait after join/relog before comparing weather — avoids false clears/starts. */
    private static final int BASELINE_WARMUP_TICKS = 60;

    public final BooleanSetting rain = addSetting(new BooleanSetting("Rain", "Announce when rain starts/stops", true));
    public final BooleanSetting thunder = addSetting(new BooleanSetting("Thunder", "Announce thunderstorm changes", true));
    public final BooleanSetting sound = addSetting(new BooleanSetting("Sound", "Play a ping on each change", true));
    public final ModeSetting output = addSetting(new ModeSetting(
            "Output", "How the change is shown", "Hud Toast", "Hud Toast", "Chat", "Action Bar"));

    private ClientLevel trackedLevel;
    private int baselineWarmup;
    private Boolean lastRaining;
    private Boolean lastThundering;
    private WeatherKind currentKind = WeatherKind.CLEAR;

    public WeatherNotifierModule() {
        super("Weather Notifier", "Large toast when the sky changes (10s)", Category.MISC);
    }

    public enum WeatherKind {
        CLEAR("Clear"),
        RAIN("Rain"),
        THUNDER("Storm");

        private final String label;

        WeatherKind(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    @Override
    protected void onEnable() {
        resetTracking();
    }

    @Override
    protected void onDisable() {
        resetTracking();
    }

    private void resetTracking() {
        trackedLevel = null;
        baselineWarmup = 0;
        lastRaining = null;
        lastThundering = null;
        currentKind = WeatherKind.CLEAR;
    }

    public WeatherKind currentKind() {
        return currentKind;
    }

    private static WeatherKind kind(boolean raining, boolean thundering) {
        if (thundering) {
            return WeatherKind.THUNDER;
        }
        if (raining) {
            return WeatherKind.RAIN;
        }
        return WeatherKind.CLEAR;
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            resetTracking();
            return;
        }

        boolean raining = level.isRaining();
        boolean thundering = level.isThundering();
        currentKind = kind(raining, thundering);

        if (level != trackedLevel) {
            trackedLevel = level;
            lastRaining = raining;
            lastThundering = thundering;
            baselineWarmup = BASELINE_WARMUP_TICKS;
            return;
        }

        if (baselineWarmup > 0) {
            baselineWarmup--;
            lastRaining = raining;
            lastThundering = thundering;
            return;
        }

        if (lastRaining == null || lastThundering == null) {
            lastRaining = raining;
            lastThundering = thundering;
            return;
        }

        boolean rainChanged = raining != lastRaining;
        boolean thunderChanged = thundering != lastThundering;

        if (thunderChanged && thunder.get()) {
            if (thundering) {
                notify(mc, "Thunderstorm rolling in", true);
            } else if (!raining) {
                notify(mc, "Storm has passed", false);
            } else {
                notify(mc, "Thunder faded — rain continues", false);
            }
        } else if (rainChanged && rain.get() && !thundering) {
            if (raining) {
                notify(mc, "Rain started", true);
            } else {
                notify(mc, "Skies cleared", false);
            }
        }

        lastRaining = raining;
        lastThundering = thundering;
    }

    private void notify(Minecraft mc, String detail, boolean started) {
        if (output.is("Hud Toast")) {
            if (FerroeClient.notifications() != null) {
                FerroeClient.notifications().pushWeather(detail);
            }
        } else {
            mc.player.displayClientMessage(Component.literal("[Ferroe] Weather — " + detail),
                    output.is("Action Bar"));
        }
        if (sound.get()) {
            float pitch = started ? 1.15F : 0.85F;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), pitch, 0.55F));
        }
    }
}
