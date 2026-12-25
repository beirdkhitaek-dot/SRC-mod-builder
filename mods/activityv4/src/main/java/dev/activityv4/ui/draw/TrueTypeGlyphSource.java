package dev.activityv4.ui.draw;

import dev.activityv4.util.ActivityLog;
import it.unimi.dsi.fastutil.ints.Int2BooleanMap;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2FloatMap;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import java.io.InputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

final class TrueTypeGlyphSource {
    private static final float CAP_HEIGHT_PIXELS = 6.6f;
    private static final float LETTER_SPACING = 0.15f;
    private final STBTTFontinfo fontInfo;
    private final ByteBuffer fontData;
    private final float pixelScale;
    private final Int2BooleanMap glyphPresenceCache = new Int2BooleanOpenHashMap();
    private final Int2FloatMap advanceCache = new Int2FloatOpenHashMap();
    private final Long2FloatMap kerningCache = new Long2FloatOpenHashMap();

    private TrueTypeGlyphSource(STBTTFontinfo info, ByteBuffer data, float scale) {
        this.fontInfo = info;
        this.fontData = data;
        this.pixelScale = scale;
    }

    static TrueTypeGlyphSource load(String resourcePath) {
        try (InputStream stream = TrueTypeGlyphSource.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IllegalStateException("missing " + resourcePath);
            }
            byte[] bytes = stream.readAllBytes();
            ByteBuffer buffer = MemoryUtil.memAlloc(bytes.length);
            buffer.put(bytes).flip();
            STBTTFontinfo info = STBTTFontinfo.create();
            if (!STBTruetype.stbtt_InitFont(info, buffer)) {
                throw new IllegalStateException("not a font: " + resourcePath);
            }
            float capHeight;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer boxLeft = stack.mallocInt(1);
                IntBuffer boxBottom = stack.mallocInt(1);
                IntBuffer boxRight = stack.mallocInt(1);
                IntBuffer boxTop = stack.mallocInt(1);
                STBTruetype.stbtt_GetCodepointBox(info, 72, boxLeft, boxBottom, boxRight, boxTop);
                capHeight = Math.max(1, boxTop.get(0));
            }
            return new TrueTypeGlyphSource(info, buffer, 6.6f / capHeight);
        }
        catch (Exception readError) {
            ActivityLog.LOGGER.warn("Clean theme: could not read the font " + resourcePath, (Throwable)readError);
            return null;
        }
    }

    boolean hasGlyph(int codepoint) {
        return this.glyphPresenceCache.computeIfAbsent(codepoint, requestedCodepoint -> requestedCodepoint == 32 || STBTruetype.stbtt_FindGlyphIndex(this.fontInfo, requestedCodepoint) != 0);
    }

    float advanceOf(int codepoint) {
        return this.advanceCache.computeIfAbsent(codepoint, this::measureAdvance);
    }

    private float measureAdvance(int codepoint) {
        float advanceWidth;
        try (MemoryStack stack = MemoryStack.stackPush();){
            IntBuffer advanceBuffer = stack.mallocInt(1);
            IntBuffer bearingBuffer = stack.mallocInt(1);
            STBTruetype.stbtt_GetCodepointHMetrics(this.fontInfo, codepoint, advanceBuffer, bearingBuffer);
            advanceWidth = (float)advanceBuffer.get(0) * this.pixelScale + 0.15f;
        }
        return advanceWidth;
    }

    float kerningBetween(int leftCodepoint, int rightCodepoint) {
        return this.kerningCache.computeIfAbsent((long)leftCodepoint << 32 | (long)rightCodepoint & 0xFFFFFFFFL, pairKey -> (float)STBTruetype.stbtt_GetCodepointKernAdvance(this.fontInfo, leftCodepoint, rightCodepoint) * this.pixelScale);
    }

    GlyphBitmap rasterizeGlyph(int codepoint, float sizeScale, int baselineY) {
        GlyphBitmap bitmap;
        rasterized: {
            GlyphBitmap noBitmap;
            float rasterScale = this.pixelScale * sizeScale;
            try (MemoryStack stack = MemoryStack.stackPush();){
                IntBuffer leftBuffer = stack.mallocInt(1);
                IntBuffer topBuffer = stack.mallocInt(1);
                IntBuffer rightBuffer = stack.mallocInt(1);
                IntBuffer bottomBuffer = stack.mallocInt(1);
                STBTruetype.stbtt_GetCodepointBitmapBox(this.fontInfo, codepoint, rasterScale, rasterScale, leftBuffer, topBuffer, rightBuffer, bottomBuffer);
                int glyphWidth = rightBuffer.get(0) - leftBuffer.get(0);
                int glyphHeight = bottomBuffer.get(0) - topBuffer.get(0);
                if (glyphWidth > 0 && glyphHeight > 0) {
                    ByteBuffer pixels = MemoryUtil.memAlloc((glyphWidth * glyphHeight));
                    try {
                        STBTruetype.stbtt_MakeCodepointBitmap(this.fontInfo, pixels, glyphWidth, glyphHeight, glyphWidth, rasterScale, rasterScale, codepoint);
                        float[] alphas = new float[glyphWidth * glyphHeight];
                        for (int index = 0; index < alphas.length; ++index) {
                            float opacity = (float)(pixels.get(index) & 0xFF) / 255.0f;
                            alphas[index] = (float)Math.pow(opacity, 0.85);
                        }
                        bitmap = new GlyphBitmap(alphas, glyphWidth, glyphHeight, leftBuffer.get(0), baselineY + topBuffer.get(0));
                        break rasterized;
                    }
                    finally {
                        MemoryUtil.memFree((Buffer)pixels);
                    }
                }
                noBitmap = null;
            }
            return noBitmap;
        }
        return bitmap;
    }

    record GlyphBitmap(float[] coverage, int width, int height, int offsetX, int offsetY) {
    }
}
