package dev.activityv4.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import dev.activityv4.render.marker.MarkerStrokes;
import java.util.Arrays;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public final class ThroughWallRenderer
implements MarkerStrokes.RawLineSink {
    private static final RenderPipeline QUAD_PIPELINE = RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET).withLocation(Identifier.of("activity_v4_extensions", "pipeline/world_quads")).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).build();
    private static final RenderPipeline LINE_PIPELINE = RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET).withLocation(Identifier.of("activity_v4_extensions", "pipeline/world_lines")).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).build();
    private static RenderLayer quadLayer;
    private static RenderLayer lineLayer;
    private final MinecraftClient client = MinecraftClient.getInstance();
    private final VertexBatch quadBatch = new VertexBatch();
    private final VertexBatch lineBatch = new VertexBatch();
    private double originX;
    private double originY;
    private double originZ;

    private static void ensureRenderLayers() {
        if (quadLayer == null) {
            quadLayer = RenderLayer.of("specterplus_world_quads", RenderSetup.builder(QUAD_PIPELINE).translucent().build());
            lineLayer = RenderLayer.of("specterplus_world_lines", RenderSetup.builder(LINE_PIPELINE).translucent().build());
        }
    }

    public void beginFrame() {
        this.quadBatch.vertexCount = 0;
        this.lineBatch.vertexCount = 0;
        this.originX = WorldToScreenProjector.getCameraX();
        this.originY = WorldToScreenProjector.getCameraY();
        this.originZ = WorldToScreenProjector.getCameraZ();
    }

    public void submitBatches(OrderedRenderCommandQueue queue, MatrixStack matrices) {
        if (this.quadBatch.vertexCount != 0 || this.lineBatch.vertexCount != 0) {
            ThroughWallRenderer.ensureRenderLayers();
            this.quadBatch.flushTo(queue, matrices, quadLayer, false);
            this.lineBatch.flushTo(queue, matrices, lineLayer, true);
        }
    }

    private void addWorldVertex(VertexBatch batch, double worldX, double worldY, double worldZ, int color) {
        batch.appendVertex((float)(worldX - this.originX), (float)(worldY - this.originY), (float)(worldZ - this.originZ), color);
    }

    @Override
    public void bypassRawLine(double startX, double startY, double startZ, double endX, double endY, double endZ, int color) {
        if (color >>> 24 != 0) {
            this.addWorldVertex(this.lineBatch, startX, startY, startZ, color);
            this.addWorldVertex(this.lineBatch, endX, endY, endZ, color);
        }
    }

    public void addQuad(double firstX, double firstY, double firstZ, double secondX, double secondY, double secondZ, double thirdX, double thirdY, double thirdZ, double fourthX, double fourthY, double fourthZ, int color) {
        if (color >>> 24 != 0) {
            this.addWorldVertex(this.quadBatch, firstX, firstY, firstZ, color);
            this.addWorldVertex(this.quadBatch, secondX, secondY, secondZ, color);
            this.addWorldVertex(this.quadBatch, thirdX, thirdY, thirdZ, color);
            this.addWorldVertex(this.quadBatch, fourthX, fourthY, fourthZ, color);
        }
    }

    public void addFlatRect(double minX, double minZ, double maxX, double maxZ, double y, int color) {
        this.addQuad(minX, y, minZ, maxX, y, minZ, maxX, y, maxZ, minX, y, maxZ, color);
    }

    public void addBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int fillColor, int outlineColor) {
        if (fillColor >>> 24 != 0) {
            this.addQuad(minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, fillColor);
            this.addQuad(minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, fillColor);
            this.addQuad(minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, maxX, minY, minZ, fillColor);
            this.addQuad(minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, fillColor);
            this.addQuad(minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, fillColor);
            this.addQuad(maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ, fillColor);
        }
        if (outlineColor >>> 24 != 0) {
            this.addEdge(minX, minY, minZ, maxX, minY, minZ, outlineColor);
            this.addEdge(maxX, minY, minZ, maxX, minY, maxZ, outlineColor);
            this.addEdge(maxX, minY, maxZ, minX, minY, maxZ, outlineColor);
            this.addEdge(minX, minY, maxZ, minX, minY, minZ, outlineColor);
            this.addEdge(minX, maxY, minZ, maxX, maxY, minZ, outlineColor);
            this.addEdge(maxX, maxY, minZ, maxX, maxY, maxZ, outlineColor);
            this.addEdge(maxX, maxY, maxZ, minX, maxY, maxZ, outlineColor);
            this.addEdge(minX, maxY, maxZ, minX, maxY, minZ, outlineColor);
            this.addEdge(minX, minY, minZ, minX, maxY, minZ, outlineColor);
            this.addEdge(maxX, minY, minZ, maxX, maxY, minZ, outlineColor);
            this.addEdge(maxX, minY, maxZ, maxX, maxY, maxZ, outlineColor);
            this.addEdge(minX, minY, maxZ, minX, maxY, maxZ, outlineColor);
        }
    }

    public void addEdge(double startX, double startY, double startZ, double endX, double endY, double endZ, int color) {
        MarkerStrokes.edge(this, startX, startY, startZ, endX, endY, endZ, color);
    }

    private static final class VertexBatch {
        float[] positions = new float[3072];
        int[] colors = new int[1024];
        int vertexCount;

        private VertexBatch() {
        }

        void appendVertex(float relativeX, float relativeY, float relativeZ, int color) {
            if (this.vertexCount == this.colors.length) {
                this.positions = Arrays.copyOf(this.positions, this.positions.length * 2);
                this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
            }
            this.positions[3 * this.vertexCount] = relativeX;
            this.positions[3 * this.vertexCount + 1] = relativeY;
            this.positions[3 * this.vertexCount + 2] = relativeZ;
            this.colors[this.vertexCount++] = color;
        }

        void flushTo(OrderedRenderCommandQueue queue, MatrixStack matrices, RenderLayer renderLayer, boolean asLines) {
            if (this.vertexCount != 0) {
                int count = this.vertexCount;
                queue.submitCustom(matrices, renderLayer, (matrixEntry, consumer) -> {
                    if (asLines) {
                        int segmentStart = 0;
                        while (segmentStart + 1 < count) {
                            float deltaX = this.positions[3 * segmentStart + 3] - this.positions[3 * segmentStart];
                            float deltaY = this.positions[3 * segmentStart + 4] - this.positions[3 * segmentStart + 1];
                            float deltaZ = this.positions[3 * segmentStart + 5] - this.positions[3 * segmentStart + 2];
                            float length = (float)Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
                            if (length < 1.0E-6f) {
                                length = 1.0f;
                            }
                            for (int endpoint = 0; endpoint < 2; ++endpoint) {
                                int vertexIndex = segmentStart + endpoint;
                                consumer.vertex(matrixEntry, this.positions[3 * vertexIndex], this.positions[3 * vertexIndex + 1], this.positions[3 * vertexIndex + 2]).color(this.colors[vertexIndex]).normal(matrixEntry, deltaX / length, deltaY / length, deltaZ / length).lineWidth(2.0f);
                            }
                            segmentStart += 2;
                        }
                    } else {
                        for (int index = 0; index < count; ++index) {
                            consumer.vertex(matrixEntry, this.positions[3 * index], this.positions[3 * index + 1], this.positions[3 * index + 2]).color(this.colors[index]);
                        }
                    }
                });
                this.vertexCount = 0;
            }
        }
    }
}
