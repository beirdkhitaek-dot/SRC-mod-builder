package dev.activityv4.render.marker;

import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

public final class MarkerStrokes {
    private static int mix(int fromColor, int toColor, int blendPercent, int alpha) {
        int red = ((fromColor >> 16 & 0xFF) * (100 - blendPercent) + (toColor >> 16 & 0xFF) * blendPercent) / 100;
        int green = ((fromColor >> 8 & 0xFF) * (100 - blendPercent) + (toColor >> 8 & 0xFF) * blendPercent) / 100;
        int blue = ((fromColor & 0xFF) * (100 - blendPercent) + (toColor & 0xFF) * blendPercent) / 100;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    public static int face(int color, int faceIndex, double primaryExtent, double secondaryExtent) {
        boolean isLit = primaryExtent > secondaryExtent || primaryExtent == secondaryExtent && faceIndex < 2;
        return MarkerStrokes.mix(color, isLit ? 14731263 : 5325427, isLit ? 26 : 14, (color >>> 24) * (isLit ? 79 : 42) / 100);
    }

    public static void edge(RawLineSink lineSink, double startX, double startY, double startZ, double endX, double endY, double endZ, int color) {
        int alpha = color >>> 24;
        if (alpha == 0) {
            return;
        }
        double deltaX = endX - startX;
        double deltaY = endY - startY;
        double deltaZ = endZ - startZ;
        double edgeLength = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        int tipColor = MarkerStrokes.mix(color, 16312319, 32, alpha);
        if (edgeLength < 3.0) {
            lineSink.bypassRawLine(startX, startY, startZ, endX, endY, endZ, tipColor);
            return;
        }
        double tipFraction = Math.min(0.14, 1.25 / edgeLength);
        double innerStartX = startX + deltaX * tipFraction;
        double innerStartY = startY + deltaY * tipFraction;
        double innerStartZ = startZ + deltaZ * tipFraction;
        double innerEndX = endX - deltaX * tipFraction;
        double innerEndY = endY - deltaY * tipFraction;
        double innerEndZ = endZ - deltaZ * tipFraction;
        lineSink.bypassRawLine(startX, startY, startZ, innerStartX, innerStartY, innerStartZ, tipColor);
        lineSink.bypassRawLine(innerStartX, innerStartY, innerStartZ, innerEndX, innerEndY, innerEndZ, MarkerStrokes.mix(color, 12296418, 15, alpha * 62 / 100));
        lineSink.bypassRawLine(innerEndX, innerEndY, innerEndZ, endX, endY, endZ, tipColor);
    }

    public static void pin(DrawContext context, int centerX, int centerY, int color) {
        int armColor = MarkerStrokes.mix(color, 0xF1DDFF, 30, color >>> 24);
        context.fill(centerX - 5, centerY - 1, centerX - 2, centerY + 1, armColor);
        context.fill(centerX + 3, centerY - 1, centerX + 6, centerY + 1, armColor);
        context.fill(centerX, centerY - 5, centerX + 1, centerY - 2, armColor);
        context.fill(centerX, centerY + 3, centerX + 1, centerY + 6, armColor);
        context.fill(centerX - 1, centerY - 1, centerX + 2, centerY + 2, -969792452);
        context.fill(centerX, centerY, centerX + 1, centerY + 1, armColor);
    }

    public static void line(DrawContext context, float fromX, float fromY, int toX, int toY, int color) {
        int tracerLength = (int)Math.hypot((float)toX - fromX, (float)toY - fromY);
        if (tracerLength < 10) {
            return;
        }
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(fromX, fromY);
            matrices.rotate((float)Math.atan2((float)toY - fromY, (float)toX - fromX));
            context.fill(6, 0, tracerLength - 4, 1, MarkerStrokes.mix(color, 13350394, 18, (color >>> 24) * 60 / 100));
            context.fill(Math.max(6, tracerLength - 11), 0, tracerLength - 4, 1, MarkerStrokes.mix(color, 16050431, 42, color >>> 24));
        }
        finally {
            matrices.popMatrix();
        }
    }

    public static interface RawLineSink {
        public void bypassRawLine(double startX, double startY, double startZ, double endX, double endY, double endZ, int color);
    }
}
