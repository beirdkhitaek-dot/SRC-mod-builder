package com.example.activityfinder.modules;

import com.example.activityfinder.ActivityFinder;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;

public class ChunkFinderModule extends Module {
    private final SettingGroup sgRender = settings.getDefaultGroup();

    public final Setting<Integer> renderDistance = sgRender.add(new IntSetting.Builder()
        .name("render-distance")
        .description("Render flagged chunks within this many chunks of you (ties to sim distance).")
        .defaultValue(4)
        .min(1)
        .sliderMax(7)
        .build()
    );

    public final Setting<Double> minScore = sgRender.add(new DoubleSetting.Builder()
        .name("min-score")
        .description("Only render chunks with at least this clue score.")
        .defaultValue(15.0)
        .min(1)
        .sliderMax(100)
        .build()
    );

    public final Setting<SettingColor> color = sgRender.add(new ColorSetting.Builder()
        .name("color")
        .description("Base outline color; opacity setting multiplies it.")
        .defaultValue(new SettingColor(0, 255, 120, 120))
        .build()
    );

    public final Setting<Integer> opacity = sgRender.add(new IntSetting.Builder()
        .name("opacity")
        .description("Render opacity 0-100.")
        .defaultValue(60)
        .min(0)
        .sliderMax(100)
        .build()
    );

    public final Setting<Boolean> showDigBeacon = sgRender.add(new BoolSetting.Builder()
        .name("dig-beacon")
        .description("Draw a vertical dig-down line at the best hotspot.")
        .defaultValue(true)
        .build()
    );

    private BaseFinderModule baseFinder;

    public ChunkFinderModule() {
        super(ActivityFinder.CATEGORY, "chunk-finder",
            "Renders flagged chunks from Base Finder with score grading and dig-down pinpoint.");
    }

    @Override
    public void onActivate() {
        baseFinder = Modules.get().get(BaseFinderModule.class);

        if (baseFinder == null || !baseFinder.isActive()) {
            warning("Base Finder is not enabled - enable it too or this module has nothing to render.");
        }
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (baseFinder == null || !baseFinder.isActive() || mc.player == null || mc.world == null) return;

        ChunkPos playerChunk = mc.player.getChunkPos();
        int rd = renderDistance.get();

        BaseFinderModule.ChunkData bestData = null;
        double bestScore = minScore.get();

        for (var entry : baseFinder.flagged.entrySet()) {
            BaseFinderModule.ChunkData d = entry.getValue();
            if (Math.abs(d.pos.x - playerChunk.x) > rd || Math.abs(d.pos.z - playerChunk.z) > rd) continue;
            if (d.score < minScore.get()) continue;

            if (d.score > bestScore) {
                bestScore = d.score;
                bestData = d;
            }

            SettingColor c = gradeColor(d.score);
            c.a = (int) (color.get().a * (opacity.get() / 100.0));

            int x0 = d.pos.getStartX();
            int z0 = d.pos.getStartZ();
            double y0 = mc.world.getBottomY();
            double y1 = mc.world.getTopYInclusive();

            // Full chunk outline
            Box chunkBox = new Box(x0, y0, z0, x0 + 16, y1, z0 + 16);
            event.renderer.box(chunkBox, c, c, ShapeMode.Lines, 0);

            // Corner markers (thick vertical pillars at chunk corners)
            double t = 2.0;
            double[][] corners = {
                {x0, z0},
                {x0 + 16, z0},
                {x0, z0 + 16},
                {x0 + 16, z0 + 16}
            };
            for (double[] cx : corners) {
                double dx = (cx[0] == x0) ? t : -t;
                double dz = (cx[1] == z0) ? t : -t;
                event.renderer.box(
                    cx[0], y0, cx[1],
                    cx[0] + dx, y1, cx[1] + dz,
                    c, c, ShapeMode.Both, 0
                );
            }
        }

        // DIG beacon on the hottest chunk
        if (showDigBeacon.get() && bestData != null && bestData.hotspot != null) {
            BlockPos h = bestData.hotspot;
            SettingColor red = new SettingColor(255, 40, 40, 200);
            double bottom = mc.world.getBottomY();

            // Small base marker
            event.renderer.box(
                h.getX(), bottom, h.getZ(),
                h.getX() + 1, bottom + 4, h.getZ() + 1,
                red, red, ShapeMode.Both, 0
            );

            // Vertical line up to sky
            event.renderer.line(
                h.getX() + 0.5, bottom, h.getZ() + 0.5,
                h.getX() + 0.5, 320, h.getZ() + 0.5,
                red
            );
        }
    }

    private SettingColor gradeColor(double score) {
        if (score < 33) return new SettingColor(0, 255, 120, 120);   // green  = faint
        if (score < 66) return new SettingColor(255, 220, 40, 140);  // yellow = medium
        return new SettingColor(255, 60, 40, 160);                   // red    = strong
    }
}
