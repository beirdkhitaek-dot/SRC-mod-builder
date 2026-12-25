package dev.activityv4.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

public final class WorldToScreenProjector {
    private static final Matrix4f VIEW_ROTATION = new Matrix4f();
    private static final Matrix4f PROJECTION_MATRIX = new Matrix4f();
    private static final Vector4f SCRATCH_CLIP_VECTOR = new Vector4f();
    private static double cameraX;
    private static double cameraY;
    private static double cameraZ;
    private static boolean hasCamera;

    private WorldToScreenProjector() {
    }

    public static void captureCamera(Vec3d cameraPosition, Matrix4f rotationMatrix, Matrix4f projectionMatrix) {
        cameraX = cameraPosition.x;
        cameraY = cameraPosition.y;
        cameraZ = cameraPosition.z;
        VIEW_ROTATION.set((Matrix4fc)rotationMatrix);
        PROJECTION_MATRIX.set((Matrix4fc)projectionMatrix);
        hasCamera = true;
    }

    public static double getCameraX() {
        return cameraX;
    }

    public static double getCameraY() {
        return cameraY;
    }

    public static double getCameraZ() {
        return cameraZ;
    }

    public static boolean projectToScreen(double worldX, double worldY, double worldZ, float[] screenPoint) {
        if (!hasCamera) {
            return false;
        }
        SCRATCH_CLIP_VECTOR.set((float)(worldX - cameraX), (float)(worldY - cameraY), (float)(worldZ - cameraZ), 1.0f);
        VIEW_ROTATION.transform(SCRATCH_CLIP_VECTOR);
        PROJECTION_MATRIX.transform(SCRATCH_CLIP_VECTOR);
        if (WorldToScreenProjector.SCRATCH_CLIP_VECTOR.w <= 0.05f) {
            return false;
        }
        float ndcX = WorldToScreenProjector.SCRATCH_CLIP_VECTOR.x / WorldToScreenProjector.SCRATCH_CLIP_VECTOR.w;
        float ndcY = WorldToScreenProjector.SCRATCH_CLIP_VECTOR.y / WorldToScreenProjector.SCRATCH_CLIP_VECTOR.w;
        Window window = MinecraftClient.getInstance().getWindow();
        screenPoint[0] = (ndcX * 0.5f + 0.5f) * (float)window.getScaledWidth();
        screenPoint[1] = (1.0f - (ndcY * 0.5f + 0.5f)) * (float)window.getScaledHeight();
        return true;
    }
}
