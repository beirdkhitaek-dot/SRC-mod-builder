package dev.ferroe.util;

import dev.ferroe.render.OverlayRenderer;

/**
 * Ferroe ClickGUI / NVG pointer in uiWidth space (framebuffer / uiScale).
 * {@link dev.ferroe.gui.ClickGuiScreen#render} updates from Screen mouse each frame;
 * mouse handlers convert {@link net.minecraft.client.input.MouseButtonEvent} coords the same way.
 */
public final class UiCoords {
    private static float pointerX;
    private static float pointerY;
    private static boolean pointerValid;

    private UiCoords() {}

    public static void updateFromGui(int guiX, int guiY) {
        updateFromGui((double) guiX, (double) guiY);
    }

    public static void updateFromGui(double guiX, double guiY) {
        pointerX = OverlayRenderer.guiToUi(guiX);
        pointerY = OverlayRenderer.guiToUi(guiY);
        pointerValid = true;
    }

    /** MouseButtonEvent x/y are GUI-scaled (same space as Screen.render). */
    public static void updateFromMouseEvent(double guiX, double guiY) {
        updateFromGui(guiX, guiY);
    }

    /** Authoritative pointer from GLFW — matches NVG layout on menus where Screen.render mouse can lie. */
    public static void updateFromRawMouse() {
        pointerX = OverlayRenderer.uiMouseX();
        pointerY = OverlayRenderer.uiMouseY();
        pointerValid = true;
    }

    public static void invalidate() {
        pointerValid = false;
    }

    public static boolean hasPointer() {
        return pointerValid;
    }

    public static float pointerX() {
        return pointerX;
    }

    public static float pointerY() {
        return pointerY;
    }

    public static float fromGuiX(double guiX) {
        return OverlayRenderer.guiToUi(guiX);
    }

    public static float fromGuiY(double guiY) {
        return OverlayRenderer.guiToUi(guiY);
    }
}
