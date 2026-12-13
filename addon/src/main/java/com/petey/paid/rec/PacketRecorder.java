package com.petey.paid.rec;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.petey.core.config.ModuleConfigStore;
import com.petey.core.module.ClientModule;
import com.petey.core.module.ModuleRegistry;
import com.petey.paid.mixin.RecPacketQueueAccessor;
import com.petey.paid.mixin.RecQueuedPacketAccessor;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.DeflaterOutputStream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.NetworkPhase;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.PacketType;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkRenderDistanceCenterS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.state.ConfigurationStates;
import net.minecraft.network.state.NetworkState;
import net.minecraft.network.state.PlayStateFactories;
import net.minecraft.network.state.NetworkState.Unbound;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.DynamicRegistryManager.Entry;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.GameMode;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PacketRecorder {
   private static final Logger LOGGER = LoggerFactory.getLogger("Petey+");
   private static final Set IGNORED_S2C_PACKETS = Set.of(
      "minecraft:light_update", "minecraft:sound", "minecraft:sound_entity", "minecraft:level_particles", "minecraft:player_chat", "minecraft:disguised_chat"
   );
   private static final Set IGNORED_C2S_PACKETS = Set.of("minecraft:chat", "minecraft:chat_command_signed", "minecraft:chat_session_update");
   private static final AtomicLong seqCounter = new AtomicLong();
   private static final AtomicInteger tickCounter = new AtomicInteger();
   private static final AtomicInteger packetsPendingApply = new AtomicInteger();
   private static final ThreadLocal recordBuilder = ThreadLocal.withInitial(BinaryRecordBuilder::new);
   private static volatile RecordingWriter activeWriter;
   private static boolean hooksRegistered;
   private static JsonObject packetTableJson;
   private static boolean[] ignoredS2CPlayIds = new boolean[0];
   private static boolean[] ignoredC2SPlayIds = new boolean[0];
   private static NetworkState s2cPlayCodecState;
   private static volatile long lastAppliedSeq;
   private static boolean endCheckWritten;
   private static boolean keepRecordingEnabled;
   private static int snapshotChunkCount;
   private static int warnLogCount;
   private static int nullWorldTicks;
   private static int restartDelayTicks;
   private static ItemStack[] prevInventoryStacks = new ItemStack[0];
   private static ItemStack prevCursorStack = ItemStack.EMPTY;
   private static int ticksSinceFullInventorySync;
   private static final byte[] EMPTY_BYTES = new byte[0];
   private static final Map<Class<?>, Boolean> foreignModClassCache = new HashMap<>();

   private PacketRecorder() {
   }

   public static void start(String var0) {
      keepRecordingEnabled = true;
      beginSession(var0);
   }

   private static void beginSession(String var0) {
      MinecraftClient var1 = MinecraftClient.getInstance();
      if (!hooksRegistered) {
         hooksRegistered = true;
         ClientTickEvents.END_CLIENT_TICK.register(PacketRecorder::onClientTick);
         Runtime.getRuntime().addShutdownHook(new Thread(PacketRecorder::onJvmShutdown, "petey-rec-shutdown"));
      }

      ClientPlayerEntity var2 = var1.player;
      ClientWorld var3 = var1.world;
      ClientPlayNetworkHandler var4 = var1.getNetworkHandler();
      if (var2 != null && var3 != null && var4 != null) {
         if (activeWriter != null) {
            finishSession("new run", null);
         }

         try {
            if (packetTableJson == null) {
               buildPacketTables();
            }

            JsonObject var5 = new JsonObject();
            var5.addProperty("minecraft_version", SharedConstants.getGameVersion().name());
            var5.addProperty("addon_version", FabricLoader.getInstance().getModContainer("petey-paid").map(PacketRecorder::getModVersion).orElse("?"));
            var5.addProperty("profile_name", var1.getSession().getUsername());
            var5.addProperty("profile_uuid", String.valueOf(var1.getSession().getUuidOrNull()));
            JsonArray var24 = new JsonArray();
            var24.add(var1.getCurrentServerEntry() != null ? var1.getCurrentServerEntry().address : "local");
            var5.add("servers", var24);
            var5.addProperty("why", var0);
            var5.add("config", snapshotSanitizedConfig());
            Path var7 = var1.runDirectory.toPath().resolve("petey-tunnelfly-recordings");
            RecordingWriter var8 = new RecordingWriter(var7, var5, packetTableJson);
            writeRegistriesJson(var8.sessionDir, var4.getRegistryManager());
            s2cPlayCodecState = PlayStateFactories.S2C.bind(RegistryByteBuf.makeFactory(var4.getRegistryManager()));
            tickCounter.set(0);
            packetsPendingApply.set(0);
            warnLogCount = 0;
            snapshotChunkCount = 0;
            nullWorldTicks = 0;
            endCheckWritten = false;
            prevInventoryStacks = new ItemStack[0];
            prevCursorStack = ItemStack.EMPTY;
            ticksSinceFullInventorySync = Integer.MAX_VALUE;
            long var9 = System.nanoTime();
            writeLifecycleEvent(var8, "session_start", var0);
            writePhaseChange(var8, 0, NetworkPhase.PLAY);
            writePhaseChange(var8, 1, NetworkPhase.PLAY);
            writePlayerTickState(var8, var1, var2, var3);
            writeMarker(var8, "snapshot begin");
            encodeAndWriteS2CPacket(var8, new ChunkRenderDistanceCenterS2CPacket(var2.getChunkPos().x, var2.getChunkPos().z));

            for (Entity var12 : var3.getEntities()) {
               if (var12 != var2) {
                  int var13 = var12 instanceof FallingBlockEntity var14 ? Block.getRawIdFromState(var14.getBlockState()) : 0;
                  encodeAndWriteS2CPacket(
                     var8,
                     new EntitySpawnS2CPacket(
                        var12.getId(),
                        var12.getUuid(),
                        var12.getX(),
                        var12.getY(),
                        var12.getZ(),
                        var12.getPitch(),
                        var12.getYaw(),
                        var12.getType(),
                        var13,
                        var12.getVelocity(),
                        var12.getHeadYaw()
                     )
                  );
                  List var28 = var12.getDataTracker().getChangedEntries();
                  if (var28 != null && !var28.isEmpty()) {
                     encodeAndWriteS2CPacket(var8, new EntityTrackerUpdateS2CPacket(var12.getId(), var28));
                  }
               }
            }

            int var25 = var2.getChunkPos().x;
            int var26 = var2.getChunkPos().z;
            int var27 = Math.max((Integer)var1.options.getViewDistance().getValue(), 32) + 2;

            for (int var29 = -var27; var29 <= var27; var29++) {
               for (int var15 = -var27; var15 <= var27; var15++) {
                  writeChunkSnapshot(var8, var3, var25 + var29, var26 + var15);
               }
            }

            int var18 = snapshotChunkCount;
            writeMarker(var8, "snapshot end (" + var18 + " chunks)");
            lastAppliedSeq = writeBlockBoxSnapshot(var8, var3, var2, "check-start", -1L);
            activeWriter = var8;
            int var30 = 0;

            for (Object var16 : ((RecPacketQueueAccessor)var1.getPacketApplyBatcher()).getEntries()) {
               if (var16 instanceof RecQueuedPacketAccessor var17 && var17.getListener() instanceof ClientPlayNetworkHandler) {
                  encodeAndWriteS2CPacket(var8, var17.getPacket());
                  var30++;
               }
            }

            packetsPendingApply.addAndGet(var30);
            writeMarker(var8, "in flight at start: " + var30 + " packets");
            long var10001 = (System.nanoTime() - var9) / 1000000L;
            int var20 = snapshotChunkCount;
            long var21 = var10001;
            var8.addWarning("start took " + var21 + " ms (" + var20 + " chunks)");
            LOGGER.info(
               "[Petey+] TunnelFly recording {} started ({} chunks, {} ms)",
               new Object[]{var8.sessionId, snapshotChunkCount, (System.nanoTime() - var9) / 1000000L}
            );
         } catch (Exception var23) {
            LOGGER.warn("[Petey+] TunnelFly recording could not start", var23);
            keepRecordingEnabled = false;
            RecordingWriter var6 = activeWriter;
            activeWriter = null;
            if (var6 != null) {
               var6.close();
            }
         }
      }
   }

   public static void stop(String var0, Path var1) {
      keepRecordingEnabled = false;
      finishSession(var0, var1);
   }

   public static void onWorldDisconnect() {
      if (activeWriter != null && MinecraftClient.getInstance().isOnThread()) {
         finishSession("left the server", null);
      }
   }

   private static void finishSession(String var0, Path var1) {
      RecordingWriter var2 = activeWriter;
      if (var2 != null) {
         MinecraftClient var3 = MinecraftClient.getInstance();

         try {
            if (!endCheckWritten && var3.player != null && var3.world != null) {
               writeBlockBoxSnapshot(var2, var3.world, var3.player, "check-end", lastAppliedSeq);
            }

            if (warnLogCount > 0) {
               int var7 = warnLogCount;
               var2.addWarning("snapshot: " + var7 + " packets could not be written");
            }

            writeLifecycleEvent(var2, "session_stop", var0);
         } catch (Exception var9) {
            LOGGER.warn("[Petey+] TunnelFly recording end", var9);
         }

         activeWriter = null;
         Path var4 = var1 != null && Files.exists(var1) ? var1 : null;
         if (var1 == null) {
            Path var5 = var3.runDirectory.toPath().resolve("petey-tunnelfly-debug.csv");

            try {
               if (Files.exists(var5) && Files.getLastModifiedTime(var5).toMillis() >= var2.startEpochMs) {
                  var4 = var5;
               }
            } catch (IOException var8) {
            }
         }

         Path finalDebugLog = var4;
         Thread var6 = new Thread(() -> writeDebugLogOrFinalize(var2, finalDebugLog, var0), "petey-rec-close");
         var6.setDaemon(false);
         var6.start();
      }
   }

   public static void recordLeavingSnapshot(String var0) {
      RecordingWriter var1 = activeWriter;
      MinecraftClient var2 = MinecraftClient.getInstance();
      if (var1 != null && !endCheckWritten && var2.player != null && var2.world != null) {
         try {
            writeMarker(var1, "leaving: " + var0);
            writeBlockBoxSnapshot(var1, var2.world, var2.player, "check-end", lastAppliedSeq);
            endCheckWritten = true;
         } catch (Exception var5) {
            LOGGER.warn("[Petey+] TunnelFly recording end check", var5);
         }
      }
   }

   public static boolean isRecording() {
      return (activeWriter != null);
   }

   static String getActiveSessionId() {
      RecordingWriter var0 = activeWriter;
      return var0 == null ? null : var0.sessionId;
   }

   public static void recordClientbound(NetworkPhase var0, ByteBuf var1) {
      RecordingWriter var2 = activeWriter;
      if (var2 != null) {
         if (var0 != NetworkPhase.PLAY || !matchesIgnoredVarIntId(ignoredS2CPlayIds, var1)) {
            writePacketRecord(var2, 0, networkPhaseToId(var0), var1);
            packetsPendingApply.incrementAndGet();
         }
      }
   }

   public static void recordServerbound(NetworkPhase var0, ByteBuf var1) {
      RecordingWriter var2 = activeWriter;
      if (var2 != null) {
         if (var0 != NetworkPhase.PLAY || !matchesIgnoredVarIntId(ignoredC2SPlayIds, var1)) {
            writePacketRecord(var2, 1, networkPhaseToId(var0), var1);
         }
      }
   }

   public static void onPacketBatchApplied() {
      RecordingWriter var0 = activeWriter;
      if (var0 != null && packetsPendingApply.getAndSet(0) != 0) {
         long var1 = seqCounter.incrementAndGet();
         var0.packetsStream
            .enqueue(((BinaryRecordBuilder)recordBuilder.get()).begin(19, var1, System.currentTimeMillis(), System.nanoTime(), tickCounter.get()).toByteArray());
         lastAppliedSeq = var1;
      }
   }

   public static void recordPhaseChange(int var0, NetworkPhase var1) {
      RecordingWriter var2 = activeWriter;
      if (var2 != null) {
         writePhaseChange(var2, var0, var1);
      }
   }

   private static void writePhaseChange(RecordingWriter var0, int var1, NetworkPhase var2) {
      long var3 = seqCounter.incrementAndGet();
      long var5 = System.currentTimeMillis();
      long var7 = System.nanoTime();
      int var9 = tickCounter.get();
      var0.packetsStream.enqueue(new BinaryRecordBuilder().begin(14, var3, var5, var7, var9).putByte(var1).putByte(networkPhaseToId(var2)).toByteArray());
      var0.recordPhaseTransition(var3, var5, var7, var9, var1, phaseIdToName(networkPhaseToId(var2)));
   }

   private static void onClientTick(MinecraftClient var0) {
      RecordingWriter var1 = activeWriter;
      if (var1 == null) {
         if (keepRecordingEnabled && var0.player != null && var0.world != null && var0.getNetworkHandler() != null && ++restartDelayTicks >= 20) {
            restartDelayTicks = 0;
            beginSession("tunnelfly still on: in a world again");
         }
      } else {
         ClientPlayerEntity var2 = var0.player;
         ClientWorld var3 = var0.world;
         if (var2 != null && var3 != null) {
            nullWorldTicks = 0;
            if (System.currentTimeMillis() - var1.startEpochMs > 1200000L) {
               finishSession("part done (20 min)", null);
               restartDelayTicks = 19;
               tickCounter.incrementAndGet();
            } else {
               try {
                  writePlayerTickState(var1, var0, var2, var3);
                  writeInventoryStateOrDiff(var1, var2, var3.getRegistryManager());
               } catch (Exception var5) {
                  if (warnLogCount++ < 3) {
                     LOGGER.warn("[Petey+] TunnelFly recording tick", var5);
                  }
               }

               tickCounter.incrementAndGet();
            }
         } else {
            if (++nullWorldTicks > 600) {
               finishSession("no world for 30 s", null);
            }

            tickCounter.incrementAndGet();
         }
      }
   }

   private static BinaryRecordBuilder beginRecord(int var0) {
      return ((BinaryRecordBuilder)recordBuilder.get())
         .begin(var0, seqCounter.incrementAndGet(), System.currentTimeMillis(), System.nanoTime(), tickCounter.get());
   }

   private static void writePacketRecord(RecordingWriter var0, int var1, int var2, ByteBuf var3) {
      int var4 = var3.readableBytes();
      if (var4 > 0) {
         byte[] var6 = new byte[35 + var4];
         int var7 = 0;
         var7++;
         var6[0] = 1;
         BinaryEncodingUtil.writeLongLE(var6, 1, seqCounter.incrementAndGet());
         var7 += 8;
         BinaryEncodingUtil.writeLongLE(var6, 9, System.currentTimeMillis());
         var7 += 8;
         BinaryEncodingUtil.writeLongLE(var6, 17, System.nanoTime());
         var7 += 8;
         BinaryEncodingUtil.writeIntLE(var6, 25, tickCounter.get());
         var7 += 4;
         var7++;
         var6[29] = (byte)var1;
         var7++;
         var6[30] = (byte)var2;
         BinaryEncodingUtil.writeIntLE(var6, 31, var4);
         var7 += 4;
         var3.getBytes(var3.readerIndex(), var6, 35, var4);
         var0.packetsStream.enqueue(var6);
      }
   }

   private static void encodeAndWriteS2CPacket(RecordingWriter var0, Packet var1) {
      ByteBuf var2 = Unpooled.buffer(1024);

      try {
         s2cPlayCodecState.codec().encode(var2, var1);
         writePacketRecord(var0, 0, 4, var2);
      } catch (Exception var7) {
         if (warnLogCount++ < 3) {
            LOGGER.warn("[Petey+] TunnelFly recording: couldn't write {}", var1.getPacketType(), var7);
         }
      } finally {
         var2.release();
      }
   }

   private static void writeChunkSnapshot(RecordingWriter var0, ClientWorld var1, int var2, int var3) {
      ClientChunkManager var4 = var1.getChunkManager();
      WorldChunk var5 = var4.getChunk(var2, var3, ChunkStatus.FULL, false);
      if (var5 != null) {
         encodeAndWriteS2CPacket(var0, new ChunkDataS2CPacket(var5, var1.getLightingProvider(), new BitSet(), new BitSet()));
         snapshotChunkCount++;
      }
   }

   private static void writeMarker(RecordingWriter var0, String var1) {
      var0.addWarning(var1);
      var0.packetsStream.enqueue(beginRecord(16).putUtf8String(var1).toByteArray());
   }

   private static void writeLifecycleEvent(RecordingWriter var0, String var1, String var2) {
      var0.packetsStream.enqueue(beginRecord(15).putUtf8String(var1).putUtf8String(var2).toByteArray());
   }

   private static void writePlayerTickState(RecordingWriter var0, MinecraftClient var1, ClientPlayerEntity var2, ClientWorld var3) {
      Vec3d var4 = var2.getVelocity();
      GameMode var5 = var1.interactionManager == null ? null : var1.interactionManager.getCurrentGameMode();
      short var6 = 0;
      if (var2.isOnGround()) {
         var6 = 1;
      }

      if (var2.isSneaking()) {
         var6 |= 2;
      }

      if (var2.isSprinting()) {
         var6 |= 4;
      }

      if (var2.isSwimming()) {
         var6 |= 8;
      }

      if (var2.getAbilities().flying) {
         var6 |= 16;
      }

      if (var2.isTouchingWater()) {
         var6 |= 32;
      }

      if (var2.isGliding()) {
         var6 |= 64;
      }

      if (var2.hasVehicle()) {
         var6 |= 128;
      }

      BinaryRecordBuilder var7 = beginRecord(2)
         .putDoubleLE(var2.getX())
         .putDoubleLE(var2.getY())
         .putDoubleLE(var2.getZ())
         .putFloatLE(var2.getYaw())
         .putFloatLE(var2.getPitch())
         .putDoubleLE(var4.x)
         .putDoubleLE(var4.y)
         .putDoubleLE(var4.z)
         .putFloatLE(var2.getHealth())
         .putIntLE(var2.getHungerManager().getFoodLevel())
         .putFloatLE(var2.getHungerManager().getSaturationLevel())
         .putIntLE(var2.experienceLevel)
         .putFloatLE(var2.experienceProgress)
         .putIntLE(var2.totalExperience)
         .putFloatLE(var2.getAbsorptionAmount())
         .putFloatLE((float)var2.fallDistance)
         .putIntLE(var2.getAir())
         .putIntLE(var6)
         .putIntLE(var5 == null ? -1 : var5.getIndex())
         .putUtf8String(var5 == null ? null : var5.getId())
         .putUtf8String(var3.getRegistryKey().getValue().toString())
         .putIntLE(var3.getBottomY())
         .putIntLE(var3.getHeight())
         .putIntLE(var2.getInventory().getSelectedSlot())
         .putIntLE(var2.getId())
         .putIntLE(var2.hasVehicle() && var2.getVehicle() != null ? var2.getVehicle().getId() : -1);
      Collection<StatusEffectInstance> var8 = var2.getStatusEffects();
      var7.putIntLE(var8.size());

      for (StatusEffectInstance var10 : var8) {
         Identifier var11 = Registries.STATUS_EFFECT.getId((StatusEffect)var10.getEffectType().value());
         int var12 = (var10.isAmbient() ? 1 : 0) | (var10.shouldShowParticles() ? 2 : 0) | (var10.shouldShowIcon() ? 4 : 0);
         var7.putUtf8String(var11 == null ? "?" : var11.toString()).putIntLE(var10.getAmplifier()).putIntLE(var10.getDuration()).putIntLE(var12);
      }

      var0.stateStream.enqueue(var7.toByteArray());
   }

   private static void writeInventoryStateOrDiff(RecordingWriter var0, ClientPlayerEntity var1, WrapperLookup var2) {
      PlayerInventory var3 = var1.getInventory();
      int var4 = var3.size();
      if (prevInventoryStacks.length != var4) {
         prevInventoryStacks = new ItemStack[var4];
         ticksSinceFullInventorySync = Integer.MAX_VALUE;
      }

      ItemStack var5 = var1.currentScreenHandler.getCursorStack();
      if (ticksSinceFullInventorySync >= 200) {
         BinaryRecordBuilder var9 = beginRecord(4).putIntLE(var4 + 1);

         for (int var10 = 0; var10 < var4; var10++) {
            ItemStack var11 = var3.getStack(var10);
            prevInventoryStacks[var10] = var11.copy();
            var9.putIntLE(var10).putLengthPrefixedBytes(encodeItemStackNbt(var11, var2));
         }

         prevCursorStack = var5.copy();
         var9.putIntLE(-1).putLengthPrefixedBytes(encodeItemStackNbt(var5, var2));
         var0.stateStream.enqueue(var9.toByteArray());
         ticksSinceFullInventorySync = 0;
      } else {
         ticksSinceFullInventorySync++;

         for (int var6 = 0; var6 < var4; var6++) {
            ItemStack var7 = var3.getStack(var6);
            ItemStack var8 = prevInventoryStacks[var6];
            if (var8 == null || !ItemStack.areEqual(var8, var7)) {
               prevInventoryStacks[var6] = var7.copy();
               var0.stateStream.enqueue(beginRecord(3).putIntLE(var6).putLengthPrefixedBytes(encodeItemStackNbt(var7, var2)).toByteArray());
            }
         }

         if (!ItemStack.areEqual(prevCursorStack, var5)) {
            prevCursorStack = var5.copy();
            var0.stateStream.enqueue(beginRecord(3).putIntLE(-1).putLengthPrefixedBytes(encodeItemStackNbt(var5, var2)).toByteArray());
         }
      }
   }

   private static byte[] encodeItemStackNbt(ItemStack var0, WrapperLookup var1) {
      if (var0 != null && !var0.isEmpty()) {
         try {
            NbtElement var2 = (NbtElement)ItemStack.CODEC.encodeStart(RegistryOps.of(NbtOps.INSTANCE, var1), var0).result().orElse(null);
            if (var2 == null) {
               return null;
            } else {
               ByteArrayOutputStream var3 = new ByteArrayOutputStream(96);
               NbtIo.writeForPacket(var2, new DataOutputStream(var3));
               return var3.toByteArray();
            }
         } catch (RuntimeException | IOException var4) {
            return null;
         }
      } else {
         return EMPTY_BYTES;
      }
   }

   private static long writeBlockBoxSnapshot(RecordingWriter var0, ClientWorld var1, ClientPlayerEntity var2, String var3, long var4) {
      int var6 = var2.getBlockX();
      int var7 = var2.getBlockY();
      int var8 = var2.getBlockZ();
      int var9 = var6 - 24;
      int var10 = var6 + 24;
      int var11 = var8 - 24;
      int var12 = var8 + 24;
      int var13 = var1.getBottomY();
      int var14 = Math.min(var1.getBottomY() + var1.getHeight() - 1, var7 + 8);
      long var15 = seqCounter.incrementAndGet();
      int var17 = (var10 - var9 + 1) * (var14 - var13 + 1) * (var12 - var11 + 1);
      ByteBuffer var18 = ByteBuffer.allocate(48 + var17 * 4).order(ByteOrder.LITTLE_ENDIAN);
      var18.putInt(var9).putInt(var13).putInt(var11).putInt(var10).putInt(var14).putInt(var12).putLong(var15).putLong(var15).putInt(tickCounter.get());
      var18.putInt(var17);
      int var19 = var10 - var9 + 1;
      boolean[] var20 = new boolean[var19 * (var12 - var11 + 1)];

      for (int var21 = var11; var21 <= var12; var21++) {
         for (int var22 = var9; var22 <= var10; var22++) {
            var20[(var21 - var11) * var19 + (var22 - var9)] = (var1.getChunkManager().getChunk(var22 >> 4, var21 >> 4, ChunkStatus.FULL, false)
                  != null);
         }
      }

      Mutable var36 = new Mutable();

      for (int var37 = var13; var37 <= var14; var37++) {
         for (int var23 = var11; var23 <= var12; var23++) {
            for (int var24 = var9; var24 <= var10; var24++) {
               var18.putInt(var20[(var23 - var11) * var19 + (var24 - var9)] ? Block.getRawIdFromState(var1.getBlockState(var36.set(var24, var37, var23))) : -1);
            }
         }
      }

      try (OutputStream var38 = Files.newOutputStream(var0.sessionDir.resolve(var3 + ".bin"))) {
         var38.write("PTCK".getBytes(StandardCharsets.US_ASCII));
         DeflaterOutputStream var39 = new DeflaterOutputStream(var38);
         var39.write(var18.array(), 0, var18.position());
         var39.finish();
      } catch (IOException var35) {
         String var26 = String.valueOf(var35);
         var0.addWarning(var3 + ": " + var26);
      }

      writeMarker(var0, var3 + " at seq " + var15 + " (applied up to " + var15 + ")");
      return var15;
   }

   private static JsonObject snapshotSanitizedConfig() {
      JsonObject var0 = ModuleConfigStore.withoutPrivateValues(ModuleConfigStore.getInstance().snapshot());
      JsonObject var1 = var0.has("modules") && var0.get("modules").isJsonObject() ? var0.getAsJsonObject("modules") : new JsonObject();
      JsonObject var2 = new JsonObject();

      for (ClientModule var4 : ModuleRegistry.all()) {
         if (var1.has(var4.id()) && !foreignModClassCache.computeIfAbsent(var4.getClass(), PacketRecorder::isForeignModClass)) {
            var2.add(var4.id(), var1.get(var4.id()));
         }
      }

      var0.add("modules", var2);
      return var0;
   }

   private static boolean isForeignModClass(Class var0) {
      String var8 = var0.getName().replace('.', '/');
      String var1 = var8 + ".class";

      for (ModContainer var3 : FabricLoader.getInstance().getAllMods()) {
         String var4 = var3.getMetadata().getId();
         if (!var4.equals("petey-addon") && !var4.equals("petey-paid")) {
            try {
               if (var3.findPath(var1).isPresent()) {
                  return true;
               }
            } catch (RuntimeException var9) {
            }
         }
      }

      return false;
   }

   private static void buildPacketTables() {
      JsonObject var0 = new JsonObject();
      addUnboundPacketMappings(var0, PlayStateFactories.S2C.buildUnbound());
      addUnboundPacketMappings(var0, PlayStateFactories.C2S.buildUnbound());
      addUnboundPacketMappings(var0, ConfigurationStates.S2C_FACTORY.buildUnbound());
      addUnboundPacketMappings(var0, ConfigurationStates.C2S_FACTORY.buildUnbound());
      boolean[] var1 = new boolean[256];
      boolean[] var2 = new boolean[256];
      PlayStateFactories.S2C.buildUnbound().forEachPacketType((type, id) -> markIgnoredS2CPacket(var1, type, id));
      PlayStateFactories.C2S.buildUnbound().forEachPacketType((type, id) -> markIgnoredC2SPacket(var2, type, id));
      ignoredS2CPlayIds = var1;
      ignoredC2SPlayIds = var2;
      packetTableJson = var0;
   }

   private static void addUnboundPacketMappings(JsonObject var0, Unbound var1) {
      String var2 = phaseIdToName(networkPhaseToId(var1.phase()));
      String var3 = var1.side() == NetworkSide.SERVERBOUND ? "serverbound" : "clientbound";
      JsonObject var4 = var0.getAsJsonObject(var2);
      if (var4 == null) {
         var4 = new JsonObject();
         var0.add(var2, var4);
      }

      JsonObject var5 = new JsonObject();
      var1.forEachPacketType((type, id) -> addPacketMapping(var5, type, id));
      var4.add(var3, var5);
   }

   private static boolean matchesIgnoredVarIntId(boolean[] var0, ByteBuf var1) {
      int var2 = 0;
      byte var3 = 0;
      int var4 = var1.readerIndex();

      for (int var5 = var1.writerIndex(); var4 < var5 && var3 < 35; var3 += 7) {
         byte var6 = var1.getByte(var4++);
         var2 |= (var6 & 127) << var3;
         if ((var6 & 128) == 0) {
            return (var2 >= 0 && var2 < var0.length && var0[var2]);
         }
      }

      return false;
   }

   private static void writeRegistriesJson(Path var0, DynamicRegistryManager var1) {
      JsonObject var2 = new JsonObject();
      var1.streamAllRegistries().forEach(entry -> serializeRegistryEntry(var2, entry));
      JsonObject var3 = new JsonObject();
      var3.addProperty("minecraft_version", SharedConstants.getGameVersion().name());
      var3.add("registries", var2);

      try {
         Files.writeString(var0.resolve("registries.json"), new GsonBuilder().disableHtmlEscaping().create().toJson(var3));
      } catch (IOException var5) {
      }
   }

   private static JsonArray serializeRegistryEntries(Registry var0) {
      int var1 = -1;

      for (Object var3 : var0) {
         var1 = Math.max(var1, var0.getRawId(var3));
      }

      String[] var8 = new String[var1 + 1];

      for (Object var4 : var0) {
         int var5 = var0.getRawId(var4);
         Identifier var6 = var0.getId(var4);
         if (var5 >= 0 && var5 < var8.length) {
            var8[var5] = var6 == null ? null : var6.toString();
         }
      }

      JsonArray var10 = new JsonArray(var8.length);

      for (String var7 : var8) {
         var10.add(var7);
      }

      return var10;
   }

   static int networkPhaseToId(NetworkPhase var0) {
      if (var0 == null) {
         return 255;
      } else {
         return switch (((int[])NetworkPhaseSwitchMap.NETWORK_PHASE_ORDINAL_MAP)[var0.ordinal()]) {
            case 1 -> 0;
            case 2 -> 1;
            case 3 -> 2;
            case 4 -> 3;
            case 5 -> 4;
            default -> throw new MatchException(null, null);
         };
      }
   }

   static String phaseIdToName(int var0) {
      return switch (var0) {
         case 0 -> "handshaking";
         case 1 -> "status";
         case 2 -> "login";
         case 3 -> "configuration";
         case 4 -> "play";
         default -> "unknown";
      };
   }

   private static void serializeRegistryEntry(JsonObject var0, Entry var1) {
      try {
         var0.add(var1.key().getValue().toString(), serializeRegistryEntries(var1.value()));
      } catch (RuntimeException var3) {
      }
   }

   private static void addPacketMapping(JsonObject var0, PacketType var1, int var2) {
      var0.addProperty(Integer.toString(var2), var1.id().toString());
   }

   private static void markIgnoredC2SPacket(boolean[] var0, PacketType var1, int var2) {
      if (var2 >= 0 && var2 < var0.length && IGNORED_C2S_PACKETS.contains(var1.id().toString())) {
         var0[var2] = true;
      }
   }

   private static void markIgnoredS2CPacket(boolean[] var0, PacketType var1, int var2) {
      if (var2 >= 0 && var2 < var0.length && IGNORED_S2C_PACKETS.contains(var1.id().toString())) {
         var0[var2] = true;
      }
   }

   private static void writeDebugLogOrFinalize(RecordingWriter var0, Path var1, String var2) {
      var0.close();

      try {
         if (var1 != null) {
            Files.copy(var1, var0.sessionDir.resolve("debug.csv"), StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (IOException var5) {
      }

      try {
         Files.writeString(var0.sessionDir.resolve("done"), var2);
      } catch (IOException var4) {
      }

      LOGGER.info("[Petey+] TunnelFly recording {} saved ({} KB)", var0.sessionId, var0.totalFileBytes() / 1024L);
      RecordingUploader.wakeUploader();
   }

   private static String getModVersion(ModContainer var0) {
      return var0.getMetadata().getVersion().getFriendlyString();
   }

   private static void onJvmShutdown() {
      RecordingWriter var0 = activeWriter;
      if (var0 != null) {
         activeWriter = null;
         var0.close();
      }
   }

   static {
      RecordingUploader.start();
   }
}
