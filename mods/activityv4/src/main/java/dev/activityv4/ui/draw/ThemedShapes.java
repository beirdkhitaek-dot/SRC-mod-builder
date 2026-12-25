package dev.activityv4.ui.draw;

import dev.activityv4.ui.theme.ThemeStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

public final class ThemedShapes {
    public static final int PANEL_TOP_COLOR = -10742234;
    public static final int PANEL_BOTTOM_COLOR = -12841961;
    public static final int PANEL_BORDER_COLOR = -659015086;
    public static final int PANEL_INNER_BORDER_COLOR = 1358273452;
    public static final int DOT_ACCENT_COLOR = -1711824206;
    private static final int PULSE_BASE_ALPHA = 160;
    private static final int PULSE_ALPHA_SWING = 72;
    private static final long PULSE_PERIOD_MILLIS = 3200L;
    private static final int SPARKLE_RGB = 16772336;
    private static final int PIXELS_PER_SPARKLE = 110;
    private static final long SPARKLE_FLASH_MILLIS = 900L;
    private static final long MIN_SPARKLE_CYCLE_MILLIS = 2800L;
    private static final long MAX_SPARKLE_CYCLE_MILLIS = 6500L;
    public static final int ACCENT_TEXT_COLOR = -15153;
    public static final int SOFT_TEXT_COLOR = -534820;
    public static final int PRIMARY_TEXT_COLOR = -1;
    public static final int MUTED_TEXT_COLOR = -2248520;
    public static final int HIGHLIGHT_OVERLAY_COLOR = 1442827478;
    public static final int DARK_BACKDROP_COLOR = -2144990702;
    public static final int CRIMSON_OVERLAY_COLOR = -1330103726;
    private static final int CLEAN_BORDER_COLOR = -1194304914;
    private static final int CLEAN_SHEEN_COLOR = 0x16FFFFFF;
    public static final int DEFAULT_CORNER_RADIUS = 4;
    public static final int CORNER_TOP_LEFT = 1;
    public static final int CORNER_TOP_RIGHT = 2;
    public static final int CORNER_BOTTOM_LEFT = 4;
    public static final int CORNER_BOTTOM_RIGHT = 8;
    public static final int ALL_CORNERS = 15;
    private static final int CORNER_DOT_SIZE = 2;
    private static GuiQuadBatch activeBatch;

    private ThemedShapes() {
    }

    public static void drawWindowFrame(DrawContext context, int left, int top, int right, int bottom) {
        long profileStart = GuiProfiler.beginShape();
        GuiQuadBatch ownedBatch = ThemedShapes.beginBatchIfNeeded(context);
        try {
            ThemedShapes.paintWindowFrame(context, left, top, right, bottom);
        }
        finally {
            ThemedShapes.endBatch(context, ownedBatch);
            GuiProfiler.endShape(profileStart);
        }
    }

    private static void paintWindowFrame(DrawContext context, int left, int top, int right, int bottom) {
        if (ThemeStyle.isClean()) {
            ThemedShapes.paintCleanFrame(context, left, top, right, bottom);
        } else {
            ThemedShapes.fillRoundedRect(context, left, top, right, bottom, 4, 15, -10742234, -12841961);
            ThemedShapes.drawRoundedBorder(context, left, top, right, bottom, 4, -659015086, -659015086);
            ThemedShapes.drawRoundedBorder(context, left + 1, top + 1, right - 1, bottom - 1, 3, 1358273452, 1358273452);
            long now = Util.getMeasuringTimeMs();
            int topDotColor = ThemedShapes.pulsingDotColor(now, 0);
            int bottomDotColor = ThemedShapes.pulsingDotColor(now, 1);
            ThemedShapes.drawCornerDot(context, left + 8, top + 4, topDotColor);
            ThemedShapes.drawCornerDot(context, left + 6, top + 6, topDotColor);
            ThemedShapes.drawCornerDot(context, left + 4, top + 8, topDotColor);
            ThemedShapes.drawCornerDot(context, right - 6, bottom - 8, bottomDotColor);
            ThemedShapes.drawCornerDot(context, right - 8, bottom - 6, bottomDotColor);
            int perimeter = 2 * (right - left + bottom - top);
            ThemedShapes.drawSparkles(context, left, top, right, bottom, Math.clamp((long)(perimeter / 110), 2, 6), 2, now);
        }
    }

    public static void drawCardFrame(DrawContext context, int left, int top, int right, int bottom) {
        long profileStart = GuiProfiler.beginShape();
        GuiQuadBatch ownedBatch = ThemedShapes.beginBatchIfNeeded(context);
        try {
            ThemedShapes.paintCardFrame(context, left, top, right, bottom);
        }
        finally {
            ThemedShapes.endBatch(context, ownedBatch);
            GuiProfiler.endShape(profileStart);
        }
    }

    private static void paintCardFrame(DrawContext context, int left, int top, int right, int bottom) {
        if (ThemeStyle.isClean()) {
            ThemedShapes.paintCleanFrame(context, left, top, right, bottom);
        } else {
            ThemedShapes.fillRoundedRect(context, left, top, right, bottom, 4, 15, -10742234, -12841961);
            ThemedShapes.drawRoundedBorder(context, left, top, right, bottom, 4, -659015086, -659015086);
            ThemedShapes.drawRoundedBorder(context, left + 1, top + 1, right - 1, bottom - 1, 3, 1358273452, 1358273452);
            long now = Util.getMeasuringTimeMs();
            int topDotColor = ThemedShapes.pulsingDotColor(now, 0);
            int bottomDotColor = ThemedShapes.pulsingDotColor(now, 1);
            ThemedShapes.fillRect(context, left + 4, top + 2, left + 5, top + 3, topDotColor);
            ThemedShapes.fillRect(context, left + 3, top + 3, left + 4, top + 4, topDotColor);
            ThemedShapes.fillRect(context, left + 2, top + 4, left + 3, top + 5, topDotColor);
            ThemedShapes.fillRect(context, right - 3, bottom - 4, right - 2, bottom - 3, bottomDotColor);
            ThemedShapes.fillRect(context, right - 4, bottom - 3, right - 3, bottom - 2, bottomDotColor);
            ThemedShapes.drawSparkles(context, left, top, right, bottom, 1, 1, now);
        }
    }

    private static void paintCleanFrame(DrawContext context, int left, int top, int right, int bottom) {
        int hairline = ThemedShapes.hairlineThickness(context);
        SmoothShapeRenderer.fillRoundedRect(context, left, top, right, bottom, 4.0f, 15, -10742234, -12841961);
        SmoothShapeRenderer.fillRoundedRect(context, left, top, right, (float)top + (float)(bottom - top) * 0.5f, 4.0f, 3, 0x16FFFFFF, 0xFFFFFF);
        SmoothShapeRenderer.drawRoundedOutline(context, left, top, right, bottom, 4.0f, 0, hairline, -1194304914, -1194304914);
        SmoothShapeRenderer.drawRoundedOutline(context, left, top, right, bottom, 4.0f, hairline, 1, 1358273452, 284531628);
    }

    private static int hairlineThickness(DrawContext context) {
        float pixelScale = context.getMatrices().m00 * (float)MinecraftClient.getInstance().getWindow().getScaleFactor();
        return Math.max(1, Math.round(pixelScale * 0.5f));
    }

    private static void drawCornerDot(DrawContext context, int dotX, int dotY, int color) {
        ThemedShapes.fillRect(context, dotX, dotY, dotX + 2, dotY + 2, color);
    }

    private static int pulsingDotColor(long timeMillis, int phaseIndex) {
        double wave = Math.sin(Math.PI * 2 * (double)(timeMillis % 3200L) / 3200.0 + (double)phaseIndex * 2.4);
        int alpha = (int)(160.0 + 72.0 * wave);
        return alpha << 24 | 0xF7A2B2;
    }

    private static void drawSparkles(DrawContext context, int left, int top, int right, int bottom, int sparkleCount, int sizeLevel, long timeMillis) {
        int rectWidth = right - left;
        int rectHeight = bottom - top;
        int margin = sizeLevel + 2;
        int innerWidth = rectWidth - 2 * margin;
        int innerHeight = rectHeight - 2 * margin;
        if (innerWidth >= 1 && innerHeight >= 1) {
            int sizeSeed = rectWidth * 73856093 ^ rectHeight * 19349663;
            for (int index = 0; index < sparkleCount; ++index) {
                int sparkleHash = ThemedShapes.scrambleHash(sizeSeed + index * 83492791);
                long cycleMillis = 2800L + (long)(sparkleHash >>> 16 & 0xFF) * 3700L / 255L;
                long shiftedTime = timeMillis + (long)(ThemedShapes.scrambleHash(sparkleHash) & Integer.MAX_VALUE) % cycleMillis;
                long phaseMillis = shiftedTime % cycleMillis;
                if (phaseMillis >= 900L) continue;
                float intensity = (float)Math.sin(Math.PI * (double)phaseMillis / 900.0);
                int positionHash = ThemedShapes.scrambleHash(sparkleHash ^ (int)(shiftedTime / cycleMillis) * -1640531527);
                int sparkleX = left + margin + (positionHash & 0xFFFF) % innerWidth;
                int sparkleY = top + margin + (positionHash >>> 16) % innerHeight;
                ThemedShapes.drawSparkle(context, sparkleX, sparkleY, intensity, sizeLevel);
            }
        }
    }

    private static void drawSparkle(DrawContext context, int centerX, int centerY, float intensity, int sizeLevel) {
        ThemedShapes.fillRect(context, centerX, centerY, centerX + 1, centerY + 1, ThemedShapes.sparkleColor(intensity));
        int armColor = ThemedShapes.sparkleColor(intensity * 0.6f);
        ThemedShapes.fillRect(context, centerX - 1, centerY, centerX, centerY + 1, armColor);
        ThemedShapes.fillRect(context, centerX + 1, centerY, centerX + 2, centerY + 1, armColor);
        ThemedShapes.fillRect(context, centerX, centerY - 1, centerX + 1, centerY, armColor);
        ThemedShapes.fillRect(context, centerX, centerY + 1, centerX + 1, centerY + 2, armColor);
        if (sizeLevel >= 2 && !(intensity < 0.55f)) {
            int tipColor = ThemedShapes.sparkleColor((intensity - 0.55f) / 0.45f * 0.35f);
            ThemedShapes.fillRect(context, centerX - 2, centerY, centerX - 1, centerY + 1, tipColor);
            ThemedShapes.fillRect(context, centerX + 2, centerY, centerX + 3, centerY + 1, tipColor);
            ThemedShapes.fillRect(context, centerX, centerY - 2, centerX + 1, centerY - 1, tipColor);
            ThemedShapes.fillRect(context, centerX, centerY + 2, centerX + 1, centerY + 3, tipColor);
        }
    }

    private static int sparkleColor(float opacity) {
        return Math.round(Math.clamp(opacity, 0.0f, 1.0f) * 255.0f) << 24 | 0xFFECF0;
    }

    private static int scrambleHash(int seed) {
        int foldedSeed = seed ^ seed >>> 16;
        int scrambled = foldedSeed * 2146121005;
        int refolded = scrambled ^ scrambled >>> 15;
        int rescrambled = refolded * -2073254261;
        return rescrambled ^ rescrambled >>> 16;
    }

    public static void fillRoundedRect(DrawContext context, int left, int top, int right, int bottom, int radius, int cornerMask, int topColor, int bottomColor) {
        long profileStart = GuiProfiler.beginShape();
        GuiQuadBatch ownedBatch = ThemedShapes.beginBatchIfNeeded(context);
        try {
            ThemedShapes.paintRoundedRect(context, left, top, right, bottom, radius, cornerMask, topColor, bottomColor);
        }
        finally {
            ThemedShapes.endBatch(context, ownedBatch);
            GuiProfiler.endShape(profileStart);
        }
    }

    private static void paintRoundedRect(DrawContext context, int left, int top, int right, int bottom, int radius, int cornerMask, int topColor, int bottomColor) {
        if (ThemeStyle.isClean()) {
            SmoothShapeRenderer.fillRoundedRect(context, left, top, right, bottom, radius, cornerMask, topColor, bottomColor);
        } else {
            int rectHeight = bottom - top;
            if (right > left && rectHeight > 0) {
                int cornerRadius = Math.min(radius, Math.min(right - left, rectHeight) / 2);
                for (int row = 0; row < cornerRadius; ++row) {
                    int inset = ThemedShapes.cornerInset(cornerRadius, row);
                    ThemedShapes.fillRect(context, left + ((cornerMask & 1) != 0 ? inset : 0), top + row, right - ((cornerMask & 2) != 0 ? inset : 0), top + row + 1, ThemedShapes.gradientColorAtRow(topColor, bottomColor, row, rectHeight));
                    int mirroredRow = rectHeight - 1 - row;
                    ThemedShapes.fillRect(context, left + ((cornerMask & 4) != 0 ? inset : 0), top + mirroredRow, right - ((cornerMask & 8) != 0 ? inset : 0), top + mirroredRow + 1, ThemedShapes.gradientColorAtRow(topColor, bottomColor, mirroredRow, rectHeight));
                }
                if (rectHeight > 2 * cornerRadius) {
                    ThemedShapes.fillVerticalGradient(context, left, top + cornerRadius, right, bottom - cornerRadius, ThemedShapes.lerpColor(topColor, bottomColor, (float)cornerRadius / (float)rectHeight), ThemedShapes.lerpColor(topColor, bottomColor, (float)(rectHeight - cornerRadius) / (float)rectHeight));
                }
            }
        }
    }

    public static void drawRoundedBorder(DrawContext context, int left, int top, int right, int bottom, int radius, int topColor, int bottomColor) {
        long profileStart = GuiProfiler.beginShape();
        GuiQuadBatch ownedBatch = ThemedShapes.beginBatchIfNeeded(context);
        try {
            ThemedShapes.paintRoundedBorder(context, left, top, right, bottom, radius, topColor, bottomColor);
        }
        finally {
            ThemedShapes.endBatch(context, ownedBatch);
            GuiProfiler.endShape(profileStart);
        }
    }

    private static void paintRoundedBorder(DrawContext context, int left, int top, int right, int bottom, int radius, int topColor, int bottomColor) {
        if (ThemeStyle.isClean()) {
            SmoothShapeRenderer.drawRoundedOutline(context, left, top, right, bottom, radius, 0, ThemedShapes.hairlineThickness(context), topColor, bottomColor);
        } else {
            int rectWidth = right - left;
            int rectHeight = bottom - top;
            if (rectWidth > 2 && rectHeight > 2) {
                int cornerRadius = Math.min(radius, Math.min(rectWidth, rectHeight) / 2);
                int cornerRows = Math.max(cornerRadius, 1);
                for (int row = 0; row < rectHeight; ++row) {
                    if (row >= cornerRows && row < rectHeight - cornerRows) continue;
                    int rowColor = ThemedShapes.gradientColorAtRow(topColor, bottomColor, row, rectHeight);
                    int outerInset = ThemedShapes.borderRowInset(cornerRadius, row, rectHeight);
                    if (row != 0 && row != rectHeight - 1) {
                        int innerInset = Math.max(outerInset + 1, ThemedShapes.borderRowInset(cornerRadius - 1, row - 1, rectHeight - 2) + 1);
                        ThemedShapes.fillRect(context, left + outerInset, top + row, left + innerInset, top + row + 1, rowColor);
                        ThemedShapes.fillRect(context, right - innerInset, top + row, right - outerInset, top + row + 1, rowColor);
                        continue;
                    }
                    ThemedShapes.fillRect(context, left + outerInset, top + row, right - outerInset, top + row + 1, rowColor);
                }
                if (rectHeight > 2 * cornerRows) {
                    int sideTopColor = ThemedShapes.lerpColor(topColor, bottomColor, (float)cornerRows / (float)rectHeight);
                    int sideBottomColor = ThemedShapes.lerpColor(topColor, bottomColor, (float)(rectHeight - cornerRows) / (float)rectHeight);
                    ThemedShapes.fillVerticalGradient(context, left, top + cornerRows, left + 1, bottom - cornerRows, sideTopColor, sideBottomColor);
                    ThemedShapes.fillVerticalGradient(context, right - 1, top + cornerRows, right, bottom - cornerRows, sideTopColor, sideBottomColor);
                }
            }
        }
    }

    public static void maskCorners(DrawContext context, int left, int top, int right, int bottom, int radius, int color) {
        GuiQuadBatch ownedBatch = ThemedShapes.beginBatchIfNeeded(context);
        try {
            ThemedShapes.paintCornerMask(context, left, top, right, bottom, radius, color);
        }
        finally {
            ThemedShapes.endBatch(context, ownedBatch);
        }
    }

    private static void paintCornerMask(DrawContext context, int left, int top, int right, int bottom, int radius, int color) {
        if (ThemeStyle.isClean()) {
            SmoothShapeRenderer.fillCornerCutouts(context, left, top, right, bottom, radius, color);
        } else {
            int cornerRadius = Math.min(radius, Math.min(right - left, bottom - top) / 2);
            for (int row = 0; row < cornerRadius; ++row) {
                int inset = ThemedShapes.cornerInset(cornerRadius, row);
                if (inset == 0) continue;
                ThemedShapes.fillRect(context, left, top + row, left + inset, top + row + 1, color);
                ThemedShapes.fillRect(context, right - inset, top + row, right, top + row + 1, color);
                ThemedShapes.fillRect(context, left, bottom - 1 - row, left + inset, bottom - row, color);
                ThemedShapes.fillRect(context, right - inset, bottom - 1 - row, right, bottom - row, color);
            }
        }
    }

    public static int cornerInset(int radius, int row) {
        double verticalOffset = (double)(radius - row) - 0.5;
        double halfChord = Math.sqrt(Math.max(0.0, (double)(radius * radius) - verticalOffset * verticalOffset));
        return Math.max(0, (int)Math.ceil((double)radius - 0.5 - halfChord));
    }

    private static int borderRowInset(int radius, int row, int rectHeight) {
        if (radius <= 0) {
            return 0;
        }
        if (row < radius) {
            return ThemedShapes.cornerInset(radius, row);
        }
        return row >= rectHeight - radius ? ThemedShapes.cornerInset(radius, rectHeight - 1 - row) : 0;
    }

    private static int gradientColorAtRow(int topColor, int bottomColor, int row, int rectHeight) {
        return topColor == bottomColor ? topColor : ThemedShapes.lerpColor(topColor, bottomColor, ((float)row + 0.5f) / (float)rectHeight);
    }

    private static GuiQuadBatch beginBatchIfNeeded(DrawContext context) {
        if (activeBatch == null && !ThemeStyle.isClean()) {
            activeBatch = GuiQuadBatch.createSolid(context);
            return activeBatch;
        }
        return null;
    }

    private static void endBatch(DrawContext context, GuiQuadBatch batch) {
        if (batch != null) {
            activeBatch = null;
            batch.submit(context);
        }
    }

    private static void fillRect(DrawContext context, int startX, int startY, int endX, int endY, int color) {
        if (activeBatch != null) {
            activeBatch.addRect(Math.min(startX, endX), Math.min(startY, endY), Math.max(startX, endX), Math.max(startY, endY), color);
        } else {
            context.fill(startX, startY, endX, endY, color);
        }
    }

    private static void fillVerticalGradient(DrawContext context, int startX, int startY, int endX, int endY, int topColor, int bottomColor) {
        if (activeBatch != null) {
            activeBatch.addGradientRect(startX, startY, endX, endY, topColor, bottomColor);
        } else {
            context.fillGradient(startX, startY, endX, endY, topColor, bottomColor);
        }
    }

    public static int lerpColor(int fromColor, int toColor, float progress) {
        int blended = 0;
        for (int shift = 0; shift < 32; shift = (int)((byte)(shift + 8))) {
            int fromChannel = fromColor >>> shift & 0xFF;
            int toChannel = toColor >>> shift & 0xFF;
            blended |= Math.round((float)fromChannel + (float)(toChannel - fromChannel) * progress) << shift;
        }
        return blended;
    }
}
