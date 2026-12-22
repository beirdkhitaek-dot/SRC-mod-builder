package dev.ferroe.render;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.modules.misc.NameProtectModule;
import dev.ferroe.module.modules.render.NameTagsModule;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.util.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * NanoVG nametags for players and ground items (Ferroe panel chrome).
 * Positions use render-tick interpolation so tags stay locked while sprinting.
 */
public final class NameTagsRenderer {
   private NameTagsRenderer() {
   }

   public static void render(NVGRenderer vg, Theme theme, NameTagsModule module) {
      if (!WorldProjection.isValid()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer self = mc.player;
      if (self == null || mc.level == null) {
         return;
      }
      float pt = WorldProjection.partialTick();
      double range = module.range.get();
      double rangeSq = range * range;
      float scale = module.renderScale();
      float opacity = (float) (module.opacity.get() / 100.0);
      NameProtectModule np = FerroeClient.modules() != null ? FerroeClient.modules().nameProtect : null;

      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity instanceof Player player) {
            if (!module.players.get()) {
               continue;
            }
            if (player == self && !module.self.get()) {
               continue;
            }
            if (self.distanceToSqr(player) > rangeSq) {
               continue;
            }
            renderPlayer(vg, theme, module, player, self, scale, opacity, np, pt);
         } else if (entity instanceof ItemEntity item && module.items.get()) {
            if (self.distanceToSqr(item) > rangeSq) {
               continue;
            }
            renderItem(vg, theme, module, item, self, scale, opacity, pt);
         }
      }
   }

   private static Vec3 lerpedPos(Entity entity, float pt) {
      // Match the rendered model — tick getX/Y/Z alone jitters while sprinting.
      return new Vec3(
            Mth.lerp(pt, entity.xo, entity.getX()),
            Mth.lerp(pt, entity.yo, entity.getY()),
            Mth.lerp(pt, entity.zo, entity.getZ()));
   }

   private static void renderPlayer(NVGRenderer vg, Theme theme, NameTagsModule module,
                                    Player player, LocalPlayer self, float scale, float opacity,
                                    NameProtectModule np, float pt) {
      Vec3 pos = lerpedPos(player, pt);
      double y = pos.y + player.getBbHeight() + 0.35;
      float[] p = WorldProjection.project(pos.x, y, pos.z);
      if (p == null) {
         return;
      }

      String name = player.getGameProfile().name();
      if (name == null || name.isEmpty()) {
         name = player.getName().getString();
      }
      if (np != null && np.isEnabled()) {
         String censored = np.replacementForDisplay(name);
         if (censored != null) {
            name = censored;
         }
      }

      StringBuilder line = new StringBuilder(name);
      if (module.distance.get()) {
         line.append("  ").append(String.format("%.0fm", self.distanceTo(player)));
      }

      float font = 12.5F * scale;
      float padX = 8.0F * scale;
      float padY = 5.0F * scale;
      float tw = vg.textWidth(line.toString(), font);
      float boxW = tw + padX * 2.0F;
      float boxH = font + padY * 2.0F;
      float x = p[0] - boxW * 0.5F;
      float yBox = p[1] - boxH;

      int fill = Colors.withAlpha(-15264995, 0.88F * opacity);
      int fillTo = Colors.withAlpha(-15856878, 0.88F * opacity);
      vg.glow(x, yBox, boxW, boxH, 8.0F, 5.0F, Colors.withAlpha(-16777216, 0.25F * opacity));
      vg.rectGradient(x, yBox, boxW, boxH, 8.0F, fill, fillTo, true);
      vg.rectOutline(x, yBox, boxW, boxH, 8.0F, 1.0F, Colors.withAlpha(theme.accent(), 0.55F * opacity));
      vg.text(line.toString(), x + padX, yBox + boxH * 0.5F, font, Colors.withAlpha(theme.textPrimary(), opacity));

      float cursorY = yBox - 4.0F * scale;
      if (module.health.get()) {
         float hp = player.getHealth() + player.getAbsorptionAmount();
         float max = Math.max(1.0F, player.getMaxHealth());
         float frac = Math.clamp(hp / max, 0.0F, 1.0F);
         float barW = boxW;
         float barH = 3.5F * scale;
         cursorY -= barH + 3.0F * scale;
         vg.rect(x, cursorY, barW, barH, 2.0F, Colors.withAlpha(-16777216, 0.45F * opacity));
         vg.rectGradient(x, cursorY, Math.max(2.0F, barW * frac), barH, 2.0F,
               Colors.withAlpha(theme.accent(), opacity),
               Colors.withAlpha(theme.accentBright(), opacity), false);
      }

      if (module.armor.get() || module.heldItem.get()) {
         String gear = gearSummary(player, module);
         if (!gear.isEmpty()) {
            float gf = 10.5F * scale;
            float gw = vg.textWidth(gear, gf);
            cursorY -= gf + 6.0F * scale;
            float gx = p[0] - gw * 0.5F;
            vg.text(gear, gx, cursorY + gf * 0.5F, gf, Colors.withAlpha(theme.textMuted(), opacity));
         }
      }
   }

   private static String gearSummary(Player player, NameTagsModule module) {
      StringBuilder sb = new StringBuilder();
      if (module.armor.get()) {
         appendPiece(sb, player.getItemBySlot(EquipmentSlot.HEAD));
         appendPiece(sb, player.getItemBySlot(EquipmentSlot.CHEST));
         appendPiece(sb, player.getItemBySlot(EquipmentSlot.LEGS));
         appendPiece(sb, player.getItemBySlot(EquipmentSlot.FEET));
      }
      if (module.heldItem.get()) {
         ItemStack main = player.getMainHandItem();
         if (!main.isEmpty()) {
            if (sb.length() > 0) {
               sb.append(" · ");
            }
            sb.append(main.getHoverName().getString());
         }
      }
      return sb.toString();
   }

   private static void appendPiece(StringBuilder sb, ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return;
      }
      if (sb.length() > 0) {
         sb.append(' ');
      }
      String n = stack.getHoverName().getString();
      if (n.length() > 10) {
         n = n.substring(0, 9) + "…";
      }
      sb.append(n);
   }

   private static void renderItem(NVGRenderer vg, Theme theme, NameTagsModule module,
                                  ItemEntity item, LocalPlayer self, float scale, float opacity, float pt) {
      ItemStack stack = item.getItem();
      if (stack.isEmpty()) {
         return;
      }
      Vec3 pos = lerpedPos(item, pt);
      float[] p = WorldProjection.project(pos.x, pos.y + 0.45, pos.z);
      if (p == null) {
         return;
      }
      String name = stack.getHoverName().getString();
      if (module.itemAmount.get() && stack.getCount() > 1) {
         name = name + " ×" + stack.getCount();
      }
      if (module.distance.get()) {
         name = name + "  " + String.format("%.0fm", self.distanceTo(item));
      }

      float font = 11.5F * scale;
      float padX = 7.0F * scale;
      float padY = 4.5F * scale;
      float tw = vg.textWidth(name, font);
      float boxW = tw + padX * 2.0F;
      float boxH = font + padY * 2.0F;
      float x = p[0] - boxW * 0.5F;
      float y = p[1] - boxH;

      vg.glow(x, y, boxW, boxH, 7.0F, 4.0F, Colors.withAlpha(-16777216, 0.22F * opacity));
      vg.rectGradient(x, y, boxW, boxH, 7.0F,
            Colors.withAlpha(-15264995, 0.9F * opacity),
            Colors.withAlpha(-15856878, 0.9F * opacity),
            true);
      vg.rectOutline(x, y, boxW, boxH, 7.0F, 1.0F, Colors.withAlpha(theme.accentBright(), 0.4F * opacity));
      vg.text(name, x + padX, y + boxH * 0.5F, font, Colors.withAlpha(theme.textPrimary(), opacity));
   }
}
