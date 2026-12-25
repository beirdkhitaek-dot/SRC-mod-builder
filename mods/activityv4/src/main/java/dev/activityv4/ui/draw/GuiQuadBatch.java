package dev.activityv4.ui.draw;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.activityv4.feature.ExtensionBootstrap;
import java.util.Arrays;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class GuiQuadBatch {
    private static final int FLOATS_PER_QUAD = 8;
    private final RenderPipeline renderPipeline;
    private final TextureSetup guiTextures;
    private final boolean textured;
    private final Matrix3x2f pose;
    @Nullable
    private final ScreenRect scissorRect;
    private float[] quadData = new float[128];
    private int[] quadColors = new int[32];
    private int quadCount;
    private float minX = Float.MAX_VALUE;
    private float minY = Float.MAX_VALUE;
    private float maxX = -3.4028235E38f;
    private float maxY = -3.4028235E38f;
    private static float alphaMultiplier = 1.0f;
    private static final float[] ALPHA_STACK = new float[16];
    private static int alphaStackDepth;

    private GuiQuadBatch(RenderPipeline pipeline, TextureSetup textures, boolean isTextured, Matrix3x2f poseMatrix, @Nullable ScreenRect scissor) {
        this.renderPipeline = pipeline;
        this.guiTextures = textures;
        this.textured = isTextured;
        this.pose = poseMatrix;
        this.scissorRect = scissor;
    }

    public static GuiQuadBatch createSolid(DrawContext context) {
        return new GuiQuadBatch(RenderPipelines.GUI, TextureSetup.empty(), false, new Matrix3x2f((Matrix3x2fc)context.getMatrices()), context.scissorStack.peekLast());
    }

    @Nullable
    public static GuiQuadBatch createTextured(DrawContext context, Identifier textureId) {
        AbstractTexture texture = ExtensionBootstrap.CLIENT.getTextureManager().getTexture(textureId);
        return texture != null && texture.getGlTextureView() != null ? new GuiQuadBatch(RenderPipelines.GUI_TEXTURED, TextureSetup.of(texture.getGlTextureView(), texture.getSampler()), true, new Matrix3x2f((Matrix3x2fc)context.getMatrices()), context.scissorStack.peekLast()) : null;
    }

    public void addRect(float left, float top, float right, float bottom, int color) {
        this.addQuad(left, top, right, bottom, 0.0f, 0.0f, 0.0f, 0.0f, color, color);
    }

    public void addGradientRect(float left, float top, float right, float bottom, int topColor, int bottomColor) {
        this.addQuad(left, top, right, bottom, 0.0f, 0.0f, 0.0f, 0.0f, topColor, bottomColor);
    }

    public void addTexturedRect(float left, float top, float right, float bottom, float minU, float minV, float maxU, float maxV, int topColor, int bottomColor) {
        this.addQuad(left, top, right, bottom, minU, minV, maxU, maxV, topColor, bottomColor);
    }

    public static void pushAlpha(float alpha) {
        if (alphaStackDepth < ALPHA_STACK.length) {
            GuiQuadBatch.ALPHA_STACK[GuiQuadBatch.alphaStackDepth] = alphaMultiplier;
        }
        ++alphaStackDepth;
        alphaMultiplier *= Math.clamp(alpha, 0.0f, 1.0f);
    }

    public static void popAlpha() {
        if (alphaStackDepth > 0 && --alphaStackDepth < ALPHA_STACK.length) {
            alphaMultiplier = ALPHA_STACK[alphaStackDepth];
        }
    }

    public static float currentAlpha() {
        return alphaMultiplier;
    }

    public static int applyAlpha(int color) {
        return alphaMultiplier >= 1.0f ? color : Math.round((float)(color >>> 24) * alphaMultiplier) << 24 | color & 0xFFFFFF;
    }

    private void addQuad(float left, float top, float right, float bottom, float minU, float minV, float maxU, float maxV, int startColor, int endColor) {
        if (alphaMultiplier < 1.0f) {
            startColor = GuiQuadBatch.applyAlpha(startColor);
            endColor = GuiQuadBatch.applyAlpha(endColor);
        }
        if (!(right <= left) && !(bottom <= top) && (startColor | endColor) >>> 24 != 0) {
            if ((this.quadCount + 1) * 8 > this.quadData.length) {
                this.quadData = Arrays.copyOf(this.quadData, this.quadData.length * 2);
                this.quadColors = Arrays.copyOf(this.quadColors, this.quadColors.length * 2);
            }
            this.quadColors[2 * this.quadCount] = startColor;
            this.quadColors[2 * this.quadCount + 1] = endColor;
            int offset = this.quadCount++ * 8;
            this.quadData[offset] = left;
            this.quadData[offset + 1] = top;
            this.quadData[offset + 2] = right;
            this.quadData[offset + 3] = bottom;
            this.quadData[offset + 4] = minU;
            this.quadData[offset + 5] = minV;
            this.quadData[offset + 6] = maxU;
            this.quadData[offset + 7] = maxV;
            this.minX = Math.min(this.minX, left);
            this.minY = Math.min(this.minY, top);
            this.maxX = Math.max(this.maxX, right);
            this.maxY = Math.max(this.maxY, bottom);
        }
    }

    public void submit(DrawContext context) {
        if (this.quadCount != 0) {
            int left = (int)Math.floor(this.minX);
            int top = (int)Math.floor(this.minY);
            int boundsWidth = (int)Math.ceil(this.maxX) - left;
            int boundsHeight = (int)Math.ceil(this.maxY) - top;
            ScreenRect bounds = new ScreenRect(left, top, Math.max(1, boundsWidth), Math.max(1, boundsHeight)).transformEachVertex((Matrix3x2fc)this.pose);
            if (this.scissorRect != null) {
                bounds = this.scissorRect.intersection(bounds);
            }
            if (bounds != null) {
                context.state.addSimpleElement(new GuiQuadBatchState(this.renderPipeline, this.guiTextures, this.textured, this.pose, Arrays.copyOf(this.quadData, this.quadCount * 8), Arrays.copyOf(this.quadColors, this.quadCount * 2), this.quadCount, this.scissorRect, bounds));
            }
        }
    }

    private record GuiQuadBatchState(RenderPipeline renderPipeline, TextureSetup guiTextures, boolean textured, Matrix3x2f pose, float[] vertexData, int[] vertexColors, int quadCount, @Nullable ScreenRect scissorRect, ScreenRect screenBounds) implements SimpleGuiElementRenderState
    {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            for (int index = 0; index < this.quadCount; ++index) {
                int offset = index * 8;
                float startX = this.vertexData[offset];
                float startY = this.vertexData[offset + 1];
                float endX = this.vertexData[offset + 2];
                float endY = this.vertexData[offset + 3];
                int startColor = this.vertexColors[2 * index];
                int endColor = this.vertexColors[2 * index + 1];
                if (this.textured) {
                    float startU = this.vertexData[offset + 4];
                    float startV = this.vertexData[offset + 5];
                    float endU = this.vertexData[offset + 6];
                    float endV = this.vertexData[offset + 7];
                    consumer.vertex((Matrix3x2fc)this.pose, startX, startY).texture(startU, startV).color(startColor);
                    consumer.vertex((Matrix3x2fc)this.pose, startX, endY).texture(startU, endV).color(endColor);
                    consumer.vertex((Matrix3x2fc)this.pose, endX, endY).texture(endU, endV).color(endColor);
                    consumer.vertex((Matrix3x2fc)this.pose, endX, startY).texture(endU, startV).color(startColor);
                    continue;
                }
                consumer.vertex((Matrix3x2fc)this.pose, startX, startY).color(startColor);
                consumer.vertex((Matrix3x2fc)this.pose, startX, endY).color(endColor);
                consumer.vertex((Matrix3x2fc)this.pose, endX, endY).color(endColor);
                consumer.vertex((Matrix3x2fc)this.pose, endX, startY).color(startColor);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return this.renderPipeline;
        }

        @Override
        public TextureSetup textureSetup() {
            return this.guiTextures;
        }

        public boolean isTextured() {
            return this.textured;
        }

        public Matrix3x2f getPose() {
            return this.pose;
        }

        public float[] getVertexData() {
            return this.vertexData;
        }

        public int[] getVertexColors() {
            return this.vertexColors;
        }

        public int getQuadCount() {
            return this.quadCount;
        }

        @Override
        @Nullable
        public ScreenRect scissorArea() {
            return this.scissorRect;
        }

        @Override
        public ScreenRect bounds() {
            return this.screenBounds;
        }
    }
}
