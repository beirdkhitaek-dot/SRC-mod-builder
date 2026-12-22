package dev.ferroe.module.modules.donut;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.settings.StringSetting;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

public class SpawnerProtectModule extends Module {
   public final SliderSetting targetStackCount = (SliderSetting)this.addSetting(new SliderSetting("Stacks To Deposit", "How many full stacks of spawners to mine before stashing.", (double)3.0F, (double)1.0F, (double)30.0F, (double)1.0F));
   public final SliderSetting scanRange = (SliderSetting)this.addSetting(new SliderSetting("Trigger Range", "Horizontal distance a stranger triggers the routine.", (double)64.0F, (double)16.0F, (double)128.0F, (double)1.0F, "m"));
   public final SliderSetting rotationSpeed = (SliderSetting)this.addSetting(new SliderSetting("Rotation Speed", "Degrees per tick the look direction is nudged toward its target.", (double)15.0F, (double)1.0F, (double)30.0F, (double)1.0F));
   public final BooleanSetting detectBlockUpdates = (BooleanSetting)this.addSetting(new BooleanSetting("Detect Block Updates", "Detects distant players by their out-of-render block break/place packets.", true));
   public final StringSetting whitelist = (StringSetting)this.addSetting(new StringSetting("Whitelist", "Comma-separated names to ignore.", "", 256, "Steve, Alex"));
   public final SliderSetting breakRange = (SliderSetting)this.addSetting(new SliderSetting("Break Range", "How close a spawner must be before it is broken.", (double)5.5F, (double)1.0F, (double)8.0F, (double)0.5F, "m"));
   public final BooleanSetting doubleCheck = (BooleanSetting)this.addSetting(new BooleanSetting("Double Check", "Requires two distant breaks within the window before triggering.", true));
   public final SliderSetting doubleCheckWindow = (SliderSetting)this.addSetting(new SliderSetting("Double Check Window", "Time window for the double check.", (double)60.0F, (double)1.0F, (double)600.0F, (double)1.0F, "s"));
   public final StringSetting webhookUrl = (StringSetting)this.addSetting(new StringSetting("Webhook URL", "Optional Discord webhook for alerts.", "", 256, "https://discord.com/api/webhooks/..."));
   private final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
   private State currentState;
   private net.minecraft.core.BlockPos targetBlock;
   private net.minecraft.core.BlockPos targetChest;
   private int chestTick;
   private int breakCooldown;
   private int lagWaitTicks;
   private boolean strangerDetected;
   private final Set verifiedPlayers;
   private int blockBreakCounter;
   private long lastBreakTimestamp;
   private int shopSequence;
   private int shopTick;
   private int miningTicks;

   public SpawnerProtectModule() {
      super("Spawner Protect", "Auto-salvages your spawners when a stranger approaches, then logs out.", Category.DONUT);
      this.currentState = SpawnerProtectModule.State.WAITING_FOR_STRANGER;
      this.targetBlock = null;
      this.targetChest = null;
      this.chestTick = 0;
      this.breakCooldown = 0;
      this.lagWaitTicks = 0;
      this.strangerDetected = false;
      this.verifiedPlayers = new HashSet<>();
      this.blockBreakCounter = 0;
      this.lastBreakTimestamp = 0L;
      this.shopSequence = 0;
      this.shopTick = 0;
      this.miningTicks = 0;
      SliderSetting var10000 = this.doubleCheckWindow;
      BooleanSetting var10001 = this.doubleCheck;
      Objects.requireNonNull(var10001);
      var10000.visibleWhen(var10001::get);
   }

   protected void onEnable() {
      this.resetModule();
   }

   protected void onDisable() {
      this.stopMovement();
      this.updateSneak(false);
   }

   private void resetModule() {
      this.currentState = SpawnerProtectModule.State.WAITING_FOR_STRANGER;
      this.strangerDetected = false;
      this.lagWaitTicks = 0;
      this.verifiedPlayers.clear();
      this.blockBreakCounter = 0;
      this.lastBreakTimestamp = 0L;
      this.resetState();
   }

   private void resetState() {
      this.targetChest = null;
      this.targetBlock = null;
      this.chestTick = 0;
      this.breakCooldown = 0;
      this.miningTicks = 0;
   }

   public boolean isTriggered() {
      return this.strangerDetected;
   }

   public String phase() {
      return this.currentState.name();
   }

   public boolean detectBlockUpdatesEnabled() {
      return (Boolean)this.detectBlockUpdates.get();
   }

   public void onBlockDestructionPacket(int breakerId, net.minecraft.core.BlockPos pos) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (!this.strangerDetected && player != null && level != null && !this.isNearSpawn()) {
         if (breakerId != player.getId()) {
            net.minecraft.world.entity.Entity breaker = level.getEntity(breakerId);
            if (breaker instanceof net.minecraft.world.entity.player.Player) {
               net.minecraft.world.entity.player.Player p = (net.minecraft.world.entity.player.Player)breaker;
               if (this.isWhitelisted(p.getName().getString())) {
                  return;
               }
            } else if (breaker == null) {
               for(net.minecraft.world.entity.player.Player p : level.players()) {
                  if (p.getEyePosition().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pos)) < (double)8.0F && this.isWhitelisted(p.getName().getString())) {
                     return;
                  }
               }
            }

            double dx = player.getX() - (double)pos.getX();
            double dz = player.getZ() - (double)pos.getZ();
            double horizontalDist = Math.sqrt(dx * dx + dz * dz);
            if (horizontalDist <= (Double)this.scanRange.get()) {
               this.strangerDetected = true;
               this.currentState = SpawnerProtectModule.State.WORKING;
               String name = breaker != null ? breaker.getName().getString() : "Invisible/Anti-ESP";
               this.warn("\ud83d\udea8 PACKET DETECT: " + name + " started breaking! (Horizontal: " + (int)horizontalDist + "m)");
               this.sendWebhook("\ud83d\udea8 **PACKET DETECT:** `" + name + "` started breaking! (Horizontal: " + (int)horizontalDist + "m, Y: " + pos.getY() + ").");
            }

         }
      }
   }

   public void onServerBlockUpdate(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState newState, boolean multi) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (!this.strangerDetected && player != null && level != null && !this.isNearSpawn()) {
         for(net.minecraft.world.entity.player.Player p : level.players()) {
            if (p.getEyePosition().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pos)) < (double)8.0F && this.isWhitelisted(p.getName().getString())) {
               return;
            }
         }

         if (pos.getY() > -64 && newState.isAir()) {
            net.minecraft.world.level.block.state.BlockState oldState = level.getBlockState(pos);
            if (!oldState.isAir() && !(oldState.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock)) {
               double distToPlayer = player.getEyePosition().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pos));
               if (!(distToPlayer < (double)6.0F)) {
                  double dx = player.getX() - (double)pos.getX();
                  double dz = player.getZ() - (double)pos.getZ();
                  double horizontalDist = Math.sqrt(dx * dx + dz * dz);
                  if (!(horizontalDist > (Double)this.scanRange.get())) {
                     if ((Boolean)this.doubleCheck.get()) {
                        long now = System.currentTimeMillis();
                        if (now - this.lastBreakTimestamp > (long)this.doubleCheckWindow.getInt() * 1000L) {
                           this.blockBreakCounter = 0;
                        }

                        ++this.blockBreakCounter;
                        this.lastBreakTimestamp = now;
                        if (this.blockBreakCounter < 2) {
                           return;
                        }
                     }

                     this.strangerDetected = true;
                     this.currentState = SpawnerProtectModule.State.WORKING;
                     String reason = multi ? "multi-block break" : "block break";
                     this.warn("\ud83d\udea8 REMOTE DETECT: a block broke nearby! (Horizontal: " + (int)horizontalDist + "m, Y: " + pos.getY() + ")");
                     this.sendWebhook("\ud83d\udea8 **REMOTE DETECT (" + reason + "):** an invisible or far-away player broke a block! (Horizontal: " + (int)horizontalDist + "m, Y: " + pos.getY() + ")");
                  }
               }
            }
         }
      }
   }

   public void onTick() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (player != null && level != null) {
         if (this.isNearSpawn()) {
            if (this.strangerDetected) {
               this.resetModule();
            }

         } else {
            if (!this.strangerDetected) {
               for(net.minecraft.world.entity.player.Player p : level.players()) {
                  if (p != player && !this.isWhitelisted(p.getName().getString())) {
                     double dx = player.getX() - p.getX();
                     double dz = player.getZ() - p.getZ();
                     double horizontalDist = Math.sqrt(dx * dx + dz * dz);
                     if (!(horizontalDist > (Double)this.scanRange.get())) {
                        boolean verified = this.verifiedPlayers.contains(p.getId());
                        if (!verified && p.isUsingItem()) {
                           verified = true;
                           this.verifiedPlayers.add(p.getId());
                        }

                        if (verified) {
                           this.strangerDetected = true;
                           this.currentState = SpawnerProtectModule.State.WORKING;
                           String var10001 = p.getName().getString();
                           this.warn("⚠ PLAYER SPOTTED (verified): " + var10001 + " (Horizontal: " + (int)horizontalDist + "m)");
                           var10001 = p.getName().getString();
                           this.sendWebhook("⚠ **PLAYER SPOTTED (verified):** `" + var10001 + "` (Horizontal: " + (int)horizontalDist + "m, Y: " + p.getBlockY() + ")!");
                           break;
                        }
                     }
                  }
               }
            }

            if (!this.strangerDetected) {
               for(net.minecraft.world.entity.Entity entity : level.entitiesForRendering()) {
                  if (entity.getType() == net.minecraft.world.entity.EntityType.ENDER_PEARL) {
                     if (entity instanceof net.minecraft.world.entity.projectile.Projectile) {
                        net.minecraft.world.entity.projectile.Projectile proj = (net.minecraft.world.entity.projectile.Projectile)entity;
                        net.minecraft.world.entity.Entity dz = proj.getOwner();
                        if (dz instanceof net.minecraft.world.entity.player.Player) {
                           net.minecraft.world.entity.player.Player owner = (net.minecraft.world.entity.player.Player)dz;
                           if (this.isWhitelisted(owner.getName().getString())) {
                              continue;
                           }
                        }
                     }

                     double dx = player.getX() - entity.getX();
                     double dz = player.getZ() - entity.getZ();
                     double horizontalDist = Math.sqrt(dx * dx + dz * dz);
                     if (horizontalDist <= (Double)this.scanRange.get()) {
                        this.strangerDetected = true;
                        this.currentState = SpawnerProtectModule.State.WORKING;
                        this.warn("⚠ ENDER PEARL SPOTTED! (Horizontal: " + (int)horizontalDist + "m)");
                        this.sendWebhook("⚠ **ENDER PEARL SPOTTED!** Someone threw a pearl. (Horizontal: " + (int)horizontalDist + "m)!");
                        break;
                     }
                  }
               }
            }

            if (this.currentState != SpawnerProtectModule.State.WAITING_FOR_STRANGER) {
               if (this.currentState != SpawnerProtectModule.State.OPENING_CHEST && this.currentState != SpawnerProtectModule.State.DEPOSITING_ITEMS && this.currentState != SpawnerProtectModule.State.BUYING_ECHEST) {
                  this.updateSneak(true);
               }

               this.handleRotation();
               switch (this.currentState.ordinal()) {
                  case 1 -> this.handleWorking();
                  case 2 -> this.handleGoingToChest();
                  case 3 -> this.handleOpeningChest();
                  case 4 -> this.handleDepositing();
                  case 5 -> this.handleFinalExit();
                  case 6 -> this.handleBuyingEChest();
                  case 7 -> this.handlePlacingEChest();
               }

            }
         }
      }
   }

   private void handleRotation() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (player != null && level != null) {
         net.minecraft.world.phys.Vec3 targetPos = null;
         if (this.currentState == SpawnerProtectModule.State.WORKING) {
            net.minecraft.world.entity.item.ItemEntity dropped = this.findDroppedSpawner();
            if (dropped != null) {
               targetPos = dropped.position();
            } else {
               if (this.targetBlock == null || level.getBlockState(this.targetBlock).getBlock() != net.minecraft.world.level.block.Blocks.SPAWNER || player.blockPosition().distSqr(this.targetBlock) > (double)256.0F) {
                  this.targetBlock = this.findRandomBlock(net.minecraft.world.level.block.Blocks.SPAWNER, 16);
                  this.miningTicks = 0;
               }

               if (this.targetBlock != null) {
                  targetPos = net.minecraft.world.phys.Vec3.atCenterOf(this.targetBlock);
               }
            }
         } else if ((this.currentState == SpawnerProtectModule.State.GOING_TO_CHEST || this.currentState == SpawnerProtectModule.State.OPENING_CHEST) && this.targetChest != null) {
            targetPos = net.minecraft.world.phys.Vec3.atCenterOf(this.targetChest);
         }

         if (targetPos != null) {
            this.smoothLook(targetPos);
         }

      }
   }

   private void smoothLook(net.minecraft.world.phys.Vec3 target) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         net.minecraft.world.phys.Vec3 eyes = player.getEyePosition();
         double dx = target.x - eyes.x;
         double dy = target.y - eyes.y;
         double dz = target.z - eyes.z;
         double dist = Math.sqrt(dx * dx + dz * dz);
         float targetYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
         float targetPitch = (float)(-Math.toDegrees(Math.atan2(dy, dist)));
         float step = this.rotationSpeed.getFloat();
         player.setYRot(player.getYRot() + net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(targetYaw - player.getYRot()), -step, step));
         player.setXRot(player.getXRot() + net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(targetPitch - player.getXRot()), -step, step));
      }
   }

   private void handleWorking() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (player != null && level != null) {
         if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
         }

         net.minecraft.world.entity.item.ItemEntity dropped = this.findDroppedSpawner();
         if (dropped != null) {
            this.lagWaitTicks = 0;
            this.stopBreaking();
            this.mc.options.keyUp.setDown(true);
         } else if (this.getSpawnerCount() >= this.targetStackCount.getInt() * 64) {
            this.goToChest();
         } else {
            if (this.targetBlock == null || level.getBlockState(this.targetBlock).getBlock() != net.minecraft.world.level.block.Blocks.SPAWNER || player.blockPosition().distSqr(this.targetBlock) > (double)256.0F) {
               this.targetBlock = this.findRandomBlock(net.minecraft.world.level.block.Blocks.SPAWNER, 16);
               this.miningTicks = 0;
            }

            if (this.targetBlock == null) {
               this.stopMovement();
               if (this.lagWaitTicks < 40) {
                  ++this.lagWaitTicks;
               } else if (this.getSpawnerCount() > 0) {
                  this.goToChest();
               } else {
                  this.currentState = SpawnerProtectModule.State.FINAL_EXIT;
                  this.lagWaitTicks = 0;
               }

            } else {
               this.lagWaitTicks = 0;
               double dist = player.getEyePosition().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(this.targetBlock));
               if (dist <= (Double)this.breakRange.get()) {
                  this.mc.options.keyUp.setDown(false);
                  ++this.miningTicks;
                  if (this.miningTicks > 60) {
                     this.mc.gameMode.useItemOn(player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(this.targetBlock), net.minecraft.core.Direction.UP, this.targetBlock, false));
                     player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                     this.miningTicks = 0;
                  }

                  if (this.breakCooldown <= 0) {
                     this.mc.gameMode.continueDestroyBlock(this.targetBlock, net.minecraft.core.Direction.UP);
                     player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                     this.mc.options.keyAttack.setDown(true);
                     this.breakCooldown = 6;
                  } else {
                     --this.breakCooldown;
                  }
               } else {
                  this.stopBreaking();
                  this.mc.options.keyUp.setDown(true);
               }

            }
         }
      }
   }

   private void goToChest() {
      this.stopMovement();
      this.targetChest = this.findNearestBlock(net.minecraft.world.level.block.Blocks.ENDER_CHEST, 4);
      if (this.targetChest != null) {
         this.currentState = SpawnerProtectModule.State.GOING_TO_CHEST;
      } else if (this.getEnderChestCount() > 0) {
         this.currentState = SpawnerProtectModule.State.PLACING_ECHEST;
         this.shopTick = 0;
      } else {
         this.currentState = SpawnerProtectModule.State.BUYING_ECHEST;
         this.shopSequence = 0;
         this.shopTick = 0;
      }

   }

   private void handleGoingToChest() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         if (this.targetChest == null) {
            this.targetChest = this.findNearestBlock(net.minecraft.world.level.block.Blocks.ENDER_CHEST, 4);
         }

         if (this.targetChest == null) {
            this.currentState = SpawnerProtectModule.State.WORKING;
         } else {
            this.mc.options.keyUp.setDown(true);
            if (player.blockPosition().closerThan(this.targetChest, (double)4.0F)) {
               this.stopMovement();
               this.currentState = SpawnerProtectModule.State.OPENING_CHEST;
            }

         }
      }
   }

   private void handleOpeningChest() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         this.updateSneak(false);
         if (this.chestTick % 12 == 0 && this.targetChest != null) {
            this.mc.gameMode.useItemOn(player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(this.targetChest), net.minecraft.core.Direction.UP, this.targetChest, false));
         }

         ++this.chestTick;
         if (player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu) {
            this.chestTick = 0;
            this.currentState = SpawnerProtectModule.State.DEPOSITING_ITEMS;
            this.lagWaitTicks = 0;
         }

      }
   }

   private void handleBuyingEChest() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         ++this.shopTick;
         if (this.shopSequence > 0 && this.mc.screen == null && this.shopTick > 60) {
            this.say("Shop screen closed, retrying...");
            this.shopSequence = 0;
            this.shopTick = 0;
         } else if (this.shopTick >= 30) {
            switch (this.shopSequence) {
               case 0:
                  this.say("Opening shop: /shop");
                  if (this.mc.getConnection() != null) {
                     this.mc.getConnection().sendCommand("shop");
                  }

                  this.shopSequence = 1;
                  this.shopTick = 0;
                  break;
               case 1:
                  if (this.mc.screen != null && this.screenTitle().contains("SHOP")) {
                     this.say("Shop: selecting the End category...");
                     this.clickSlot(11, net.minecraft.world.inventory.ClickType.PICKUP);
                     this.shopSequence = 2;
                     this.shopTick = 0;
                  }
                  break;
               case 2:
                  if (this.mc.screen != null && this.screenTitle().contains("END")) {
                     this.say("Shop: selecting Ender Chest...");
                     this.clickSlot(9, net.minecraft.world.inventory.ClickType.PICKUP);
                     this.shopSequence = 3;
                     this.shopTick = 0;
                  }
                  break;
               case 3:
                  if (this.mc.screen != null && this.screenTitle().contains("ENDER CHEST")) {
                     this.say("Shop: confirming purchase...");
                     this.clickSlot(25, net.minecraft.world.inventory.ClickType.PICKUP);
                     this.shopSequence = 4;
                     this.shopTick = 0;
                  }
                  break;
               case 4:
                  if (this.getEnderChestCount() > 0) {
                     this.say("Ender Chest purchased.");
                     player.closeContainer();
                     this.currentState = SpawnerProtectModule.State.PLACING_ECHEST;
                     this.shopTick = 0;
                  } else if (this.shopTick > 100) {
                     this.say("Purchase failed (timeout).");
                     player.closeContainer();
                     this.shopSequence = 0;
                     this.shopTick = 0;
                  }
            }

         }
      }
   }

   private void handlePlacingEChest() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (player != null && level != null) {
         ++this.shopTick;
         if (this.shopTick >= 10) {
            int slot = -1;

            for(int i = 0; i < 9; ++i) {
               if (player.getInventory().getItem(i).getItem() == net.minecraft.world.level.block.Blocks.ENDER_CHEST.asItem()) {
                  slot = i;
                  break;
               }
            }

            if (slot == -1) {
               for(int i = 9; i < 36; ++i) {
                  if (player.getInventory().getItem(i).getItem() == net.minecraft.world.level.block.Blocks.ENDER_CHEST.asItem()) {
                     this.mc.gameMode.handleInventoryMouseClick(player.containerMenu.containerId, i, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, player);
                     this.shopTick = 0;
                     return;
                  }
               }

               this.currentState = SpawnerProtectModule.State.BUYING_ECHEST;
               this.shopSequence = 0;
            } else {
               player.getInventory().setSelectedSlot(slot);
               net.minecraft.core.BlockPos p = player.blockPosition();
               net.minecraft.core.BlockPos placePos = null;

               for(net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                  if (d != net.minecraft.core.Direction.UP && d != net.minecraft.core.Direction.DOWN) {
                     net.minecraft.core.BlockPos bp = p.relative(d);
                     if (level.getBlockState(bp).canBeReplaced()) {
                        placePos = bp;
                        break;
                     }
                  }
               }

               if (placePos != null) {
                  this.mc.gameMode.useItemOn(player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(placePos), net.minecraft.core.Direction.UP, placePos, false));
                  player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                  this.targetChest = placePos;
                  this.currentState = SpawnerProtectModule.State.GOING_TO_CHEST;
               } else {
                  this.warn("No spot to place the Ender Chest!");
                  this.currentState = SpawnerProtectModule.State.FINAL_EXIT;
                  this.lagWaitTicks = 0;
               }

            }
         }
      }
   }

   private void handleDepositing() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         if (this.lagWaitTicks < 15) {
            ++this.lagWaitTicks;
         } else {
            net.minecraft.world.inventory.AbstractContainerMenu var3 = player.containerMenu;
            if (var3 instanceof net.minecraft.world.inventory.ChestMenu) {
               net.minecraft.world.inventory.ChestMenu handler = (net.minecraft.world.inventory.ChestMenu)var3;
               int var8 = handler.slots.size() - 36;
               boolean hasSpace = false;

               for(int i = 0; i < var8; ++i) {
                  net.minecraft.world.item.ItemStack stack = handler.getSlot(i).getItem();
                  if (stack.isEmpty() || stack.getItem() == net.minecraft.world.level.block.Blocks.SPAWNER.asItem() && stack.getCount() < stack.getMaxStackSize()) {
                     hasSpace = true;
                     break;
                  }
               }

               int invStart = var8;

               for(int i = 0; i < 36; ++i) {
                  int slotId = invStart + i;
                  if (handler.getSlot(slotId).getItem().getItem() == net.minecraft.world.level.block.Blocks.SPAWNER.asItem()) {
                     if (!hasSpace) {
                        this.currentState = SpawnerProtectModule.State.FINAL_EXIT;
                        this.lagWaitTicks = 0;
                        return;
                     }

                     this.mc.gameMode.handleInventoryMouseClick(handler.containerId, slotId, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, player);
                     return;
                  }
               }

               player.closeContainer();
               if (this.findNearestBlock(net.minecraft.world.level.block.Blocks.SPAWNER, 16) != null) {
                  this.currentState = SpawnerProtectModule.State.WORKING;
               } else {
                  this.currentState = SpawnerProtectModule.State.FINAL_EXIT;
                  this.lagWaitTicks = 0;
               }

            }
         }
      }
   }

   private void handleFinalExit() {
      if (this.lagWaitTicks == 0) {
         this.sendWebhook("\ud83c\udfc1 **DONE.** Waiting for items to save...");
         this.say("Task done \u2014 waiting 2s for the server to save, then disconnecting...");
      }

      ++this.lagWaitTicks;
      if (this.lagWaitTicks > 40) {
         net.minecraft.client.multiplayer.ClientPacketListener conn = this.mc.getConnection();
         if (conn != null) {
            conn.getConnection().disconnect(net.minecraft.network.chat.Component.literal("[SpawnerProtect] Task complete, safe disconnect."));
         }

         this.resetModule();
      }

   }

   private void updateSneak(boolean sneak) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         player.setShiftKeyDown(sneak);
      }

      this.mc.options.keyShift.setDown(sneak);
   }

   private boolean isNearSpawn() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      return player != null && Math.abs(player.getX()) < (double)100.0F && Math.abs(player.getZ()) < (double)100.0F;
   }

   private boolean isWhitelisted(String name) {
      if (name != null && !name.isEmpty()) {
         for(String n : ((String)this.whitelist.get()).split(",")) {
            if (n.trim().equalsIgnoreCase(name)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private String screenTitle() {
      return this.mc.screen == null ? "" : this.mc.screen.getTitle().getString().toUpperCase(Locale.ROOT);
   }

   private void clickSlot(int slot, net.minecraft.world.inventory.ClickType type) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         this.mc.gameMode.handleInventoryMouseClick(player.containerMenu.containerId, slot, 0, type, player);
      }
   }

   private net.minecraft.core.BlockPos findNearestBlock(net.minecraft.world.level.block.Block block, int r) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (player != null && level != null) {
         net.minecraft.core.BlockPos p = player.blockPosition();
         net.minecraft.core.BlockPos nearest = null;
         double minDist = Double.MAX_VALUE;

         for(int x = -r; x <= r; ++x) {
            for(int y = -r; y <= r; ++y) {
               for(int z = -r; z <= r; ++z) {
                  net.minecraft.core.BlockPos bp = p.offset(x, y, z);
                  if (level.getBlockState(bp).getBlock() == block) {
                     double d = p.distSqr(bp);
                     if (d < minDist) {
                        minDist = d;
                        nearest = bp;
                     }
                  }
               }
            }
         }

         return nearest;
      } else {
         return null;
      }
   }

   private net.minecraft.core.BlockPos findRandomBlock(net.minecraft.world.level.block.Block block, int r) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (player != null && level != null) {
         net.minecraft.core.BlockPos p = player.blockPosition();
         List<net.minecraft.core.BlockPos> list = new ArrayList<>();
         double maxDistSq = (double)r * (double)r;

         for(int x = -r; x <= r; ++x) {
            for(int y = -r; y <= r; ++y) {
               for(int z = -r; z <= r; ++z) {
                  net.minecraft.core.BlockPos bp = p.offset(x, y, z);
                  if (p.distSqr(bp) <= maxDistSq && level.getBlockState(bp).getBlock() == block) {
                     list.add(bp);
                  }
               }
            }
         }

         return list.isEmpty() ? null : (net.minecraft.core.BlockPos)list.get((new Random()).nextInt(list.size()));
      } else {
         return null;
      }
   }

   private int getSpawnerCount() {
      return this.countItem(net.minecraft.world.level.block.Blocks.SPAWNER.asItem(), 36);
   }

   private int getEnderChestCount() {
      return this.countItem(net.minecraft.world.level.block.Blocks.ENDER_CHEST.asItem(), 45);
   }

   private int countItem(net.minecraft.world.item.Item item, int slots) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player == null) {
         return 0;
      } else {
         int count = 0;

         for(int i = 0; i < slots; ++i) {
            net.minecraft.world.item.ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() == item) {
               count += stack.getCount();
            }
         }

         return count;
      }
   }

   private net.minecraft.world.entity.item.ItemEntity findDroppedSpawner() {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      net.minecraft.client.multiplayer.ClientLevel level = this.mc.level;
      if (player != null && level != null) {
         net.minecraft.world.entity.item.ItemEntity best = null;
         double bestDist = Double.MAX_VALUE;

         for(net.minecraft.world.entity.Entity e : level.entitiesForRendering()) {
            if (e instanceof net.minecraft.world.entity.item.ItemEntity) {
               net.minecraft.world.entity.item.ItemEntity item = (net.minecraft.world.entity.item.ItemEntity)e;
               if (item.getItem().getItem() == net.minecraft.world.level.block.Blocks.SPAWNER.asItem()) {
                  double d = (double)player.distanceTo(item);
                  if (d < (double)16.0F && d < bestDist) {
                     bestDist = d;
                     best = item;
                  }
               }
            }
         }

         return best;
      } else {
         return null;
      }
   }

   private void stopBreaking() {
      this.mc.options.keyAttack.setDown(false);
      this.breakCooldown = 0;
   }

   private void stopMovement() {
      this.stopBreaking();
      this.mc.options.keyUp.setDown(false);
   }

   private void warn(String msg) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         player.displayClientMessage(net.minecraft.network.chat.Component.literal("§c[SpawnerProtect] §f" + msg), false);
      }

      try {
         FerroeClient.notifications().pushModuleAlert("SpawnerProtect · " + msg.replaceAll("\u00a7.", ""));
      } catch (Exception var4) {
      }

   }

   private void say(String msg) {
      net.minecraft.client.player.LocalPlayer player = this.mc.player;
      if (player != null) {
         player.displayClientMessage(net.minecraft.network.chat.Component.literal("§7[SpawnerProtect] " + msg), false);
      }

   }

   private void sendWebhook(String message) {
      String urlStr = ((String)this.webhookUrl.get()).trim();
      if (!urlStr.isEmpty()) {
         String var10000 = message.replace("\\", "\\\\");
         String var10001 = "\"";
         String json = "{\"content\": \"" + var10000.replace(var10001, "\\\"") + "\"}";
         (new Thread(() -> {
            try {
               HttpURLConnection conn = (HttpURLConnection)URI.create(urlStr).toURL().openConnection();
               conn.setRequestMethod("POST");
               conn.setRequestProperty("Content-Type", "application/json");
               conn.setDoOutput(true);
               OutputStream os = conn.getOutputStream();

               try {
                  os.write(json.getBytes(StandardCharsets.UTF_8));
               } catch (Throwable var7) {
                  if (os != null) {
                     try {
                        os.close();
                     } catch (Throwable x2) {
                        var7.addSuppressed(x2);
                     }
                  }

                  throw var7;
               }

               if (os != null) {
                  os.close();
               }

               conn.getInputStream().close();
            } catch (Exception var8) {
            }

         }, "SpawnerProtect-Webhook")).start();
      }
   }

   private static enum State {
      WAITING_FOR_STRANGER,
      WORKING,
      GOING_TO_CHEST,
      OPENING_CHEST,
      DEPOSITING_ITEMS,
      FINAL_EXIT,
      BUYING_ECHEST,
      PLACING_ECHEST;

      // $FF: synthetic method
      private static State[] $values() {
         return new State[]{WAITING_FOR_STRANGER, WORKING, GOING_TO_CHEST, OPENING_CHEST, DEPOSITING_ITEMS, FINAL_EXIT, BUYING_ECHEST, PLACING_ECHEST};
      }
   }
}
