package dev.ferroe.module.modules.client;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;

public class HudModule extends Module {
    public final BooleanSetting watermark = addSetting(new BooleanSetting("Watermark", "Ferroe+ badge", true));
    public final BooleanSetting arrayList = addSetting(new BooleanSetting("ArrayList", "Enabled modules list", true));
    public final BooleanSetting fps = addSetting(new BooleanSetting("FPS", "Frames per second counter", true));
    public final BooleanSetting ping = addSetting(new BooleanSetting("Ping", "Latency counter", true));
    public final BooleanSetting coordinates = addSetting(new BooleanSetting("Coordinates", "Player XYZ position", true));
    public final BooleanSetting keybinds = addSetting(new BooleanSetting(
            "Keybinds", "Show bound modules and their keys", true));
    public final BooleanSetting notifications = addSetting(new BooleanSetting(
            "Notifications", "Module enabled / disabled toasts", true));
    public final BooleanSetting moduleToasts = addSetting(new BooleanSetting(
            "Module Toasts", "Discovery alerts (debris, chunks, staff, bases, etc.)", true));
    public final SliderSetting notifyDuration = addSetting(new SliderSetting(
            "Notify Duration", "Toast lifetime", 2.5, 1.0, 6.0, 0.5, "s"));
    public final SliderSetting scale = addSetting(new SliderSetting(
            "HUD Scale", "Scales every HUD element together, on top of each element's own size", 1.0, 0.5, 2.0, 0.05));

    public HudModule() {
        super("HUD", "HUD elements — move via chat (T)", Category.CLIENT);
        notifyDuration.visibleWhen(() -> notifications.get() || moduleToasts.get());
        setEnabled(true);
    }
}
