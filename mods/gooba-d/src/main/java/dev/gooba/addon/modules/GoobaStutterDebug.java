package dev.gooba.addon.modules;

import dev.gooba.addon.GoobaDAddon;
import dev.gooba.addon.util.ScanBudget;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.Map;

/** Gooba Stutter Debug: tells you in chat what caused a lag spike (slow frame, slow tick, garbage collection, Gooba scans). */
public class GoobaStutterDebug extends Module {
    private final SettingGroup sg = settings.getDefaultGroup();

    private final Setting<Double> spikeMs = sg.add(new DoubleSetting.Builder()
        .name("spike-ms").description("Report any frame or tick slower than this many milliseconds.")
        .defaultValue(50).min(10).max(500).sliderRange(10, 250).build());
    private final Setting<Double> scanBudget = sg.add(new DoubleSetting.Builder()
        .name("scan-budget-ms").description("Most milliseconds the Gooba scanners may use per tick. Lower = smoother game, slower scans. Applies even when this module is off once it was set.")
        .defaultValue(3).min(0.5).max(20).sliderRange(0.5, 10).build());
    private final Setting<Boolean> chat = sg.add(new BoolSetting.Builder()
        .name("report-in-chat").description("Show spike reports in chat.").defaultValue(true).build());

    private long lastFrame, tickStart, lastReport;
    private long lastGcMs;
    private Map<String, Long> recentScan = Map.of();
    private int spikes;
    private double worst;

    public GoobaStutterDebug() {
        super(GoobaDAddon.CATEGORY, "gooba-stutter-debug", "Finds what causes lag spikes and game stutter, and reports it.");
    }

    private static long gcMs() {
        long t = 0;
        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) t += Math.max(0, b.getCollectionTime());
        return t;
    }

    @Override
    public void onActivate() {
        lastFrame = 0; spikes = 0; worst = 0; lastGcMs = gcMs();
        ScanBudget.budgetMs = scanBudget.get();
        info("Stutter debug on. Spikes over %.0f ms are reported.".formatted(spikeMs.get()));
    }

    @Override
    public void onDeactivate() {
        if (spikes > 0) info("Stutter debug: %d spike(s), worst %.0f ms.".formatted(spikes, worst));
    }

    @EventHandler
    private void onTickPre(TickEvent.Pre e) {
        ScanBudget.budgetMs = scanBudget.get();
        tickStart = System.nanoTime();
    }

    @EventHandler
    private void onTickPost(TickEvent.Post e) {
        double ms = (System.nanoTime() - tickStart) / 1.0e6;
        Map<String, Long> t = ScanBudget.takeTimes();
        if (!t.isEmpty()) recentScan = t;
        if (ms > spikeMs.get()) report("Slow tick %.0f ms".formatted(ms), ms);
    }

    @EventHandler
    private void onRender(Render3DEvent e) {
        long now = System.nanoTime();
        if (lastFrame != 0) {
            double ms = (now - lastFrame) / 1.0e6;
            if (ms > spikeMs.get()) report("Slow frame %.0f ms".formatted(ms), ms);
        }
        lastFrame = now;
    }

    private void report(String what, double ms) {
        spikes++;
        worst = Math.max(worst, ms);
        long now = System.currentTimeMillis();
        long gc = gcMs();
        long gcDelta = gc - lastGcMs;
        lastGcMs = gc;
        if (!chat.get() || now - lastReport < 1000) return;
        lastReport = now;

        StringBuilder sb = new StringBuilder(what);
        if (gcDelta > 5) sb.append(" | garbage collection +").append(gcDelta).append(" ms (give the game more RAM)");
        StringBuilder scans = new StringBuilder();
        for (Map.Entry<String, Long> en : recentScan.entrySet()) {
            double s = en.getValue() / 1.0e6;
            if (s >= 1.0) scans.append(' ').append(en.getKey()).append(' ').append("%.1f".formatted(s)).append("ms");
        }
        if (scans.length() > 0) sb.append(" | Gooba scans:").append(scans);
        else if (gcDelta <= 5) sb.append(" | not a Gooba scan or GC - likely rendering, chunk loading or the server");
        Runtime rt = Runtime.getRuntime();
        sb.append(" | RAM %d/%d MB".formatted((rt.totalMemory() - rt.freeMemory()) >> 20, rt.maxMemory() >> 20));
        warning(sb.toString());
    }
}
