package com.petey.addon.modules;

import com.petey.addon.PeteyAddon;
import com.petey.core.event.EventHandler;
import com.petey.core.event.impl.BlockUpdateEvent;
import com.petey.core.event.impl.PacketReceiveEvent;
import com.petey.core.event.impl.PacketSendEvent;
import com.petey.core.event.impl.Render3DEvent;
import com.petey.core.event.impl.TickEvent;
import com.petey.core.gui.WorldLabel;
import com.petey.core.module.ClientModule;
import com.petey.core.module.HudOverlayProvider;
import com.petey.core.module.setting.BooleanSetting;
import com.petey.core.module.setting.ColorSetting;
import imgui.ImDrawList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PistonBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEventS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import org.slf4j.LoggerFactory;

public final class HiddenEspModule extends ClientModule implements HudOverlayProvider {
   private static final Set NATURAL_HOST_BLOCKS = Set.of(
      Blocks.STONE,
      Blocks.DEEPSLATE,
      Blocks.TUFF,
      Blocks.GRAVEL,
      Blocks.BEDROCK,
      Blocks.ANDESITE,
      Blocks.DIORITE,
      Blocks.GRANITE,
      Blocks.DIRT,
      Blocks.CALCITE,
      Blocks.SMOOTH_BASALT,
      Blocks.COAL_ORE,
      Blocks.IRON_ORE,
      Blocks.COPPER_ORE,
      Blocks.GOLD_ORE,
      Blocks.REDSTONE_ORE,
      Blocks.EMERALD_ORE,
      Blocks.LAPIS_ORE,
      Blocks.DIAMOND_ORE,
      Blocks.DEEPSLATE_COAL_ORE,
      Blocks.DEEPSLATE_IRON_ORE,
      Blocks.DEEPSLATE_COPPER_ORE,
      Blocks.DEEPSLATE_GOLD_ORE,
      Blocks.DEEPSLATE_REDSTONE_ORE,
      Blocks.DEEPSLATE_EMERALD_ORE,
      Blocks.DEEPSLATE_LAPIS_ORE,
      Blocks.DEEPSLATE_DIAMOND_ORE
   );
   private final ColorSetting colorSetting;
   private final BooleanSetting tracersSetting;
   private final BooleanSetting soundSetting;
   private final BooleanSetting labelsSetting;
   private final BooleanSetting showVisibleSetting;
   private static final double CLUSTER_RADIUS = 4.0;
   private static final double MAX_CLUSTER_DIST = 8.0;
   private static final float MODEL_ALPHA = 0.6F;
   private final EnumMap<HiddenEspSource, Long2ObjectOpenHashMap<HiddenActivityEntry>> detectionsBySource = new EnumMap<>(HiddenEspSource.class);
   private int totalDetections;
   private final ConcurrentLinkedQueue<RawActivitySignal> signalQueue = new ConcurrentLinkedQueue<>();
   private final AtomicInteger queuedSignalCount = new AtomicInteger();
   private final ConcurrentLinkedDeque<RecentClick> recentClicks = new ConcurrentLinkedDeque<>();
   private final Long2IntOpenHashMap pendingBlockUpdates = new Long2IntOpenHashMap();
   private final List<HiddenActivityEntry> activeBlockFinds = new ArrayList<>();
   private final List<Entity> activeEntityFinds = new ArrayList<>();
   private final IntOpenHashSet seenEntityIds = new IntOpenHashSet();
   private final IntOpenHashSet checkedEntityIds = new IntOpenHashSet();
   private final IntOpenHashSet alertedEntityIds = new IntOpenHashSet();
   private final List<Vec3d> tracerTargets = new ArrayList<>();
   private List<EspSpot> clusterLabels = List.of();
   private final LongOpenHashSet alertedClusterKeys = new LongOpenHashSet();
   private ClientWorld lastWorld;
   static volatile List<BlockPos> exposedFindPositions = List.of();
   private int tickCounter;
   private long lastRescanMs;
   private static HiddenEspModule instance;
   private boolean drawBlockModels = true;
   private final LongOpenHashSet renderedModelPositions = new LongOpenHashSet();
   private static final Map<String, Block> SOUND_TO_BLOCK = new HashMap<>();

   public HiddenEspModule() {
      super(
         "peteys-hidden-esp",
         "Petey's ESP Bypass",
         "Shows hidden blocks with longer range, that other ESPs can't see: tracer, sound and a label on each find. Made by Petey.",
         PeteyAddon.CATEGORY
      );

      for (HiddenEspSource var4 : HiddenEspSource.values()) {
         this.detectionsBySource.put(var4, new Long2ObjectOpenHashMap());
      }

      this.colorSetting = (ColorSetting)this.addSetting("color", new ColorSetting("Color", -50373));
      this.tracersSetting = (BooleanSetting)this.addSetting("tracers", new BooleanSetting("Tracers", true));
      this.soundSetting = (BooleanSetting)this.addSetting("sound", new BooleanSetting("Sound", true));
      this.labelsSetting = (BooleanSetting)this.addSetting("labels", new BooleanSetting("Labels", true));
      this.showVisibleSetting = (BooleanSetting)this.addSetting("show-visible", new BooleanSetting("Show Even When Visible", true));
      instance = this;
   }

   public static void submitBlockModels(MatrixStack var0, OrderedRenderCommandQueue var1) {
      HiddenEspModule var2 = instance;
      if (var2 != null) {
         var2.renderBlockModels(var0, var1, MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos());
      }
   }

   private void renderBlockModels(MatrixStack var1, OrderedRenderCommandQueue var2, Vec3d var3) {
      if (this.isEnabled() && this.drawBlockModels && !this.activeBlockFinds.isEmpty()) {
         MinecraftClient var4 = MinecraftClient.getInstance();

         try {
            RenderLayer var5 = RenderLayers.textSeeThrough(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
            this.renderedModelPositions.clear();

            for (HiddenActivityEntry var7 : this.activeBlockFinds) {
               if (hasRenderableBlockState(var7.ghostState) && this.renderedModelPositions.add(var7.pos.asLong())) {
                  BlockStateModel var8 = var4.getBlockRenderManager().getModel(var7.ghostState);
                  var1.push();
                  var1.translate(var7.pos.getX() - var3.x, var7.pos.getY() - var3.y, var7.pos.getZ() - var3.z);
                  var2.submitCustom(var1, var5, (entry, vc) -> renderFadedModel(var8, entry, vc));
                  var1.pop();
               }
            }
         } catch (Throwable var9) {
            this.drawBlockModels = false;
            LoggerFactory.getLogger("Petey").error("[ESP Bypass] drawing the real blocks failed, boxes from now on", var9);
         }
      }
   }

   private static boolean hasRenderableBlockState(BlockState var0) {
      return (var0 != null && var0.getRenderType() == BlockRenderType.MODEL);
   }

   private static BlockState stateFromSoundId(String var0) {
      if (!var0.startsWith("block.")) {
         return null;
      } else {
         int var1 = var0.lastIndexOf(46);
         if (var1 <= 6) {
            return null;
         } else {
            String var2 = var0.substring(6, var1);
            Block var3 = (Block)SOUND_TO_BLOCK.get(var2);
            if (var3 == null) {
               if (var2.endsWith("_trapdoor")) {
                  var3 = Blocks.OAK_TRAPDOOR;
               } else if (var2.endsWith("_door")) {
                  var3 = Blocks.OAK_DOOR;
               } else if (var2.endsWith("_fence_gate")) {
                  var3 = Blocks.OAK_FENCE_GATE;
               } else if (var2.endsWith("_button")) {
                  var3 = Blocks.STONE_BUTTON;
               } else if (var2.endsWith("_pressure_plate")) {
                  var3 = Blocks.STONE_PRESSURE_PLATE;
               }
            }

            return var3 == null ? null : var3.getDefaultState();
         }
      }
   }

   private static BlockState defaultOrGhostState(Block var0, int var1) {
      BlockState var2 = var0.getDefaultState();
      if (var0 instanceof PistonBlock && var1 >= 0 && var1 < 6 && var2.contains(Properties.FACING)) {
         var2 = (BlockState)var2.with(Properties.FACING, Direction.byIndex(var1));
      }

      return var2;
   }

   private static BlockState stateFromBlockEvent(int var0, int var1) {
      return switch (var0) {
         case 1000, 1001, 1002 -> (BlockState)Blocks.DISPENSER.getDefaultState();
         case 1010, 1011 -> (BlockState)Blocks.JUKEBOX.getDefaultState();
         case 1029, 1030, 1031 -> (BlockState)Blocks.ANVIL.getDefaultState();
         case 1033, 1034 -> (BlockState)Blocks.CHORUS_FLOWER.getDefaultState();
         case 1035 -> (BlockState)Blocks.BREWING_STAND.getDefaultState();
         case 1042 -> (BlockState)Blocks.GRINDSTONE.getDefaultState();
         case 1043 -> (BlockState)Blocks.LECTERN.getDefaultState();
         case 1044 -> (BlockState)Blocks.SMITHING_TABLE.getDefaultState();
         case 1045, 1504 -> (BlockState)Blocks.POINTED_DRIPSTONE.getDefaultState();
         case 1046, 1047 -> (BlockState)Blocks.CAULDRON.getDefaultState();
         case 1049, 1050, 2010 -> (BlockState)Blocks.CRAFTER.getDefaultState();
         case 1500 -> (BlockState)Blocks.COMPOSTER.getDefaultState();
         case 1502 -> (BlockState)Blocks.REDSTONE_TORCH.getDefaultState();
         case 1503 -> (BlockState)Blocks.END_PORTAL_FRAME.getDefaultState();
         case 2000 -> var1 >= 0 && var1 < 6
            ? (BlockState)Blocks.DISPENSER.getDefaultState().with(Properties.FACING, Direction.byIndex(var1))
            : (BlockState)Blocks.DISPENSER.getDefaultState();
         case 2001 -> {
            BlockState var2 = Block.getStateFromRawId(var1);
            yield var2 != null && !var2.isAir() ? var2 : null;
         }
         case 2004 -> (BlockState)Blocks.SPAWNER.getDefaultState();
         case 3006 -> (BlockState)Blocks.SCULK.getDefaultState();
         case 3007 -> (BlockState)Blocks.SCULK_SHRIEKER.getDefaultState();
         case 3011, 3012, 3013, 3014, 3019, 3020 -> (BlockState)Blocks.TRIAL_SPAWNER.getDefaultState();
         case 3015, 3016, 3017 -> (BlockState)Blocks.VAULT.getDefaultState();
         case 3018 -> (BlockState)Blocks.COBWEB.getDefaultState();
         default -> null;
      };
   }

   private static String describeSignal(HiddenEspSource var0, String var1) {
      String[] var2 = var1.split("\\.");
      if (var2.length < 2) {
         return "Activity";
      } else if (var2[0].equals("block")) {
         if (var0 == HiddenEspSource.MOB_SOUND) {
            return "Mob or player";
         } else {
            String var5 = var2[var2.length - 1];
            if (var5.equals("break") || var5.equals("hit")) {
               return "Mining";
            } else {
               return var5.equals("place") ? "Building" : formatSoundName(var2[1]);
            }
         }
      } else if (var2[0].equals("item")) {
         return "Player";
      } else {
         String var3 = var2[1];

         return switch (var3) {
            case "player", "item", "experience_orb" -> "Player";
            case "generic" -> "Mob or player";
            default -> (String)formatSoundName(var2[1]);
         };
      }
   }

   private static String formatSoundName(String var0) {
      StringBuilder var1 = new StringBuilder();

      for (String var5 : var0.split("_")) {
         if (!var5.isEmpty()) {
            if (var1.length() > 0) {
               var1.append(' ');
            }

            var1.append(Character.toUpperCase(var5.charAt(0))).append(var5.substring(1));
         }
      }

      return var1.length() == 0 ? "Activity" : var1.toString();
   }

   private static String labelForEntry(HiddenActivityEntry var0) {
      if (var0.hint != null) {
         return var0.hint;
      } else {
         return var0.ghostState != null ? var0.ghostState.getBlock().getName().getString() : "Activity";
      }
   }

   private static String formatClusterTitle(Map<String, Integer> var0) {
      ArrayList<Entry<String, Integer>> var1 = new ArrayList<>(var0.entrySet());
      var1.sort(HiddenEspModule::compareLabelCounts);
      StringBuilder var2 = new StringBuilder();

      for (int var3 = 0; var3 < Math.min(2, var1.size()); var3++) {
         if (var3 > 0) {
            var2.append(", ");
         }

         var2.append((String)((Entry)var1.get(var3)).getKey());
         if ((Integer)((Entry)var1.get(var3)).getValue() > 1) {
            var2.append(" x").append(((Entry)var1.get(var3)).getValue());
         }
      }

      if (var1.size() > 2) {
         var2.append(" +").append(var1.size() - 2).append(" more");
      }

      return var2.append(" detected").toString();
   }

   protected void onEnable() {
      this.clearAllDetections();
   }

   protected void onDisable() {
      this.clearAllDetections();
      exposedFindPositions = List.of();
   }

   private void clearAllDetections() {
      for (Long2ObjectOpenHashMap<HiddenActivityEntry> var2 : this.detectionsBySource.values()) {
         var2.clear();
      }

      this.totalDetections = 0;
      this.signalQueue.clear();
      this.queuedSignalCount.set(0);
      this.pendingBlockUpdates.clear();
      this.activeBlockFinds.clear();
      this.activeEntityFinds.clear();
      this.seenEntityIds.clear();
      this.checkedEntityIds.clear();
      this.alertedEntityIds.clear();
      this.tracerTargets.clear();
      this.clusterLabels = List.of();
   }

   @EventHandler
   public void onPacketReceive(PacketReceiveEvent var1) {
      Packet var2 = var1.packet;

      try {
         if (var2 instanceof PlaySoundS2CPacket var3) {
            String var10 = ((SoundEvent)var3.getSound().value()).id().getPath();
            HiddenEspSource var8 = classifySoundSource(var10);
            if (var8 != null) {
               this.enqueueSignal(
                  new RawActivitySignal(
                     var8, BlockPos.ofFloored(var3.getX(), var3.getY(), var3.getZ()), var8 == HiddenEspSource.BLOCK_SOUND ? stateFromSoundId(var10) : null, describeSignal(var8, var10)
                  )
               );
            }
         } else if (var2 instanceof BlockEventS2CPacket var4) {
            this.enqueueSignal(new RawActivitySignal(HiddenEspSource.BLOCK_EVENT, var4.getPos(), defaultOrGhostState(var4.getBlock(), var4.getData()), null));
         } else if (var2 instanceof WorldEventS2CPacket var5) {
            int var7 = var5.getEventId();
            if (var5.isGlobal() || var7 == 2018 || var7 == 2019 || var7 == 2020 || var7 == 1053) {
               return;
            }

            this.enqueueSignal(new RawActivitySignal(HiddenEspSource.WORLD_EVENT, var5.getPos(), stateFromBlockEvent(var7, var5.getData()), var7 == 2001 ? "Mining" : null));
         } else if (var2 instanceof BlockBreakingProgressS2CPacket var6 && var6.getProgress() >= 0 && var6.getProgress() <= 9) {
            this.enqueueSignal(new RawActivitySignal(HiddenEspSource.MINING, var6.getPos(), null, "Mining"));
         }
      } catch (Throwable var9) {
      }
   }

   private static HiddenEspSource classifySoundSource(String var0) {
      if (var0.startsWith("block.")) {
         String var1 = var0.substring(var0.lastIndexOf(46) + 1);
         return !var1.equals("step") && !var1.equals("fall") ? HiddenEspSource.BLOCK_SOUND : HiddenEspSource.MOB_SOUND;
      } else {
         return !var0.startsWith("entity.") && !var0.startsWith("item.") ? null : HiddenEspSource.MOB_SOUND;
      }
   }

   private void enqueueSignal(RawActivitySignal var1) {
      if (var1.pos().getY() <= 40 && this.queuedSignalCount.get() < 50000) {
         this.queuedSignalCount.incrementAndGet();
         this.signalQueue.add(var1);
      }
   }

   @EventHandler
   public void onPacketSend(PacketSendEvent var1) {
      long var2 = System.currentTimeMillis();
      if (var1.packet instanceof PlayerInteractBlockC2SPacket var4) {
         this.recentClicks.add(new RecentClick(var4.getBlockHitResult().getBlockPos().asLong(), var2));
      } else if (var1.packet instanceof PlayerActionC2SPacket var5) {
         switch (((int[])PlayerActionSwitchMap.ACTION_ORDINAL_MAP)[var5.getAction().ordinal()]) {
            case 1:
            case 2:
            case 3:
               this.recentClicks.add(new RecentClick(var5.getPos().asLong(), var2));
         }
      }
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent var1) {
      MinecraftClient var2 = MinecraftClient.getInstance();
      if (var2.isOnThread() && var1.oldState != null && var1.newState != null) {
         if (var1.pos.getY() < 0 && var1.oldState != var1.newState) {
            if (isInterestingBlock(var1.oldState) && isInterestingBlock(var1.newState)) {
               if (this.pendingBlockUpdates.size() < 50000) {
                  long var3 = var1.pos.asLong();
                  if (!this.pendingBlockUpdates.containsKey(var3)) {
                     this.pendingBlockUpdates.put(var3, this.tickCounter);
                  }
               }
            }
         }
      }
   }

   private static boolean isNaturalHostBlock(BlockState var0) {
      return NATURAL_HOST_BLOCKS.contains(var0.getBlock());
   }

   private static boolean isInterestingBlock(BlockState var0) {
      if (!var0.isAir() && !isNaturalHostBlock(var0)) {
         Block var1 = var0.getBlock();
         return (var1 != Blocks.WATER && var1 != Blocks.LAVA && var1 != Blocks.BUBBLE_COLUMN && var1 != Blocks.FIRE && var1 != Blocks.SOUL_FIRE);
      } else {
         return false;
      }
   }

   @EventHandler
   public void onTick(TickEvent var1) {
      MinecraftClient var2 = MinecraftClient.getInstance();
      if (var2.world != null && var2.player != null) {
         if (var2.world != this.lastWorld) {
            this.clearAllDetections();
            this.lastWorld = var2.world;
         }

         this.tickCounter++;
         long var3 = System.currentTimeMillis();

         while (!this.recentClicks.isEmpty() && var3 - ((RecentClick)this.recentClicks.peekFirst()).ms() > 3000L) {
            this.recentClicks.pollFirst();
         }

         int var6 = 20000;

         RawActivitySignal var5;
         while (var6-- > 0 && (var5 = (RawActivitySignal)this.signalQueue.poll()) != null) {
            this.queuedSignalCount.decrementAndGet();
            this.processSignal(var2, var5, var3);
         }

         if (!this.pendingBlockUpdates.isEmpty()) {
            this.drainPendingBlockUpdates(var2, var3, -4410174439264466458L);
         }

         if (this.tickCounter % 5 == 0) {
            this.rebuildActiveBlockFinds(var2);
            this.rebuildActiveEntityFinds(var2, var3);
         }

         if (this.tickCounter % 10 == 0) {
            this.rebuildClustersAndLabels();
         }
      }
   }

   private void processSignal(MinecraftClient var1, RawActivitySignal var2, long var3) {
      BlockPos var5 = var2.pos();
      if (var5.getY() <= 40) {
         if (!(var1.player.getEntityPos().squaredDistanceTo(var5.getX() + 0.5, var5.getY() + 0.5, var5.getZ() + 0.5) < 4.0)) {
            if (!this.wasRecentlyClicked(var5, var3, 2)) {
               Long2ObjectOpenHashMap var6 = (Long2ObjectOpenHashMap)this.detectionsBySource.get(var2.sig());
               long var7 = var5.asLong();
               HiddenActivityEntry var9 = (HiddenActivityEntry)var6.get(var7);
               if (var9 != null) {
                  var9.lastSeenMs = var3;
                  if (var2.hint() != null) {
                     var9.hint = var2.hint();
                  }

                  if (var2.ghost() != null
                     && (var9.ghostState == null || var2.sig() == HiddenEspSource.BLOCK_EVENT || var2.sig() == HiddenEspSource.BLOCK_UPDATE)) {
                     var9.ghostState = var2.ghost();
                  }
               } else {
                  if (this.totalDetections >= 30000) {
                     this.evictOldestDetections();
                  }

                  HiddenActivityEntry var10 = new HiddenActivityEntry(var2.sig(), var5.toImmutable(), var3);
                  var10.ghostState = var2.ghost();
                  var10.hint = var2.hint();
                  var6.put(var7, var10);
                  this.totalDetections++;
                  if (this.showVisibleSetting.get() || isChunkLoaded(var1, var5) && isWithinPlayerRange(var1, var5)) {
                     this.notifyNewFind(var1, var3);
                  }
               }
            }
         }
      }
   }

   private boolean wasRecentlyClicked(BlockPos var1, long var2, int var4) {
      for (RecentClick var6 : this.recentClicks) {
         if (var2 - var6.ms() <= 3000L) {
            BlockPos var7 = BlockPos.fromLong(var6.pos());
            if (Math.abs(var7.getX() - var1.getX()) <= var4 && Math.abs(var7.getY() - var1.getY()) <= var4 && Math.abs(var7.getZ() - var1.getZ()) <= var4) {
               return true;
            }
         }
      }

      return false;
   }

   private void drainPendingBlockUpdates(MinecraftClient var1, long var2, long var4) {
      ObjectIterator var6 = this.pendingBlockUpdates.long2IntEntrySet().fastIterator();
      ArrayList<RawActivitySignal> var7 = new ArrayList<>();

      while (var6.hasNext()) {
         it.unimi.dsi.fastutil.longs.Long2IntMap.Entry var8 = (it.unimi.dsi.fastutil.longs.Long2IntMap.Entry)var6.next();
         if (this.tickCounter - var8.getIntValue() >= 10) {
            long var9 = var8.getLongKey();
            var6.remove();
            BlockPos var11 = BlockPos.fromLong(var9);
            if (isChunkLoaded(var1, var11)) {
               BlockState var12 = var1.world.getBlockState(var11);
               if (isInterestingBlock(var12) && !isExposedToAir(var1, var11)) {
                  var7.add(new RawActivitySignal(HiddenEspSource.BLOCK_UPDATE, var11, var12, null));
               }
            }
         }
      }

      for (RawActivitySignal var14 : var7) {
         this.processSignal(var1, var14, var2);
      }
   }

   private void evictOldestDetections() {
      ArrayList<HiddenActivityEntry> var1 = new ArrayList<>(this.totalDetections);

      for (Long2ObjectOpenHashMap<HiddenActivityEntry> var3 : this.detectionsBySource.values()) {
         var1.addAll(var3.values());
      }

      var1.sort(HiddenEspModule::compareEntriesByTime);
      int var5 = Math.max(1, var1.size() / 10);

      for (int var6 = 0; var6 < var5; var6++) {
         HiddenActivityEntry var4 = (HiddenActivityEntry)var1.get(var6);
         ((Long2ObjectOpenHashMap)this.detectionsBySource.get(var4.trigger)).remove(var4.pos.asLong());
      }

      this.totalDetections -= var5;
   }

   private static boolean isChunkLoaded(MinecraftClient var0, BlockPos var1) {
      return var0.world.getChunkManager().isChunkLoaded(var1.getX() >> 4, var1.getZ() >> 4);
   }

   private static boolean isWithinPlayerRange(MinecraftClient var0, BlockPos var1) {
      BlockState var2 = var0.world.getBlockState(var1);
      if (isNaturalHostBlock(var2)) {
         return true;
      } else if (isSolidOrFluid(var2)) {
         return false;
      } else {
         return (!isExposedToAir(var0, var1));
      }
   }

   private static boolean isSolidOrFluid(BlockState var0) {
      return !(!var0.isAir() && var0.getFluidState().isEmpty());
   }

   private static boolean isExposedToAir(MinecraftClient var0, BlockPos var1) {
      Mutable var2 = new Mutable();

      for (Direction var6 : Direction.values()) {
         var2.set(var1, var6);
         if (isSolidOrFluid(var0.world.getBlockState(var2))) {
            return true;
         }
      }

      return false;
   }

   private void rebuildActiveBlockFinds(MinecraftClient var1) {
      this.activeBlockFinds.clear();
      boolean var2 = this.showVisibleSetting.get();

      for (HiddenEspSource var6 : HiddenEspSource.values()) {
         if (var6 != HiddenEspSource.ENTITY) {
            ObjectIterator var7 = ((Long2ObjectOpenHashMap)this.detectionsBySource.get(var6)).values().iterator();

            while (var7.hasNext()) {
               HiddenActivityEntry var8 = (HiddenActivityEntry)var7.next();
               boolean var9 = isChunkLoaded(var1, var8.pos);
               if (var9 && var6 == HiddenEspSource.BLOCK_UPDATE) {
                  BlockState var10 = var1.world.getBlockState(var8.pos);
                  if (!var10.isAir() && !isNaturalHostBlock(var10)) {
                     var8.ghostState = var10;
                  }
               }

               if (!var2 && (!var9 || !isWithinPlayerRange(var1, var8.pos))) {
                  if (!var9 || !var8.visible || ++var8.missedChecks >= 4) {
                     var8.visible = false;
                  }
               } else {
                  var8.visible = true;
                  var8.missedChecks = 0;
               }

               if (var8.visible) {
                  this.activeBlockFinds.add(var8);
               }
            }
         }
      }

      ArrayList<BlockPos> var11 = new ArrayList<>(this.activeBlockFinds.size());

      for (HiddenActivityEntry var13 : this.activeBlockFinds) {
         var11.add(var13.pos);
      }

      exposedFindPositions = var11;
   }

   private void rebuildActiveEntityFinds(MinecraftClient var1, long var2) {
      this.activeEntityFinds.clear();
      ClientPlayerEntity var4 = var1.player;
      if (this.checkedEntityIds.size() > 20000) {
         this.checkedEntityIds.clear();
         this.alertedEntityIds.clear();
      }

      for (Entity var6 : var1.world.getEntities()) {
         if (var6 != var4 && var6 != var4.getVehicle() && !var6.isRemoved()) {
            if (var6 instanceof ItemEntity || var6 instanceof ExperienceOrbEntity) {
               if (this.checkedEntityIds.add(var6.getId()) && this.wasRecentlyClicked(var6.getBlockPos(), var2, 3)) {
                  this.alertedEntityIds.add(var6.getId());
               }

               if (this.alertedEntityIds.contains(var6.getId())) {
                  continue;
               }
            }

            if (!(var6.getY() >= 0.0)
               && isNaturalHostBlock(var1.world.getBlockState(var6.getBlockPos()))
               && isNaturalHostBlock(var1.world.getBlockState(BlockPos.ofFloored(var6.getBoundingBox().getCenter())))) {
               this.activeEntityFinds.add(var6);
               if (this.seenEntityIds.add(var6.getId())) {
                  this.notifyNewFind(var1, var2);
               }
            }
         }
      }
   }

   private void rebuildClustersAndLabels() {
      this.tracerTargets.clear();
      ArrayList var1 = new ArrayList(this.activeBlockFinds.size());

      for (HiddenActivityEntry var3 : this.activeBlockFinds) {
         var1.add(Vec3d.ofCenter(var3.pos));
      }

      int[] var18 = clusterPositions(var1);
      LinkedHashMap<Integer, List<HiddenActivityEntry>> var19 = new LinkedHashMap<>();

      for (int var4 = 0; var4 < var18.length; var4++) {
         var19.computeIfAbsent(var18[var4], HiddenEspModule::newEntryList).add(this.activeBlockFinds.get(var4));
      }

      ArrayList<EspSpot> var20 = new ArrayList<>(var19.size());

      for (List<HiddenActivityEntry> var6 : var19.values()) {
         double var7 = 0.0;
         double var9 = 0.0;
         double var11 = 0.0;
         double var13 = -Double.MAX_VALUE;
         HashMap<String, Integer> var15 = new HashMap<>();

         for (HiddenActivityEntry var17 : var6) {
            var7 += var17.pos.getX() + 0.5;
            var9 += var17.pos.getY() + 0.5;
            var11 += var17.pos.getZ() + 0.5;
            var13 = Math.max(var13, var17.pos.getY() + 1.0);
            var15.merge(labelForEntry(var17), 1, Integer::sum);
         }

         Vec3d var23 = new Vec3d(var7 / var6.size(), var9 / var6.size(), var11 / var6.size());
         if (this.tracersSetting.get()) {
            this.tracerTargets.add(var23);
         }

         if (this.labelsSetting.get()) {
            var20.add(new EspSpot(new Vec3d(var23.x, var13 + 0.6, var23.z), formatClusterTitle(var15)));
         }
      }

      if (this.tracersSetting.get()) {
         for (Entity var22 : this.activeEntityFinds) {
            this.tracerTargets.add(var22.getBoundingBox().getCenter());
         }
      }

      this.clusterLabels = var20;
   }

   private static int[] clusterPositions(List<Vec3d> var0) {
      int var1 = var0.size();
      int[] var2 = new int[var1];
      int var3 = 0;

      while (var3 < var1) {
         var2[var3] = var3++;
      }

      HashMap<Long, List<Integer>> var14 = new HashMap<>();

      for (int var4 = 0; var4 < var1; var4++) {
         var14.computeIfAbsent(packSpatialCell(var0.get(var4), 0, 0, 0), HiddenEspModule::newIntList).add(var4);
      }

      double var15 = 64.0;

      for (int var6 = 0; var6 < var1; var6++) {
         Vec3d var7 = var0.get(var6);

         for (int var8 = -1; var8 <= 1; var8++) {
            for (int var9 = -1; var9 <= 1; var9++) {
               for (int var10 = -1; var10 <= 1; var10++) {
                  List<Integer> var11 = var14.get(packSpatialCell(var7, var8, var9, var10));
                  if (var11 != null) {
                     for (int var13 : var11) {
                        if (var13 > var6 && var7.squaredDistanceTo((Vec3d)var0.get(var13)) <= var15) {
                           unionNodes(var2, var6, var13);
                        }
                     }
                  }
               }
            }
         }
      }

      int[] var16 = new int[var1];

      for (int var17 = 0; var17 < var1; var17++) {
         var16[var17] = findRoot(var2, var17);
      }

      return var16;
   }

   private static long packSpatialCell(Vec3d var0, int var1, int var2, int var3) {
      long var4 = (long)Math.floor(var0.x / 8.0) + var1;
      long var6 = (long)Math.floor(var0.y / 8.0) + var2;
      long var8 = (long)Math.floor(var0.z / 8.0) + var3;
      return (var4 & 2097151L) << 42 | (var6 & 2097151L) << 21 | var8 & 2097151L;
   }

   private static int findRoot(int[] var0, int var1) {
      while (var0[var1] != var1) {
         var0[var1] = var0[var0[var1]];
         var1 = var0[var1];
      }

      return var1;
   }

   private static void unionNodes(int[] var0, int var1, int var2) {
      int var3 = findRoot(var0, var1);
      int var4 = findRoot(var0, var2);
      if (var3 != var4) {
         var0[var3] = var4;
      }
   }

   private void notifyNewFind(MinecraftClient var1, long var2) {
      if (this.soundSetting.get() && var2 - this.lastRescanMs >= 2000L) {
         this.lastRescanMs = var2;
         var1.getSoundManager().play(PositionedSoundInstance.ui((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 2.0F, 1.0F));
      }
   }

   public boolean isHudOverlayEnabled() {
      MinecraftClient var1 = MinecraftClient.getInstance();
      return !(!this.isEnabled()
            || !this.labelsSetting.get()
            || var1.world == null
            || var1.player == null
            || this.clusterLabels.isEmpty() && this.activeEntityFinds.isEmpty());
   }

   public void renderHudOverlay(ImDrawList var1, float var2, float var3) {
      MinecraftClient var4 = MinecraftClient.getInstance();
      if (!var4.options.hudHidden && var4.player != null) {
         Vec3d var5 = var4.gameRenderer.getCamera().getCameraPos();
         List<WorldTextLabel> var6 = new ArrayList<>();

         for (EspSpot var8 : this.clusterLabels) {
            var6.add(new WorldTextLabel(var8.at(), var8.title(), Math.sqrt(var5.squaredDistanceTo(var8.at()))));
         }

         for (Entity var17 : this.activeEntityFinds) {
            if (!var17.isRemoved()) {
               Vec3d var9 = new Vec3d(var17.getX(), var17.getBoundingBox().maxY + 0.5, var17.getZ());
               String var12 = var17.getName().getString();
               var6.add(new WorldTextLabel(var9, var12 + " detected", Math.sqrt(var5.squaredDistanceTo(var9))));
            }
         }

         var6.sort(Comparator.comparingDouble(WorldTextLabel::dist));
         if (var6.size() > 40) {
            var6 = var6.subList(0, 40);
         }

         for (int var16 = var6.size() - 1; var16 >= 0; var16--) {
            WorldTextLabel var18 = (WorldTextLabel)var6.get(var16);
            float[] var19 = WorldLabel.project(var4, var18.at(), var2, var3);
            if (var19 != null) {
               float var10001 = var19[0];
               float var10002 = var19[1];
               long var13 = Math.round(var18.dist());
               WorldLabel.drawText(var1, var10001, var10002, var18.title(), var13 + "m", 1.0F);
            }
         }
      }
   }

   @EventHandler
   public void onRender3D(Render3DEvent var1) {
      MinecraftClient var2 = MinecraftClient.getInstance();
      if (var2.world != null && var2.gameRenderer != null && var2.gameRenderer.getCamera().isReady()) {
         int var3 = this.colorSetting.argb();
         int var4 = var3 & 16777215 | 754974720;
         this.alertedClusterKeys.clear();

         for (HiddenActivityEntry var6 : this.activeBlockFinds) {
            if (this.alertedClusterKeys.add(var6.pos.asLong())) {
               Box var7 = new Box(
                  var6.pos.getX() + 0.004,
                  var6.pos.getY() + 0.004,
                  var6.pos.getZ() + 0.004,
                  var6.pos.getX() + 0.996,
                  var6.pos.getY() + 0.996,
                  var6.pos.getZ() + 0.996
               );
               if (var1.frustum == null || var1.frustum.isVisible(var7)) {
                  int var8 = this.drawBlockModels && hasRenderableBlockState(var6.ghostState) ? 1 : 0;
                  GizmoDrawing.box(var7, var8 != 0 ? DrawStyle.stroked(var3, 2.0F) : DrawStyle.filledAndStroked(var3, 2.0F, var4)).ignoreOcclusion();
               }
            }
         }

         for (Entity var11 : this.activeEntityFinds) {
            if (!var11.isRemoved()) {
               GizmoDrawing.box(var11.getBoundingBox(), DrawStyle.filledAndStroked(var3, 2.0F, var4)).ignoreOcclusion();
            }
         }

         if (!this.tracerTargets.isEmpty()) {
            Camera var10 = var2.gameRenderer.getCamera();
            Vec3d var12 = var10.getCameraPos().add(Vec3d.fromPolar(var10.getPitch(), var10.getYaw()));

            for (Vec3d var14 : this.tracerTargets) {
               GizmoDrawing.line(var12, var14, var3, 1.5F).ignoreOcclusion();
            }
         }
      }
   }

   private static List<Integer> newIntList(Long var0) {
      return new ArrayList<>();
   }

   private static List<HiddenActivityEntry> newEntryList(Integer var0) {
      return new ArrayList<>();
   }

   private static int compareEntriesByTime(HiddenActivityEntry var0, HiddenActivityEntry var1) {
      return Long.compare(var0.lastSeenMs, var1.lastSeenMs);
   }

   private static int compareLabelCounts(Entry<String, Integer> var0, Entry<String, Integer> var1) {
      return !var0.getValue().equals(var1.getValue())
         ? Integer.compare(var1.getValue(), var0.getValue())
         : var0.getKey().compareTo(var1.getKey());
   }

   private static void renderFadedModel(BlockStateModel var0, net.minecraft.client.util.math.MatrixStack.Entry var1, VertexConsumer var2) {
      BlockModelRenderer.render(var1, new FadedVertexConsumer(var2, 0.6F), var0, 1.0F, 1.0F, 1.0F, 15728880, OverlayTexture.DEFAULT_UV);
   }

   static {
      Object[] var0 = new Object[]{
         "piston",
         Blocks.PISTON,
         "note_block",
         Blocks.NOTE_BLOCK,
         "composter",
         Blocks.COMPOSTER,
         "wooden_trapdoor",
         Blocks.OAK_TRAPDOOR,
         "iron_trapdoor",
         Blocks.IRON_TRAPDOOR,
         "copper_trapdoor",
         Blocks.COPPER_TRAPDOOR,
         "bamboo_wood_trapdoor",
         Blocks.BAMBOO_TRAPDOOR,
         "cherry_wood_trapdoor",
         Blocks.CHERRY_TRAPDOOR,
         "nether_wood_trapdoor",
         Blocks.CRIMSON_TRAPDOOR,
         "wooden_door",
         Blocks.OAK_DOOR,
         "iron_door",
         Blocks.IRON_DOOR,
         "copper_door",
         Blocks.COPPER_DOOR,
         "bamboo_wood_door",
         Blocks.BAMBOO_DOOR,
         "cherry_wood_door",
         Blocks.CHERRY_DOOR,
         "nether_wood_door",
         Blocks.CRIMSON_DOOR,
         "fence_gate",
         Blocks.OAK_FENCE_GATE,
         "bamboo_wood_fence_gate",
         Blocks.BAMBOO_FENCE_GATE,
         "cherry_wood_fence_gate",
         Blocks.CHERRY_FENCE_GATE,
         "nether_wood_fence_gate",
         Blocks.CRIMSON_FENCE_GATE,
         "lever",
         Blocks.LEVER,
         "stone_button",
         Blocks.STONE_BUTTON,
         "wooden_button",
         Blocks.OAK_BUTTON,
         "stone_pressure_plate",
         Blocks.STONE_PRESSURE_PLATE,
         "wooden_pressure_plate",
         Blocks.OAK_PRESSURE_PLATE,
         "metal_pressure_plate",
         Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE,
         "tripwire",
         Blocks.TRIPWIRE_HOOK,
         "comparator",
         Blocks.COMPARATOR,
         "chest",
         Blocks.CHEST,
         "ender_chest",
         Blocks.ENDER_CHEST,
         "barrel",
         Blocks.BARREL,
         "shulker_box",
         Blocks.SHULKER_BOX,
         "crafter",
         Blocks.CRAFTER,
         "dispenser",
         Blocks.DISPENSER,
         "furnace",
         Blocks.FURNACE,
         "blastfurnace",
         Blocks.BLAST_FURNACE,
         "smoker",
         Blocks.SMOKER,
         "campfire",
         Blocks.CAMPFIRE,
         "brewing_stand",
         Blocks.BREWING_STAND,
         "beehive",
         Blocks.BEEHIVE,
         "bell",
         Blocks.BELL,
         "beacon",
         Blocks.BEACON,
         "conduit",
         Blocks.CONDUIT,
         "respawn_anchor",
         Blocks.RESPAWN_ANCHOR,
         "portal",
         Blocks.NETHER_PORTAL,
         "sculk_sensor",
         Blocks.SCULK_SENSOR,
         "sculk_shrieker",
         Blocks.SCULK_SHRIEKER,
         "sculk_catalyst",
         Blocks.SCULK_CATALYST,
         "copper_bulb",
         Blocks.COPPER_BULB,
         "redstone_torch",
         Blocks.REDSTONE_TORCH,
         "anvil",
         Blocks.ANVIL,
         "grindstone",
         Blocks.GRINDSTONE,
         "smithing_table",
         Blocks.SMITHING_TABLE,
         "trial_spawner",
         Blocks.TRIAL_SPAWNER,
         "vault",
         Blocks.VAULT,
         "spawner",
         Blocks.SPAWNER,
         "end_portal_frame",
         Blocks.END_PORTAL_FRAME,
         "lodestone",
         Blocks.LODESTONE,
         "chiseled_bookshelf",
         Blocks.CHISELED_BOOKSHELF,
         "decorated_pot",
         Blocks.DECORATED_POT,
         "hopper",
         Blocks.HOPPER
      };

      for (byte var1 = 0; var1 < var0.length; var1 += 2) {
         SOUND_TO_BLOCK.put((String)var0[var1], (Block)var0[var1 + 1]);
      }
   }
}
