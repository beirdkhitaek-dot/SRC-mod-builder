package dev.activityv4.ui.draw;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.activityv4.feature.ExtensionBootstrap;
import dev.activityv4.ui.theme.ThemeSettings;
import dev.activityv4.ui.theme.ThemeStyle;
import dev.activityv4.util.ActivityLog;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

public final class CardTextRenderer {
    private static final Identifier CARD_FONT_ID = Identifier.of("activity_v4_extensions", "font/card.json");
    private static final Identifier DEFAULT_FONT_ID = Identifier.ofVanilla("font/include/default.json");
    private static final int BASELINE_ASCENT = 7;
    private static final int ATLAS_WIDTH = 512;
    private static final int MAX_CACHED_ATLASES = 48;
    private static final Int2IntMap VANILLA_WIDTH_CACHE = new Int2IntOpenHashMap();
    private static final CardFont CARD_FONT = new CardFont(CARD_FONT_ID, DEFAULT_FONT_ID);
    private static final CardFont VANILLA_FONT = new CardFont(DEFAULT_FONT_ID);
    private static final CardFont SEMIBOLD_FONT = new CardFont("/assets/activity_v4_extensions/font/plus-jakarta-sans-semibold.ttf", DEFAULT_FONT_ID);
    private static int nextTextureNumber;
    private static final IntArrayList LINE_CODE_POINTS;
    private static final IntArrayList LINE_COLORS;
    private static final Map<String, String> TRIM_CACHE;
    private static CardFont trimCacheFont;

    private CardTextRenderer() {
    }

    public static void drawString(DrawContext context, String text, float x, float y, int color, boolean shadow) {
        CardTextRenderer.drawOrderedText(context, Text.literal(text).asOrderedText(), x, y, color, shadow);
    }

    public static void drawText(DrawContext context, Text text, float x, float y, int color, boolean shadow) {
        CardTextRenderer.drawOrderedText(context, text.asOrderedText(), x, y, color, shadow);
    }

    public static void drawOrderedText(DrawContext context, OrderedText text, float x, float y, int color, boolean shadow) {
        if (!GuiProfiler.isProfiling()) {
            CardTextRenderer.renderOrderedText(context, text, x, y, color, shadow);
        } else {
            long startNanos = System.nanoTime();
            CardTextRenderer.renderOrderedText(context, text, x, y, color, shadow);
            GuiProfiler.recordText(System.nanoTime() - startNanos, LINE_CODE_POINTS.size());
        }
    }

    private static void renderOrderedText(DrawContext context, OrderedText text, float x, float y, int color, boolean shadow) {
        Matrix3x2fStack matrices = context.getMatrices();
        int guiScale = ExtensionBootstrap.CLIENT.getWindow().getScaleFactor();
        float pixelScale = matrices.m00 * (float)guiScale;
        if (!(pixelScale <= 0.0f)) {
            float pixelX = (matrices.m00 * x + matrices.m10 * y + matrices.m20) * (float)guiScale;
            float pixelY = (matrices.m01 * x + matrices.m11 * y + matrices.m21) * (float)guiScale;
            LINE_CODE_POINTS.clear();
            LINE_COLORS.clear();
            text.accept((index, style, codePoint) -> {
                TextColor textColor = style.getColor();
                LINE_CODE_POINTS.add(codePoint);
                LINE_COLORS.add(textColor == null ? color : color & 0xFF000000 | textColor.getRgb());
                return true;
            });
            if (!LINE_CODE_POINTS.isEmpty()) {
                CardFont font = CardTextRenderer.getActiveFont();
                GlyphAtlas atlas = CardTextRenderer.getAtlas(font, pixelScale);
                if (atlas != null && !font.getBitmapGlyphs().isEmpty()) {
                    matrices.pushMatrix();
                    matrices.identity();
                    matrices.scale(1.0f / (float)guiScale, 1.0f / (float)guiScale);
                    GuiQuadBatch batch = GuiQuadBatch.createTextured(context, atlas.textureId);
                    if (batch != null) {
                        if (shadow) {
                            CardTextRenderer.drawGlyphPass(batch, font, atlas, pixelX, pixelY, pixelScale, font.getTtfFont() != null ? Math.max(1, Math.round(pixelScale * 0.5f)) : Math.max(1, Math.round(pixelScale)), true);
                        }
                        CardTextRenderer.drawGlyphPass(batch, font, atlas, pixelX, pixelY, pixelScale, 0, false);
                        batch.submit(context);
                    }
                    matrices.popMatrix();
                } else {
                    context.drawText(ExtensionBootstrap.CLIENT.textRenderer, text, Math.round(x), Math.round(y), color, shadow);
                }
            }
        }
    }

    private static void drawGlyphPass(GuiQuadBatch batch, CardFont font, GlyphAtlas atlas, float originX, float originY, float pixelScale, int shadowOffset, boolean isShadow) {
        int baselineY = Math.round(originY) + shadowOffset;
        TrueTypeGlyphSource kerningFont = font.getTtfFont();
        float penX = 0.0f;
        for (int index = 0; index < LINE_CODE_POINTS.size(); ++index) {
            AtlasGlyph glyph;
            int codePoint = LINE_CODE_POINTS.getInt(index);
            if (kerningFont != null && index > 0) {
                penX += CardTextRenderer.getKerning(kerningFont, LINE_CODE_POINTS.getInt(index - 1), codePoint);
            }
            if ((glyph = atlas.glyphs.get(codePoint)) != null) {
                int glyphColor = LINE_COLORS.getInt(index);
                if (isShadow) {
                    glyphColor = kerningFont != null ? (glyphColor >>> 24) * 3 / 5 << 24 | (glyphColor & 0xF8F8F8) >> 3 : glyphColor & 0xFF000000 | (glyphColor & 0xFCFCFC) >> 2;
                }
                int glyphLeft = Math.round(originX + penX * pixelScale) + glyph.bearingX + shadowOffset;
                int glyphTop = baselineY + glyph.bearingY;
                batch.addTexturedRect(glyphLeft, glyphTop, glyphLeft + glyph.width, glyphTop + glyph.height, (float)glyph.atlasX / 512.0f, (float)glyph.atlasY / (float)atlas.textureHeight, (float)(glyph.atlasX + glyph.width) / 512.0f, (float)(glyph.atlasY + glyph.height) / (float)atlas.textureHeight, glyphColor, glyphColor);
            }
            penX += CardTextRenderer.getAdvance(codePoint);
        }
    }

    private static float getKerning(TrueTypeGlyphSource kerningFont, int previousCodePoint, int codePoint) {
        return kerningFont.hasGlyph(previousCodePoint) && kerningFont.hasGlyph(codePoint) ? kerningFont.kerningBetween(previousCodePoint, codePoint) : 0.0f;
    }

    private static CardFont getActiveFont() {
        if (ThemeStyle.isClean() && SEMIBOLD_FONT.getTtfFont() != null) {
            return SEMIBOLD_FONT;
        }
        return ThemeSettings.useCustomFont ? CARD_FONT : VANILLA_FONT;
    }

    private static float getAdvance(int codePoint) {
        CardFont font = CardTextRenderer.getActiveFont();
        TrueTypeGlyphSource kerningFont = font.getTtfFont();
        return kerningFont != null && kerningFont.hasGlyph(codePoint) ? kerningFont.advanceOf(codePoint) : (float)CardTextRenderer.getBitmapAdvance(font, codePoint);
    }

    private static int getBitmapAdvance(CardFont font, int codePoint) {
        BitmapGlyph bitmapGlyph = font.getBitmapGlyphs().get(codePoint);
        if (bitmapGlyph != null && bitmapGlyph.advance >= 0) {
            return bitmapGlyph.advance;
        }
        int cachedWidth = VANILLA_WIDTH_CACHE.getOrDefault(codePoint, -1);
        if (cachedWidth >= 0) {
            return cachedWidth;
        }
        int vanillaWidth = ExtensionBootstrap.CLIENT.textRenderer.getWidth(Character.toString(codePoint));
        VANILLA_WIDTH_CACHE.put(codePoint, vanillaWidth);
        return vanillaWidth;
    }

    public static int getStringWidth(String text) {
        int codePoint;
        float totalWidth = 0.0f;
        for (int offset = 0; offset < text.length(); offset += Character.charCount(codePoint)) {
            codePoint = text.codePointAt(offset);
            totalWidth += CardTextRenderer.getAdvance(codePoint);
        }
        return (int)Math.ceil(totalWidth);
    }

    public static String trimString(String text, int maxWidth) {
        String result;
        String source = text;
        int widthLimit = maxWidth;
        String cacheKey = widthLimit + "\u0000" + source;
        CardFont activeFont = CardTextRenderer.getActiveFont();
        if (trimCacheFont == activeFont) {
            String cachedResult = TRIM_CACHE.get(cacheKey);
            if (cachedResult != null) {
                return cachedResult;
            }
        } else {
            TRIM_CACHE.clear();
            trimCacheFont = activeFont;
        }
        if (CardTextRenderer.getStringWidth(text) <= maxWidth) {
            result = text;
        } else {
            float availableWidth = maxWidth - CardTextRenderer.getStringWidth("...");
            if (availableWidth <= 0.0f) {
                result = "";
            } else {
                int codePoint;
                float advance;
                float usedWidth = 0.0f;
                int cutIndex = 0;
                int scanIndex = 0;
                while (scanIndex < text.length() && !(usedWidth + (advance = CardTextRenderer.getAdvance(codePoint = text.codePointAt(scanIndex))) > availableWidth)) {
                    usedWidth += advance;
                    cutIndex = scanIndex += Character.charCount(codePoint);
                }
                String prefix = text.substring(0, cutIndex).stripTrailing();
                result = prefix + "...";
            }
        }
        if (TRIM_CACHE.size() > 2048) {
            TRIM_CACHE.clear();
        }
        TRIM_CACHE.put(cacheKey, result);
        return result;
    }

    public static int getTextWidth(Text text) {
        return CardTextRenderer.getOrderedTextWidth(text.asOrderedText());
    }

    public static int getOrderedTextWidth(OrderedText text) {
        float[] totalWidth = new float[]{0.0f};
        text.accept((index, style, codePoint) -> {
            totalWidth[0] = totalWidth[0] + CardTextRenderer.getAdvance(codePoint);
            return true;
        });
        return (int)Math.ceil(totalWidth[0]);
    }

    public static OrderedText trimText(Text text, int maxWidth) {
        if (CardTextRenderer.getTextWidth(text) <= maxWidth) {
            return text.asOrderedText();
        }
        int availableWidth = Math.max(0, maxWidth - CardTextRenderer.getStringWidth("..."));
        IntArrayList keptCodePoints = new IntArrayList();
        ArrayList keptStyles = new ArrayList();
        float[] usedWidth = new float[]{0.0f};
        text.asOrderedText().accept((charIndex, style, codePoint) -> {
            float advance = CardTextRenderer.getAdvance(codePoint);
            if (usedWidth[0] + advance > (float)availableWidth) {
                return false;
            }
            usedWidth[0] = usedWidth[0] + advance;
            keptCodePoints.add(codePoint);
            keptStyles.add(style);
            return true;
        });
        while (!keptCodePoints.isEmpty() && keptCodePoints.getInt(keptCodePoints.size() - 1) == 32) {
            keptCodePoints.removeInt(keptCodePoints.size() - 1);
            keptStyles.removeLast();
        }
        return visitor -> {
            for (int index = 0; index < keptCodePoints.size(); ++index) {
                if (visitor.accept(index, (Style)keptStyles.get(index), keptCodePoints.getInt(index))) continue;
                return false;
            }
            for (int dotIndex = 0; dotIndex < 3; ++dotIndex) {
                if (visitor.accept(keptCodePoints.size() + dotIndex, Style.EMPTY, 46)) continue;
                return false;
            }
            return true;
        };
    }

    private static GlyphAtlas getAtlas(CardFont font, float pixelScale) {
        Int2ObjectMap<BitmapGlyph> bitmapGlyphs = font.getBitmapGlyphs();
        DeferredTextureDestroyer.destroyExpired();
        if (!font.commonGlyphsQueued) {
            font.commonGlyphsQueued = true;
            for (int asciiCodePoint = 32; asciiCodePoint < 127; ++asciiCodePoint) {
                if (!font.hasGlyph(asciiCodePoint)) continue;
                font.requestedCodePoints.add(asciiCodePoint);
            }
            for (int latinCodePoint = 160; latinCodePoint < 256; ++latinCodePoint) {
                if (!font.hasGlyph(latinCodePoint)) continue;
                font.requestedCodePoints.add(latinCodePoint);
            }
        }
        for (int index = 0; index < LINE_CODE_POINTS.size(); ++index) {
            int codePoint = LINE_CODE_POINTS.getInt(index);
            if (!font.hasGlyph(codePoint)) continue;
            font.requestedCodePoints.add(codePoint);
        }
        int sizeKey = font.getTtfFont() != null ? Math.round(pixelScale * 20.0f) * 5 : Math.round(pixelScale * 100.0f);
        GlyphAtlas atlas = font.atlasesBySize.get(sizeKey);
        if (atlas == null) {
            int textureNumber = nextTextureNumber++;
            atlas = new GlyphAtlas(Identifier.of("activity_v4_extensions", "card_text_" + textureNumber), (float)sizeKey / 100.0f);
            font.atlasesBySize.put(sizeKey, atlas);
            if (font.atlasesBySize.size() > 48) {
                Iterator<GlyphAtlas> atlasIterator = font.atlasesBySize.values().iterator();
                GlyphAtlas eldestAtlas = atlasIterator.next();
                atlasIterator.remove();
                if (eldestAtlas.texture != null) {
                    DeferredTextureDestroyer.retire(eldestAtlas.textureId);
                }
            }
        }
        if (atlas.bakedGlyphCount != font.requestedCodePoints.size()) {
            CardTextRenderer.rebuildGlyphAtlas(font, atlas);
        }
        return atlas.texture != null ? atlas : null;
    }

    private static void rebuildGlyphAtlas(CardFont font, GlyphAtlas atlas) {
        long startNanos = System.nanoTime();
        float atlasScale = atlas.scale;
        atlas.glyphs.clear();
        Int2ObjectMap<BitmapGlyph> bitmapGlyphs = font.getBitmapGlyphs();
        int[] codePoints = font.requestedCodePoints.toIntArray();
        int cursorX = 0;
        int cursorY = 0;
        int rowHeight = 0;
        int[][] positions = new int[codePoints.length][];
        float[][] coverages = new float[codePoints.length][];
        int[][] sizes = new int[codePoints.length][];
        int[][] bearings = new int[codePoints.length][];
        TrueTypeGlyphSource kerningFont = font.getTtfFont();
        int baselinePixels = Math.round(7.0f * atlasScale);
        for (int index = 0; index < codePoints.length; ++index) {
            int glyphHeight;
            int glyphWidth;
            if (kerningFont != null && kerningFont.hasGlyph(codePoints[index])) {
                TrueTypeGlyphSource.GlyphBitmap ttfGlyph = kerningFont.rasterizeGlyph(codePoints[index], atlasScale, baselinePixels);
                if (ttfGlyph == null) continue;
                glyphWidth = ttfGlyph.width();
                glyphHeight = ttfGlyph.height();
                coverages[index] = ttfGlyph.coverage();
                bearings[index] = new int[]{ttfGlyph.offsetX(), ttfGlyph.offsetY()};
            } else {
                BitmapGlyph bitmapGlyph = bitmapGlyphs.get(codePoints[index]);
                if (bitmapGlyph == null) continue;
                float bitmapScale = bitmapGlyph.scale * atlasScale;
                glyphWidth = Math.max(1, (int)Math.ceil((float)bitmapGlyph.width * bitmapScale));
                glyphHeight = Math.max(1, (int)Math.ceil((float)bitmapGlyph.height * bitmapScale));
                coverages[index] = CardTextRenderer.rasterizeBitmapGlyph(bitmapGlyph, bitmapScale, glyphWidth, glyphHeight);
                bearings[index] = new int[]{0, Math.round(bitmapGlyph.offsetY * atlasScale)};
            }
            if (cursorX + glyphWidth + 1 > 512) {
                cursorX = 0;
                cursorY += rowHeight + 1;
                rowHeight = 0;
            }
            positions[index] = new int[]{cursorX, cursorY};
            sizes[index] = new int[]{glyphWidth, glyphHeight};
            cursorX += glyphWidth + 1;
            rowHeight = Math.max(rowHeight, glyphHeight);
        }
        int atlasHeight = Math.max(1, cursorY + rowHeight);
        NativeImage image = new NativeImage(512, atlasHeight, true);
        for (int clearY = 0; clearY < atlasHeight; ++clearY) {
            for (int clearX = 0; clearX < 512; ++clearX) {
                image.setColorArgb(clearX, clearY, 0);
            }
        }
        for (int glyphIndex = 0; glyphIndex < codePoints.length; ++glyphIndex) {
            if (sizes[glyphIndex] == null) continue;
            int copyWidth = sizes[glyphIndex][0];
            int copyHeight = sizes[glyphIndex][1];
            for (int row = 0; row < copyHeight; ++row) {
                for (int column = 0; column < copyWidth; ++column) {
                    int alpha = Math.round(Math.min(1.0f, coverages[glyphIndex][row * copyWidth + column]) * 255.0f);
                    if (alpha <= 0) continue;
                    image.setColorArgb(positions[glyphIndex][0] + column, positions[glyphIndex][1] + row, alpha << 24 | 0xFFFFFF);
                }
            }
            atlas.glyphs.put(codePoints[glyphIndex], new AtlasGlyph(positions[glyphIndex][0], positions[glyphIndex][1], copyWidth, copyHeight, bearings[glyphIndex][0], bearings[glyphIndex][1]));
        }
        if (atlas.texture != null) {
            DeferredTextureDestroyer.retire(atlas.textureId);
            int textureNumber = nextTextureNumber++;
            atlas.textureId = Identifier.of("activity_v4_extensions", "card_text_" + textureNumber);
        }
        atlas.texture = new NativeImageBackedTexture(() -> "specterplus-card-text", image);
        ExtensionBootstrap.CLIENT.getTextureManager().registerTexture(atlas.textureId, atlas.texture);
        atlas.textureHeight = atlasHeight;
        atlas.bakedGlyphCount = font.requestedCodePoints.size();
        AtlasRebuildMonitor.recordRebuild(atlas.scale, System.nanoTime() - startNanos);
    }

    private static float[] rasterizeBitmapGlyph(BitmapGlyph glyph, float glyphScale, int outputWidth, int outputHeight) {
        float[] coverage = new float[outputWidth * outputHeight];
        for (int sourceY = 0; sourceY < glyph.height; ++sourceY) {
            for (int sourceX = 0; sourceX < glyph.width; ++sourceX) {
                if (!glyph.pixels[sourceY * glyph.width + sourceX]) continue;
                float left = (float)sourceX * glyphScale;
                float right = left + glyphScale;
                float top = (float)sourceY * glyphScale;
                float bottom = top + glyphScale;
                for (int destY = (int)Math.floor(top); destY < Math.min(outputHeight, (int)Math.ceil(bottom)); ++destY) {
                    float overlapY = Math.min(bottom, (float)(destY + 1)) - Math.max(top, (float)destY);
                    if (overlapY <= 0.0f) continue;
                    for (int destX = (int)Math.floor(left); destX < Math.min(outputWidth, (int)Math.ceil(right)); ++destX) {
                        float overlapX = Math.min(right, (float)(destX + 1)) - Math.max(left, (float)destX);
                        if (!(overlapX > 0.0f)) continue;
                        coverage[destY * outputWidth + destX] = coverage[destY * outputWidth + destX] + overlapX * overlapY;
                    }
                }
            }
        }
        return coverage;
    }

    private static Int2ObjectMap<BitmapGlyph> loadBitmapGlyphs(Identifier[] fontIds) {
        Int2ObjectOpenHashMap glyphMap = new Int2ObjectOpenHashMap();
        for (Identifier fontId : fontIds) {
            CardTextRenderer.readFontProviders(fontId, !fontId.equals(DEFAULT_FONT_ID), (Int2ObjectMap<BitmapGlyph>)glyphMap);
        }
        return glyphMap;
    }

    private static void readFontProviders(Identifier fontId, boolean computeAdvance, Int2ObjectMap<BitmapGlyph> glyphs) {
        try (BufferedReader reader = ExtensionBootstrap.CLIENT.getResourceManager().openAsReader(fontId);){
            JsonObject root = JsonParser.parseReader((Reader)reader).getAsJsonObject();
            for (JsonElement element : root.getAsJsonArray("providers")) {
                JsonObject provider = element.getAsJsonObject();
                if (!"bitmap".equals(provider.get("type").getAsString())) continue;
                CardTextRenderer.loadBitmapProvider(provider, computeAdvance, glyphs);
            }
        }
        catch (Exception error) {
            String fontName = String.valueOf(fontId);
            ActivityLog.LOGGER.warn("Card text: could not read the font " + fontName, (Throwable)error);
        }
    }

    private static void loadBitmapProvider(JsonObject provider, boolean computeAdvance, Int2ObjectMap<BitmapGlyph> glyphs) throws Exception {
        Identifier textureId = Identifier.of(provider.get("file").getAsString()).withPrefixedPath("textures/");
        int providerHeight = provider.has("height") ? provider.get("height").getAsInt() : 8;
        int ascent = provider.get("ascent").getAsInt();
        List<int[]> charRows = provider.getAsJsonArray("chars").asList().stream().map(charRow -> charRow.getAsString().codePoints().toArray()).toList();
        if (!charRows.isEmpty() && charRows.getFirst().length != 0) {
            try (InputStream stream = ExtensionBootstrap.CLIENT.getResourceManager().open(textureId);
                 NativeImage image = NativeImage.read(stream);){
                int cellWidth = image.getWidth() / charRows.getFirst().length;
                int cellHeight = image.getHeight() / charRows.size();
                float glyphScale = (float)providerHeight / (float)cellHeight;
                float verticalOffset = 7 - ascent;
                for (int rowIndex = 0; rowIndex < charRows.size(); ++rowIndex) {
                    int[] rowChars = charRows.get(rowIndex);
                    for (int columnIndex = 0; columnIndex < rowChars.length; ++columnIndex) {
                        int codePoint = rowChars[columnIndex];
                        if (codePoint == 0 || codePoint == 32 || glyphs.containsKey(codePoint)) continue;
                        int inkWidth = 0;
                        boolean[] cellPixels = new boolean[cellWidth * cellHeight];
                        for (int pixelRow = 0; pixelRow < cellHeight; ++pixelRow) {
                            for (int pixelColumn = 0; pixelColumn < cellWidth; ++pixelColumn) {
                                if (image.getColorArgb(columnIndex * cellWidth + pixelColumn, rowIndex * cellHeight + pixelRow) >>> 24 == 0) continue;
                                cellPixels[pixelRow * cellWidth + pixelColumn] = true;
                                inkWidth = Math.max(inkWidth, pixelColumn + 1);
                            }
                        }
                        if (inkWidth == 0) continue;
                        boolean[] trimmedPixels = new boolean[inkWidth * cellHeight];
                        for (int lineIndex = 0; lineIndex < cellHeight; ++lineIndex) {
                            System.arraycopy(cellPixels, lineIndex * cellWidth, trimmedPixels, lineIndex * inkWidth, inkWidth);
                        }
                        int advance = computeAdvance ? (int)(0.5f + (float)inkWidth * glyphScale) + 1 : -1;
                        glyphs.put(codePoint, new BitmapGlyph(trimmedPixels, inkWidth, cellHeight, glyphScale, verticalOffset, advance));
                    }
                }
            }
        }
    }

    static {
        LINE_CODE_POINTS = new IntArrayList();
        LINE_COLORS = new IntArrayList();
        TRIM_CACHE = new HashMap<String, String>();
    }

    private static final class CardFont {
        final Identifier[] fontIds;
        Int2ObjectMap<BitmapGlyph> bitmapGlyphs;
        final Map<Integer, GlyphAtlas> atlasesBySize = new LinkedHashMap<Integer, GlyphAtlas>(16, 0.75f, true);
        final IntSet requestedCodePoints = new IntOpenHashSet();
        final String ttfPath;
        TrueTypeGlyphSource ttfFont;
        boolean ttfLoadAttempted;
        boolean commonGlyphsQueued;

        CardFont(Identifier ... fontIds) {
            this((String)null, fontIds);
        }

        CardFont(String ttfPath, Identifier ... fontIds) {
            this.ttfPath = ttfPath;
            this.fontIds = fontIds;
        }

        TrueTypeGlyphSource getTtfFont() {
            if (this.ttfPath != null && !this.ttfLoadAttempted) {
                this.ttfLoadAttempted = true;
                this.ttfFont = TrueTypeGlyphSource.load(this.ttfPath);
            }
            return this.ttfFont;
        }

        boolean hasGlyph(int codePoint) {
            TrueTypeGlyphSource ttf = this.getTtfFont();
            return ttf != null && ttf.hasGlyph(codePoint) || this.getBitmapGlyphs().containsKey(codePoint);
        }

        Int2ObjectMap<BitmapGlyph> getBitmapGlyphs() {
            if (this.bitmapGlyphs == null) {
                this.bitmapGlyphs = CardTextRenderer.loadBitmapGlyphs(this.fontIds);
            }
            return this.bitmapGlyphs;
        }
    }

    private static final class GlyphAtlas {
        Identifier textureId;
        final float scale;
        final Int2ObjectMap<AtlasGlyph> glyphs = new Int2ObjectOpenHashMap();
        NativeImageBackedTexture texture;
        int textureHeight = 1;
        int bakedGlyphCount = -1;

        GlyphAtlas(Identifier textureId, float scale) {
            this.textureId = textureId;
            this.scale = scale;
        }
    }

    private record AtlasGlyph(int atlasX, int atlasY, int width, int height, int bearingX, int bearingY) {
    }

    private record BitmapGlyph(boolean[] pixels, int width, int height, float scale, float offsetY, int advance) {
    }

    private static final class AtlasRebuildMonitor {
        private static int rebuildCount;
        private static long rebuildNanos;
        private static long reportWindowStart;
        private static final Set<Integer> REBUILT_SIZES;

        private AtlasRebuildMonitor() {
        }

        static void recordRebuild(float scale, long elapsedNanos) {
            long now = System.nanoTime();
            if (reportWindowStart == 0L) {
                reportWindowStart = now;
            }
            ++rebuildCount;
            rebuildNanos += elapsedNanos;
            REBUILT_SIZES.add(Math.round(scale * 100.0f));
            if (now - reportWindowStart >= 5000000000L) {
                if (rebuildCount > 10) {
                    ActivityLog.LOGGER.warn("Specter text: {} letter atlases redrawn in the last {} s ({} ms in all), sizes x100: {}", new Object[]{rebuildCount, (now - reportWindowStart) / 1000000000L, rebuildNanos / 1000000L, REBUILT_SIZES});
                }
                rebuildCount = 0;
                rebuildNanos = 0L;
                reportWindowStart = now;
                REBUILT_SIZES.clear();
            }
        }

        static {
            REBUILT_SIZES = new TreeSet<Integer>();
        }
    }
}
