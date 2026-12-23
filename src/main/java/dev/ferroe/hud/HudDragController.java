package dev.ferroe.hud;

import dev.ferroe.render.OverlayRenderer;
import dev.ferroe.render.nanovg.NVGRenderer;

public final class HudDragController {
   private static HudComponent dragging;
   private static HudComponent interacting;
   private static float grabDx;
   private static float grabDy;
   private static float interactScale = 1.0F;
   private static float interactX;
   private static float interactY;
   /** True when interacting with controls without moving the HUD. */
   private static boolean interactOnly;

   private HudDragController() {
   }

   public static boolean isEditing() {
      return net.minecraft.client.Minecraft.getInstance().screen instanceof net.minecraft.client.gui.screens.ChatScreen;
   }

   public static boolean isDragging() {
      return dragging != null || interacting != null;
   }

   public static boolean isInteractOnly() {
      return interacting != null && interactOnly;
   }

   /** Chat edit mode: drag HUD or start control interaction. */
   public static boolean tryStartDrag(HudManager hud) {
      NVGRenderer vg = NVGRenderer.get();
      float mx = OverlayRenderer.uiMouseX();
      float my = OverlayRenderer.uiMouseY();

      for (HudManager.Placement p : hud.layout(vg, OverlayRenderer.uiWidth(), OverlayRenderer.uiHeight(), true)) {
         if (p.contains(mx, my)) {
            float scale = p.component().getScale() * hud.globalScale();
            float lx = (mx - p.x()) / scale;
            float ly = (my - p.y()) / scale;
            if (p.component().onEditPress(lx, ly)) {
               interacting = p.component();
               interactOnly = true;
               interactScale = scale;
               interactX = p.x();
               interactY = p.y();
               return true;
            }

            dragging = p.component();
            interactOnly = false;
            grabDx = mx - p.x();
            grabDy = my - p.y();
            return true;
         }
      }

      return false;
   }

   public static boolean tryResize(HudManager hud, double scrollY) {
      if (scrollY == 0.0) {
         return false;
      }
      NVGRenderer vg = NVGRenderer.get();
      float mx = OverlayRenderer.uiMouseX();
      float my = OverlayRenderer.uiMouseY();
      float step = scrollY > 0.0 ? 0.1F : -0.1F;

      for (HudManager.Placement p : hud.layout(vg, OverlayRenderer.uiWidth(), OverlayRenderer.uiHeight(), true)) {
         if (p.contains(mx, my)) {
            HudComponent component = p.component();
            float next = Math.round((component.getScale() + step) * 10.0F) / 10.0F;
            component.setScale(next);
            return true;
         }
      }

      return false;
   }

   public static void updateDrag(NVGRenderer vg) {
      if (interacting != null) {
         float lx = (OverlayRenderer.uiMouseX() - interactX) / interactScale;
         float ly = (OverlayRenderer.uiMouseY() - interactY) / interactScale;
         interacting.onEditDrag(lx, ly);
         return;
      }
      if (dragging != null) {
         float uiWidth = OverlayRenderer.uiWidth();
         float uiHeight = OverlayRenderer.uiHeight();
         float scale = dragging.getScale() * dev.ferroe.FerroeClient.hud().globalScale();
         float w = dragging.measureWidth(vg) * scale;
         float h = dragging.measureHeight(vg) * scale;
         float freeW = Math.max(1.0F, uiWidth - w);
         float freeH = Math.max(1.0F, uiHeight - h);
         dragging.setPosition(
               (OverlayRenderer.uiMouseX() - grabDx) / freeW,
               (OverlayRenderer.uiMouseY() - grabDy) / freeH);
      }
   }

   public static void stopDrag() {
      if (interacting != null) {
         float lx = (OverlayRenderer.uiMouseX() - interactX) / interactScale;
         float ly = (OverlayRenderer.uiMouseY() - interactY) / interactScale;
         interacting.onEditRelease(lx, ly);
         interacting = null;
      }
      dragging = null;
      interactOnly = false;
   }

   public static HudComponent draggedComponent() {
      return dragging != null ? dragging : interacting;
   }
}
