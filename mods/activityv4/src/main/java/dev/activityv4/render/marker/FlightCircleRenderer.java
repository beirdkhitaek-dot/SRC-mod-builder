package dev.activityv4.render.marker;

import dev.activityv4.ExplorationInit;
import dev.activityv4.debug.DebugBase;
import dev.activityv4.event.RenderEvents;
import dev.activityv4.feature.FeatureModule;
import dev.activityv4.finder.ActivityFinderModule;
import dev.activityv4.finder.activity.ActivityTracker;
import dev.activityv4.finder.chunk.TargetSpotGuide;
import dev.activityv4.render.ThroughWallRenderer;
import dev.activityv4.render.WorldToScreenProjector;
import dev.activityv4.ui.hud.HudBadge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.Window;
import net.minecraft.client.world.ClientWorld;
import org.joml.Matrix3x2fStack;

public final class FlightCircleRenderer {
    public static KeyBinding testKey;
    public static KeyBinding menuKey;
    public static int radius;
    public static int spiralHeight;
    public static int spiralWidth;
    public static int rippleOpacity;
    public static double spiralSpeed;
    public static double ringWidth;
    public static double beamWidth;
    static final TargetSpotGuide arrival;
    static boolean manual;
    static Object lastWorld;
    static double manualX;
    static double manualZ;
    static boolean drawn;
    static String state;
    public static double drawnCenterX;
    public static double drawnCenterZ;
    public static String kind;
    static long lastDrawnNanos;
    static boolean ready;
    static int count;
    static float stroke;
    static final int CAPACITY = 2624;
    static final float[] strokes;
    static final double[] coords;
    static final int[] colors;
    static final float[] SCREEN_START;
    static final float[] SCREEN_END;

    static void status(String newStatus) {
        if (!state.equals(newStatus)) {
            String statusText = newStatus;
            System.out.println("[Activity V4] " + statusText);
            state = newStatus;
        }
    }

    public static boolean fresh() {
        return lastDrawnNanos != 0L && System.nanoTime() - lastDrawnNanos < 250000000L;
    }

    public static boolean active() {
        return ExplorationInit.pinpoint != null && ExplorationInit.pinpoint.isEnabled();
    }

    public static boolean enabled(boolean forced) {
        return forced || FlightCircleRenderer.active() || manual | DebugBase.marked();
    }

    public static void tick() {
        FeatureModule activitySource;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (lastWorld != client.world || player == null) {
            manual = false;
            ready = false;
            arrival.clear();
            lastWorld = client.world;
        }
        if (!FlightCircleRenderer.active()) {
            arrival.clear();
            FlightCircleRenderer.status("Activity V4 disabled");
        } else if (state.equals("Activity V4 disabled") || state.equals("Waiting for renderer")) {
            FlightCircleRenderer.status("Activity V4 enabled, awaiting render");
        }
        if (FlightCircleRenderer.active() && player != null && lastWorld != null && !manual && (activitySource = ExplorationInit.pinpoint.source()) instanceof ActivityFinderModule) {
            ActivityFinderModule activityFinder = (ActivityFinderModule)activitySource;
            if (Boolean.TRUE.equals(activityFinder.activityv4FlightCircle.get())) {
                arrival.tick(player.getX(), player.getZ());
            }
        }
        while (testKey != null && testKey.wasPressed()) {
            if (client.currentScreen != null || player == null || lastWorld == null) continue;
            FlightCircleRenderer.toggle(player.getX(), player.getZ(), player.getYaw());
        }
    }

    static void toggle(double playerX, double playerZ, double yawDegrees) {
        manual = !manual;
        ready = false;
        arrival.clear();
        if (manual) {
            double yawRadians = Math.toRadians(yawDegrees);
            manualX = playerX - 32.0 * Math.sin(yawRadians);
            manualZ = playerZ + 32.0 * Math.cos(yawRadians);
        }
    }

    public static void before(RenderEvents.WorldRenderEvent renderEvent) {
        FeatureModule activitySource;
        drawn = false;
        ready = false;
        lastDrawnNanos = 0L;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) {
            return;
        }
        if (manual | DebugBase.marked()) {
            FlightCircleRenderer.status("Manual circle");
            kind = "Manual";
            FlightCircleRenderer.draw(renderEvent.shapeRenderer, DebugBase.x(manualX), FlightCircleRenderer.renderHeight(client) + 0.15, DebugBase.z(manualZ), client.world.getBottomY(), client.world.getTopYInclusive() + 1, (double)System.nanoTime() * 1.0E-9);
            drawn = true;
        } else if (FlightCircleRenderer.active() && (activitySource = ExplorationInit.pinpoint.source()) instanceof ActivityFinderModule) {
            ActivityFinderModule activityFinder = (ActivityFinderModule)activitySource;
            FlightCircleRenderer.render(activityFinder, renderEvent);
        }
    }

    static boolean pair(ActivityTracker.ActivityMarker firstDetection, ActivityTracker.ActivityMarker secondDetection, long now) {
        double deltaZ;
        double deltaY;
        if (firstDetection.kind() != ActivityTracker.MarkerKind.ACTIVITY || secondDetection.kind() != ActivityTracker.MarkerKind.ACTIVITY || firstDetection.method() == null || secondDetection.method() == null || firstDetection.method() == secondDetection.method()) {
            return false;
        }
        long timeGap = Math.abs(firstDetection.at() - secondDetection.at());
        if (timeGap < 250L || timeGap > 10000L || now - Math.max(firstDetection.at(), secondDetection.at()) > 15000L) {
            return false;
        }
        double deltaX = firstDetection.x() - secondDetection.x();
        return deltaX * deltaX + (deltaY = firstDetection.y() - secondDetection.y()) * deltaY + (deltaZ = firstDetection.z() - secondDetection.z()) * deltaZ <= 144.0;
    }

    static double center(double coordinate) {
        return Math.floor(coordinate / 16.0) * 16.0 + 8.0;
    }

    static double renderHeight(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        return TargetSpotGuide.frameHeight(player.lastY, player.getY(), client.getRenderTickCounter().getTickProgress(false));
    }

    public static void render(ActivityFinderModule finder, RenderEvents.WorldRenderEvent event) {
        if (drawn) {
            return;
        }
        drawn = true;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        ThroughWallRenderer renderer = event.shapeRenderer;
        if (player == null || world == null || renderer == null) {
            return;
        }
        if (!Boolean.TRUE.equals(finder.activityv4FlightCircle.get())) {
            arrival.clear();
            FlightCircleRenderer.status("Flight circle disabled");
            return;
        }
        long nowNanos = System.nanoTime();
        if (!arrival.update(FlightCircleRenderer.renderHeight(client) - 2.0, player.getX(), player.getZ(), nowNanos)) {
            FlightCircleRenderer.status("Scanning, no stable destination");
            return;
        }
        FlightCircleRenderer.status("Rendering destination");
        kind = "Activity V4";
        FlightCircleRenderer.draw(renderer, FlightCircleRenderer.arrival.x, FlightCircleRenderer.arrival.y, FlightCircleRenderer.arrival.z, world.getBottomY(), world.getTopYInclusive() + 1, (double)nowNanos * 1.0E-9, radius);
    }

    static void draw(ThroughWallRenderer renderer, double centerX, double baseY, double centerZ, double bottomY, double topY, double timeSeconds) {
        FlightCircleRenderer.draw(renderer, centerX, baseY, centerZ, bottomY, topY, timeSeconds, radius);
    }

    static void draw(ThroughWallRenderer renderer, double centerX, double baseY, double centerZ, double bottomY, double topY, double timeSeconds, double circleRadius) {
        drawnCenterX = centerX;
        drawnCenterZ = centerZ;
        lastDrawnNanos = System.nanoTime();
        ready = true;
        count = 0;
        double outerThickness = Math.min(ringWidth, circleRadius * 0.45);
        double pulsedRadius = circleRadius * MarkerStyleOption.SIZE.scale() * (1.0 + MarkerStyleOption.PULSE.scale() * Math.sin(timeSeconds * MarkerStyleOption.TEMPO.scale() * (Math.PI * 2) / 2.0));
        double innerRadius = Math.min(pulsedRadius, (MarkerStyleOption.OUT_INK.get() > 0 ? circleRadius - outerThickness : circleRadius) * 0.94);
        if (MarkerStyleOption.OUT_INK.get() > 0) {
            FlightCircleRenderer.fixedRing(renderer, centerX, baseY, centerZ, circleRadius, outerThickness, FlightCircleRenderer.tint(136, MarkerStyleOption.OUT_RGB.rgb(16750645), MarkerStyleOption.OUT_INK), FlightCircleRenderer.tint(255, MarkerStyleOption.OUT_RGB.rgb(16760146), MarkerStyleOption.OUT_INK), MarkerStyleOption.EDGE.scale());
        }
        if (MarkerStyleOption.INNER.get() != 0 && MarkerStyleOption.INK.get() > 0) {
            FlightCircleRenderer.fixedRing(renderer, centerX, baseY, centerZ, innerRadius, Math.min(innerRadius * 0.8, Math.min(outerThickness * 0.65, circleRadius * 0.1) * MarkerStyleOption.WIDTH.scale()), FlightCircleRenderer.tint(186, MarkerStyleOption.IN_RGB.rgb(16738324), MarkerStyleOption.INK), FlightCircleRenderer.tint(255, MarkerStyleOption.IN_RGB.rgb(16742172), MarkerStyleOption.INK), MarkerStyleOption.BORDER.scale());
        }
        if (MarkerStyleOption.BEAM.get() > 0) {
            FlightCircleRenderer.beam(renderer, centerX, baseY, centerZ);
        }
        stroke = (float)(0.42 * MarkerStyleOption.STROKE.scale());
        int coilSegments = Math.max(144, 48 * MarkerStyleOption.TURNS.get());
        if (stroke > 0.0f && MarkerStyleOption.COIL_INK.get() > 0) {
            for (int strand = 0; strand < MarkerStyleOption.STRANDS.get(); ++strand) {
                double previousX = 0.0;
                double previousZ = 0.0;
                double previousY = 0.0;
                for (int coilStep = 0; coilStep <= coilSegments; ++coilStep) {
                    double progress = (double)coilStep / (double)coilSegments;
                    double angle = Math.PI * 2 * ((double)MarkerStyleOption.TURNS.get() * progress + (double)strand / (double)MarkerStyleOption.STRANDS.get()) + (double)(MarkerStyleOption.REVERSE.get() == 0 ? -1 : 1) * 1.45 * timeSeconds * spiralSpeed;
                    double coilRadius = beamWidth * 0.5 + (double)spiralWidth * 0.1;
                    double pointX = centerX + coilRadius * Math.cos(angle);
                    double pointZ = centerZ + coilRadius * Math.sin(angle);
                    double pointY = baseY + (double)spiralHeight * progress;
                    if (coilStep > 0) {
                        int alphaBits = (int)(245.0 * MarkerStyleOption.COIL_INK.scale() * Math.sin(Math.PI * (0.14 + 0.86 * ((double)coilStep - 0.5) / (double)coilSegments))) << 24;
                        FlightCircleRenderer.line(renderer, previousX, previousY, previousZ, pointX, pointY, pointZ, alphaBits | MarkerStyleOption.COIL_RGB.rgb(16766840));
                    }
                    previousX = pointX;
                    previousZ = pointZ;
                    previousY = pointY;
                }
            }
        }
        stroke = (float)(0.52 * MarkerStyleOption.CORE.scale());
        for (int beamSegment = 0; beamSegment < 64; ++beamSegment) {
            FlightCircleRenderer.line(renderer, centerX, baseY + (double)spiralHeight * MarkerStyleOption.HEIGHT.scale() * (double)beamSegment / 64.0, centerZ, centerX, baseY + (double)spiralHeight * MarkerStyleOption.HEIGHT.scale() * (double)(beamSegment + 1) / 64.0, centerZ, 0xD9000000 | MarkerStyleOption.BEAM_RGB.rgb(16759895));
        }
        stroke = (float)(0.48 * MarkerStyleOption.TICK_WIDTH.scale());
        int tickCount = MarkerStyleOption.TICKS.get() >= 0 ? MarkerStyleOption.TICKS.get() : Math.max(16, Math.min(64, (int)Math.ceil(Math.PI * 2 * circleRadius / 3.5)));
        double tickOuterRadius = Math.max(0.0, circleRadius - outerThickness - 0.18);
        double tickLength = MarkerStyleOption.LENGTH.scale() * Math.min(0.65, Math.max(0.18, circleRadius * 0.035));
        for (int tickIndex = 0; tickIndex < tickCount; ++tickIndex) {
            double tickAngle = Math.PI * 2 * (double)tickIndex / (double)tickCount;
            double tickInnerRadius = Math.max(0.0, tickOuterRadius - tickLength);
            FlightCircleRenderer.line(renderer, centerX + tickOuterRadius * Math.cos(tickAngle), baseY + 0.02, centerZ + tickOuterRadius * Math.sin(tickAngle), centerX + tickInnerRadius * Math.cos(tickAngle), baseY + 0.02, centerZ + tickInnerRadius * Math.sin(tickAngle), FlightCircleRenderer.tint(201, MarkerStyleOption.OUT_RGB.rgb(16766314), MarkerStyleOption.OUT_INK));
        }
        stroke = (float)(0.48 * Math.clamp(MarkerStyleOption.BAND.scale() * 2.0, 0.4, 3.0));
        for (int waveIndex = 0; waveIndex < MarkerStyleOption.WAVES.get() && rippleOpacity > 0; ++waveIndex) {
            double wavePhase = timeSeconds * MarkerStyleOption.RATE.scale() / 3.6 + (double)waveIndex / (double)MarkerStyleOption.WAVES.get();
            double waveProgress = wavePhase - Math.floor(wavePhase);
            double waveRadius = circleRadius * MarkerStyleOption.RANGE.scale() * (MarkerStyleOption.INWARD.get() == 0 ? waveProgress : 1.0 - waveProgress);
            double waveFade = Math.min(1.0, waveProgress / 0.12) * Math.pow(1.0 - waveProgress, 1.3);
            int waveAlpha = (int)((double)(255 * rippleOpacity) / 100.0 * waveFade);
            if (waveAlpha < 1) continue;
            FlightCircleRenderer.band(renderer, centerX, baseY + 0.015, centerZ, Math.max(0.0, waveRadius - MarkerStyleOption.BAND.scale()), waveRadius, waveAlpha << 24 | MarkerStyleOption.WAVE_RGB.rgb(16747056));
            for (int rippleSegment = 0; rippleSegment < 96; ++rippleSegment) {
                double startAngle = Math.PI * 2 * (double)rippleSegment / 96.0;
                double endAngle = Math.PI * 2 * (double)(rippleSegment + 1) / 96.0;
                FlightCircleRenderer.line(renderer, centerX + waveRadius * Math.cos(startAngle), baseY + 0.015, centerZ + waveRadius * Math.sin(startAngle), centerX + waveRadius * Math.cos(endAngle), baseY + 0.015, centerZ + waveRadius * Math.sin(endAngle), waveAlpha << 24 | MarkerStyleOption.WAVE_RGB.rgb(16747056));
            }
        }
    }

    static void fixedRing(ThroughWallRenderer renderer, double centerX, double ringY, double centerZ, double outerRadius, double thickness, int fillColor, int edgeColor, double edgeWidthScale) {
        FlightCircleRenderer.band(renderer, centerX, ringY, centerZ, outerRadius - thickness, outerRadius, fillColor);
        stroke = (float)(0.52 * edgeWidthScale);
        for (int segment = 0; segment < 96; ++segment) {
            double startAngle = Math.PI * 2 * (double)segment / 96.0;
            double endAngle = Math.PI * 2 * (double)(segment + 1) / 96.0;
            FlightCircleRenderer.line(renderer, centerX + outerRadius * Math.cos(startAngle), ringY, centerZ + outerRadius * Math.sin(startAngle), centerX + outerRadius * Math.cos(endAngle), ringY, centerZ + outerRadius * Math.sin(endAngle), edgeColor);
        }
    }

    static void band(ThroughWallRenderer renderer, double centerX, double bandY, double centerZ, double innerRadius, double outerRadius, int color) {
        for (int segment = 0; segment < 128; ++segment) {
            double startAngle = Math.PI * 2 * (double)segment / 128.0;
            double endAngle = Math.PI * 2 * (double)(segment + 1) / 128.0;
            renderer.addQuad(centerX + innerRadius * Math.cos(startAngle), bandY, centerZ + innerRadius * Math.sin(startAngle), centerX + outerRadius * Math.cos(startAngle), bandY, centerZ + outerRadius * Math.sin(startAngle), centerX + outerRadius * Math.cos(endAngle), bandY, centerZ + outerRadius * Math.sin(endAngle), centerX + innerRadius * Math.cos(endAngle), bandY, centerZ + innerRadius * Math.sin(endAngle), FlightCircleRenderer.opacity(color));
        }
    }

    static void beam(ThroughWallRenderer renderer, double centerX, double baseY, double centerZ) {
        double beamRadius = beamWidth * 0.5;
        for (int layer = 0; layer < 12; ++layer) {
            double lowerFraction = (double)layer / 12.0;
            double upperFraction = (double)(layer + 1) / 12.0;
            int alpha = (int)(255.0 * MarkerStyleOption.BEAM.scale() * (1.0 - lowerFraction) * Math.min(1.0, (1.0 - lowerFraction) * 4.0));
            for (int segment = 0; segment < 48; ++segment) {
                double startAngle = Math.PI * 2 * (double)segment / 48.0;
                double endAngle = Math.PI * 2 * (double)(segment + 1) / 48.0;
                renderer.addQuad(centerX + beamRadius * Math.cos(startAngle), baseY + (double)spiralHeight * MarkerStyleOption.HEIGHT.scale() * lowerFraction, centerZ + beamRadius * Math.sin(startAngle), centerX + beamRadius * Math.cos(endAngle), baseY + (double)spiralHeight * MarkerStyleOption.HEIGHT.scale() * lowerFraction, centerZ + beamRadius * Math.sin(endAngle), centerX + beamRadius * Math.cos(endAngle), baseY + (double)spiralHeight * MarkerStyleOption.HEIGHT.scale() * upperFraction, centerZ + beamRadius * Math.sin(endAngle), centerX + beamRadius * Math.cos(startAngle), baseY + (double)spiralHeight * MarkerStyleOption.HEIGHT.scale() * upperFraction, centerZ + beamRadius * Math.sin(startAngle), FlightCircleRenderer.opacity(alpha << 24 | MarkerStyleOption.BEAM_RGB.rgb(16755781)));
            }
        }
    }

    static int tint(int baseAlpha, int rgb, MarkerStyleOption opacitySetting) {
        return rgb | baseAlpha * opacitySetting.get() / 100 << 24;
    }

    static int opacity(int argb) {
        return argb & 0xFFFFFF | (argb >>> 24) * MarkerStyleOption.ALPHA.get() / 255 << 24;
    }

    static void line(ThroughWallRenderer renderer, double startX, double startY, double startZ, double endX, double endY, double endZ, int color) {
        int finalColor = FlightCircleRenderer.opacity(color);
        if (stroke <= 0.0f || finalColor >>> 24 == 0) {
            return;
        }
        FlightCircleRenderer.strokes[FlightCircleRenderer.count] = stroke;
        int coordOffset = count * 6;
        FlightCircleRenderer.coords[coordOffset] = startX;
        FlightCircleRenderer.coords[coordOffset + 1] = startY;
        FlightCircleRenderer.coords[coordOffset + 2] = startZ;
        FlightCircleRenderer.coords[coordOffset + 3] = endX;
        FlightCircleRenderer.coords[coordOffset + 4] = endY;
        FlightCircleRenderer.coords[coordOffset + 5] = endZ;
        FlightCircleRenderer.colors[FlightCircleRenderer.count++] = finalColor;
    }

    static boolean project(int pointOffset, float[] screenOut) {
        return WorldToScreenProjector.projectToScreen(coords[pointOffset], coords[pointOffset + 1], coords[pointOffset + 2], screenOut);
    }

    public static void overlay(DrawContext context) {
        float tracerDeltaY;
        float tracerDeltaX;
        float tracerLength;
        HudBadge.paint(context, false);
        if (!ready) {
            return;
        }
        ready = false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.options.hudHidden) {
            return;
        }
        Window window = client.getWindow();
        int screenWidth = window.getScaledWidth();
        int screenHeight = window.getScaledHeight();
        Matrix3x2fStack matrices = context.getMatrices();
        if (!manual && MarkerStyleOption.TRACERS.get() != 0 && MarkerStyleOption.TRACEALPHA.get() > 0 && WorldToScreenProjector.projectToScreen(FlightCircleRenderer.arrival.x, FlightCircleRenderer.arrival.y, FlightCircleRenderer.arrival.z, SCREEN_END) && (tracerLength = (float)Math.hypot(tracerDeltaX = SCREEN_END[0] - (float)screenWidth * 0.5f, tracerDeltaY = SCREEN_END[1] - (float)screenHeight * 0.5f)) > 6.0f && tracerLength < 100000.0f) {
            matrices.pushMatrix();
            try {
                matrices.translate((float)screenWidth * 0.5f, (float)screenHeight * 0.5f).rotate((float)Math.atan2(tracerDeltaY, tracerDeltaX)).scale(tracerLength, 0.6f * (float)MarkerStyleOption.TRACE_WIDTH.scale());
                context.fill(0, -1, 1, 1, MarkerStyleOption.TRACEALPHA.get() << 24 | MarkerStyleOption.TRACE_RGB.rgb(16755781));
            }
            finally {
                matrices.popMatrix();
            }
        }
        for (int lineIndex = 0; lineIndex < count; ++lineIndex) {
            float deltaY;
            float deltaX;
            float lineLength;
            int coordOffset = lineIndex * 6;
            if (!FlightCircleRenderer.project(coordOffset, SCREEN_START) || !FlightCircleRenderer.project(coordOffset + 3, SCREEN_END) || Math.max(SCREEN_START[0], SCREEN_END[0]) < 0.0f || Math.min(SCREEN_START[0], SCREEN_END[0]) > (float)screenWidth || Math.max(SCREEN_START[1], SCREEN_END[1]) < 0.0f || Math.min(SCREEN_START[1], SCREEN_END[1]) > (float)screenHeight || !((lineLength = (float)Math.hypot(deltaX = SCREEN_END[0] - SCREEN_START[0], deltaY = SCREEN_END[1] - SCREEN_START[1])) > 0.01f) || !(lineLength < 100000.0f)) continue;
            matrices.pushMatrix();
            try {
                matrices.translate(SCREEN_START[0], SCREEN_START[1]).rotate((float)Math.atan2(deltaY, deltaX)).scale(lineLength + 0.2f, strokes[lineIndex]);
                int lineAlpha = colors[lineIndex] >>> 24;
                int glowAlpha = (int)((double)lineAlpha * MarkerStyleOption.GLOW.scale() / 6.0);
                if (glowAlpha > 0) {
                    context.fill(0, -3, 1, 3, glowAlpha << 24 | colors[lineIndex] & 0xFFFFFF);
                }
                context.fill(0, -1, 1, 1, colors[lineIndex]);
                continue;
            }
            finally {
                matrices.popMatrix();
            }
        }
    }

    static {
        radius = 8;
        spiralHeight = 40;
        spiralWidth = 25;
        rippleOpacity = 50;
        spiralSpeed = 1.0;
        ringWidth = 0.5;
        beamWidth = 1.5;
        arrival = new TargetSpotGuide();
        state = "Waiting for renderer";
        kind = "Target";
        strokes = new float[2624];
        coords = new double[15744];
        colors = new int[2624];
        SCREEN_START = new float[2];
        SCREEN_END = new float[2];
    }
}
