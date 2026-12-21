package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.render.StorageEspRenderer;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.IconListSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.Colors;
import dev.ferroe.util.EspBlockColors;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.client.Minecraft;

public class StorageEspModule extends Module {
   public final SliderSetting highlightAlpha = (SliderSetting)this.addSetting(new SliderSetting("Highlight Alpha", "Fill opacity (0-255)", (double)125.0F, (double)0.0F, (double)255.0F, (double)1.0F));
   public final BooleanSetting tracers = (BooleanSetting)this.addSetting(new BooleanSetting("Tracers", "Draw lines from the crosshair to each container", true));
   public final BooleanSetting coloredShulkers = (BooleanSetting)this.addSetting(new BooleanSetting("Colored Shulkers", "Tint dyed shulker boxes as their dye color", true));
   public final IconListSetting containers = (IconListSetting)this.addSetting(new IconListSetting("Containers", "Which container types to highlight"));
   public final BooleanSetting hideOpened;
   private final Set<BlockPos> interactedBlocks = new HashSet<>();

   public StorageEspModule() {
      super("Storage ESP", "Highlights chests, barrels, shulkers", Category.RENDER);

      for(StorageType type : StorageEspModule.StorageType.values()) {
         this.containers.add(type.key, type.label, type.icon, type.defaultEnabled, type.defaultColor);
      }

      this.hideOpened = (BooleanSetting)this.addSetting(new BooleanSetting("Hide Opened", "Don't highlight containers you've already opened", false));
   }

   /** Bump saved colours that still match an old shipped default. */
   public void migrateLegacyColors() {
      for (StorageType type : StorageType.values()) {
         IconListSetting.Entry e = this.containers.get(type.key);
         if (e != null && EspBlockColors.isLegacyDefault(e.color.get())) {
            e.color.set(type.defaultColor);
         }
      }
   }

   /** Force container list colours to the current palette (palette version bump). */
   public void applyPaletteColors() {
      for (StorageType type : StorageType.values()) {
         IconListSetting.Entry e = this.containers.get(type.key);
         if (e != null) {
            e.color.set(type.defaultColor);
         }
      }
   }

   public boolean isTypeEnabled(StorageType type) {
      return this.containers.isEnabled(type.key);
   }

   /**
    * True when Storage ESP is drawing this block-entity type (chest-shaped box, etc.).
    * Used so Block Entity ESP does not stack a second full-cube layer on top.
    */
   public boolean coversBlockEntityKey(String typeKey) {
      if (!this.isEnabled() || typeKey == null) {
         return false;
      }
      String key = typeKey;
      int slash = key.indexOf(':');
      String path = slash >= 0 ? key.substring(slash + 1) : key;
      if (path.contains("shulker") && this.isTypeEnabled(StorageType.SHULKER)) {
         return true;
      }
      return switch (path) {
         case "chest" -> this.isTypeEnabled(StorageType.CHEST);
         case "trapped_chest" -> this.isTypeEnabled(StorageType.TRAPPED);
         case "ender_chest" -> this.isTypeEnabled(StorageType.ENDER);
         case "barrel" -> this.isTypeEnabled(StorageType.BARREL);
         case "mob_spawner", "spawner" -> this.isTypeEnabled(StorageType.SPAWNER);
         case "hopper" -> this.isTypeEnabled(StorageType.HOPPER);
         case "furnace", "blast_furnace", "smoker" -> this.isTypeEnabled(StorageType.FURNACE);
         case "dispenser" -> this.isTypeEnabled(StorageType.DISPENSER);
         case "dropper" -> this.isTypeEnabled(StorageType.DROPPER);
         case "piston" -> this.isTypeEnabled(StorageType.PISTON);
         case "sticky_piston" -> this.isTypeEnabled(StorageType.STICKY_PISTON);
         case "brewing_stand" -> this.isTypeEnabled(StorageType.FURNACE);
         default -> false;
      };
   }

   public boolean coversBlock(net.minecraft.world.level.block.Block block) {
      if (!this.isEnabled() || block == null) {
         return false;
      }
      StorageType type = StorageEspRenderer.classifyPublic(block);
      return type != null && this.isTypeEnabled(type);
   }

   public int colorFor(StorageType type) {
      return this.containers.color(type.key);
   }

   /** Current palette colour for a container type (ignores saved overrides). */
   public int canonicalColorFor(StorageType type) {
      return type.defaultColor;
   }

   public boolean hideOpened() {
      return (Boolean)this.hideOpened.get();
   }

   public boolean isInteracted(int x, int y, int z) {
      return !this.interactedBlocks.isEmpty() && this.interactedBlocks.contains(new net.minecraft.core.BlockPos(x, y, z));
   }

   public void trackInteraction(net.minecraft.core.BlockPos pos) {
      if (pos != null) {
         net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
         if (mc.level != null) {
            this.interactedBlocks.add(pos.immutable());
            net.minecraft.world.level.block.entity.BlockEntity be = mc.level.getBlockEntity(pos);
            if (be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity) {
               net.minecraft.world.level.block.state.BlockState state = mc.level.getBlockState(pos);
               if (state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock) {
                  net.minecraft.world.level.block.state.properties.ChestType ct = (net.minecraft.world.level.block.state.properties.ChestType)state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE);
                  if (ct != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                     net.minecraft.core.Direction facing = (net.minecraft.core.Direction)state.getValue(net.minecraft.world.level.block.ChestBlock.FACING);
                     net.minecraft.core.BlockPos other = pos.relative(ct == net.minecraft.world.level.block.state.properties.ChestType.LEFT ? facing.getClockWise() : facing.getCounterClockWise());
                     this.interactedBlocks.add(other);
                  }
               }
            }

         }
      }
   }

   protected void onEnable() {
      this.interactedBlocks.clear();
   }

   protected void onDisable() {
      this.interactedBlocks.clear();
   }

   public static enum StorageType {
      CHEST("chest", "Chest", net.minecraft.world.item.Items.CHEST, EspBlockColors.CHEST, true),
      TRAPPED("trapped", "Trapped Chest", net.minecraft.world.item.Items.TRAPPED_CHEST, EspBlockColors.TRAPPED, true),
      ENDER("ender", "Ender Chest", net.minecraft.world.item.Items.ENDER_CHEST, EspBlockColors.ENDER, true),
      SHULKER("shulker", "Shulker Box", net.minecraft.world.item.Items.SHULKER_BOX, EspBlockColors.SHULKER, true),
      BARREL("barrel", "Barrel", net.minecraft.world.item.Items.BARREL, EspBlockColors.BARREL, true),
      SPAWNER("spawner", "Spawner", net.minecraft.world.item.Items.SPAWNER, EspBlockColors.SPAWNER, true),
      PISTON("piston", "Piston", net.minecraft.world.item.Items.PISTON, EspBlockColors.PISTON, true),
      STICKY_PISTON("sticky_piston", "Sticky Piston", net.minecraft.world.item.Items.STICKY_PISTON, EspBlockColors.PISTON, true),
      DISPENSER("dispenser", "Dispenser", net.minecraft.world.item.Items.DISPENSER, EspBlockColors.DISPENSER, true),
      DROPPER("dropper", "Dropper", net.minecraft.world.item.Items.DROPPER, EspBlockColors.DROPPER, true),
      HOPPER("hopper", "Hopper", net.minecraft.world.item.Items.HOPPER, EspBlockColors.HOPPER, false),
      FURNACE("furnace", "Furnace", net.minecraft.world.item.Items.FURNACE, EspBlockColors.FURNACE, false);

      final String key;
      final String label;
      final net.minecraft.world.item.Item icon;
      final int defaultColor;
      final boolean defaultEnabled;

      private StorageType(String key, String label, net.minecraft.world.item.Item icon, int defaultColor, boolean defaultEnabled) {
         this.key = key;
         this.label = label;
         this.icon = icon;
         this.defaultColor = defaultColor;
         this.defaultEnabled = defaultEnabled;
      }

      // $FF: synthetic method
      private static StorageType[] $values() {
         return new StorageType[]{CHEST, TRAPPED, ENDER, SHULKER, BARREL, SPAWNER, PISTON, STICKY_PISTON, DISPENSER, DROPPER, HOPPER, FURNACE};
      }
   }
}
