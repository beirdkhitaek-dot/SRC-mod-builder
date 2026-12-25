package dev.activityv4.debug;

import dev.activityv4.ExplorationInit;
import dev.activityv4.module.Category;
import dev.activityv4.module.Module;
import dev.activityv4.module.setting.BooleanSetting;
import dev.activityv4.module.setting.NumberSetting;
import dev.activityv4.rtp.RtpBypassSource;
import java.util.ArrayDeque;
import java.util.function.Supplier;

public abstract class DebugBase
extends Module
implements RtpBypassSource {
    static volatile DebugBase instance;
    static Point target;
    protected ArrayDeque<Point> marks;
    protected Supplier<Boolean> detectGrass = this.toggleOption("Grass", "Watch for new patches of grass");
    protected Supplier<Boolean> detectKelp = this.toggleOption("Kelp", "Watch for kelp changes");
    protected Supplier<Boolean> notify = this.toggleOption("Chat alerts", "Report potential activity in chat");
    protected Supplier<Boolean> renderSusChunks = this.toggleOption("Yellow ring", "Show the most recent activity marker");
    protected Supplier<Integer> grassPatchSize = this.numberOption("Patch size", 3, 2, 8);
    protected Supplier<Integer> grassPatchWindow = this.numberOption("Patch seconds", 6, 1, 15);
    protected Supplier<Integer> horizontalRange = this.numberOption("Horizontal range", 32, 8, 48);
    protected Supplier<Integer> verticalRange = this.numberOption("Vertical range", 16, 8, 32);
    protected Supplier<Integer> scanBudget = this.numberOption("Scan budget", 4096, 512, 8192);
    protected Supplier<Integer> alertLifetime = this.numberOption("Ring seconds", 120, 10, 600);

    public static boolean marked() {
        return target != null;
    }

    public static double x(double fallbackX) {
        return DebugBase.marked() ? target.x() : fallbackX;
    }

    public static double z(double fallbackZ) {
        return DebugBase.marked() ? target.z() : fallbackZ;
    }

    Supplier<Boolean> toggleOption(String title, String help) {
        return this.add(new BooleanSetting(title, help, true))::isEnabled;
    }

    Supplier<Integer> numberOption(String title, int defaultValue, int minimum, int maximum) {
        return this.add(new NumberSetting(title, title + " (" + minimum + " - " + maximum + ")", defaultValue, minimum, maximum, 1.0))::getInt;
    }

    public DebugBase() {
        super("Activity Debug", "Grass and kelp changes", Category.MISC);
    }

    public static String group(String settingName) {
        return settingName.startsWith("Chat") ? "Alerts" : (settingName.contains("ring") || settingName.startsWith("Ring") ? "Markers" : "Detection");
    }

    public static String group(int pageIndex) {
        return switch (pageIndex) {
            case 0 -> "Detection";
            case 1 -> "Markers";
            case 2 -> "Alerts";
            default -> "All settings";
        };
    }

    public abstract void onActivate();

    public abstract void onDeactivate();

    public abstract void onTick(Object tickContext);

    public abstract void onPacketReceive(Object packet);

    public abstract void onPacketSend(Object packet);

    public void tick(long now) {
        if (this.isEnabled()) {
            this.onTick(null);
            target = this.renderSusChunks.get() != false ? this.marks.peekLast() : null;
        }
    }

    public static void receive(Object packet) {
        DebugBase module = instance;
        if (module != null) {
            module.onPacketReceive(packet);
        }
    }

    public static void send(Object packet) {
        DebugBase module = instance;
        if (module != null) {
            module.onPacketSend(packet);
        }
    }

    @Override
    protected void onEnable() {
        this.onActivate();
        instance = this;
    }

    @Override
    protected void onDisable() {
        instance = null;
        this.disconnected();
    }

    public void disconnected() {
        target = null;
        this.onDeactivate();
    }

    @Override
    public boolean bypassRtpActive() {
        return false;
    }

    public void positionApplied(long appliedAt) {
    }

    public void info(String format, Object ... formatArgs) {
        ExplorationInit.showChatMessage("[Activity Debug] " + String.format(format, formatArgs));
    }

    public static interface Point {
        public double x();

        public double z();
    }
}
