package dev.activityv4.render;

import dev.activityv4.render.marker.MarkerStrokes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

public final class ScreenProjector {
    private static float projectionScaleX;
    private static float projectionScaleY;

    public static void captureProjection(Matrix4f projection) {
        if (projection != null && projection.isFinite() && projection.m00() > 0.0f && projection.m11() > 0.0f) {
            projectionScaleX = projection.m00();
            projectionScaleY = projection.m11();
        }
    }

    static ScreenPoint project(MinecraftClient client, double blockX, double blockY, double blockZ, int screenWidth, int screenHeight) {
        Camera camera = client.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        Vector3f relative = new Vector3f((float)(blockX + 0.5 - cameraPos.x), (float)(blockY + 1.1 - cameraPos.y), (float)(blockZ + 0.5 - cameraPos.z));
        new Quaternionf((Quaternionfc)camera.getRotation()).conjugate().transform(relative);
        float focalScale = (float)(1.0 / Math.tan(Math.toRadians((double)client.options.getFov().getValue().intValue() / 2.0)));
        return ScreenProjector.projectView(relative.x, relative.y, relative.z, projectionScaleX == 0.0f ? focalScale * (float)screenHeight / (float)screenWidth : projectionScaleX, projectionScaleY == 0.0f ? focalScale : projectionScaleY, screenWidth, screenHeight);
    }

    static ScreenPoint projectView(float viewX, float viewY, float viewZ, float scaleX, float scaleY, int screenWidth, int screenHeight) {
        float halfWidth = (float)screenWidth / 2.0f;
        float halfHeight = (float)screenHeight / 2.0f;
        float depth = Math.max(0.01f, -viewZ);
        float offsetX = halfWidth * scaleX * viewX / depth;
        float offsetY = -halfHeight * scaleY * viewY / depth;
        if (viewZ >= 0.0f && Math.abs(viewX) + Math.abs(viewY) < 0.001f) {
            offsetY = halfHeight;
        }
        float shrink = Math.max(1.0f, Math.max(Math.abs(offsetX) / Math.max(1.0f, halfWidth - 12.0f), Math.abs(offsetY) / Math.max(1.0f, halfHeight - 32.0f)));
        return new ScreenPoint(Math.round(halfWidth + offsetX / shrink), Math.round(halfHeight + offsetY / shrink));
    }

    static void pin(DrawContext context, int centerX, int centerY, int color) {
        MarkerStrokes.pin(context, centerX, centerY, color);
    }

    static void line(DrawContext context, float fromX, float fromY, int toX, int toY, int color) {
        MarkerStrokes.line(context, fromX, fromY, toX, toY, color);
    }

    record ScreenPoint(int x, int y) {
    }
}
