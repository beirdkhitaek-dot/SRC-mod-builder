package dev.ferroe.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ferroe.util.Colors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class FlatOverlay {
    private static final RenderPipeline FILL_PIPELINE;
    public static final RenderType FILL;
    private static final RenderPipeline ESP_QUAD_PIPELINE;
    /**
     * Quad layer for solid ESP boxes: no cull, no depth test, plain translucent.
     * The sorted variant re-orders the batch so overlapping boxes composite cleanly.
     */
    public static final RenderType ESP_QUADS;
    private static final RenderPipeline LINE_PIPELINE;
    public static final RenderType LINES;

    private FlatOverlay() {
    }

    public static void fillQuad(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                                double x0, double z0, double x1, double z1, double y, int color) {
        VertexConsumer buffer = bufferSource.getBuffer(FILL);
        PoseStack.Pose pose = poseStack.last();
        float ax = (float) (x0 - cam.x);
        float az = (float) (z0 - cam.z);
        float bx = (float) (x1 - cam.x);
        float bz = (float) (z1 - cam.z);
        float fy = (float) (y - cam.y);
        buffer.addVertex(pose, ax, fy, az).setColor(color);
        buffer.addVertex(pose, ax, fy, bz).setColor(color);
        buffer.addVertex(pose, bx, fy, bz).setColor(color);
        buffer.addVertex(pose, bx, fy, az).setColor(color);
    }

    /**
     * Constant-width edge. {@link #edge} thins lines with distance, which reads
     * as the colour fading out across a view — wrong for anything that is meant
     * to look identical near and far, like the chunk overlay.
     */
    public static void edgeFlat(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                                double x0, double z0, double x1, double z1, double y, int color, float width) {
        VertexConsumer buffer = bufferSource.getBuffer(LINES);
        PoseStack.Pose pose = poseStack.last();
        float ax = (float) (x0 - cam.x);
        float ay = (float) (y - cam.y);
        float az = (float) (z0 - cam.z);
        float bx = (float) (x1 - cam.x);
        float bz = (float) (z1 - cam.z);
        Vector3f normal = new Vector3f(bx - ax, 0.0F, bz - az);
        if (normal.lengthSquared() > 1.0E-9F) {
            normal.normalize();
        } else {
            normal.set(0.0F, 1.0F, 0.0F);
        }
        buffer.addVertex(pose, ax, ay, az).setColor(color).setNormal(pose, normal).setLineWidth(width);
        buffer.addVertex(pose, bx, ay, bz).setColor(color).setNormal(pose, normal).setLineWidth(width);
    }

    public static void edge(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                            double x0, double z0, double x1, double z1, double y, int color, float width) {
        VertexConsumer buffer = bufferSource.getBuffer(LINES);
        PoseStack.Pose pose = poseStack.last();
        float ax = (float) (x0 - cam.x);
        float ay = (float) (y - cam.y);
        float az = (float) (z0 - cam.z);
        float bx = (float) (x1 - cam.x);
        float by = ay;
        float bz = (float) (z1 - cam.z);
        Vector3f normal = new Vector3f(bx - ax, 0.0F, bz - az);
        if (normal.lengthSquared() > 1.0E-9F) {
            normal.normalize();
        } else {
            normal.set(0.0F, 1.0F, 0.0F);
        }
        float w = EspBoxRenderer.distanceAwareWidth(width, ax, ay, az, bx, by, bz);
        float a = Colors.alpha(color) / 255.0F;
        if (a <= 0.0F) {
            a = 1.0F;
        }
        emitSoft(buffer, pose, normal, ax, ay, az, bx, by, bz, color, w, a);
    }

    private static void emitSoft(VertexConsumer buffer, PoseStack.Pose pose, Vector3f normal,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 int color, float w, float a) {
        buffer.addVertex(pose, x1, y1, z1).setColor(Colors.withAlpha(color, a * 0.35F)).setNormal(pose, normal).setLineWidth(w * 2.6F);
        buffer.addVertex(pose, x2, y2, z2).setColor(Colors.withAlpha(color, a * 0.35F)).setNormal(pose, normal).setLineWidth(w * 2.6F);
        buffer.addVertex(pose, x1, y1, z1).setColor(Colors.withAlpha(color, a * 0.72F)).setNormal(pose, normal).setLineWidth(w * 1.55F);
        buffer.addVertex(pose, x2, y2, z2).setColor(Colors.withAlpha(color, a * 0.72F)).setNormal(pose, normal).setLineWidth(w * 1.55F);
        buffer.addVertex(pose, x1, y1, z1).setColor(Colors.withAlpha(color, a)).setNormal(pose, normal).setLineWidth(w);
        buffer.addVertex(pose, x2, y2, z2).setColor(Colors.withAlpha(color, a)).setNormal(pose, normal).setLineWidth(w);
    }

    /**
     * Axis-aligned border segment drawn as a flat quad rather than a GL line.
     * <p>
     * The reason is colour. Lines go through {@code rendertype_lines}, which is
     * the one shader here that applies fog — {@code linear_fog(color, ...,
     * FogColor)} — so a border picks up whatever the fog is at that distance.
     * Underwater that is a strong blue, which is why the chunk outlines turned
     * blue and their corners worst of all, where two fogged segments overlap.
     * The fill never had the problem: it runs on {@code position_color}, which
     * has no fog term at all.
     * <p>
     * Width is in blocks, not pixels, so it thins with distance the way the world
     * does. A constant-pixel border cannot be had without the line shader.
     */
    public static void edgeQuad(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                                double x0, double z0, double x1, double z1, double y, int color, double width) {
        double half = width * 0.5;
        double ax0;
        double az0;
        double ax1;
        double az1;
        if (Math.abs(x1 - x0) >= Math.abs(z1 - z0)) {
            ax0 = Math.min(x0, x1);
            ax1 = Math.max(x0, x1);
            az0 = z0 - half;
            az1 = z0 + half;
        } else {
            az0 = Math.min(z0, z1);
            az1 = Math.max(z0, z1);
            ax0 = x0 - half;
            ax1 = x0 + half;
        }
        fillQuad(bufferSource, poseStack, cam, ax0, az0, ax1, az1, y, color);
    }

    /**
     * Soft border segment that holds its colour and its on-screen thickness.
     * <p>
     * {@link #edge} looks right but goes through {@code rendertype_lines}, the one
     * shader here that applies fog — {@code linear_fog(color, vertexDistance,
     * FogStart, FogEnd, FogColor)} — so a border takes on the fog colour with
     * distance and underwater, which is why far edges went blue and submerged ones
     * darker blue. The fill never did: {@code position_color} has no fog term.
     * <p>
     * Drawing quads on the fill's pipeline avoids the fog, but a fixed world width
     * thins with distance, which is what made the first attempt look wrong. So the
     * width is derived from the distance to the segment: one pixel subtends
     * {@code 2·tan(fov/2)/height} radians, so multiplying by distance gives the
     * world size of a pixel there. The result is constant thickness on screen, the
     * same as a line, with none of the fog.
     * <p>
     * Three nested quads at the widths and alphas {@link #edge} uses, so the soft
     * edge is preserved rather than a hard-edged bar.
     */
    public static void edgeSoftFlat(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                                    double x0, double z0, double x1, double z1, double y, int color, float pixels) {
        double midX = (x0 + x1) * 0.5 - cam.x;
        double midY = y - cam.y;
        double midZ = (z0 + z1) * 0.5 - cam.z;
        double distance = Math.sqrt(midX * midX + midY * midY + midZ * midZ);
        double perPixel = worldSizeOfPixel(distance);
        float a = Colors.alpha(color) / 255.0F;
        if (a <= 0.0F) {
            a = 1.0F;
        }
        double w = Math.max(0.02, pixels * perPixel);
        edgeQuad(bufferSource, poseStack, cam, x0, z0, x1, z1, y, Colors.withAlpha(color, a * 0.35F), w * 2.6);
        edgeQuad(bufferSource, poseStack, cam, x0, z0, x1, z1, y, Colors.withAlpha(color, a * 0.72F), w * 1.55);
        edgeQuad(bufferSource, poseStack, cam, x0, z0, x1, z1, y, Colors.withAlpha(color, a), w);
    }

    /**
     * Single-pixel-ish border on world overlays. Width is derived from screen pixels at
     * the segment distance but capped so elytra-height views do not paint metre-wide edges.
     */
    public static void edgeFlatCapped(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                                      double x0, double z0, double x1, double z1, double y, int color,
                                      float pixels, double maxWorldWidth) {
        double midX = (x0 + x1) * 0.5 - cam.x;
        double midY = y - cam.y;
        double midZ = (z0 + z1) * 0.5 - cam.z;
        double distance = Math.sqrt(midX * midX + midY * midY + midZ * midZ);
        double w = Math.min(maxWorldWidth, Math.max(0.015, pixels * worldSizeOfPixel(distance)));
        edgeQuad(bufferSource, poseStack, cam, x0, z0, x1, z1, y, color, w);
    }

    /** World size of one screen pixel at the given distance from the camera. */
    private static double worldSizeOfPixel(double distance) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        int height = Math.max(1, mc.getWindow().getHeight());
        double fov = mc.options.fov().get();
        return 2.0 * Math.tan(Math.toRadians(fov) * 0.5) / height * Math.max(distance, 0.1);
    }

    public static void marker(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                              double x, double z, double y, double r, int color) {
        fillQuadRot(bufferSource, poseStack, cam, x, z, y, r, color);
        int outline = Colors.withAlpha(color, 1.0F);
        edge(bufferSource, poseStack, cam, x - r, z, x, z - r, y, outline, 2.0F);
        edge(bufferSource, poseStack, cam, x, z - r, x + r, z, y, outline, 2.0F);
        edge(bufferSource, poseStack, cam, x + r, z, x, z + r, y, outline, 2.0F);
        edge(bufferSource, poseStack, cam, x, z + r, x - r, z, y, outline, 2.0F);
    }

    private static void fillQuadRot(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                                    double cx, double cz, double y, double r, int color) {
        VertexConsumer buffer = bufferSource.getBuffer(FILL);
        PoseStack.Pose pose = poseStack.last();
        float fy = (float) (y - cam.y);
        buffer.addVertex(pose, (float) (cx - r - cam.x), fy, (float) (cz - cam.z)).setColor(color);
        buffer.addVertex(pose, (float) (cx - cam.x), fy, (float) (cz - r - cam.z)).setColor(color);
        buffer.addVertex(pose, (float) (cx + r - cam.x), fy, (float) (cz - cam.z)).setColor(color);
        buffer.addVertex(pose, (float) (cx - cam.x), fy, (float) (cz + r - cam.z)).setColor(color);
    }

    public static void flush(MultiBufferSource.BufferSource bufferSource) {
        bufferSource.endBatch(ESP_QUADS);
        bufferSource.endBatch(FILL);
        bufferSource.endBatch(LINES);
    }

    static {
        FILL_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation("ferroclient/pipeline/flat_fill")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .build();
        FILL = RenderType.create("ferroclient:flat_fill",
            RenderSetup.builder(FILL_PIPELINE).sortOnUpload().createRenderSetup());
        ESP_QUAD_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation("ferroclient/pipeline/esp_quads")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .build();
        ESP_QUADS = RenderType.create("ferroclient:esp_quads",
            RenderSetup.builder(ESP_QUAD_PIPELINE).createRenderSetup());
        LINE_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation("ferroclient/pipeline/flat_lines")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .build();
        LINES = RenderType.create("ferroclient:flat_lines",
            RenderSetup.builder(LINE_PIPELINE).createRenderSetup());
    }
}
