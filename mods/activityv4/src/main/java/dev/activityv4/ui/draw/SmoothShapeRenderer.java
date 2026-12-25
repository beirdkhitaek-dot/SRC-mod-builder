package dev.activityv4.ui.draw;

import dev.activityv4.feature.ExtensionBootstrap;
import dev.activityv4.util.ActivityLog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

final class SmoothShapeRenderer {
    private static final int FILLED_THICKNESS = 0;
    private static final int INVERTED_THICKNESS = -1;
    private static final int SOLID_PATCH_SIZE = 4;
    private static final Map<CornerTileKey, CornerTile> CORNER_TILES = new HashMap<CornerTileKey, CornerTile>();
    private static Identifier atlasId;
    private static NativeImageBackedTexture atlasTexture;
    private static int atlasSize;
    private static int atlasGeneration;
    private static int shelfCursorX;
    private static int shelfY;
    private static int shelfHeight;
    private static int tilesCreatedInWindow;
    private static long reportWindowStart;

    private SmoothShapeRenderer() {
    }

    static void fillRoundedRect(DrawContext context, float left, float top, float right, float bottom, float radius, int cornerMask, int topColor, int bottomColor) {
        PixelRect rect = PixelRect.fromGuiCoords(context, left, top, right, bottom, radius);
        if (rect != null) {
            int width = rect.getWidth();
            int height = rect.getHeight();
            float cornerRadius = Math.min(rect.radius, (float)Math.min(width, height) / 2.0f);
            int cornerSize = Math.min((int)Math.ceil(cornerRadius), Math.min(width, height) / 2);
            boolean useSolidColor = topColor == bottomColor || height <= 48;
            int solidColor = useSolidColor ? ThemedShapes.lerpColor(topColor, bottomColor, 0.5f) : 0;
            CornerTile tile = cornerSize > 0 ? SmoothShapeRenderer.getCornerTile(cornerRadius, cornerSize, 0) : null;
            rect.pushPixelSpace(context);
            GuiQuadBatch batch = SmoothShapeRenderer.beginBatch(context);
            if (batch == null) {
                rect.popPixelSpace(context);
            } else if (tile == null) {
                if (useSolidColor) {
                    SmoothShapeRenderer.addSolidQuad(batch, rect.left, rect.top, rect.right, rect.bottom, solidColor);
                } else {
                    SmoothShapeRenderer.addGradientQuad(batch, rect.left, rect.top, rect.right, rect.bottom, topColor, bottomColor);
                }
                batch.submit(context);
                rect.popPixelSpace(context);
            } else {
                int topCornerColor = useSolidColor ? solidColor : SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, cornerSize / 2, height);
                int bottomCornerColor = useSolidColor ? solidColor : SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, height - 1 - cornerSize / 2, height);
                SmoothShapeRenderer.drawCorner(batch, tile, cornerMask, 1, rect.left, rect.top, 0, 0, topCornerColor);
                SmoothShapeRenderer.drawCorner(batch, tile, cornerMask, 2, rect.right - cornerSize, rect.top, cornerSize, 0, topCornerColor);
                SmoothShapeRenderer.drawCorner(batch, tile, cornerMask, 4, rect.left, rect.bottom - cornerSize, 0, cornerSize, bottomCornerColor);
                SmoothShapeRenderer.drawCorner(batch, tile, cornerMask, 8, rect.right - cornerSize, rect.bottom - cornerSize, cornerSize, cornerSize, bottomCornerColor);
                if (useSolidColor) {
                    if (width > 2 * cornerSize) {
                        SmoothShapeRenderer.addSolidQuad(batch, rect.left + cornerSize, rect.top, rect.right - cornerSize, rect.bottom, solidColor);
                    }
                    if (height > 2 * cornerSize) {
                        SmoothShapeRenderer.addSolidQuad(batch, rect.left, rect.top + cornerSize, rect.left + cornerSize, rect.bottom - cornerSize, solidColor);
                        SmoothShapeRenderer.addSolidQuad(batch, rect.right - cornerSize, rect.top + cornerSize, rect.right, rect.bottom - cornerSize, solidColor);
                    }
                } else {
                    if (width > 2 * cornerSize) {
                        SmoothShapeRenderer.addGradientQuad(batch, rect.left + cornerSize, rect.top, rect.right - cornerSize, rect.top + cornerSize, topColor, SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, cornerSize - 1, height));
                        SmoothShapeRenderer.addGradientQuad(batch, rect.left + cornerSize, rect.bottom - cornerSize, rect.right - cornerSize, rect.bottom, SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, height - cornerSize, height), bottomColor);
                    }
                    if (height > 2 * cornerSize) {
                        SmoothShapeRenderer.addGradientQuad(batch, rect.left, rect.top + cornerSize, rect.right, rect.bottom - cornerSize, SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, cornerSize, height), SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, height - cornerSize - 1, height));
                    }
                }
                batch.submit(context);
                rect.popPixelSpace(context);
            }
        }
    }

    static void drawRoundedOutline(DrawContext context, float left, float top, float right, float bottom, float radius, int insetAmount, int borderThickness, int topColor, int bottomColor) {
        PixelRect rect = PixelRect.fromGuiCoords(context, left, top, right, bottom, radius);
        if (rect != null) {
            rect.inset(insetAmount);
            int width = rect.getWidth();
            int height = rect.getHeight();
            if (width > 2 * borderThickness && height > 2 * borderThickness) {
                float cornerRadius = Math.min(rect.radius, (float)Math.min(width, height) / 2.0f);
                int cornerSize = Math.min(Math.max((int)Math.ceil(cornerRadius), borderThickness), Math.min(width, height) / 2);
                CornerTile tile = SmoothShapeRenderer.getCornerTile(cornerRadius, cornerSize, borderThickness);
                rect.pushPixelSpace(context);
                GuiQuadBatch batch = SmoothShapeRenderer.beginBatch(context);
                if (batch == null) {
                    rect.popPixelSpace(context);
                } else {
                    int topCornerColor = SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, cornerSize / 2, height);
                    int bottomCornerColor = SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, height - 1 - cornerSize / 2, height);
                    SmoothShapeRenderer.drawCorner(batch, tile, 15, 1, rect.left, rect.top, 0, 0, topCornerColor);
                    SmoothShapeRenderer.drawCorner(batch, tile, 15, 2, rect.right - cornerSize, rect.top, cornerSize, 0, topCornerColor);
                    SmoothShapeRenderer.drawCorner(batch, tile, 15, 4, rect.left, rect.bottom - cornerSize, 0, cornerSize, bottomCornerColor);
                    SmoothShapeRenderer.drawCorner(batch, tile, 15, 8, rect.right - cornerSize, rect.bottom - cornerSize, cornerSize, cornerSize, bottomCornerColor);
                    if (width > 2 * cornerSize) {
                        SmoothShapeRenderer.addSolidQuad(batch, rect.left + cornerSize, rect.top, rect.right - cornerSize, rect.top + borderThickness, topColor);
                        SmoothShapeRenderer.addSolidQuad(batch, rect.left + cornerSize, rect.bottom - borderThickness, rect.right - cornerSize, rect.bottom, bottomColor);
                    }
                    if (height > 2 * cornerSize) {
                        int sideBottomColor;
                        int sideTopColor = SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, cornerSize, height);
                        if (sideTopColor == (sideBottomColor = SmoothShapeRenderer.gradientColorAt(topColor, bottomColor, height - cornerSize - 1, height))) {
                            SmoothShapeRenderer.addSolidQuad(batch, rect.left, rect.top + cornerSize, rect.left + borderThickness, rect.bottom - cornerSize, sideTopColor);
                            SmoothShapeRenderer.addSolidQuad(batch, rect.right - borderThickness, rect.top + cornerSize, rect.right, rect.bottom - cornerSize, sideTopColor);
                        } else {
                            SmoothShapeRenderer.addGradientQuad(batch, rect.left, rect.top + cornerSize, rect.left + borderThickness, rect.bottom - cornerSize, sideTopColor, sideBottomColor);
                            SmoothShapeRenderer.addGradientQuad(batch, rect.right - borderThickness, rect.top + cornerSize, rect.right, rect.bottom - cornerSize, sideTopColor, sideBottomColor);
                        }
                    }
                    batch.submit(context);
                    rect.popPixelSpace(context);
                }
            }
        }
    }

    static void fillCornerCutouts(DrawContext context, float left, float top, float right, float bottom, float radius, int color) {
        int height;
        int width;
        float cornerRadius;
        int cornerSize;
        PixelRect rect = PixelRect.fromGuiCoords(context, left, top, right, bottom, radius);
        if (rect != null && (cornerSize = Math.min((int)Math.ceil(cornerRadius = Math.min(rect.radius, (float)Math.min(width = rect.getWidth(), height = rect.getHeight()) / 2.0f)), Math.min(width, height) / 2)) > 0) {
            CornerTile tile = SmoothShapeRenderer.getCornerTile(cornerRadius, cornerSize, -1);
            rect.pushPixelSpace(context);
            GuiQuadBatch batch = SmoothShapeRenderer.beginBatch(context);
            if (batch == null) {
                rect.popPixelSpace(context);
            } else {
                SmoothShapeRenderer.drawCorner(batch, tile, 15, 1, rect.left, rect.top, 0, 0, color);
                SmoothShapeRenderer.drawCorner(batch, tile, 15, 2, rect.right - cornerSize, rect.top, cornerSize, 0, color);
                SmoothShapeRenderer.drawCorner(batch, tile, 15, 4, rect.left, rect.bottom - cornerSize, 0, cornerSize, color);
                SmoothShapeRenderer.drawCorner(batch, tile, 15, 8, rect.right - cornerSize, rect.bottom - cornerSize, cornerSize, cornerSize, color);
                batch.submit(context);
                rect.popPixelSpace(context);
            }
        }
    }

    private static void drawCorner(GuiQuadBatch batch, CornerTile tile, int cornerMask, int cornerBit, int x, int y, int uOffset, int vOffset, int color) {
        int size = tile.size();
        if ((cornerMask & cornerBit) == 0) {
            if (tile.thickness() == 0) {
                SmoothShapeRenderer.addSolidQuad(batch, x, y, x + size, y + size, color);
            }
        } else {
            float atlasExtent = atlasSize;
            batch.addTexturedRect(x, y, x + size, y + size, (float)(tile.atlasX() + uOffset) / atlasExtent, (float)(tile.atlasY() + vOffset) / atlasExtent, (float)(tile.atlasX() + uOffset + size) / atlasExtent, (float)(tile.atlasY() + vOffset + size) / atlasExtent, color, color);
        }
    }

    private static void addSolidQuad(GuiQuadBatch batch, int left, int top, int right, int bottom, int color) {
        SmoothShapeRenderer.addGradientQuad(batch, left, top, right, bottom, color, color);
    }

    private static void addGradientQuad(GuiQuadBatch batch, int left, int top, int right, int bottom, int topColor, int bottomColor) {
        float solidUv = 2.0f / (float)atlasSize;
        batch.addTexturedRect(left, top, right, bottom, solidUv, solidUv, solidUv, solidUv, topColor, bottomColor);
    }

    private static GuiQuadBatch beginBatch(DrawContext context) {
        SmoothShapeRenderer.ensureAtlas();
        return GuiQuadBatch.createTextured(context, atlasId);
    }

    private static void ensureAtlas() {
        DeferredTextureDestroyer.destroyExpired();
        if (atlasTexture == null) {
            SmoothShapeRenderer.rebuildShapeAtlas(atlasSize, List.of());
        }
    }

    private static void rebuildShapeAtlas(int size, List<CornerTileKey> keys) {
        if (atlasTexture != null) {
            DeferredTextureDestroyer.retire(atlasId);
        }
        atlasSize = size;
        NativeImage image = new NativeImage(size, size, true);
        image.fillRect(0, 0, size, size, 0);
        image.fillRect(0, 0, 4, 4, -1);
        atlasTexture = new NativeImageBackedTexture(() -> "specterplus-smooth-shapes", image);
        int generation = atlasGeneration++;
        atlasId = Identifier.of("activity_v4_extensions", "smooth_shapes_" + generation);
        ExtensionBootstrap.CLIENT.getTextureManager().registerTexture(atlasId, atlasTexture);
        CORNER_TILES.clear();
        shelfCursorX = 5;
        shelfY = 0;
        shelfHeight = 4;
        for (CornerTileKey key : keys) {
            SmoothShapeRenderer.packCornerTile(key);
        }
        atlasTexture.upload();
    }

    private static CornerTile getCornerTile(float radius, int cornerSize, int thickness) {
        int newSize;
        SmoothShapeRenderer.ensureAtlas();
        CornerTileKey key = new CornerTileKey(Math.round(radius * 4.0f), cornerSize, thickness);
        CornerTile cachedTile = CORNER_TILES.get(key);
        if (cachedTile != null) {
            return cachedTile;
        }
        if (SmoothShapeRenderer.fitsInAtlas(2 * cornerSize)) {
            SmoothShapeRenderer.recordTileCreation();
            CornerTile packedTile = SmoothShapeRenderer.packCornerTile(key);
            atlasTexture.upload();
            return packedTile;
        }
        ArrayList<CornerTileKey> keys = new ArrayList<CornerTileKey>(CORNER_TILES.keySet());
        keys.add(key);
        for (newSize = atlasSize * 2; newSize < 2 * cornerSize + 4 + 2; newSize *= 2) {
        }
        SmoothShapeRenderer.rebuildShapeAtlas(newSize, keys);
        return CORNER_TILES.get(key);
    }

    private static void recordTileCreation() {
        long now = System.nanoTime();
        if (reportWindowStart == 0L) {
            reportWindowStart = now;
        }
        ++tilesCreatedInWindow;
        if (now - reportWindowStart >= 5000000000L) {
            if (tilesCreatedInWindow > 40) {
                ActivityLog.LOGGER.warn("Specter shapes: {} corner tiles made in the last 5 s ({} kept)", (Object)tilesCreatedInWindow, (Object)CORNER_TILES.size());
            }
            tilesCreatedInWindow = 0;
            reportWindowStart = now;
        }
    }

    private static boolean fitsInAtlas(int tileExtent) {
        int cursorX = shelfCursorX;
        int shelfTop = shelfY;
        int rowHeight = shelfHeight;
        if (cursorX + tileExtent > atlasSize) {
            shelfTop += rowHeight + 1;
            boolean rowWrapped = false;
        }
        return shelfTop + tileExtent <= atlasSize && tileExtent <= atlasSize;
    }

    private static CornerTile packCornerTile(CornerTileKey key) {
        int diameter = 2 * key.cornerSize();
        if (shelfCursorX + diameter > atlasSize) {
            shelfCursorX = 0;
            shelfY = shelfY + shelfHeight + 1;
            shelfHeight = 0;
        }
        CornerTile tile = new CornerTile(shelfCursorX, shelfY, key.cornerSize(), key.thickness());
        SmoothShapeRenderer.rasterizeCornerTile(atlasTexture.getImage(), tile, (float)key.radiusQuarters() / 4.0f);
        CORNER_TILES.put(key, tile);
        shelfCursorX += diameter + 1;
        shelfHeight = Math.max(shelfHeight, diameter);
        return tile;
    }

    private static void rasterizeCornerTile(NativeImage image, CornerTile tile, float radius) {
        int diameter = 2 * tile.size();
        for (int row = 0; row < diameter; ++row) {
            for (int column = 0; column < diameter; ++column) {
                if (tile.atlasX() + column >= image.getWidth() || tile.atlasY() + row >= image.getHeight()) continue;
                float coverage = SmoothShapeRenderer.roundedSquareCoverage(diameter, column, row, 0, radius);
                if (tile.thickness() == -1) {
                    coverage = 1.0f - coverage;
                } else if (tile.thickness() > 0) {
                    coverage -= SmoothShapeRenderer.roundedSquareCoverage(diameter, column, row, tile.thickness(), Math.max(0.0f, radius - (float)tile.thickness()));
                }
                int alpha = Math.round(Math.clamp(coverage, 0.0f, 1.0f) * 255.0f);
                image.setColorArgb(tile.atlasX() + column, tile.atlasY() + row, alpha << 24 | 0xFFFFFF);
            }
        }
    }

    private static float roundedSquareCoverage(int diameter, int pixelX, int pixelY, int insetAmount, float radius) {
        float halfExtent = (float)diameter / 2.0f - (float)insetAmount;
        if (halfExtent <= 0.0f) {
            return 0.0f;
        }
        float clampedRadius = Math.min(radius, halfExtent);
        float centredX = (float)pixelX + 0.5f - (float)diameter / 2.0f;
        float centredY = (float)pixelY + 0.5f - (float)diameter / 2.0f;
        float edgeX = Math.abs(centredX) - (halfExtent - clampedRadius);
        float edgeY = Math.abs(centredY) - (halfExtent - clampedRadius);
        float outsideX = Math.max(edgeX, 0.0f);
        float outsideY = Math.max(edgeY, 0.0f);
        float distance = (float)Math.sqrt(outsideX * outsideX + outsideY * outsideY) + Math.min(Math.max(edgeX, edgeY), 0.0f) - clampedRadius;
        return Math.clamp(0.5f - distance, 0.0f, 1.0f);
    }

    private static int gradientColorAt(int topColor, int bottomColor, int row, int totalHeight) {
        return topColor == bottomColor ? topColor : ThemedShapes.lerpColor(topColor, bottomColor, ((float)row + 0.5f) / (float)totalHeight);
    }

    static {
        atlasSize = 256;
    }

    private static final class PixelRect {
        int left;
        int top;
        int right;
        int bottom;
        float radius;
        private final int guiScale;

        private PixelRect(int left, int top, int right, int bottom, float radius, int guiScale) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.radius = radius;
            this.guiScale = guiScale;
        }

        static PixelRect fromGuiCoords(DrawContext context, float guiLeft, float guiTop, float guiRight, float guiBottom, float radius) {
            Matrix3x2fStack matrices = context.getMatrices();
            int guiScale = ExtensionBootstrap.CLIENT.getWindow().getScaleFactor();
            float pixelScale = matrices.m00 * (float)guiScale;
            if (pixelScale <= 0.0f) {
                return null;
            }
            int left = Math.round((matrices.m00 * guiLeft + matrices.m10 * guiTop + matrices.m20) * (float)guiScale);
            int top = Math.round((matrices.m01 * guiLeft + matrices.m11 * guiTop + matrices.m21) * (float)guiScale);
            int right = Math.round((matrices.m00 * guiRight + matrices.m10 * guiBottom + matrices.m20) * (float)guiScale);
            int bottom = Math.round((matrices.m01 * guiRight + matrices.m11 * guiBottom + matrices.m21) * (float)guiScale);
            return right > left && bottom > top ? new PixelRect(left, top, right, bottom, Math.max(0.0f, radius * pixelScale), guiScale) : null;
        }

        void inset(int amount) {
            this.left += amount;
            this.top += amount;
            this.right -= amount;
            this.bottom -= amount;
            this.radius = Math.max(0.0f, this.radius - (float)amount);
        }

        int getWidth() {
            return this.right - this.left;
        }

        int getHeight() {
            return this.bottom - this.top;
        }

        void pushPixelSpace(DrawContext context) {
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.identity();
            matrices.scale(1.0f / (float)this.guiScale, 1.0f / (float)this.guiScale);
        }

        void popPixelSpace(DrawContext context) {
            context.getMatrices().popMatrix();
        }
    }

    private record CornerTile(int atlasX, int atlasY, int size, int thickness) {
    }

    private record CornerTileKey(int radiusQuarters, int cornerSize, int thickness) {
    }
}
