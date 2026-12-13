package com.petey.addon.modules;

import com.petey.addon.BlockBudget;
import com.petey.addon.DigWatch;
import com.petey.addon.PeteyAddon;
import com.petey.addon.map.DonutRegions;
import com.petey.addon.map.GoliathPickerScreen;
import com.petey.addon.map.DonutRegions.Spot;
import com.petey.addon.mixin.MultiPlayerGameModeAccessor;
import com.petey.core.chat.ModuleChat;
import com.petey.core.chat.ModuleChat.Body;
import com.petey.core.esp.ChunkScanner;
import com.petey.core.esp.ChunkScanner.Consumer;
import com.petey.core.event.EventBus;
import com.petey.core.event.EventHandler;
import com.petey.core.event.impl.PacketReceiveEvent;
import com.petey.core.event.impl.PacketSendEvent;
import com.petey.core.event.impl.TickEvent;
import com.petey.core.module.ClientModule;
import com.petey.core.module.ModuleRegistry;
import com.petey.core.module.setting.ActionSetting;
import com.petey.core.module.setting.BlockColorListSetting;
import com.petey.core.module.setting.BooleanSetting;
import com.petey.core.module.setting.ModeSetting;
import com.petey.core.module.setting.NumberSetting;
import com.petey.core.module.setting.StringListSetting;
import com.petey.core.module.setting.StringSetting;
import com.petey.paid.dashboard.DashboardController;
import com.petey.paid.rec.PacketRecorder;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.ClickEvent.OpenFile;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TunnelFlyModule extends ClientModule {
   private static final Logger f_1 = LoggerFactory.getLogger("Petey+");
   private static final int[] f_34 = new int[]{0, 10, 20, 30, 40, 60, 80, 100};
   private static final double[] f_35 = new double[]{0.0, 2.3, 5.9, 10.8, 15.3, 22.0, 28.9, 36.0};
   private static final Direction[] f_58 = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
   private static TunnelFlyModule instance;
   static OreSimMinerModule activeOreSimMiner;
   public static BiConsumer onBlockDugCallback;
   public static boolean elyBounceActive;
   public static boolean elyBounceGuiPause;
   public static boolean elyBounceBlockActions;
   public static int lastDigTicks;
   public static float lastDigDelta;
   public static String lastDugBlockId = "minecraft:deepslate";
   private float f_68;
   private Block f_69;
   private final ActionSetting f_70 = (ActionSetting)this.addSetting("open-dashboard", new ActionSetting("Open Dashboard", DashboardController::openInBrowser));
   private final BooleanSetting f_71 = (BooleanSetting)this.addSetting("dashboard-on-site", new BooleanSetting("Dashboard On Site", true));
   private final NumberSetting f_72 = (NumberSetting)this.addSetting("dig-down-to", new NumberSetting("Dig Down To", -50.0F, -60.0F, 0.0F).step(1.0F));
   private final ModeSetting f_73 = (ModeSetting)this.addSetting("pickaxe", new ModeSetting("Dig Pattern", "Shard", new String[]{"Normal", "Shard"}));
   private final NumberSetting f_74 = (NumberSetting)this.addSetting("stop-durability", new NumberSetting("Stop At Durability", 10.0F, 1.0F, 100.0F).step(1.0F));
   private final ModeSetting f_75 = (ModeSetting)this.addSetting(
      "propulsion", new ModeSetting("Propulsion", "Rockets", new String[]{"Rockets", "ElyBounce", "Run"})
   );
   private final NumberSetting f_76 = (NumberSetting)this.addSetting("flight-speed", new NumberSetting("Flight Speed", 18.0F, 8.0F, 40.0F).step(1.0F));
   private final BooleanSetting f_77 = (BooleanSetting)this.addSetting("keep-elytra-reset", new BooleanSetting("Keep Elytra", false));
   private final BooleanSetting f_78 = (BooleanSetting)this.addSetting("wall-brake", new BooleanSetting("Wall Brake", true));
   private final BooleanSetting f_79 = (BooleanSetting)this.addSetting("drone-camera", new BooleanSetting("Drone Camera", true));
   private final NumberSetting f_80 = (NumberSetting)this.addSetting("drone-distance", new NumberSetting("Drone Distance", 8.0F, 3.0F, 30.0F).step(1.0F));
   private final BooleanSetting f_81 = (BooleanSetting)this.addSetting("fast-reopen-off", new BooleanSetting("Fast Reopen", false));
   private final BooleanSetting f_82 = (BooleanSetting)this.addSetting("low-bounce-2", new BooleanSetting("Low Bounce", false));
   private final BooleanSetting f_83 = (BooleanSetting)this.addSetting("hop-steps", new BooleanSetting("Hop Steps", true));
   private final BlockColorListSetting f_84 = (BlockColorListSetting)this.addSetting(
      "base-blocks-amounts", BlockColorListSetting.blockAmounts("Base Blocks", m_8(5670057646361516441L), 10)
   );
   private final BooleanSetting f_85 = (BooleanSetting)this.addSetting("leave-on-players", new BooleanSetting("Leave On Players", true));
   private final ModeSetting f_88 = (ModeSetting)this.addSetting(
      "on-a-base", new ModeSetting("On A Base", "Mark + Discord", new String[]{"Mark + Discord", "Leave"})
   );
   private final StringSetting f_89 = (StringSetting)this.addSetting("discord-webhook", new StringSetting("Discord Webhook", ""));
   private final BaseClusterScanner baseScanner = new BaseClusterScanner(this::m_268);
   private final NumberSetting f_91 = (NumberSetting)this.addSetting(
      "griefed-goliath-rtp-at", new NumberSetting("/rtp Away At % Dug", 0.0F, 0.0F, 50.0F).step(0.5F)
   );
   private final TunnelActivityEstimator activityEstimator = new TunnelActivityEstimator();
   private Spot f_93;
   private final LongOpenHashSet f_94 = new LongOpenHashSet();
   private String f_96;
   private long f_97;
   private final ActionSetting f_98 = (ActionSetting)this.addSetting("forget-flown", new ActionSetting("Forget Flown Tunnels", this::m_206));
   private final LongOpenHashSet f_99 = new LongOpenHashSet();
   private long f_100;
   private int f_101;
   private final LongOpenHashSet f_102 = new LongOpenHashSet();
   private final Set f_103 = new HashSet();
   private final BooleanSetting f_104 = (BooleanSetting)this.addSetting("debug-record", new BooleanSetting("Debug Log", true));
   private final BooleanSetting f_105 = (BooleanSetting)this.addSetting("dig-down-held", new BooleanSetting("Held Dig Down", true));
   private final BooleanSetting f_106 = (BooleanSetting)this.addSetting("careful-dig", new BooleanSetting("Careful Digging", true));
   private final BooleanSetting f_107 = (BooleanSetting)this.addSetting("hourly-block-limit", new BooleanSetting("Hourly Block Limit", true));
   private final NumberSetting f_108 = (NumberSetting)this.addSetting(
      "blocks-per-hour", new NumberSetting("Blocks Per Hour", 450.0F, 50.0F, 600.0F).step(10.0F)
   );
   private boolean f_109;
   private long f_110;
   private int f_111;
   private final NumberSetting f_112 = (NumberSetting)this.addSetting(
      "refused-wait", new NumberSetting("Wait After A Refused Dig (s)", 2.0F, 0.0F, 5.0F).step(0.5F)
   );
   private final NumberSetting f_113 = (NumberSetting)this.addSetting(
      "dig-settle", new NumberSetting("Stand Still Before A Dig (ticks)", 4.0F, 0.0F, 10.0F).step(1.0F)
   );
   private final NumberSetting f_114 = (NumberSetting)this.addSetting(
      "dig-look-still", new NumberSetting("Look Still Before A Dig (s)", 2.0F, 0.0F, 5.0F).step(0.5F)
   );
   private final BooleanSetting f_115 = (BooleanSetting)this.addSetting("human-look", new BooleanSetting("Human Look", true));
   private final NumberSetting f_116 = (NumberSetting)this.addSetting("turn-speed", new NumberSetting("Turn Speed", 30.0F, 8.0F, 90.0F).step(1.0F));
   private final BooleanSetting f_117 = (BooleanSetting)this.addSetting("short-rocket-runs-2", new BooleanSetting("Short Rocket Runs", true));
   private final BooleanSetting f_118 = (BooleanSetting)this.addSetting("rocket-window-3", new BooleanSetting("Rocket All The Way", false));
   private final BooleanSetting f_119 = (BooleanSetting)this.addSetting("buy-supplies", new BooleanSetting("Buy Supplies", true));
   private final StringListSetting f_120 = (StringListSetting)this.addSetting(
      "sell-list", new StringListSetting("Sell List", SupplyAndSellManager.DEFAULT_SELL_LIST).itemPicker()
   );
   private final BooleanSetting f_121 = (BooleanSetting)this.addSetting("mend-with-xp", new BooleanSetting("Mend With XP", true));
   private final SupplyAndSellManager supplyManager = new SupplyAndSellManager();
   private boolean f_123;
   private final InventoryEventSink f_124 = new TunnelFlyInventorySink(this);
   volatile Map<Block, Integer> f_125 = Map.of();
   final Long2ObjectOpenHashMap<Block> f_126 = new Long2ObjectOpenHashMap<>();
   private final Mutable f_127 = new Mutable();
   private boolean f_128;
   private final Consumer f_129 = new TunnelBlockConsumer(this);
   private TunnelFlyState state;
   private boolean f_131;
   private Direction tunnelDirection;
   private Direction f_133;
   private Direction f_134;
   private int f_135;
   private int f_136;
   private int f_137;
   private BlockPos f_138;
   private Direction f_139;
   private float f_140;
   private float f_141;
   private int f_142;
   private int f_143;
   private int f_144;
   private boolean f_145;
   private double f_146;
   private double f_147;
   private double f_148;
   private final LongOpenHashSet f_149 = new LongOpenHashSet();
   private int f_150;
   private TunnelBore f_151;
   private BlockPos f_152;
   private List f_153 = List.of();
   private int f_154;
   private int f_155;
   private int f_156;
   private int f_157;
   private int f_158;
   private int f_159;
   private boolean f_160;
   private boolean f_161;
   private boolean f_162;
   private boolean f_163;
   private boolean f_164;
   private boolean f_165;
   private int f_166;
   private final TunnelRoutePlanner routePlanner = new TunnelRoutePlanner();
   private final TunnelRoutePlanner f_168 = new TunnelRoutePlanner();
   private int f_171;
   private float f_172;
   private float f_173;
   private float f_174;
   private float f_175;
   private float f_176;
   private float f_177;
   private float f_178;
   private double f_179;
   private int f_180;
   private int f_181;
   private int f_182;
   private int f_183;
   private int f_184;
   private float f_185;
   private final TunnelFlyRunRecorder runRecorder = new TunnelFlyRunRecorder();
   private Direction f_192;
   private final LongOpenHashSet f_193 = new LongOpenHashSet();
   private boolean f_194;
   private int f_195;
   private int f_196;
   private int f_197;
   private double f_198 = Double.NaN;
   private double f_199;
   private final int[] f_203 = new int[1089];
   private final int[] f_204 = new int[1089];
   private int f_205 = -1;
   private int f_206;
   private int f_207;
   private double f_208;
   private double f_209;
   private boolean f_210;
   private int f_215 = -1;
   private int f_216;
   private int f_217;
   private double f_218;
   private boolean f_219;
   private boolean f_220;
   private boolean f_221;
   private double f_222;
   private BlockPos f_223;
   private int f_224 = 8;
   private int f_225;
   private String f_226 = "";
   private final LongOpenHashSet f_227 = new LongOpenHashSet();
   private final LongOpenHashSet f_228 = new LongOpenHashSet();
   private long f_229 = Long.MIN_VALUE;
   private int f_230;
   private int f_231 = 99;
   private int f_232;
   private int f_233;
   private int f_234;
   private boolean f_235;
   private boolean f_236;
   private boolean f_237;
   private int f_238;
   private int f_239;
   private int f_240 = -100;
   private int f_241;
   private Direction f_242;
   private static final String[] f_243 = new String[]{"EU Central", "EU West", "NA West", "NA East", "Asia", "Oceania"};
   private static final String[] f_244 = new String[]{"eu central", "eu west", "west", "east", "asia", "oceania"};
   private final BooleanSetting f_249 = (BooleanSetting)this.addSetting("rtp-when-stuck", new BooleanSetting("/rtp When Stuck", true));
   private final ModeSetting f_250 = (ModeSetting)this.addSetting("rtp-region", new ModeSetting("/rtp Region", f_243[0], f_243));
   private final StringListSetting f_251 = (StringListSetting)this.addSetting("rtp-goliaths", new StringListSetting("/rtp Goliaths", new String[0]));
   private final ActionSetting f_252 = (ActionSetting)this.addSetting("pick-rtp-goliaths", new ActionSetting("Pick /rtp Goliaths", this::m_224));
   private String f_253;
   private int f_254;
   private boolean f_255;
   private final NumberSetting f_256 = (NumberSetting)this.addSetting(
      "stuck-seconds", new NumberSetting("Getting Nowhere After (s)", 60.0F, 20.0F, 600.0F).step(10.0F)
   );
   private final NumberSetting f_257 = (NumberSetting)this.addSetting(
      "stuck-chunks", new NumberSetting("New Chunks It Needs In That Time", 5.0F, 1.0F, 50.0F).step(1.0F)
   );
   private final BooleanSetting f_258 = (BooleanSetting)this.addSetting("offhand-totem", new BooleanSetting("Keep A Totem In The Offhand", true));
   private int f_259;
   private int f_260;
   private int f_261;
   private int f_262;
   private int f_263;
   private int f_264;
   private int f_265;
   private int f_266;
   private double f_267;
   private double f_268;
   private String f_269 = "";
   private String f_270;
   private boolean f_271;
   private boolean f_272;
   private boolean f_273;
   private final ArrayDeque f_274 = new ArrayDeque();
   private final LongOpenHashSet f_275 = new LongOpenHashSet();
   private float f_276;
   private float f_277;
   private int f_283;
   private long f_284 = Long.MIN_VALUE;
   private long f_285 = Long.MIN_VALUE;
   private Direction f_286 = Direction.UP;
   private Direction f_287 = Direction.UP;
   private BlockPos f_288;
   private int f_289;
   private int f_290;
   private int f_291;
   private int f_292;
   private int f_293;
   private int f_294;
   private int f_295;
   private double f_296;
   private double f_297;
   private double f_298;
   private int f_299 = -1;
   private int f_302;
   private int f_303;
   private int f_304;
   private int f_305;
   private int f_306;
   private int f_307;
   private int f_308;
   private int f_309;
   private int f_310;
   private int f_311;
   private float f_312;
   private double f_313;
   private double f_314;
   private boolean f_315;
   private boolean f_316;
   private int f_317;
   private int f_318;
   private int f_319 = 12;
   private int f_320;
   private int f_321;
   private int f_322;
   private int f_323;
   private int f_324;
   private boolean f_325;
   private BlockPos f_326;
   private BlockPos f_327;
   private boolean f_330;
   private int f_331;
   private int f_332;
   private int f_333;
   private boolean f_334;
   private int f_335 = 30;
   private String f_336 = "";
   private int f_337;
   private int f_339;
   private int f_340 = -1;
   private final LongOpenHashSet f_341 = new LongOpenHashSet();
   private String f_342;
   private BlockPos f_343;
   private BufferedWriter f_344;
   private int f_345;
   private final Mutable f_346 = new Mutable();
   private static boolean f_347;
   private float f_348;
   private float f_349;
   private boolean f_350;
   private boolean f_351;
   private int f_357;
   private int f_358 = -1;
   private int f_359;
   private int f_360;
   private int f_361;
   private int f_362;
   private int f_363;
   private boolean f_364;
   private String f_365;
   private BlockPos f_366;
   private boolean f_367;
   private final LongOpenHashSet f_368 = new LongOpenHashSet();
   private int f_369;
   private int f_370;
   private int f_371;
   private int f_372;
   private int f_373;
   private boolean f_374;
   private boolean f_375;
   private BlockPos f_376;
   private Direction f_377;
   private boolean f_389;
   private boolean f_390;
   private double f_391;
   private double f_392;
   private static final Set f_394 = Set.of(
      Blocks.DEEPSLATE,
      Blocks.COBBLED_DEEPSLATE,
      Blocks.STONE,
      Blocks.COBBLESTONE,
      Blocks.TUFF,
      Blocks.GRANITE,
      Blocks.DIORITE,
      Blocks.ANDESITE,
      Blocks.NETHERRACK
   );
   private int f_395;
   private int f_396;
   private int f_397;
   private int f_398;
   private int f_399;
   private int f_400 = -1;
   private int f_401;
   private int f_402;
   private int f_403;
   private int f_404;
   private int f_405;
   private int f_406;
   private int f_407;
   private int f_408;
   private double f_409;
   private double f_410;
   private double f_411;
   private double f_412;
   private double f_413;
   private boolean f_414;
   private boolean f_415;
   private boolean f_416;
   private float f_417;
   private float f_418;
   private BlockPos f_419;
   private final LongOpenHashSet f_420 = new LongOpenHashSet();
   private int f_421;
   private int f_422;
   private int f_423;
   private Direction f_424;
   private BlockPos f_425;
   private BlockPos f_426;
   private boolean f_427;
   private Vec3d f_429 = Vec3d.ZERO;
   private int f_435;
   private int f_436;
   private int f_437;
   private Vec3d f_438;
   private boolean f_439;
   private boolean f_440;
   private boolean f_441;
   private int f_442;
   private int f_443;
   private int f_444 = -100;
   private int f_445 = 20;
   private int f_446;
   private final int[] f_447 = new int[4];
   private float f_448;
   private final IntOpenHashSet f_449 = new IntOpenHashSet();
   private boolean f_452;
   private BlockPos f_453;
   private int f_454;
   private int f_455;
   private Direction f_456;
   private int f_457;
   private int f_458;
   private final HumanRotationController humanLookController = new HumanRotationController();
   private float f_460;
   private float f_461;
   private boolean f_462;
   private float f_463;
   private float f_464;
   private boolean f_465;
   private int f_466;
   private int f_467;
   private int f_468;
   private double f_469;
   private double f_470;
   private int f_471;
   private static final int[] f_472 = new int[]{1, 0, -1, 4, 3, 6, 5};
   private static final String[] f_473 = new String[]{"eu central", "eu west", null, "west", "east", "asia", "oceania"};
   private double f_474 = Double.NaN;
   private double f_475;
   private int f_476;
   private int f_477 = Integer.MIN_VALUE;
   private int f_478 = 99;
   private int f_479;
   private int f_480;
   private int f_481;
   private int f_482;
   private int f_483 = -1;
   private volatile boolean f_484;
   private volatile boolean f_487;
   private int f_488;
   private int f_489;
   private int f_490;
   private double f_491;
   private double f_492;
   private ClientWorld f_493;
   private TunnelFlyState f_494;
   private int f_495 = -1;

   static double estimateFlyTicks(double var0) {
      for (int var2 = 1; var2 < ((int[])f_34).length; var2++) {
         if (var0 <= f_35[var2]) {
            return f_34[var2 - 1] + (var0 - f_35[var2 - 1]) / (f_35[var2] - f_35[var2 - 1]) * (f_34[var2] - f_34[var2 - 1]) + 11.0;
         }
      }

      return f_34[((int[])f_34).length - 1] + (var0 - f_35[((double[])f_35).length - 1]) / 0.355 + 11.0;
   }

   static double estimateRunTicks(double var0) {
      return var0 / 0.255;
   }

   public boolean isDashboardOnSiteEnabled() {
      return this.f_71.get();
   }

   private static String m_4(int var0) {
      return var0 == Integer.MAX_VALUE ? "no" : Integer.toString(var0);
   }

   private boolean m_5() {
      return !(!this.f_106.get() || this.f_321 >= this.f_291 && DigWatch.ticksSinceRefused() >= Math.round(this.f_112.get() * 20.0F));
   }

   public TunnelFlyModule() {
      super(
         "peteys-tunnelfly",
         "Petey's TunnelFly Base Finder",
         "Digs down, tunnels straight until it cuts into a shard 3x3 tunnel, then flies that tunnel on an elytra (rockets or Ely Bounce) reading every chunk, and disconnects you when it finds Base Blocks below Y0 or another player. Needs an elytra, a pickaxe and rockets. Made by Petey.",
         PeteyAddon.CATEGORY
      );
      instance = this;
      this.f_84.onChange(this::m_9);
      this.m_9();
      ClientTickEvents.END_CLIENT_TICK.register(this::m_167);
      ClientTickEvents.END_CLIENT_TICK.register(this::m_251);
      ClientTickEvents.END_CLIENT_TICK.register(this::m_6);
   }

   private void m_6(MinecraftClient var1) {
      ClientPlayerEntity var2 = var1.player;
      ClientWorld var3 = var1.world;
      if (var2 != null && var3 != null) {
         long var4 = m_155(var2.getBlockX() >> 4, var2.getBlockZ() >> 4);
         if (var4 != this.f_229 || ++this.f_225 >= 100) {
            this.f_229 = var4;
            this.f_225 = 0;
            String var10000 = String.valueOf(var3.getRegistryKey());
            String var14 = var1.getCurrentServerEntry() != null ? var1.getCurrentServerEntry().address : "local";
            String var15 = var10000;
            String var6 = var15 + "@" + var14;
            if (!var6.equals(this.f_226) || this.f_228.size() > 1500000) {
               if (this.f_96 != null && !var6.equals(this.f_96)) {
                  this.m_205();
               }

               this.f_228.clear();
               this.f_226 = var6;
               if (!var6.equals(this.f_96)) {
                  this.m_204(var6);
               }
            }

            int var7 = var2.getBlockX() >> 4;
            int var8 = var2.getBlockZ() >> 4;
            int var9 = 2;

            for (int var10 = -33; var10 <= 33; var10++) {
               for (int var11 = -33; var11 <= 33; var11++) {
                  if (var3.getChunkManager().getWorldChunk(var7 + var10, var8 + var11) != null) {
                     this.f_228.add(m_155(var7 + var10, var8 + var11));
                     var9 = Math.max(var9, Math.max(Math.abs(var10), Math.abs(var11)));
                  }
               }
            }

            this.f_224 = var9;
            this.routePlanner.unseenChunkRadius = var9;
         }
      }
   }

   public boolean m_7() {
      return false;
   }

   private static Map m_8(long var0) {
      LinkedHashMap var2 = new LinkedHashMap();
      var2.put("minecraft:spawner", 1);
      var2.put("minecraft:chest", 20);
      var2.put("minecraft:trapped_chest", 20);
      var2.put("minecraft:barrel", 20);
      var2.put("minecraft:hopper", 20);
      var2.put("minecraft:ender_chest", 5);
      var2.put("minecraft:shulker_box", 5);

      for (String var4 : List.of(
         "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
      )) {
         var2.put("minecraft:" + var4 + "_shulker_box", 5);
      }

      return var2;
   }

   private void m_9() {
      HashMap var1 = new HashMap(this.f_84.enabledAmounts());
      if (!var1.equals(this.f_125)) {
         this.f_125 = var1;
         if (this.f_128) {
            ChunkScanner.rescan();
         }
      }
   }

   protected void onEnable() {
      {
         this.humanLookController.deactivate();
         this.f_109 = false;
         this.f_462 = false;
         MinecraftClient var1 = MinecraftClient.getInstance();
         ClientPlayerEntity var2 = var1.player;
         if (var2 != null && var1.world != null && var1.interactionManager != null) {
            if (activeOreSimMiner == null && !this.f_75.is("Run") && !var2.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
               this.m_238("Put an elytra on first, or set Propulsion to Run.");
            } else {
               if (activeOreSimMiner == null
                  && this.f_75.is("Rockets")
                  && m_219(var2.getInventory()) < 0
                  && !var2.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
                  if (this.f_119.get()) {
                     this.f_123 = false;
                  } else {
                     this.f_123 = true;
                  }

                  if (this.f_123) {
                     this.m_238("Put firework rockets in your hotbar first (or switch Propulsion to ElyBounce, or turn Buy Supplies on).");
                     return;
                  }
               }

               if (m_218(var2.getInventory()) < 0 && !m_217(var2.getMainHandStack())) {
                  this.m_238("Put a pickaxe in your hotbar first.");
               } else {
                  if (this.f_85.get()) {
                     List var3 = m_210(var1);
                     if (!var3.isEmpty()) {
                        Body var10001 = ModuleChat.body().danger("Not starting: ");
                        String var6 = String.join(", ", var3);
                        ModuleChat.send(this, var10001.text(var6 + " in render distance."));
                        this.requestDisable();
                        return;
                     }
                  }

                  this.f_131 = activeOreSimMiner != null ? activeOreSimMiner.isShardPattern() : this.f_73.is("Shard");
                  this.f_368.clear();
                  this.f_366 = null;
                  this.f_369 = this.f_370 = 0;
                  this.tunnelDirection = var2.getHorizontalFacing();
                  this.f_162 = false;
                  this.f_340 = -1;
                  if (this.f_149.size() > 400000) {
                     this.f_149.clear();
                  }

                  this.f_94.clear();
                  this.f_126.clear();
                  this.m_9();
                  ChunkScanner.register(this.f_129);
                  ChunkScanner.register(this.baseScanner.chunkConsumer);
                  this.f_128 = true;
                  this.m_248();
                  PacketRecorder.start("tunnelfly on");
                  this.runRecorder.startRun(var1.getCurrentServerEntry() != null ? var1.getCurrentServerEntry().address : "local");
                  this.runRecorder.recordEvent("start", var2.getX(), var2.getY(), var2.getZ(), "");
                  this.f_357 = this.f_359 = 0;
                  this.f_364 = false;
                  this.f_259 = this.f_262 = this.f_263 = this.f_265 = this.f_266 = 0;
                  this.f_100 = 0L;
                  this.f_93 = null;
                  this.f_101 = 0;
                  this.f_253 = null;
                  this.f_254 = 0;
                  this.f_271 = false;
                  this.f_197 = this.f_207 = 0;
                  this.f_216 = this.f_217 = 0;
                  this.f_215 = -1;
                  this.f_219 = this.f_220 = false;
                  this.m_36("TunnelFly started");
                  this.f_488 = 0;
                  this.f_487 = false;
                  this.f_474 = Double.NaN;
                  this.f_476 = this.f_480 = this.f_481 = 0;
                  this.f_484 = false;
                  this.f_270 = null;
                  this.m_11(var2);
                  String var10002 = this.tunnelDirection.getId();
                  int var10003 = this.f_72.getInt();
                  String var7 = this.f_75.get();
                  int var8 = var10003;
                  String var9 = var10002;
                  this.m_250("enable", "facing " + var9 + " digDownTo " + var8 + " prop " + var7);
               }
            }
         } else {
            ModuleChat.send(this, ModuleChat.body().text("Join the server first."));
            this.requestDisable();
         }
      }
   }

   private void m_11(ClientPlayerEntity var1) {
      this.f_138 = null;
      this.f_143 = 0;
      this.f_161 = this.f_163 = false;
      this.f_164 = this.f_165 = this.f_160 = false;
      this.f_180 = this.f_181 = this.f_155 = this.f_156 = this.f_157 = this.f_154 = 0;
      this.f_152 = null;
      this.f_151 = null;
      this.f_153 = List.of();
      this.routePlanner.reset();
      this.f_230 = 0;
      this.f_341.clear();
      this.f_150 = 0;
      this.m_200();
      this.m_241(var1);
      this.f_232 = this.f_230 = this.f_238 = 0;
      this.f_302 = this.f_303 = this.f_304 = this.f_308 = this.f_309 = 0;
      this.f_235 = this.f_236 = this.f_237 = false;
      this.f_439 = this.f_440 = this.f_441 = false;
      this.f_442 = this.f_443 = 0;
      this.f_444 = -100;
      this.f_438 = null;
      Arrays.fill(this.f_447, 0);
      this.f_231 = 99;
      this.f_327 = null;
      this.f_326 = null;
      this.f_339 = 0;
      this.f_227.clear();
      this.f_420.clear();
      this.f_395 = this.f_398 = this.f_402 = this.f_401 = this.f_408 = 0;
      this.f_452 = false;
      this.f_400 = -1;
      this.f_193.clear();
      this.f_135 = this.f_136 = 0;
      this.f_134 = null;
      this.f_274.clear();
      int var2 = m_242(var1);
      if (activeOreSimMiner == null && var2 > this.f_72.getInt()) {
         this.state = TunnelFlyState.DESCEND;
      } else {
         this.state = TunnelFlyState.TUNNEL;
         this.f_137 = var2;
         this.f_150 = 14;
      }
   }

   protected void onDisable() {
      if (activeOreSimMiner != null) {
         activeOreSimMiner.onTunnelFlyStopped();
      }

      this.supplyManager.forceSellWhenFull = this.supplyManager.pauseBuying = false;
      this.supplyManager.reset(MinecraftClient.getInstance());
      this.m_39(MinecraftClient.getInstance(), MinecraftClient.getInstance().player);
      this.m_182();
      this.m_200();
      this.m_168();
      this.m_190();
      DroneCameraController.updateState(false, 0.0F, 0.0F);
      if (this.f_340 >= 0) {
         ClientPlayerEntity var1 = MinecraftClient.getInstance().player;
         if (var1 != null) {
            var1.getInventory().setSelectedSlot(this.f_340);
         }

         this.f_340 = -1;
      }

      ElytraWallBrake.enabled = false;
      this.m_205();
      if (this.f_128) {
         ChunkScanner.unregister(this.f_129);
         ChunkScanner.unregister(this.baseScanner.chunkConsumer);
         this.baseScanner.clear();
         this.f_103.clear();
         this.f_102.clear();
      }

      this.f_128 = false;
      this.f_126.clear();
      this.f_341.clear();
      this.f_161 = false;
      this.f_164 = this.f_165 = false;
      this.f_153 = List.of();
      this.state = null;
      this.m_249();
      PacketRecorder.stop("tunnelfly off", this.f_104.get() ? MinecraftClient.getInstance().runDirectory.toPath().resolve("petey-tunnelfly-debug.csv") : null);
      if (this.runRecorder.isActive()) {
         ClientPlayerEntity var3 = MinecraftClient.getInstance().player;
         if (var3 != null) {
            this.runRecorder.recordEvent("end", var3.getX(), var3.getY(), var3.getZ(), "");
         }

         Path var2 = this.runRecorder.finishAndWriteOutputs(MinecraftClient.getInstance().runDirectory.toPath(), "");
         if (var2 != null) {
            f_1.info("[Petey's TunnelFly Base Finder] Map of this run -> {}", var2);
            if (var3 != null) {
               var3.sendMessage(
                  Text.literal("TunnelFly map of this run: ").append(Text.literal(var2.getFileName().toString()).styled(style -> m_267(var2, style))), false
               );
            }
         }
      }
   }

   public static void resetSessionCaches() {
      TunnelFlyModule var0 = instance;
      if (var0 != null) {
         var0.f_228.clear();
         var0.f_193.clear();
         var0.f_149.clear();
         var0.f_420.clear();
         var0.f_94.clear();
         var0.f_99.clear();
      }

      f_347 = true;
   }

   public static boolean isRunning() {
      TunnelFlyModule var0 = instance;
      return (var0 != null && var0.isEnabled() && var0.state != null);
   }

   @EventHandler
   public void onPacketSend(PacketSendEvent var1) {
      if (var1.packet instanceof PlayerMoveC2SPacket var2 && var2.changesLook()) {
         if (this.f_344 != null && (!this.f_350 || var2.getYaw(0.0F) != this.f_348 || var2.getPitch(0.0F) != this.f_349)) {
            float var9 = var2.getPitch(0.0F);
            float var10 = var2.getYaw(0.0F);
            this.m_250("look", var10 + " " + var9);
         }

         this.f_348 = var2.getYaw(0.0F);
         this.f_349 = var2.getPitch(0.0F);
         this.f_350 = true;
      } else if (var1.packet instanceof PlayerInteractItemC2SPacket var3 && this.f_344 != null) {
         ClientPlayerEntity var20 = MinecraftClient.getInstance().player;
         String var5 = var20 == null ? "?" : Registries.ITEM.getId(var20.getStackInHand(var3.getHand()).getItem()).getPath();
         int var6 = this.f_350 && var3.getYaw() == this.f_348 && var3.getPitch() == this.f_349 ? 1 : 0;
         String var10003 = var3.getHand().name().toLowerCase(Locale.ROOT);
         float var10004 = var3.getYaw();
         float var10005 = var3.getPitch();
         String var10006;
         if (this.f_350) {
            float var11 = this.f_349;
            float var12 = this.f_348;
            var10006 = var12 + "/" + var11;
         } else {
            var10006 = "nothing yet";
         }

         String var13 = var6 != 0 ? " same" : " DIFFERENT";
         String var14 = var10006;
         float var15 = var10005;
         float var16 = var10004;
         String var17 = var10003;
         this.m_250("click", var5 + " " + var17 + " look " + var16 + "/" + var15 + " server had " + var14 + var13);
      }
   }

   public static float[] getServerLookForClick(PlayerEntity var0) {
      TunnelFlyModule var1 = instance;
      return var1 != null && var1.isEnabled() && var1.state != null && var1.f_350 && var0 == MinecraftClient.getInstance().player
         ? new float[]{var1.f_348, var1.f_349}
         : null;
   }

   public static float getBounceTargetYaw() {
      TunnelFlyModule var0 = instance;
      return var0 != null && var0.m_19() ? var0.f_172 : Float.NaN;
   }

   public static boolean isBounceDriven() {
      TunnelFlyModule var0 = instance;
      return (var0 != null && var0.m_19());
   }

   private boolean m_19() {
      return (this.isEnabled()
            && this.state == TunnelFlyState.FLY
            && this.f_161
            && this.f_164
            && this.f_357 == 0
            && !this.supplyManager.isBusy()
            && this.f_263 == 0
            && this.f_259 == 0);
   }

   public static boolean isLowBounceEnabled() {
      TunnelFlyModule var0 = instance;
      return (var0 != null && var0.f_82.get() && !var0.f_237);
   }

   public static boolean isFastReopenEnabled() {
      TunnelFlyModule var0 = instance;
      return (var0 != null && var0.f_81.get());
   }

   public static boolean isHopStepsEnabled() {
      TunnelFlyModule var0 = instance;
      return (var0 != null && var0.f_83.get());
   }

   public static String getStateName() {
      TunnelFlyModule var0 = instance;
      return var0 != null && var0.isEnabled() && var0.state != null ? var0.state.name() : null;
   }

   public static boolean requestLeaveFromDashboard() {
      TunnelFlyModule var0 = instance;
      if (var0 != null && var0.isEnabled() && var0.state != null && MinecraftClient.getInstance().player != null) {
         var0.m_226("Asked from the dashboard.");
         return true;
      } else {
         return false;
      }
   }

   public static boolean drivesMining() {
      TunnelFlyModule var0 = instance;
      return !(var0 == null
            || !var0.isEnabled()
            || var0.state != TunnelFlyState.DESCEND && var0.state != TunnelFlyState.TUNNEL && var0.state != TunnelFlyState.ACQUIRE);
   }

   private static String m_26(Screen var0) {
      if (var0 instanceof GameMenuScreen) {
         return "pause";
      } else if (var0 instanceof ChatScreen) {
         return "chat";
      } else if (var0 instanceof InventoryScreen) {
         return "inventory";
      } else {
         return var0 instanceof HandledScreen ? "container" : var0.getClass().getSimpleName();
      }
   }

   public static boolean drivesInput() {
      TunnelFlyModule var0 = instance;
      if (var0 == null || !var0.isEnabled()) {
         return false;
      } else if (var0.state != TunnelFlyState.DESCEND && var0.state != TunnelFlyState.TUNNEL && var0.state != TunnelFlyState.ACQUIRE) {
         return !(var0.state != TunnelFlyState.FLY || var0.f_161 && var0.f_194 && !var0.f_351);
      } else {
         return true;
      }
   }

   public static boolean isBounceCoastingOrPaused() {
      TunnelFlyModule var0 = instance;
      return !(var0 == null || !var0.m_19() || !var0.f_165 && var0.f_357 <= 0);
   }

   @EventHandler
   public void onTick(TickEvent var1) {
      MinecraftClient var2 = MinecraftClient.getInstance();
      ClientPlayerEntity var3 = var2.player;
      ClientWorld var4 = var2.world;
      if (var3 != null && var4 != null && var2.interactionManager != null && this.state != null) {
         if (this.f_115.get()) {
            this.m_188(var3);
         }

         DroneCameraController.updateState(
            this.f_79.get(),
            this.state == TunnelFlyState.FLY
               ? this.f_185
               : (this.tunnelDirection != null ? this.tunnelDirection.getPositiveHorizontalDegrees() : var3.getYaw()),
            this.f_80.get()
         );
         ElytraWallBrake.enabled = false;
         if (this.state != TunnelFlyState.DESCEND) {
            for (byte var5 = -2; var5 <= 2; var5 += 2) {
               for (byte var6 = -2; var6 <= 2; var6 += 2) {
                  for (byte var7 = -2; var7 <= 2; var7 += 2) {
                     this.f_341.add(m_159(var3.getX() + var5, var3.getY() + var6, var3.getZ() + var7));
                  }
               }
            }
         }

         for (int var23 = -1; var23 <= 1; var23++) {
            for (int var26 = -1; var26 <= 1; var26++) {
               this.f_193.add(BlockPos.asLong(var3.getBlockX() + var23, 0, var3.getBlockZ() + var26));
            }
         }

         this.runRecorder.recordTick(var3.getX(), var3.getY(), var3.getZ(), this.state.name(), var3.getHealth());
         if (this.f_344 != null) {
            String var37;
            if (this.state != TunnelFlyState.FLY) {
               var37 = "";
            } else {
               var37 = this.routePlanner.hasRoute
                  ? String.format(
                     Locale.ROOT,
                     "route yaw %.1f run %.0f corner %.0f of %d",
                     this.routePlanner.routeYaw,
                     this.routePlanner.straightRun,
                     Math.min(this.routePlanner.getCornerDistance(), 999.0),
                     this.routePlanner.pathLength
                  )
                  : "no route";
               String var10003;
               if (this.routePlanner.hasRoute && this.routePlanner.nextHopStepIndex < 1.0E8) {
                  int var14 = (int)this.routePlanner.nextHopStepIndex;
                  var10003 = " hopstep " + var14;
               } else {
                  var10003 = "";
               }

               String var10004 = this.f_321 - this.f_444 <= 1 ? " window" : "";
               String var10005 = this.f_165 ? " coast" : "";
               String var10006 = this.f_220 ? " clip" : "";
               String var10007;
               if (this.m_19()) {
                  String var15 = PeteysElyBounce.driveInfo();
                  var10007 = " " + var15;
               } else {
                  var10007 = "";
               }

               String var10008;
               if (var2.currentScreen != null) {
                  String var16 = m_26(var2.currentScreen);
                  var10008 = " screen " + var16;
               } else {
                  var10008 = "";
               }

               var37 = var37 + var10003 + var10004 + var10005 + var10006 + var10007 + var10008;
            }

            this.m_250("tick", var37);
            this.f_345++;
         }

         if (this.m_234(var2, var3)) {
            this.f_474 = Double.NaN;
         } else if (!this.m_229(var2, var3)) {
            if (this.state == TunnelFlyState.LEAVING || !this.m_225(var2, var3)) {
               if (this.state != TunnelFlyState.LEAVING) {
                  if (this.m_201(var4)) {
                     if (this.f_88.is("Leave")) {
                        this.m_162(var2, var3);
                        return;
                     }

                     if (this.f_343 != null
                        && !BaseClusterScanner.isGriefOrStorageMarker(var4.getBlockState(this.f_343).getBlock())
                        && this.f_102.add(BlockPos.asLong(this.f_343.getX() >> 4, this.f_343.getY() >> 4, this.f_343.getZ() >> 4))) {
                        String var10001 = this.f_342;
                        String var17 = m_243(this.f_343);
                        String var18 = var10001;
                        this.m_209(var18 + " at " + var17);
                     }
                  }

                  long var24 = System.currentTimeMillis();
                  if (this.f_100 == 0L) {
                     this.f_100 = var24 + 20000L;
                  }

                  if (var24 - this.f_97 > 300000L) {
                     this.m_205();
                  }

                  if (this.f_321 % 40 == 0) {
                     this.m_207(var3);
                  }

                  if (this.f_259 == 0 && var24 >= this.f_100) {
                     this.f_100 = var24 + 60000L;
                     this.activityEstimator.measureAroundAsync(var4, var3.getBlockPos());
                  }

                  double[] var27 = this.activityEstimator.pollResult();
                  if (var27 != null) {
                     this.m_208(var3, var27[0], (int)var27[1]);
                  }

                  if (this.f_321 % 40 == 0) {
                     List<DetectedBase> var8 = this.baseScanner.scanClusters(var4, this::m_158, this.f_149::contains);

                     for (Block var10 : this.baseScanner.getIgnoredBlocks()) {
                        if (this.f_103.add(var10)) {
                           Body var36 = ModuleChat.body();
                           String var19 = var10.getName().getString();
                           ModuleChat.send(this, var36.text("Base Blocks: " + var19 + " is everywhere here, so it is skipped. Pick a rarer block."));
                        }
                     }

                     for (DetectedBase var35 : var8) {
                        String var11 = BaseClusterScanner.formatBaseAlert(var35);
                        if (this.f_88.is("Leave") && activeOreSimMiner == null) {
                           this.f_342 = var35.labels();
                           this.f_343 = var35.at();
                           this.m_162(var2, var3);
                           return;
                        }

                        BaseClusterScanner.appendBaseJsonl(var35);
                        this.m_209(var11);
                     }
                  }

                  if (activeOreSimMiner != null) {
                     for (AbstractClientPlayerEntity var32 : var4.getPlayers()) {
                        if (var32 != var3 && var32.getUuid().version() != 2) {
                           String var20 = var32.getGameProfile().name();
                           this.m_226("player " + var20 + " in render distance");
                           return;
                        }
                     }
                  } else if (this.f_85.get()) {
                     for (AbstractClientPlayerEntity var33 : var4.getPlayers()) {
                        if (var33 != var3 && var33.getUuid().version() != 2) {
                           String var21 = var33.getGameProfile().name();
                           this.f_342 = "player " + var21;
                           this.f_343 = var33.getBlockPos();
                           this.m_162(var2, var3);
                           return;
                        }
                     }
                  }
               }

               this.f_316 = false;
               this.f_438 = null;
               if (!this.f_439 && this.f_442 > 0 && this.f_321 - this.f_444 <= 8 && var3.getHealth() < this.f_448 - 0.4F) {
                  this.m_128(
                     String.format(Locale.ROOT, "health %.1f -> %.1f within %d ticks of it driving", this.f_448, var3.getHealth(), this.f_321 - this.f_444)
                  );
               }

               this.f_321++;
               if (this.f_241 > 0) {
                  this.m_200();
                  DigInput.sneak(false);
                  if (var3.isSprinting()) {
                     var3.setSprinting(false);
                  }

                  if (--this.f_241 == 0 && var2.currentScreen == null && var3.currentScreenHandler == var3.playerScreenHandler) {
                     var3.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(var3.playerScreenHandler.syncId));
                     int var22 = this.f_239;
                     this.m_250("storm-shut", var22 + " throw-backs in a row: stood still and told the server the inventory is shut");
                  }
               } else {
                  this.m_177(var4);
                  if (!var3.isOnGround() && this.state != TunnelFlyState.FLY) {
                     DigInput.noJump();
                  }

                  if (this.f_401 > 0) {
                     this.f_401--;
                  }

                  double var25 = var3.getX() - this.f_296;
                  double var28 = var3.getY() - this.f_297;
                  double var34 = var3.getZ() - this.f_298;
                  this.f_292 = var25 * var25 + var28 * var28 + var34 * var34 < 1.0E-4 ? this.f_292 + 1 : 0;
                  this.f_468 = var3.isOnGround() ? this.f_468 + 1 : 0;
                  this.f_293 = Math.abs(MathHelper.wrapDegrees(var3.getYaw() - this.f_276)) < 0.05F && Math.abs(var3.getPitch() - this.f_277) < 0.05F
                     ? this.f_293 + 1
                     : 0;
                  this.f_296 = var3.getX();
                  this.f_297 = var3.getY();
                  this.f_298 = var3.getZ();
                  this.f_276 = var3.getYaw();
                  this.f_277 = var3.getPitch();
                  if (!PeteysAutoTotem.movingATotem() || this.state == TunnelFlyState.FLY && var3.isGliding()) {
                     if (!this.m_30(var2, var4, var3)) {
                        if (!this.m_233(var2, var4, var3)) {
                           if (this.f_259 != 0) {
                              this.m_228(var2, var3);
                           } else if (!this.f_258.get() || elyBounceBlockActions || this.state == TunnelFlyState.LEAVING || !this.m_236(var2, var3)) {
                              this.supplyManager.forceSellWhenFull = (activeOreSimMiner != null);
                              this.supplyManager.pauseBuying = (activeOreSimMiner != null && !this.f_119.get());
                              if ((this.f_119.get() || activeOreSimMiner != null)
                                 && this.state != TunnelFlyState.LEAVING
                                 && this.f_357 == 0
                                 && (
                                    this.supplyManager.isBusy()
                                       || var3.isOnGround()
                                          && !var3.isGliding()
                                          && !var3.isTouchingWater()
                                          && this.f_395 == 0
                                          && this.f_398 == 0
                                          && this.f_402 == 0
                                          && this.f_232 == 0
                                 )
                                 && this.supplyManager
                                    .tick(
                                       var2,
                                       var3,
                                       this.f_75.is("Rockets") && activeOreSimMiner == null,
                                       this.f_121.get(),
                                       TunnelFlyModule::m_266,
                                       this::m_265,
                                       this.f_124
                                    )) {
                                 if (this.f_138 != null) {
                                    this.m_182();
                                 }

                                 this.m_200();
                                 if (var3.isSprinting()) {
                                    var3.setSprinting(false);
                                 }

                                 this.m_241(var3);
                                 this.f_274.clear();
                              } else if (this.m_38(var2, var3)) {
                                 this.f_274.clear();
                              } else if (!this.m_240(var3)) {
                                 this.m_235(var3);
                                 if (this.f_259 == 0) {
                                    switch (this.state) {
                                       case DESCEND:
                                          this.m_41(var2, var4, var3);
                                          break;
                                       case TUNNEL:
                                          this.m_50(var2, var4, var3);
                                          break;
                                       case ACQUIRE:
                                          this.m_114(var2, var4, var3);
                                          break;
                                       case FLY:
                                          this.m_123(var2, var4, var3);
                                          break;
                                       case LEAVING:
                                          this.m_163(var2, var4, var3);
                                    }
                                 }
                              }
                           }
                        }
                     }
                  } else {
                     if (this.f_138 != null) {
                        this.m_182();
                     }

                     this.m_200();
                     if (var3.isSprinting()) {
                        var3.setSprinting(false);
                     }

                     this.m_241(var3);
                     this.f_274.clear();
                  }
               }
            }
         }
      } else {
         DroneCameraController.updateState(false, 0.0F, 0.0F);
      }
   }

   private boolean m_30(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      int var4 = var3.isInLava() ? 1 : 0;
      if (var4 == 0 && this.f_197 > 0 && this.f_259 != 3) {
         int var5 = var2.getFluidState(this.f_346.set(var3.getBlockX(), MathHelper.floor(var3.getY() + 0.2), var3.getBlockZ())).isEmpty()
               && var2.getFluidState(this.f_346.set(var3.getBlockX(), MathHelper.floor(var3.getY() - 0.5), var3.getBlockZ())).isEmpty()
            ? 0
            : 1;
         var4 = var5 == 0 && (var3.isOnGround() || ++this.f_207 >= 100) ? 0 : 1;
      }

      if (var4 == 0) {
         if (this.f_197 > 0) {
            this.m_250("lava-out", String.format(Locale.ROOT, "after %d ticks, health %.1f", this.f_197, var3.getHealth()));
            this.f_197 = 0;
            this.m_200();
            this.m_241(var3);
            this.f_150 = 0;
         }

         if (var3.isOnGround() && !var3.isTouchingWater() && m_215(var2, BlockPos.ofFloored(var3.getX(), var3.getY() - 0.5, var3.getZ()))) {
            this.f_198 = var3.getX();
            this.f_199 = var3.getZ();
         }

         return false;
      } else {
         if (var3.isInLava()) {
            this.f_207 = 0;
         }

         if (this.f_197++ == 0) {
            this.f_205 = this.m_31(var2, var3);
            if (this.f_205 == -2) {
               this.f_205 = 0;
               this.f_208 = var3.getBlockX() + 0.5;
               this.f_209 = var3.getBlockZ() + 0.5;
            }

            this.f_206 = this.f_205;
            this.f_210 = false;
            String var10002;
            if (this.f_205 < 0) {
               var10002 = "no way out within 16 blocks over its surface";
            } else {
               int var19 = this.f_205;
               String var7 = m_35(var3, this.f_205);
               int var8 = var19;
               var10002 = "the nearest way out is " + var8 + " cells off; " + var7;
            }

            this.m_250("lava-in", var10002);
            if (this.state == TunnelFlyState.FLY) {
               this.m_154(var3, "in lava");
            }

            this.m_182();
            this.f_395 = this.f_398 = this.f_402 = 0;
            if (this.state == TunnelFlyState.ACQUIRE) {
               this.f_153 = List.of();
               this.state = TunnelFlyState.TUNNEL;
               this.f_137 = m_242(var3);
            }

            this.m_36("in lava");
         } else if (this.f_197 % 5 == 0) {
            int var15 = this.f_205;
            int var6 = this.m_31(var2, var3);
            if (var6 != -2) {
               this.f_205 = var6;
            }

            if ((var15 < 0 ? 1 : 0) != (this.f_205 < 0 ? 1 : 0)) {
               String var20;
               if (this.f_205 < 0) {
                  var20 = "no way out in reach any more";
               } else {
                  int var21 = this.f_205;
                  String var9 = m_35(var3, this.f_205);
                  int var10 = var21;
                  var20 = "a way out " + var10 + " cells off; " + var9;
               }

               this.m_250("lava-plan", var20);
            }

            if (this.f_206 < 0) {
               this.f_206 = this.f_205;
            }
         }

         if (!this.f_210 && this.f_259 == 0 && this.f_249.get() && !elyBounceBlockActions) {
            String var17;
            if (this.f_205 < 0) {
               var17 = "In lava with nowhere to climb out within 16 blocks.";
            } else if (!m_34(var3, this.f_205)) {
               int var18 = this.f_205;
               String var11 = m_35(var3, this.f_205);
               int var12 = var18;
               var17 = "In lava, " + var12 + " blocks from the bank: " + var11 + ".";
            } else if (this.f_197 > 120 + 72 * Math.max(this.f_206, 1)) {
               int var13 = this.f_205;
               int var14 = this.f_197;
               var17 = "In lava for " + var14 + " ticks, the bank " + var13 + " blocks off still.";
            } else {
               var17 = null;
            }

            String var16 = var17;
            if (var16 != null) {
               this.f_210 = true;
               this.m_226(var16);
            }
         }

         if (this.f_259 == 1 || this.f_259 == 2) {
            this.m_228(var1, var3);
            if (this.f_259 == 3) {
               return true;
            }
         }

         if (this.f_205 < 0) {
            if (Double.isNaN(this.f_198)) {
               DigInput.set(false, true);
               this.f_145 = false;
               this.m_241(var3);
               return true;
            }

            this.f_208 = this.f_198;
            this.f_209 = this.f_199;
         }

         this.m_186(var3, (float)Math.toDegrees(Math.atan2(-(this.f_208 - var3.getX()), this.f_209 - var3.getZ())), 0.0F);
         DigInput.set(true, true, true);
         this.f_145 = true;
         this.m_241(var3);
         return true;
      }
   }

   private int m_31(ClientWorld var1, ClientPlayerEntity var2) {
      int var3 = var2.getBlockX();
      int var4 = var2.getBlockZ();
      int var5 = MathHelper.floor(var2.getY() + 0.2);
      if (var1.getFluidState(this.f_346.set(var3, var5, var4)).isEmpty()) {
         var5--;
      }

      if (var1.getFluidState(this.f_346.set(var3, var5, var4)).isEmpty()) {
         return -2;
      } else {
         for (int var6 = 0; var6 < 8 && !var1.getFluidState(this.f_346.set(var3, var5 + 1, var4)).isEmpty(); var6++) {
            var5++;
         }

         byte var20 = 33;
         Arrays.fill(this.f_203, -1);
         int var8 = 0;
         int var9 = 0;
         int var10 = -1;
         this.f_203[544] = 544;
         int[] var10000 = this.f_204;
         var9++;
         var10000[0] = 544;

         while (var8 < var9 && var10 < 0) {
            int var11 = this.f_204[var8++];

            for (Direction var15 : f_58) {
               int var16 = var11 % 33 + var15.getOffsetX();
               int var17 = var11 / 33 + var15.getOffsetZ();
               if (var16 >= 0 && var17 >= 0 && var16 < 33 && var17 < 33) {
                  int var18 = var17 * 33 + var16;
                  if (this.f_203[var18] == -1) {
                     int var19 = this.m_32(var1, var3 + var16 - 16, var5, var4 + var17 - 16);
                     if (var19 == 0) {
                        this.f_203[var18] = -2;
                     } else {
                        this.f_203[var18] = var11;
                        if (var19 == 2) {
                           var10 = var18;
                           break;
                        }

                        this.f_204[var9++] = var18;
                     }
                  }
               }
            }
         }

         if (var10 < 0) {
            return -1;
         } else {
            int var22 = 0;
            int var23 = var10;

            for (int var24 = var10; var24 != 544; var24 = this.f_203[var24]) {
               var23 = var24;
               var22++;
            }

            this.f_208 = var3 + var23 % 33 - 16 + 0.5;
            this.f_209 = var4 + var23 / 33 - 16 + 0.5;
            return var22;
         }
      }
   }

   private int m_32(ClientWorld var1, int var2, int var3, int var4) {
      BlockState var5 = var1.getBlockState(this.f_346.set(var2, var3, var4));
      int var6 = !var5.getFluidState().isEmpty() ? 1 : 0;
      int var7 = var6 == 0 && !var5.getCollisionShape(var1, this.f_346).isEmpty() ? 1 : 0;
      boolean var8 = m_214(var1, this.f_346.set(var2, var3 + 1, var4));
      if (var6 != 0) {
         return var8 ? 1 : 0;
      } else if (var8 && m_214(var1, this.f_346.set(var2, var3 + 2, var4))) {
         return var7 == 0 && !m_215(var1, this.f_346.set(var2, var3 - 1, var4)) ? 0 : 2;
      } else {
         return 0;
      }
   }

   private static int m_33(ClientPlayerEntity var0) {
      StatusEffectInstance var1 = var0.getStatusEffect(StatusEffects.FIRE_RESISTANCE);
      return var1 == null ? 0 : (var1.isInfinite() ? 1000000 : var1.getDuration());
   }

   private static boolean m_34(ClientPlayerEntity var0, int var1) {
      int var2 = var1 * 36;
      return !(m_33(var0) < var2 && !(var0.getHealth() + var0.getAbsorptionAmount() - var2 * 0.22 >= 4.0));
   }

   private static String m_35(ClientPlayerEntity var0, int var1) {
      Locale var10000 = Locale.ROOT;
      Object[] var10002 = new Object[]{var1 * 36, var0.getHealth() + var0.getAbsorptionAmount(), null, null};
      String var10005;
      if (m_33(var0) > 0) {
         int var2 = m_33(var0);
         var10005 = ", fire resistance for " + var2 + " ticks";
      } else {
         var10005 = "";
      }

      var10002[2] = var10005;
      var10002[3] = m_34(var0, var1) ? "it lasts" : "it won't last";
      return String.format(var10000, "%d ticks of swimming, health %.1f%s: %s", var10002);
   }

   private void m_36(String var1) {
      if (this.f_258.get()) {
         PeteysAutoTotem var2 = (PeteysAutoTotem)ModuleRegistry.get(PeteysAutoTotem.class);
         if (var2 != null && !var2.isEnabled()) {
            EventBus.INSTANCE.postAsync(() -> m_264(var2));
            this.m_250("auto-totem", "Petey's Auto Totem was off: turned on (" + var1 + ")");
            ModuleChat.send(this, ModuleChat.body().text("Petey's Auto Totem was off: turned it on (Offhand Totem)."));
         }
      }
   }

   private static int m_37(PlayerInventory var0) {
      int var1 = -1;

      for (int var2 = 0; var2 < PlayerInventory.getHotbarSize(); var2++) {
         ItemStack var3 = var0.getStack(var2);
         if (var3.isOf(Items.GOLDEN_CARROT)) {
            return var2;
         }

         if (var1 < 0
            && var3.contains(DataComponentTypes.FOOD)
            && !var3.isOf(Items.ROTTEN_FLESH)
            && !var3.isOf(Items.SPIDER_EYE)
            && !var3.isOf(Items.PUFFERFISH)
            && !var3.isOf(Items.CHORUS_FRUIT)
            && !var3.isOf(Items.POISONOUS_POTATO)) {
            var1 = var2;
         }
      }

      return var1;
   }

   private boolean m_38(MinecraftClient var1, ClientPlayerEntity var2) {
      int var3 = var2.getHungerManager().getFoodLevel();
      if (this.f_359 > 0) {
         this.f_359--;
      }

      if (this.f_357 == 0) {
         String var16 = var3 <= 14 && this.state != TunnelFlyState.LEAVING
            ? (
               this.f_359 > 0
                  ? "a meal failed less than a minute ago"
                  : (
                     var2.currentScreenHandler != var2.playerScreenHandler
                        ? "a server menu is open"
                        : (var1.currentScreen instanceof HandledScreen ? "the inventory is open" : null)
                  )
            )
            : null;
         if (var16 != null && !var16.equals(this.f_365)) {
            this.m_250("eat-held", "food " + var3 + ": " + var16);
         }

         this.f_365 = var16;
         if (var3 <= 14 && var16 == null && this.state != TunnelFlyState.LEAVING && var2.isOnGround() && !var2.isGliding()) {
            int var5 = m_37(var2.getInventory());
            if (var5 < 0) {
               if (!this.f_364) {
                  this.f_364 = true;
                  this.m_250("eat-none", "food " + var3 + " and nothing to eat in the hotbar");
                  if (!this.f_119.get()) {
                     ModuleChat.send(
                        this, ModuleChat.body().danger("Hungry (food " + var3 + ") and no food in the hotbar. ").text("Below 7 the Ely Bounce can't sprint.")
                     );
                  }
               }

               return false;
            } else {
               if (this.state != TunnelFlyState.FLY) {
                  this.m_182();
               }

               this.m_200();
               var2.setSprinting(false);
               this.f_358 = var2.getInventory().getSelectedSlot();
               var2.getInventory().setSelectedSlot(var5);
               this.f_357 = 1;
               this.f_360 = var3;
               this.f_361 = this.f_362 = this.f_363 = 0;
               String var10 = String.valueOf(var2.getInventory().getStack(var5).getItem());
               this.m_250("eat", "food " + var3 + ": " + var10);
               return true;
            }
         } else {
            return false;
         }
      } else {
         this.f_357++;
         boolean var4 = var2.getMainHandStack().contains(DataComponentTypes.FOOD);
         if (var3 <= this.f_360 && var4 && this.f_357 <= 400 && this.state != TunnelFlyState.LEAVING) {
            this.m_200();
            if (var2.isSprinting()) {
               var2.setSprinting(false);
            }

            if (var2.isUsingItem()) {
               if (++this.f_362 > 44) {
                  this.f_363++;
                  int var14 = this.f_363 + 1;
                  int var15 = this.f_362;
                  this.m_250("eat-again", "nothing from the server " + var15 + " ticks after the click: let go, clicking again (try " + var14 + ")");
                  var1.options.useKey.setPressed(false);
                  if (var1.interactionManager != null) {
                     var1.interactionManager.stopUsingItem(var2);
                  }

                  this.f_362 = 0;
                  this.f_361 = 6;
                  return true;
               } else {
                  var1.options.useKey.setPressed(true);
                  return true;
               }
            } else {
               this.f_362 = 0;
               this.f_361 = var2.isOnGround() && !var2.isGliding() && var2.getVelocity().horizontalLengthSquared() < 1.0E-6 ? this.f_361 + 1 : 0;
               var1.options.useKey.setPressed((this.f_361 >= 10));
               if (var1.currentScreen != null && this.f_361 >= 10 && (this.f_361 - 10) % 4 == 0 && var1.interactionManager != null) {
                  if (this.f_361 == 10) {
                     String var13 = var1.currentScreen.getClass().getSimpleName();
                     this.m_250("eat-click", "under " + var13);
                  }

                  var1.interactionManager.interactItem(var2, Hand.MAIN_HAND);
               }

               return true;
            }
         } else {
            if (var3 <= this.f_360 && this.f_357 > 400) {
               this.f_359 = 1200;
               int var12 = this.f_363 + 1;
               this.m_250("eat-failed", "the server finished none of " + var12 + " tries in 400 ticks: not tried again for a minute");
            }

            this.m_39(var1, var2);
            return false;
         }
      }
   }

   private void m_39(MinecraftClient var1, ClientPlayerEntity var2) {
      if (this.f_357 != 0) {
         var1.options.useKey.setPressed(false);
         if (var2 != null) {
            if (var2.isUsingItem() && var1.interactionManager != null) {
               var1.interactionManager.stopUsingItem(var2);
            }

            if (this.f_358 >= 0) {
               var2.getInventory().setSelectedSlot(this.f_358);
            }

            int var10002 = var2.getHungerManager().getFoodLevel();
            int var3 = this.f_357;
            int var4 = var10002;
            this.m_250("ate", "food now " + var4 + " after " + var3 + " ticks");
         }

         this.f_357 = 0;
         this.f_358 = -1;
      }
   }

   @EventHandler
   public void onPacketReceive(PacketReceiveEvent var1) {
      if (var1.packet instanceof EntityDamageS2CPacket var5) {
         ClientPlayerEntity var10 = MinecraftClient.getInstance().player;
         if (var10 != null && var5.entityId() == var10.getId() && var5.sourceType().matchesKey(DamageTypes.IN_WALL)) {
            this.f_484 = true;
         }
      } else if (var1.packet instanceof GameMessageS2CPacket var4) {
         String var9 = var4.content().getString();
         if (this.supplyManager.isBusy()) {
            this.supplyManager.onChatMessage(var9);
         }

         if (var9.toLowerCase(Locale.ROOT).contains("proxy limbo")) {
            this.f_487 = true;
         }
      } else if (var1.packet instanceof PlayerPositionLookS2CPacket var2) {
         int var8 = var2.teleportId();
         MinecraftClient.getInstance().execute(() -> this.m_263(var8));
      }
   }

   private void m_41(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      if (this.f_302 == 0 || !this.m_48(var1, var2, var3)) {
         this.m_183(var3);
         int var4 = m_242(var3);
         if (var4 <= this.f_72.getInt() || this.f_236) {
            this.f_236 = false;
            this.m_182();
            this.state = TunnelFlyState.TUNNEL;
            this.f_137 = var4;
            this.m_241(var3);
            this.f_150 = 14;
            int var7 = this.f_137;
            this.m_250("depth", "y " + var7);
         } else if (this.f_105.get()) {
            this.m_42(var1, var2, var3, var4);
         } else {
            if (this.f_138 != null) {
               this.m_179(var1, var2, var3);
               if (this.f_138 != null || this.f_143 > 0) {
                  return;
               }
            }

            if (this.m_239(var3)) {
               this.m_241(var3);
            }

            if (++this.f_144 > 200) {
               String var8 = m_243(var3.getBlockPos());
               this.m_220("Stuck digging down at " + var8 + ".");
            } else if (this.f_143 > 0) {
               this.f_143--;
            } else if (var3.isOnGround()) {
               if (!var2.getNonSpectatingEntities(FallingBlockEntity.class, var3.getBoundingBox().expand(4.0)).isEmpty()) {
                  this.m_241(var3);
               } else if (this.m_43(var3)) {
                  BlockPos var5 = new BlockPos(var3.getBlockX(), var4 - 1, var3.getBlockZ());
                  if (this.m_245(var2, var5, this.tunnelDirection)) {
                     String var9 = m_243(var5);
                     this.m_45(var2, var3, "lava or water next to the shaft at " + var9, Integer.MIN_VALUE);
                  } else if (!m_214(var2, var5)) {
                     int var6 = m_65(var2, var5.getX(), var4 - (this.f_131 ? 2 : 1), var5.getZ());
                     if ((var6 < 0 || var6 >= 2) && !this.m_46(var3)) {
                        if (var4 <= -40) {
                           this.f_236 = true;
                        } else {
                           String var10 = m_243(var5);
                           this.m_45(var2, var3, "a drop under the shaft at " + var10, var4 - (this.f_131 ? 2 : 1));
                        }
                     } else if (!this.m_184(var3)) {
                        this.m_250("digdown", m_243(var5));
                        this.m_176(var5, Direction.UP, this.tunnelDirection.getPositiveHorizontalDegrees(), 90.0F);
                     }
                  }
               }
            }
         }
      }
   }

   private void m_42(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3, int var4) {
      this.m_187(var3, this.tunnelDirection.getPositiveHorizontalDegrees(), 90.0F, 4.0F);
      if (this.f_223 != null && var2.getBlockState(this.f_223).isAir()) {
         BlockPos var5 = this.f_223;
         this.f_223 = null;
         this.f_149.add(var5.asLong());
         if (onBlockDugCallback != null) {
            lastDigTicks = -1;
            onBlockDugCallback.accept(var5, this.tunnelDirection);
         }

         if (this.f_131) {
            Direction var6 = this.tunnelDirection.rotateYClockwise();

            for (int var7 = -1; var7 <= 1; var7++) {
               for (int var8 = -1; var8 <= 1; var8++) {
                  this.f_149.add(BlockPos.asLong(var5.getX() + var6.getOffsetX() * var7, var5.getY() + var8, var5.getZ() + var6.getOffsetZ() * var7));
               }
            }
         }

         this.f_327 = var5;
         this.f_323 = this.f_321;
         this.f_324 = -1;
         this.f_231 = 0;
         this.m_241(var3);
      }

      if (this.m_239(var3)) {
         this.m_241(var3);
      }

      if (++this.f_144 > 200) {
         String var10 = m_243(var3.getBlockPos());
         this.m_220("Stuck digging down at " + var10 + ".");
      } else if (!var2.getNonSpectatingEntities(FallingBlockEntity.class, var3.getBoundingBox().expand(4.0)).isEmpty()) {
         this.m_241(var3);
      } else if (!var3.isOnGround() || this.m_43(var3)) {
         if (!var3.isOnGround()) {
            MultiPlayerGameModeAccessor var16 = (MultiPlayerGameModeAccessor)var1.interactionManager;
            if (var16.petey$getDestroyDelay() > 0) {
               var16.petey$setDestroyDelay(var16.petey$getDestroyDelay() - 1);
            }

            var3.swingHand(Hand.MAIN_HAND);
         } else {
            int var15 = var3.getBlockX();
            int var17 = var3.getBlockZ();
            BlockPos var18 = null;

            for (int var19 = 1; var19 <= 4 && var18 == null; var19++) {
               BlockPos var9 = new BlockPos(var15, var4 - var19, var17);
               if (!var2.getFluidState(var9).isEmpty()) {
                  if (var3.isOnGround()) {
                     String var11 = m_243(var9);
                     this.m_45(var2, var3, "lava or water under the shaft at " + var11, Integer.MIN_VALUE);
                  }

                  return;
               }

               if (!m_214(var2, var9)) {
                  var18 = var9;
               }
            }

            if (var18 != null && !(var3.getEyeY() - (var18.getY() + 1) > 4.3) && var18.getY() + 1 > this.f_72.getInt()) {
               if (!m_213(var2, var18)) {
                  if (var3.isOnGround()) {
                     String var12 = m_243(var18);
                     this.m_45(var2, var3, "bedrock under the shaft at " + var12, Integer.MIN_VALUE);
                  }
               } else if (this.m_245(var2, var18, this.tunnelDirection)) {
                  if (var3.isOnGround()) {
                     String var13 = m_243(var18);
                     this.m_45(var2, var3, "lava or water next to the shaft at " + var13, Integer.MIN_VALUE);
                  }
               } else {
                  int var20 = m_65(var2, var15, var18.getY() - (this.f_131 ? 1 : 0), var17);
                  if ((var20 < 0 || var20 >= 2) && !this.m_46(var3)) {
                     if (var3.isOnGround()) {
                        if (var4 <= -40) {
                           this.f_236 = true;
                        } else {
                           String var14 = m_243(var18);
                           this.m_45(var2, var3, "a drop under the shaft at " + var14, var18.getY() - (this.f_131 ? 1 : 0));
                        }
                     }
                  } else if (!this.m_184(var3)) {
                     if (!this.m_5() || var1.interactionManager.isBreakingBlock()) {
                        if (!var18.equals(this.f_223)) {
                           this.m_250("digdown", m_243(var18));
                        }

                        this.f_223 = var18;
                        this.m_180(var1, var18, Direction.UP);
                        this.f_316 = true;
                        var3.swingHand(Hand.MAIN_HAND);
                     }
                  }
               }
            }
         }
      }
   }

   private boolean m_43(ClientPlayerEntity var1) {
      double var2 = var1.getBlockX() + 0.5 - var1.getX();
      double var4 = var1.getBlockZ() + 0.5 - var1.getZ();
      if (Math.abs(var2) <= 0.15 && Math.abs(var4) <= 0.15) {
         this.m_200();
         return (var1.getVelocity().horizontalLengthSquared() < 4.0E-4);
      } else {
         if (!this.f_115.get()) {
            this.m_186(var1, (float)Math.toDegrees(Math.atan2(-var2, var4)), 90.0F);
         }

         DigInput.set(true, false);
         this.m_197(var1.getBlockX() + 0.5, var1.getBlockZ() + 0.5);
         this.f_145 = true;
         return false;
      }
   }

   private static int m_44(ClientWorld var0, BlockPos var1) {
      int var2 = 0;

      while (var2 < 8 && m_214(var0, var1.down(var2))) {
         var2++;
      }

      return var2;
   }

   private void m_45(ClientWorld var1, ClientPlayerEntity var2, String var3, int var4) {
      this.m_182();
      int var5 = ++this.f_157 > 6 ? 1 : 0;
      int var6 = var2.getBlockX();
      int var7 = m_242(var2);
      int var8 = var2.getBlockZ();
      Direction var9 = null;
      int var10 = Integer.MAX_VALUE;
      int var11 = MathHelper.clamp(var7 - this.f_72.getInt(), 4, 12);

      for (Direction var15 : new Direction[]{
         this.tunnelDirection, this.tunnelDirection.rotateYClockwise(), this.tunnelDirection.rotateYCounterclockwise(), this.tunnelDirection.getOpposite()
      }) {
         for (int var16 = 1; var5 == 0 && var16 <= 16 && var16 < var10; var16++) {
            int var17 = var6 + var15.getOffsetX() * var16;
            int var18 = var8 + var15.getOffsetZ() * var16;
            if (!m_211(var1, var17, var18)
               || !m_66(var1, var17, var7, var18)
               || m_65(var1, var17, var7, var18) != 0
               || this.m_245(var1, new BlockPos(var17, var7 + 1, var18), var15)) {
               break;
            }

            if (var16 >= 2 && this.m_49(var1, var17, var7, var18, var11)) {
               var10 = var16;
               var9 = var15;
            }
         }
      }

      this.f_302 = 0;
      if (var9 != null) {
         this.f_242 = this.tunnelDirection;
         this.f_233 = var6;
         this.f_234 = var8;
         this.f_232 = var10;
         this.tunnelDirection = var9;
         this.state = TunnelFlyState.TUNNEL;
         this.f_137 = var7;
         this.f_138 = null;
         this.f_143 = 0;
         this.m_200();
         this.m_241(var2);
         String var26 = var9.getId();
         this.m_250("relocate", var3 + "; " + var10 + " blocks " + var26 + " (the nearest clear column)");
      } else {
         this.f_157 = 0;
         int var29 = var4 != Integer.MIN_VALUE && LivingEntity.canGlideWith(var2.getEquippedStack(EquipmentSlot.CHEST), EquipmentSlot.CHEST)
            ? this.m_47(var1, var6, var4, var8)
            : Integer.MIN_VALUE;
         if (var29 != Integer.MIN_VALUE) {
            this.f_302 = 1;
            this.f_303 = 0;
            this.f_305 = var6;
            this.f_306 = var8;
            this.f_307 = var29;
            this.m_241(var2);
            int var22 = var7 - var29;
            this.m_250("drop", var3 + "; no clear column: down it on the elytra, " + var22 + " blocks to " + var6 + " " + var29 + " " + var8);
         } else {
            this.f_309 = 24;
            this.f_310 = var6;
            this.f_311 = var8;
            this.state = TunnelFlyState.TUNNEL;
            this.f_137 = var7;
            this.f_138 = null;
            this.f_143 = 0;
            this.m_200();
            this.m_241(var2);
            this.f_150 = 14;
            String var24 = this.tunnelDirection.getId();
            this.m_250("wander", var3 + "; no clear column and no dry floor under the drop: on 24 blocks " + var24);
         }
      }
   }

   private boolean m_46(ClientPlayerEntity var1) {
      return (this.f_302 == 1 && var1.getBlockX() == this.f_305 && var1.getBlockZ() == this.f_306);
   }

   private int m_47(ClientWorld var1, int var2, int var3, int var4) {
      for (byte var5 = -1; var5 <= 1; var5 += 2) {
         for (byte var6 = -1; var6 <= 1; var6 += 2) {
            if (!m_211(var1, var2 + var5, var4 + var6)) {
               return Integer.MIN_VALUE;
            }
         }
      }

      int var9 = Integer.MIN_VALUE;

      for (int var10 = var3 - 1; var10 >= -64; var10--) {
         BlockState var7 = var1.getBlockState(this.f_346.set(var2, var10, var4));
         if (!var7.getFluidState().isEmpty()) {
            return Integer.MIN_VALUE;
         }

         if (!var7.getCollisionShape(var1, this.f_346).isEmpty()) {
            if (var7.isOf(Blocks.MAGMA_BLOCK) || var7.isOf(Blocks.POINTED_DRIPSTONE)) {
               return Integer.MIN_VALUE;
            }

            var9 = var10 + 1;
            break;
         }
      }

      if (var9 != Integer.MIN_VALUE && !this.m_244(var1, var2, var9, var4)) {
         for (int var11 = var3; var11 >= var9 + 2; var11--) {
            for (int var12 = -1; var12 <= 1; var12++) {
               for (int var8 = -1; var8 <= 1; var8++) {
                  if (!var1.getFluidState(this.f_346.set(var2 + var12, var11, var4 + var8)).isEmpty()) {
                     return Integer.MIN_VALUE;
                  }
               }
            }
         }

         return var9;
      } else {
         return Integer.MIN_VALUE;
      }
   }

   private boolean m_48(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      if (this.f_302 == 1) {
         if (var3.isOnGround()) {
            this.f_303 = 0;
            if (var3.getBlockX() != this.f_305 || var3.getBlockZ() != this.f_306 || m_242(var3) <= this.f_307) {
               this.f_302 = 0;
            }

            return false;
         }

         int var4 = m_65(var2, this.f_305, m_242(var3), this.f_306);
         if (++this.f_303 < 3 || var4 >= 0 && var4 <= 2 || var3.getVelocity().y > -0.08) {
            return false;
         }

         this.m_182();
         this.f_302 = 2;
         this.f_304 = this.f_308 = 0;
         this.f_312 = this.tunnelDirection.getPositiveHorizontalDegrees();
         String var10002 = String.format(Locale.ROOT, "%.2f", var3.getY());
         int var20 = this.f_307;
         String var21 = var10002;
         this.m_250("drop-open", "falling from y " + var21 + ", floor at y " + var20);
      }

      this.m_200();
      this.f_304++;
      this.m_241(var3);
      if (!var3.isOnGround() && !var3.isTouchingWater() && !var3.isInLava() && this.f_304 <= 1200) {
         Vec3d var30 = var3.getVelocity();
         if (!var3.isGliding() && var3.checkGliding()) {
            this.m_169(var3);
         }

         if (this.f_304 % 4 == 1) {
            int var5 = m_242(var3);
            int var6 = this.m_47(var2, this.f_305, var5, this.f_306);
            if (var6 != Integer.MIN_VALUE) {
               this.f_307 = var6;
            } else {
               int var7 = var3.getBlockX();
               int var8 = var3.getBlockZ();
               int var9 = Integer.MAX_VALUE;

               for (int var10 = -5; var10 <= 5; var10++) {
                  for (int var11 = -5; var11 <= 5; var11++) {
                     int var12 = Math.abs(var10) + Math.abs(var11);
                     if (var12 != 0 && var12 < var9) {
                        int var13 = this.m_47(var2, var7 + var10, var5, var8 + var11);
                        if (var13 != Integer.MIN_VALUE && var13 <= var5 - 2 - 2 * var12) {
                           var9 = var12;
                           this.f_305 = var7 + var10;
                           this.f_306 = var8 + var11;
                           this.f_307 = var13;
                        }
                     }
                  }
               }

               String var38;
               if (var9 == Integer.MAX_VALUE) {
                  var38 = "lava or water under it and no dry floor within 5 blocks";
               } else {
                  int var26 = this.f_306;
                  int var27 = this.f_307;
                  int var28 = this.f_305;
                  var38 = "lava or water under it: over to " + var28 + " " + var27 + " " + var26;
               }

               this.m_250("drop-wet", var38);
            }
         }

         if (this.f_308 == 1) {
            this.m_193(var3, var3.getYaw(), 90.0F);
            var1.interactionManager.interactItem(var3, Hand.MAIN_HAND);
            var3.swingHand(Hand.MAIN_HAND);
            this.f_308 = 2;
            return true;
         } else {
            if (this.f_308 == 0 && this.f_304 >= 5 && var30.y < -0.75 && var3.getY() - this.f_307 > 4.0) {
               int var31 = m_84(var3.getInventory(), Items.ENDER_PEARL);
               if (var31 >= 0 && !var3.getItemCooldownManager().isCoolingDown(var3.getInventory().getStack(var31))) {
                  var3.getInventory().setSelectedSlot(var31);
                  this.m_193(var3, var3.getYaw(), 90.0F);
                  this.f_308 = 1;
                  String var29 = String.format(Locale.ROOT, "%.2f", var30.y);
                  this.m_250("drop-pearl", "the elytra isn't open, falling at " + var29 + ": a pearl straight down");
                  return true;
               }
            }

            double var32 = this.f_305 + 0.5 - var3.getX();
            double var33 = this.f_306 + 0.5 - var3.getZ();
            double var34 = Math.sqrt(var32 * var32 + var33 * var33);
            double var35 = var34 > 1.5 ? 1.5 / var34 : 1.0;
            double var36 = var32 * var35 - var30.x * 6.0;
            double var15 = var33 * var35 - var30.z * 6.0;
            double var17 = Math.sqrt(var36 * var36 + var15 * var15);
            float var19 = var17 > 1.0E-6 ? MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-var36, var15)) - this.f_312) : 0.0F;
            if (var17 >= 0.4) {
               this.f_312 = this.f_312 + MathHelper.clamp(var19, -60.0F, 60.0F);
            } else {
               this.f_312 = this.f_312 + (float)(30.0 * (1.0 - 0.9 * (var17 / 0.4) * Math.cos(Math.toRadians(var19))));
            }

            this.f_312 = MathHelper.wrapDegrees(this.f_312);
            this.m_186(var3, this.f_312, var3.getY() - this.f_307 > 8.0 ? 25.0F : 0.0F);
            return true;
         }
      } else {
         String var37 = var3.isOnGround() ? "on the ground" : (var3.isInLava() ? "IN LAVA" : (var3.isTouchingWater() ? "in water" : "still in the air"));
         String var10003 = m_243(var3.getBlockPos());
         int var10004 = this.f_304;
         String var22 = String.format(Locale.ROOT, "%.1f", var3.getHealth());
         int var23 = var10004;
         String var24 = var10003;
         String var25 = var37;
         this.m_250("dropped", var25 + " at " + var24 + " after " + var23 + " ticks, health " + var22);
         this.f_302 = 0;
         this.f_157 = 0;
         this.f_143 = 0;
         return false;
      }
   }

   private boolean m_49(ClientWorld var1, int var2, int var3, int var4, int var5) {
      for (int var6 = var3 - 1; var6 >= var3 - var5; var6--) {
         BlockState var7 = var1.getBlockState(this.f_346.set(var2, var6, var4));
         if (!var7.getFluidState().isEmpty() || var7.getCollisionShape(var1, this.f_346).isEmpty()) {
            return false;
         }

         if (var7.getHardness(var1, this.f_346) < 0.0F) {
            break;
         }
      }

      for (int var8 = var3 - 1; var8 >= var3 - var5; var8 -= this.f_131 ? 2 : 1) {
         if (this.m_245(var1, new BlockPos(var2, var8, var4), this.tunnelDirection)) {
            return false;
         }
      }

      return true;
   }

   private void m_50(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      if (this.f_398 != 0) {
         this.m_97(var1, var3);
      } else if (this.f_402 != 0) {
         this.m_102(var1, var2, var3);
      } else {
         this.m_183(var3);
         if (this.f_395 != 0) {
            this.m_92(var2, var3);
         } else if (!this.m_231(var2, var3)) {
            int var4 = m_242(var3);
            if (var4 != this.f_137 && var3.isOnGround()) {
               this.f_137 = var4;
            }

            this.f_231++;
            if (this.f_309 > 0
               && this.f_232 == 0
               && var3.isOnGround()
               && Math.abs(var3.getBlockX() - this.f_310) + Math.abs(var3.getBlockZ() - this.f_311) >= this.f_309) {
               this.f_309 = 0;
               if (activeOreSimMiner == null && var4 > this.f_72.getInt()) {
                  this.m_182();
                  this.m_200();
                  this.state = TunnelFlyState.DESCEND;
                  this.m_241(var3);
                  String var21 = m_243(var3.getBlockPos());
                  this.m_250("wandered", "down again from " + var21);
                  return;
               }
            }

            if (this.f_232 > 0) {
               if (Math.abs(var3.getBlockX() - this.f_233) + Math.abs(var3.getBlockZ() - this.f_234) >= this.f_232 && var3.isOnGround()) {
                  this.f_232 = 0;
                  this.tunnelDirection = this.f_242;
                  this.m_182();
                  this.m_200();
                  this.state = activeOreSimMiner != null ? TunnelFlyState.TUNNEL : TunnelFlyState.DESCEND;
                  this.m_241(var3);
                  this.m_250("relocated", "");
                  return;
               }
            } else {
               if (var3.isOnGround() && this.f_395 == 0) {
                  for (int var5 = 1; var5 <= 14; var5++) {
                     int var6 = var3.getBlockX() + this.tunnelDirection.getOffsetX() * var5;
                     int var7 = var3.getBlockZ() + this.tunnelDirection.getOffsetZ() * var5;
                     if (!this.m_85(var2, var6, this.f_137, var7) || this.m_75(var2, var6, this.f_137, var7, this.tunnelDirection)) {
                        if (this.m_87(var2, var3, var5)) {
                           return;
                        }
                        break;
                     }
                  }
               }

               if (activeOreSimMiner != null ? this.m_51(var2, var3) : this.m_54(var2, var3)) {
                  return;
               }
            }

            if (this.f_138 != null) {
               this.m_179(var1, var2, var3);
               if (this.f_138 == null && this.f_131 && this.f_143 <= 3) {
                  this.f_143 = 0;
               }

               if (this.f_138 != null || this.f_143 > 0) {
                  return;
               }
            }

            if (this.m_239(var3)) {
               this.m_241(var3);
            }

            if (++this.f_144 > 200) {
               String var22 = m_243(var3.getBlockPos());
               this.m_220("Stuck tunneling at " + var22 + ".");
            } else if (this.f_143 > 0) {
               this.f_143--;
            } else if (var3.isOnGround()) {
               if (!var2.getNonSpectatingEntities(FallingBlockEntity.class, var3.getBoundingBox().expand(4.0)).isEmpty()) {
                  this.m_241(var3);
               } else {
                  int var46 = var3.getBlockX();
                  int var47 = var3.getBlockZ();
                  int var48 = var46 + this.tunnelDirection.getOffsetX();
                  int var8 = var47 + this.tunnelDirection.getOffsetZ();
                  if (!m_211(var2, var48, var8)) {
                     this.m_241(var3);
                  } else {
                     if (this.f_136 > 0) {
                        this.f_136--;
                     } else if (this.f_232 == 0 && this.f_135 < 24) {
                        int var9 = 0;

                        for (int var10 = 1; var10 <= 6 && var9 == 0; var10++) {
                           if (this.m_75(
                              var2,
                              var46 + this.tunnelDirection.getOffsetX() * var10,
                              this.f_137,
                              var47 + this.tunnelDirection.getOffsetZ() * var10,
                              this.tunnelDirection
                           )) {
                              var9 = var10;
                           }
                        }

                        if (var9 > 0) {
                           List var52 = this.m_78(var2, var3, var9);
                           BlockPos var11 = this.m_99(var2, var46, this.f_137, var47, var9);
                           int var12 = this.m_88(var2, var3, var9, false) ? 55 : Integer.MAX_VALUE;
                           int var13 = var11 != null && this.m_96(var2, var3, var11, false) ? 26 : Integer.MAX_VALUE;
                           int var14 = var52 != null ? var52.size() * 10 : Integer.MAX_VALUE;
                           int var15 = this.m_101(var2, var3, var9, false) ? this.f_283 * 24 : Integer.MAX_VALUE;
                           int var16 = Math.min(Math.min(var12, var13), Math.min(var14, var15));
                           if (var16 < Integer.MAX_VALUE) {
                              String var10003 = m_4(var12);
                              String var10004 = m_4(var13);
                              String var10005 = m_4(var14);
                              String var10006;
                              if (var52 != null) {
                                 int var23 = var52.size();
                                 var10006 = " (" + var23 + " steps)";
                              } else {
                                 var10006 = "";
                              }

                              String var10007 = m_4(var15);
                              String var10008;
                              if (var15 < Integer.MAX_VALUE) {
                                 int var24 = this.f_283;
                                 var10008 = " (" + var24 + " blocks)";
                              } else {
                                 var10008 = "";
                              }

                              String var25 = var10008;
                              String var26 = var10007;
                              String var27 = var10006;
                              String var28 = var10005;
                              String var29 = var10004;
                              String var30 = var10003;
                              this.m_250(
                                 "choose",
                                 var9 + " ahead; ticks: jump " + var30 + ", pearl " + var29 + ", round " + var28 + var27 + ", bridge " + var26 + var25
                              );
                              if (var16 == var12 && this.m_87(var2, var3, var9)) {
                                 return;
                              }

                              if (var16 == var13 && this.m_95(var2, var3, var11)) {
                                 return;
                              }

                              if (var16 == var15 && this.m_100(var2, var3, var9)) {
                                 return;
                              }
                           }

                           if (var52 != null) {
                              this.f_135++;
                              this.f_151 = null;
                              this.f_152 = null;
                              this.f_192 = this.tunnelDirection;
                              this.m_113(var3, var52, false);
                              int var32 = var52.size();
                              this.m_250("sidestep", "lava/water/drop " + var9 + " ahead; round it at this height in " + var32 + " steps");
                              return;
                           }

                           if (this.m_77(var2, var3, var9)) {
                              return;
                           }

                           this.f_136 = 40;
                        }
                     }

                     if (this.m_74(var2, var48, var8)) {
                        Direction var51 = this.tunnelDirection;
                        Direction var55 = null;

                        for (Direction var67 : new Direction[]{var51.rotateYClockwise(), var51.rotateYCounterclockwise(), var51.getOpposite()}) {
                           this.tunnelDirection = var67;
                           int var73 = var46 + var67.getOffsetX();
                           int var77 = var47 + var67.getOffsetZ();
                           if (m_211(var2, var73, var77) && !this.m_74(var2, var73, var77)) {
                              var55 = var67;
                              break;
                           }
                        }

                        this.tunnelDirection = var51;
                        if (var55 != null) {
                           String var84 = var51.getId();
                           String var37 = var55.getId();
                           String var38 = var84;
                           this.m_250("turn", "lava/water/bedrock/drop ahead; " + var38 + " -> " + var37);
                           this.tunnelDirection = var55;
                        } else if (this.f_339++ >= 6 || !this.m_73(var2, var3)) {
                           int var35 = this.f_137;
                           this.m_220("Lava, water, bedrock or a drop ahead and to both sides at " + var48 + " " + var35 + " " + var8 + ".");
                        }
                     } else {
                        if (this.f_232 == 0
                           && (
                              m_213(var2, new BlockPos(var48, this.f_137 + 1, var8))
                                 || m_213(
                                    var2, new BlockPos(var48 + this.tunnelDirection.getOffsetX(), this.f_137 + 1, var8 + this.tunnelDirection.getOffsetZ())
                                 )
                           )) {
                           for (Direction var59 : new Direction[]{this.tunnelDirection.rotateYClockwise(), this.tunnelDirection.rotateYCounterclockwise()}) {
                              int var62;
                              for (var62 = 0; var62 < 4; var62++) {
                                 int var65 = var46 + var59.getOffsetX() * (var62 + 1);
                                 int var68 = var47 + var59.getOffsetZ() * (var62 + 1);
                                 if (!m_211(var2, var65, var68) || !m_212(var2, var65, this.f_137, var68) || m_65(var2, var65, this.f_137, var68) != 0) {
                                    break;
                                 }
                              }

                              if (var62 >= 4
                                 && !this.f_193.contains(BlockPos.asLong(var46 + var59.getOffsetX() * 3, 0, var47 + var59.getOffsetZ() * 3))
                                 && !this.f_193.contains(BlockPos.asLong(var46 + var59.getOffsetX() * 4, 0, var47 + var59.getOffsetZ() * 4))) {
                                 String var10002 = var59.getId();
                                 String var85 = this.tunnelDirection.getId();
                                 String var39 = var59.getId();
                                 String var40 = var85;
                                 String var41 = var10002;
                                 this.m_250("turn", "rock ahead, the tunnel goes on to the " + var41 + "; " + var40 + " -> " + var39);
                                 this.tunnelDirection = var59;
                                 this.f_150 = 14;
                                 return;
                              }
                           }
                        }

                        BlockPos var50 = new BlockPos(var48, this.f_137, var8);
                        BlockPos var54 = var50.up();
                        boolean var57 = this.f_131 && this.f_231 <= 4;
                        Predicate<BlockPos> var60 = pos -> this.m_262(var2, var57, pos);
                        BlockPos var63 = var60.test(var54) ? var54 : (!this.f_131 && var60.test(var50) ? var50 : null);
                        boolean var66 = this.f_131 && var60.test(var50);
                        if (var63 == null && this.f_131 && !var66) {
                           int var69 = var48 + this.tunnelDirection.getOffsetX();
                           int var74 = var8 + this.tunnelDirection.getOffsetZ();
                           BlockPos var17 = new BlockPos(var69, this.f_137 + 1, var74);
                           if (m_211(var2, var69, var74) && var60.test(var17) && !this.m_74(var2, var69, var74)) {
                              var63 = var17;
                           }
                        }

                        if (var63 == null && var66) {
                           BlockPos var70 = new BlockPos(var46, this.f_137 + 2, var47);
                           BlockPos var75 = new BlockPos(var48, this.f_137 + 2, var8);
                           BlockPos var78 = var60.test(var70) ? var70 : (var60.test(var75) ? var75 : null);
                           if (var78 != null && !this.m_245(var2, var78, this.tunnelDirection)) {
                              BlockAim var18 = m_71(var2, var3, var78, this.tunnelDirection);
                              if (var18 != null && !this.m_184(var3)) {
                                 String var42 = m_243(var78);
                                 this.m_250("dig", var42 + " the roof over a step up");
                                 this.m_176(var78, var18.face(), var18.yaw(), var18.pitch());
                                 return;
                              }
                           }
                        }

                        if (var63 != null) {
                           BlockAim var72 = this.m_70(var2, var3, this.f_131 ? 10.0F : 35.0F, var63, this.f_131 ? this.tunnelDirection.getOpposite() : null);
                           if (var72 == null) {
                              this.m_111(var3, var46 + 0.5, var47 + 0.5);
                           } else if (!this.m_184(var3)) {
                              this.m_185(var3, this.tunnelDirection, var46, var47);
                              String var83 = m_243(var63);
                              String var44 = this.tunnelDirection.getId();
                              String var45 = var83;
                              this.m_250("dig", var45 + " heading " + var44);
                              this.m_176(var63, var72.face(), this.tunnelDirection.getPositiveHorizontalDegrees(), var72.pitch());
                              if (!this.f_316) {
                                 this.m_179(var1, var2, var3);
                              }
                           }
                        } else {
                           boolean var71 = this.f_75.is("Run");
                           if (activeOreSimMiner == null
                              && this.f_232 == 0
                              && this.f_321 >= this.f_195
                              && var3.isOnGround()
                              && (var71 || LivingEntity.canGlideWith(var3.getEquippedStack(EquipmentSlot.CHEST), EquipmentSlot.CHEST))) {
                              int var76 = 0;

                              Direction var79;
                              for (var79 = this.tunnelDirection.rotateYClockwise(); var76 < 48; var76++) {
                                 int var80 = var46 + this.tunnelDirection.getOffsetX() * (var76 + 1);
                                 int var19 = var47 + this.tunnelDirection.getOffsetZ() * (var76 + 1);
                                 if (!this.m_85(var2, var80, this.f_137, var19)
                                    || m_214(var2, this.f_346.set(var80, this.f_137 + 3, var19))
                                       && m_214(var2, this.f_346.set(var80, this.f_137 + 4, var19))
                                       && m_214(var2, this.f_346.set(var80, this.f_137 + 5, var19))
                                    || m_60(var2, var80, this.f_137, var19, var79.getOffsetX(), var79.getOffsetZ())
                                          + m_60(var2, var80, this.f_137, var19, -var79.getOffsetX(), -var79.getOffsetZ())
                                       > 5) {
                                    break;
                                 }
                              }

                              if ((var71 ? var76 >= 12 : var76 >= 6 && estimateFlyTicks(var76) < estimateRunTicks(var76))
                                 && !this.f_149
                                    .contains(
                                       BlockPos.asLong(
                                          var46 + this.tunnelDirection.getOffsetX() * Math.min(var76, 10),
                                          this.f_137,
                                          var47 + this.tunnelDirection.getOffsetZ() * Math.min(var76, 10)
                                       )
                                    )
                                 && !this.f_149
                                    .contains(
                                       BlockPos.asLong(var46 + this.tunnelDirection.getOffsetX() * 3, this.f_137, var47 + this.tunnelDirection.getOffsetZ() * 3)
                                    )) {
                                 for (int var81 = 0; var81 <= var76; var81++) {
                                    for (int var82 = -2; var82 <= 2; var82++) {
                                       for (int var20 = -2; var20 <= 2; var20++) {
                                          this.f_341
                                             .remove(
                                                m_159(
                                                   var46 + this.tunnelDirection.getOffsetX() * var81 + var79.getOffsetX() * var82 + 0.5,
                                                   this.f_137 + var20 + 0.5,
                                                   var47 + this.tunnelDirection.getOffsetZ() * var81 + var79.getOffsetZ() * var82 + 0.5
                                                )
                                             );
                                       }
                                    }
                                 }

                                 this.m_250(
                                    "fly-on",
                                    var71
                                       ? var76 + " blocks of open floor ahead: running it along the route"
                                       : String.format(
                                          Locale.ROOT,
                                          "%d blocks of open floor ahead: flying (%.0f ticks) beats running (%.0f)",
                                          var76,
                                          estimateFlyTicks(var76),
                                          estimateRunTicks(var76)
                                       )
                                 );
                                 this.f_151 = null;
                                 this.f_152 = null;
                                 this.m_122(var3);
                                 return;
                              }
                           }

                           if (var66) {
                              this.m_111(var3, var48 + 0.5, var8 + 0.5);
                           } else {
                              this.m_110(var3, var48, var8);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean m_51(ClientWorld var1, ClientPlayerEntity var2) {
      if (!var2.isOnGround() || ++this.f_150 % 5 != 0) {
         return false;
      } else if (var2.getVelocity().horizontalLengthSquared() > 0.0016) {
         this.f_150--;
         this.m_200();
         return true;
      } else if (OreSimMinerModule.isInValidOreSimRange(var2)) {
         this.f_370 = 0;
         if (!activeOreSimMiner.isOreSimReady()) {
            if (this.f_371++ % 100 == 0) {
               this.m_250("ore-wait", activeOreSimMiner.getOreSimStatusText());
            }

            this.m_200();
            return true;
         } else {
            BlockPos var3 = activeOreSimMiner.findNearestOre(var1, var2, this.f_368::contains);
            if (var3 == null) {
               return false;
            } else {
               int var4 = var2.getBlockX();
               int var5 = m_242(var2);
               int var6 = var2.getBlockZ();
               int var7 = var3.getX() - var4;
               int var8 = var3.getY() - var5;
               int var9 = var3.getZ() - var6;
               int var12 = Math.max(Math.abs(var7), Math.abs(var9));
               BlockPos var13 = var3;
               byte var14 = 1;
               if (var12 > 22 || Math.abs(var8) > 20) {
                  double var15 = Math.min(var12 > 22 ? (double)22 / var12 : 1.0, Math.abs(var8) > 20 ? (double)20 / Math.abs(var8) : 1.0);
                  var13 = new BlockPos(var4 + (int)Math.round(var7 * var15), var5 + (int)Math.round(var8 * var15), var6 + (int)Math.round(var9 * var15));
                  var14 = 0;
               }

               var13 = new BlockPos(var13.getX(), Math.max(var13.getY(), var1.getBottomY() + 1), var13.getZ());
               TunnelBore var27 = new TunnelBore(var13, Axis.X, var13.getX(), var13.getX(), 1);
               List var16 = this.m_68(var1, var2, var27);
               int var17 = var16 != null ? 1 : 0;
               if (var16 == null) {
                  var16 = this.m_52(var2, var13);
               }

               if (var16 != null && !var16.isEmpty()) {
                  this.f_151 = var27;
                  this.f_152 = var13;
                  this.f_330 = true;
                  this.f_331 = 0;
                  this.f_408 = 0;
                  this.f_366 = var3;
                  this.f_367 = (var14 != 0);
                  if (Math.abs(var7) >= Math.abs(var9) && var7 != 0) {
                     this.tunnelDirection = var7 > 0 ? Direction.EAST : Direction.WEST;
                  } else if (var9 != 0) {
                     this.tunnelDirection = var9 > 0 ? Direction.SOUTH : Direction.NORTH;
                  }

                  this.m_113(var2, var16, false);
                  String var28 = m_243(var3);
                  String var10003;
                  if (var14 != 0) {
                     var10003 = "";
                  } else {
                     String var20 = m_243(var13);
                     var10003 = " (on the way: " + var20 + ")";
                  }

                  int var10004 = var16.size();
                  String var10005;
                  if (var17 != 0) {
                     int var21 = RemoteTunnelPlannerClient.lastPlannedNodeCount;
                     var10005 = " (planner, " + var21 + " cells)";
                  } else {
                     var10005 = " (straight)";
                  }

                  String var22 = var10005;
                  int var23 = var10004;
                  String var24 = var10003;
                  String var25 = var28;
                  this.m_250("ore-target", var25 + var24 + " steps " + var23 + var22);
                  return true;
               } else {
                  this.f_368.add(var3.asLong());
                  String var10002 = m_243(var3);
                  String var18 = this.f_336;
                  String var19 = var10002;
                  this.m_250("ore-none", "no way to " + var19 + ": " + var18);
                  return false;
               }
            }
         }
      } else if (this.f_370 >= 5) {
         this.m_238("Still under 175,000 out after 5 /rtp's: OreSim is wrong here.");
         return true;
      } else {
         this.f_370++;
         this.m_226("under 175,000 out: OreSim is wrong here");
         return true;
      }
   }

   private List m_52(ClientPlayerEntity var1, BlockPos var2) {
      ArrayList var3 = new ArrayList();
      int var4 = var1.getBlockX();
      int var5 = m_242(var1);
      int var6 = var1.getBlockZ();
      if (var2.getY() < var5) {
         var3.add(new TunnelStep(var4, var2.getY(), var6, true));
         var5 = var2.getY();
      }

      for (; (var4 != var2.getX() || var6 != var2.getZ()) && var3.size() < 80; var3.add(new TunnelStep(var4, var5, var6, false))) {
         if (var4 != var2.getX()) {
            var4 += Integer.signum(var2.getX() - var4);
         } else {
            var6 += Integer.signum(var2.getZ() - var6);
         }

         if (var5 < var2.getY()) {
            var5++;
         }
      }

      return var3;
   }

   private void m_53(ClientPlayerEntity var1, boolean var2, String var3) {
      ClientWorld var4 = MinecraftClient.getInstance().world;
      BlockPos var5 = this.f_366;
      this.f_366 = null;
      this.f_151 = null;
      this.f_152 = null;
      if (var5 != null && var4 != null && activeOreSimMiner != null) {
         if (var4.getBlockState(var5).isAir()) {
            activeOreSimMiner.markOreMined(var5.asLong());
            this.f_369 = this.f_321;
            String var10002 = m_243(var5);
            int var6 = activeOreSimMiner.oresMinedCount;
            String var7 = var10002;
            this.m_250("ore-mined", var7 + " (" + var6 + " this run)");
         } else if (!var2 || this.f_367) {
            this.f_368.add(var5.asLong());
            this.m_250("ore-giveup", m_243(var5) + (var2 ? ": still there" : ": " + var3));
         }
      }

      this.m_121(var1);
      this.f_150 = 4;
   }

   private boolean m_54(ClientWorld var1, ClientPlayerEntity var2) {
      if (!var2.isOnGround() || ++this.f_150 % 15 != 0) {
         return false;
      } else if (var2.getVelocity().horizontalLengthSquared() > 0.0016) {
         this.f_150--;
         this.m_200();
         return true;
      } else {
         TunnelBore var3 = this.m_57(var1, var2);
         if (var3 == null && ++this.f_171 >= 3) {
            this.f_171 = 0;
            var3 = this.m_55(var1, var2);
         }

         if (var3 == null) {
            return false;
         } else {
            int var4 = var3.cell().getY() - m_242(var2);
            if (var4 >= 2 && var4 <= 14 && this.f_119.get() && this.f_408 < 3) {
               PlayerInventory var5 = var2.getInventory();
               int var6 = m_81(var5);
               int var7 = var6 < 0 ? 0 : var5.getStack(var6).getCount();
               if (var7 < var4 && m_83(var5) > var7) {
                  this.f_408++;
                  this.supplyManager.triggerImmediateCheck();
                  this.f_150 = 14;
                  int var39 = m_83(var5);
                  String var13 = m_243(var3.cell());
                  int var15 = var39;
                  this.m_250("blocks-to-hotbar", var7 + " in the hotbar, a stack of " + var15 + " in the inventory; " + var4 + " up to " + var13);
                  return true;
               }
            }

            this.f_235 = false;
            List var32 = this.m_68(var1, var2, var3);
            int var33 = var32 != null ? 1 : 0;
            if (this.f_374) {
               return false;
            } else {
               if (var32 == null) {
                  var32 = var3.cell().getY() > m_242(var2) ? this.m_62(var2, var3) : this.m_67(var2, var3);
               }

               this.f_373 = 0;
               if (var3.cell().getY() > m_242(var2)) {
                  List var34 = this.m_107(var1, var2, var3);
                  int var8 = var3.cell().getY() - m_242(var2);
                  if (var34 == null || var32 != null && (var34.size() - 2) * 5 + var8 * 13 >= var32.size() * 14) {
                     if (var34 == null) {
                        this.m_250("pillar-none", this.f_336);
                     }
                  } else {
                     var32 = var34;
                     this.f_407 = 0;
                     int var17 = var34.size() - 2;
                     this.m_250("pillar", var8 + " up by placed blocks, " + var17 + " blocks' walk to the spot");
                  }
               }

               if (var32 == null || var32.size() >= 14) {
                  int var35 = var3.axis() == Axis.X ? 1 : 0;

                  for (int var11 : new int[]{0, 2, -2, 4, -4}) {
                     int var12 = (var35 != 0 ? var3.cell().getX() : var3.cell().getZ()) + var11;
                     if (var12 > var3.lo()
                        && var12 < var3.hi()
                        && this.m_95(
                           var1,
                           var2,
                           var35 != 0
                              ? new BlockPos(var12, var3.cell().getY(), var3.cell().getZ())
                              : new BlockPos(var3.cell().getX(), var3.cell().getY(), var12)
                        )) {
                        return true;
                     }
                  }
               }

               if (var32 == null) {
                  String var37 = m_243(var3.cell());
                  String var38 = String.valueOf(var3.axis());
                  int var40 = m_242(var2);
                  String var19 = this.f_336;
                  int var20 = var40;
                  String var21 = var38;
                  String var22 = var37;
                  this.m_250("cut-none", "no corridor to " + var22 + " axis " + var21 + " from y " + var20 + ": " + var19);
                  this.m_120(var3.cell());
                  return false;
               } else {
                  this.f_151 = var3;
                  this.f_152 = var3.cell();
                  this.f_330 = false;
                  this.f_331 = 0;
                  this.f_408 = 0;
                  this.m_113(var2, var32, false);
                  String var10002 = m_243(var3.cell());
                  String var10003 = String.valueOf(var3.axis());
                  int var10004 = var3.hi() - var3.lo() + 1;
                  int var10005 = var32.size();
                  String var10006;
                  if (var33 != 0) {
                     long var23 = RemoteTunnelPlannerClient.lastPlanDurationMs;
                     int var25 = RemoteTunnelPlannerClient.lastPlannedNodeCount;
                     var10006 = " (planner, " + var25 + " cells looked at in " + var23 + " ms)";
                  } else {
                     String var26 = this.f_336;
                     var10006 = " (fixed shape; " + var26 + ")";
                  }

                  String var27 = var10006;
                  int var28 = var10005;
                  int var29 = var10004;
                  String var30 = var10003;
                  String var31 = var10002;
                  this.m_250("acquire", "target " + var31 + " axis " + var30 + " run " + var29 + " steps " + var28 + var27);
                  return true;
               }
            }
         }
      }
   }

   private TunnelBore m_55(ClientWorld var1, ClientPlayerEntity var2) {
      int var3 = var2.getBlockX();
      int var4 = m_242(var2);
      int var5 = var2.getBlockZ();
      int var6 = Math.max(-60, var4 - 20);
      int var7 = Math.min(Math.max(-40, var4), var4 + 20);
      ArrayList<long[]> var8 = new ArrayList<>();

      for (int var9 = -18; var9 <= 18; var9++) {
         for (int var10 = -18; var10 <= 18; var10++) {
            int var11 = var3 + var9;
            int var12 = var5 + var10;
            if (m_211(var1, var11, var12)) {
               long var13 = (long)var9 * var9 + (long)var10 * var10;

               for (int var15 = var6; var15 <= var7; var15++) {
                  long var16 = var15 - var4;
                  if (var13 + var16 * var16 >= 9L
                     && m_212(var1, var11, var15, var12)
                     && m_215(var1, this.f_346.set(var11, var15 - 1, var12))
                     && m_214(var1, this.f_346.set(var11, var15 + 2, var12))
                     && !this.f_149.contains(BlockPos.asLong(var11, var15, var12))
                     && !this.f_341.contains(m_159(var11, var15, var12))
                     && !this.f_94.contains(m_159(var11, var15, var12))) {
                     int var18 = m_60(var1, var11, var15, var12, 1, 0) + m_60(var1, var11, var15, var12, -1, 0);
                     int var19 = m_60(var1, var11, var15, var12, 0, 1) + m_60(var1, var11, var15, var12, 0, -1);
                     if (Math.min(var18, var19) <= 3 && !this.m_244(var1, var11, var15, var12)) {
                        var8.add(new long[]{var13 + var16 * var16 * 3L, var11, var15, var12});
                     }
                  }
               }
            }
         }
      }

      var8.sort(TunnelFlyModule::m_261);
      this.f_168.blockedCells = this.f_94;
      ArrayList<long[]> var40 = new ArrayList<>();

      for (long[] var42 : var8) {
         if (var40.size() >= 8) {
            break;
         }

         int var43 = 0;

         for (long[] var14 : var40) {
            var43 |= Math.abs(var14[1] - var42[1]) + Math.abs(var14[2] - var42[2]) + Math.abs(var14[3] - var42[3]) < 5L ? 1 : 0;
         }

         if (var43 == 0) {
            var40.add(var42);
            int var45 = (int)var42[1];
            int var46 = (int)var42[2];
            int var47 = (int)var42[3];
            int var48 = this.f_168.probeTunnelFrom(var1, var45, var46, var47, this.f_341);
            if (var48 >= 24) {
               if (this.m_56(var1, this.f_168)) {
                  int var17 = this.f_372;
                  int var49 = 0;

                  while (
                     var49 < this.f_168.pathLength
                        && var49 < 30
                        && Math.abs(this.f_168.getPathX(var49) - var3) + Math.abs(this.f_168.getPathZ(var49) - var5)
                           < Math.abs(this.f_168.getPathY(var49) - var4) + 1
                  ) {
                     var49++;
                  }

                  int var50 = this.f_168.getPathX(var49);
                  int var20 = this.f_168.getPathY(var49);
                  int var21 = this.f_168.getPathZ(var49);
                  int var22 = Math.min(this.f_168.pathLength, var49 + 1);
                  int var23 = Math.max(0, var49 - 1);
                  int var24 = Math.abs(this.f_168.getPathX(var22) - this.f_168.getPathX(var23))
                        >= Math.abs(this.f_168.getPathZ(var22) - this.f_168.getPathZ(var23))
                     ? 1
                     : 0;
                  int var25 = var24 != 0 ? var50 : var21;
                  int var31 = this.f_168.pathLength;
                  this.m_250(
                     "passage",
                     var48
                        + " blocks of unflown floor from "
                        + var45
                        + " "
                        + var46
                        + " "
                        + var47
                        + "; in at "
                        + var50
                        + " "
                        + var20
                        + " "
                        + var21
                        + "; "
                        + var17
                        + " of 12 cells in a row dug-shaped, "
                        + var31
                        + " cells to its far end"
                  );
                  return new TunnelBore(new BlockPos(var50, var20, var21), var24 != 0 ? Axis.X : Axis.Z, var25 - 2, var25 + 2, 3);
               }

               int var26 = this.f_372;
               this.m_250(
                  "passage-cave",
                  var48
                     + " blocks of floor from "
                     + var45
                     + " "
                     + var46
                     + " "
                     + var47
                     + ", but no stretch of it is shaped like a dug tunnel (best "
                     + var26
                     + " of 12 cells in a row)"
               );
            }
         }
      }

      return null;
   }

   private boolean m_56(ClientWorld var1, TunnelRoutePlanner var2) {
      int var3 = Math.min(var2.pathLength, 40);
      boolean[] var4 = new boolean[var3 + 1];

      for (int var5 = 0; var5 <= var3; var5++) {
         int var6 = Math.max(0, var5 - 1);
         int var7 = Math.min(var3, var5 + 1);
         int var8 = var2.getPathX(var7) - var2.getPathX(var6);
         int var9 = var2.getPathZ(var7) - var2.getPathZ(var6);
         int var10 = Math.abs(var8) >= Math.abs(var9) ? 1 : 0;
         var4[var5] = this.m_61(var1, var2.getPathX(var5), var2.getPathY(var5), var2.getPathZ(var5), var10 != 0 ? 0 : 1, var10 != 0 ? 1 : 0, 3);
      }

      this.f_372 = 0;

      for (int var11 = 0; var11 + 11 <= var3; var11++) {
         int var12 = 0;

         for (int var13 = var11; var13 < var11 + 12; var13++) {
            if (var4[var13]) {
               var12++;
            }
         }

         this.f_372 = Math.max(this.f_372, var12);
      }

      return (this.f_372 >= 9);
   }

   private TunnelBore m_57(ClientWorld var1, ClientPlayerEntity var2) {
      int var3 = var2.getBlockX();
      int var4 = m_242(var2);
      int var5 = var2.getBlockZ();
      int var6 = Math.max(-60, var4 - 20);
      int var7 = Math.min(Math.max(-40, var4), var4 + 20);
      TunnelBore var8 = null;
      double var9 = Double.MAX_VALUE;

      for (int var11 = -18; var11 <= 18; var11++) {
         for (int var12 = -18; var12 <= 18; var12++) {
            int var13 = var3 + var11;
            int var14 = var5 + var12;
            if (m_211(var1, var13, var14)) {
               double var15 = Math.sqrt((double)var11 * var11 + (double)var12 * var12);

               for (int var17 = var6; var17 <= var7; var17++) {
                  double var18 = var15 + 1.7 * Math.abs(var17 - var4) + 1.0;
                  if (!(var18 / 40.0 >= var9)
                     && m_212(var1, var13, var17, var14)
                     && m_215(var1, this.f_346.set(var13, var17 - 1, var14))
                     && !this.f_149.contains(BlockPos.asLong(var13, var17, var14))
                     && !this.f_341.contains(m_159(var13, var17, var14))
                     && !this.f_94.contains(m_159(var13, var17, var14))) {
                     TunnelBore var20 = this.m_58(var1, var13, var17, var14);
                     if (var20 != null && !this.m_244(var1, var20.cell().getX(), var17, var20.cell().getZ()) && this.m_59(var20) >= 8) {
                        double var21 = var18 / Math.min(40, var20.hi() - var20.lo() + 1);
                        if (!(var21 >= var9)) {
                           int var23 = var20.axis() == Axis.X ? 1 : 0;
                           int var24 = Math.max(
                              this.m_156(var23 != 0 ? var20.lo() - 160 : var20.cell().getX(), var23 != 0 ? var20.cell().getZ() : var20.lo() - 160),
                              this.m_156(var23 != 0 ? var20.hi() + 160 : var20.cell().getX(), var23 != 0 ? var20.cell().getZ() : var20.hi() + 160)
                           );
                           if (var24 == 0) {
                              if (this.f_235) {
                                 continue;
                              }

                              var21 += 100000.0;
                              if (var21 >= var9) {
                                 continue;
                              }
                           }

                           var9 = var21;
                           var8 = var20;
                        }
                     }
                  }
               }
            }
         }
      }

      return var8;
   }

   private TunnelBore m_58(ClientWorld var1, int var2, int var3, int var4) {
      for (int var5 = 0; var5 <= 1; var5++) {
         int var6 = 1 - var5;
         int var7 = m_60(var1, var2, var3, var4, -var6, -var5);
         int var8 = m_60(var1, var2, var3, var4, var6, var5);
         int var9 = var7 + var8 + 1;
         if (var9 >= 3 && var9 <= 7) {
            int var10 = var2 + var6 * ((var8 - var7) / 2);
            int var11 = var4 + var5 * ((var8 - var7) / 2);
            if (this.m_61(var1, var10, var3, var11, var6, var5, var9)) {
               int var12 = 0;
               int var13 = 0;
               int var14 = 1;
               int var15 = 1;

               for (byte var16 = -1; var16 <= 1; var16 += 2) {
                  for (int var17 = 1; var17 <= 24; var17++) {
                     int var18 = var10 + var5 * var17 * var16;
                     int var19 = var11 + var6 * var17 * var16;
                     if (!m_211(var1, var18, var19)
                        || !m_212(var1, var18, var3, var19)
                        || !var1.getFluidState(this.f_346.set(var18, var3 - 1, var19)).isEmpty()
                        || m_214(var1, this.f_346.set(var18, var3 - 1, var19)) && m_44(var1, new BlockPos(var18, var3 - 1, var19)) >= 2
                        || m_214(var1, this.f_346.set(var18, var3 + 3, var19)) && m_214(var1, this.f_346.set(var18, var3 + 4, var19))) {
                        break;
                     }

                     var15++;
                     if (this.m_61(var1, var18, var3, var19, var6, var5, var9)) {
                        var14++;
                     }

                     if (var16 < 0) {
                        var12 = var17;
                     } else {
                        var13 = var17;
                     }
                  }
               }

               if (var9 == 3 ? var15 >= 12 && var14 * 4 >= var15 * 3 : var15 >= 16 && var14 * 10 >= var15 * 9) {
                  int var20 = var5 == 1 ? var10 : var11;
                  return new TunnelBore(new BlockPos(var10, var3, var11), var5 == 1 ? Axis.X : Axis.Z, var20 - var12, var20 + var13, var9);
               }
            }
         }
      }

      return null;
   }

   private int m_59(TunnelBore var1) {
      int var2 = var1.axis() == Axis.X ? 1 : 0;
      int var3 = 0;

      for (int var4 = var1.lo(); var4 <= var1.hi(); var4++) {
         if (!this.f_341.contains(m_159(var2 != 0 ? var4 : var1.cell().getX(), var1.cell().getY(), var2 != 0 ? var1.cell().getZ() : var4))
            && !this.f_94.contains(m_159(var2 != 0 ? var4 : var1.cell().getX(), var1.cell().getY(), var2 != 0 ? var1.cell().getZ() : var4))) {
            var3++;
         }
      }

      return var3;
   }

   private static int m_60(ClientWorld var0, int var1, int var2, int var3, int var4, int var5) {
      int var6 = 0;

      while (var6 < 7 && m_212(var0, var1 + var4 * (var6 + 1), var2, var3 + var5 * (var6 + 1))) {
         var6++;
      }

      return var6;
   }

   private boolean m_61(ClientWorld var1, int var2, int var3, int var4, int var5, int var6, int var7) {
      int var8 = m_60(var1, var2, var3, var4, -var5, -var6) + m_60(var1, var2, var3, var4, var5, var6) + 1;
      return (Math.abs(var8 - var7) <= 1 && m_214(var1, this.f_346.set(var2, var3 + 2, var4)) && !m_214(var1, this.f_346.set(var2, var3 + 3, var4)));
   }

   private List m_62(ClientPlayerEntity var1, TunnelBore var2) {
      int var3 = var2.axis() == Axis.X ? 1 : 0;
      int var4 = var1.getBlockX();
      int var5 = m_242(var1);
      int var6 = var1.getBlockZ();
      int var7 = var2.cell().getY();
      int var8 = var3 != 0 ? var4 : var6;
      int var9 = var3 != 0 ? var6 : var4;
      int var10 = var3 != 0 ? var2.cell().getZ() : var2.cell().getX();
      int var11 = Math.max(1, var2.wide() / 2);
      int var12 = var9 >= var10 ? 1 : -1;
      int var13 = var10 + var12 * (var11 + 3);
      if (Math.abs(var9 - var10) <= var11
         && (var8 < var2.lo() || var8 > var2.hi())
         && Math.abs((var8 < var2.lo() ? var2.lo() - 1 : var2.hi() + 1) - var8) >= var7 - var5) {
         int var14 = var8 < var2.lo() ? 1 : -1;
         int var15 = var8 < var2.lo() ? var2.lo() - 1 : var2.hi() + 1;
         int var16 = var5;
         int var17 = var8;

         ArrayList var18;
         for (var18 = new ArrayList();
            var17 != var15;
            var18.add(var3 != 0 ? new TunnelStep(var17, var16, var6, false) : new TunnelStep(var4, var16, var17, false))
         ) {
            var17 += var14;
            if (Math.abs(var15 - var17) < var7 - var5) {
               var16++;
            }
         }

         for (int var19 = 0; var19 < 2; var19++) {
            var17 += var14;
            var18.add(var3 != 0 ? new TunnelStep(var17, var7, var6, false) : new TunnelStep(var4, var7, var17, false));
         }

         if (var16 == var7 && var18.size() <= 60 && this.m_63(var1, var18) && this.m_64(var18)) {
            return var18;
         }
      }

      ArrayList var22 = new ArrayList();
      int var23 = var5;
      int var24 = var8;
      int var25 = var9;
      if (Math.abs(var9 - var10) <= var11 + 2 && var7 - var5 <= 3 && var5 - 2 >= -60) {
         var23 = var5 - 2;
         var22.add(new TunnelStep(var4, var23, var6, true));
      }

      for (; var25 != var13; var22.add(var3 != 0 ? new TunnelStep(var24, var23, var25, false) : new TunnelStep(var25, var23, var24, false))) {
         var25 += Integer.signum(var13 - var25);
         if (Math.abs(var25 - var10) >= var11 + 3 && var23 < var7) {
            var23++;
         }
      }

      int var26 = var8 <= (var2.lo() + var2.hi()) / 2 ? 1 : -1;
      byte var27 = 1;

      while (var23 < var7) {
         var24 += var26;
         if (var27 == 0) {
            var23++;
         }

         var27 = 0;
         var22.add(var3 != 0 ? new TunnelStep(var24, var23, var25, false) : new TunnelStep(var25, var23, var24, false));
      }

      int var20 = MathHelper.clamp(var24, var2.lo() + 1, var2.hi() - 1);

      while (var24 != var20) {
         var24 += Integer.signum(var20 - var24);
         var22.add(var3 != 0 ? new TunnelStep(var24, var23, var25, false) : new TunnelStep(var25, var23, var24, false));
      }

      while (var25 != var10) {
         var25 -= var12;
         var22.add(var3 != 0 ? new TunnelStep(var24, var23, var25, false) : new TunnelStep(var25, var23, var24, false));
      }

      String var10001;
      if (var22.size() > 40) {
         int var21 = var22.size();
         var10001 = var21 + " steps";
      } else {
         var10001 = !this.m_63(var1, var22) ? "lava or water by the stairs" : (!this.m_64(var22) ? "nothing to walk on" : "");
      }

      this.f_336 = var10001;
      return this.f_336.isEmpty() ? var22 : null;
   }

   private boolean m_63(ClientPlayerEntity var1, List<TunnelStep> var2) {
      ClientWorld var3 = MinecraftClient.getInstance().world;
      int var4 = var1.getBlockX();
      int var5 = m_242(var1);
      int var6 = var1.getBlockZ();

      for (TunnelStep var8 : var2) {
         if (var8.shaft()) {
            for (int var9 = var5 - 1; var9 > var8.y(); var9 -= 2) {
               BlockPos var10 = new BlockPos(var8.x(), var9, var8.z());
               if (this.m_245(var3, var10, this.tunnelDirection) || this.m_245(var3, var10, this.tunnelDirection.rotateYClockwise())) {
                  return false;
               }
            }
         } else if (!var8.pillar()) {
            int var12 = var8.x() - var4;
            int var13 = var8.z() - var6;
            Direction var11 = var12 > 0
               ? Direction.EAST
               : (var12 < 0 ? Direction.WEST : (var13 > 0 ? Direction.SOUTH : (var13 < 0 ? Direction.NORTH : this.tunnelDirection)));
            if (this.m_245(var3, new BlockPos(var8.x(), var8.y() + 1, var8.z()), var11)) {
               return false;
            }
         }

         var4 = var8.x();
         var5 = var8.y();
         var6 = var8.z();
      }

      return true;
   }

   private boolean m_64(List<TunnelStep> var1) {
      ClientWorld var2 = MinecraftClient.getInstance().world;

      for (TunnelStep var4 : var1) {
         if (this.f_227.contains(BlockPos.asLong(var4.x(), var4.y(), var4.z()))) {
            return false;
         }

         if (!var4.shaft() && !var4.pillar()) {
            int var5 = m_65(var2, var4.x(), var4.y(), var4.z());
            if (var5 < 0 || var5 >= 2 || !m_66(var2, var4.x(), var4.y(), var4.z())) {
               return false;
            }
         }
      }

      return true;
   }

   private static int m_65(ClientWorld var0, int var1, int var2, int var3) {
      Mutable var4 = new Mutable();

      for (int var5 = 0; var5 <= 3; var5++) {
         BlockState var6 = var0.getBlockState(var4.set(var1, var2 - 1 - var5, var3));
         if (!var6.getFluidState().isEmpty()) {
            return -1;
         }

         if (!var6.getCollisionShape(var0, var4).isEmpty()) {
            return var5;
         }
      }

      return -1;
   }

   private static boolean m_66(ClientWorld var0, int var1, int var2, int var3) {
      Mutable var4 = new Mutable();

      for (int var5 = 0; var5 <= 2; var5++) {
         BlockState var6 = var0.getBlockState(var4.set(var1, var2 + var5, var3));
         if (!var6.isAir() && var6.getFluidState().isEmpty() && !var6.getCollisionShape(var0, var4).isEmpty() && var6.getHardness(var0, var4) < 0.0F) {
            return false;
         }
      }

      return true;
   }

   private List m_67(ClientPlayerEntity var1, TunnelBore var2) {
      int var3 = var2.axis() == Axis.X ? 1 : 0;
      int var4 = var1.getBlockX();
      int var5 = m_242(var1);
      int var6 = var1.getBlockZ();
      int var7 = var2.cell().getY();
      int var8 = var3 != 0 ? var4 : var6;
      int var9 = var3 != 0 ? var6 : var4;
      int var10 = var3 != 0 ? var2.cell().getZ() : var2.cell().getX();
      int var11 = Math.max(1, var2.wide() / 2);
      if (Math.abs(var9 - var10) <= var11 && var5 - var7 >= 2 && (var8 < var2.lo() || var8 > var2.hi())) {
         int var12 = var8 < var2.lo() ? 1 : -1;
         int var13 = var8 < var2.lo() ? var2.lo() - 1 : var2.hi() + 1;
         ArrayList var14 = new ArrayList();
         int var15 = var5;
         int var16 = var8;

         while (var16 != var13) {
            var16 += var12;
            var14.add(var3 != 0 ? new TunnelStep(var16, var15, var6, false) : new TunnelStep(var4, var15, var16, false));
         }

         while (var15 - var7 >= 2) {
            var15 -= 2;
            var14.add(var3 != 0 ? new TunnelStep(var16, var15, var6, true) : new TunnelStep(var4, var15, var16, true));
         }

         for (int var17 = 0; var17 < 2; var17++) {
            var16 += var12;
            var14.add(var3 != 0 ? new TunnelStep(var16, var7, var6, false) : new TunnelStep(var4, var7, var16, false));
         }

         if (var14.size() <= 60 && this.m_63(var1, var14) && this.m_64(var14)) {
            return var14;
         }
      }

      int[] var33 = Math.abs(var5 - var7) <= 1 ? new int[]{0, var11 + 2, -(var11 + 2), var11 + 3, -(var11 + 3)} : new int[]{0};

      for (int var37 : var33) {
         for (int var20 : new int[]{0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5, 6, -6, 7, -7, 8, -8, 9, -9, 10, -10}) {
            int var21 = MathHelper.clamp(var8, var2.lo() + 1, var2.hi() - 1) + var20;
            if (var21 > var2.lo() && var21 < var2.hi()) {
               int var22 = Math.abs(var21 - var8) + Math.abs(var10 - var9);
               ArrayList var23 = new ArrayList();
               int var24 = var4;
               int var25 = var5;
               int var26 = var6;
               int var27 = var9;
               if (var37 != 0 || var5 - var7 >= 2 && Math.abs(var9 - var10) <= var11 + 1) {
                  for (int var28 = var10 + (var37 != 0 ? var37 : (var9 >= var10 ? 1 : -1) * (var11 + 2));
                     var27 != var28;
                     var23.add(new TunnelStep(var24, var25, var26, false))
                  ) {
                     var27 += Integer.signum(var28 - var27);
                     if (var3 != 0) {
                        var26 = var27;
                     } else {
                        var24 = var27;
                     }
                  }
               }

               while (var25 - var7 >= 2) {
                  var25 -= 2;
                  var23.add(new TunnelStep(var24, var25, var26, true));
               }

               if (var7 - var25 > var22) {
                  this.f_336 = "too far up";
               } else {
                  for (int var39 = var8; var39 != var21; var23.add(new TunnelStep(var24, var25, var26, false))) {
                     var39 += Integer.signum(var21 - var39);
                     if (var7 > var25) {
                        var25++;
                     }

                     if (var3 != 0) {
                        var24 = var39;
                     } else {
                        var26 = var39;
                     }
                  }

                  int var40 = var21 != var8 ? 1 : 0;

                  for (int var29 = var27; var29 != var10; var23.add(new TunnelStep(var24, var25, var26, false))) {
                     var29 += Integer.signum(var10 - var29);
                     if (var7 > var25 && var40 == 0) {
                        var25++;
                     }

                     var40 = 0;
                     if (var3 != 0) {
                        var26 = var29;
                     } else {
                        var24 = var29;
                     }
                  }

                  if (var23.size() <= 60) {
                     boolean var41 = this.m_63(var1, var23);
                     if (var41 && this.m_64(var23)) {
                        if (var37 != 0) {
                           String var10002 = m_243(var2.cell());
                           int var10003 = Math.abs(var37);
                           int var30 = var23.size();
                           int var31 = var10003;
                           String var32 = var10002;
                           this.m_250("round", "to " + var32 + " by a lane " + var31 + " to the side, " + var30 + " steps");
                        }

                        return var23;
                     }

                     this.f_336 = var41 ? "nothing to walk on" : "lava or water on the way";
                  }
               }
            }
         }
      }

      return null;
   }

   private List m_68(ClientWorld var1, ClientPlayerEntity var2, TunnelBore var3) {
      this.f_374 = false;
      if (this.f_131 && var1 != null && var3 != null) {
         int var4 = var3.axis() == Axis.X ? 1 : 0;
         int var5 = var4 != 0 ? var3.cell().getZ() : var3.cell().getX();
         int var6 = var3.cell().getY();
         int var7 = var3.lo() + 1;
         int var8 = var3.hi() - 1;
         if (var7 > var8) {
            var7 = var3.lo();
            var8 = var3.hi();
         }

         PathSolveResult var9 = RemoteTunnelPlannerClient.requestPlan(
            var1, var2.getBlockX(), m_242(var2), var2.getBlockZ(), (var4 != 0), var5, var6, var7, var8, this.tunnelDirection, 26, 24, 15000, this.f_227
         );
         if (!var9.answered()) {
            this.f_374 = true;
            this.f_336 = "the planner on the server did not answer";
            if (!this.f_375) {
               this.f_375 = true;
               long var14 = RemoteTunnelPlannerClient.lastPlanDurationMs;
               this.m_250("plan-wait", "the planner did not answer (" + var14 + " ms); no cut-in until it does");
               ModuleChat.send(this, ModuleChat.body().text("The tunnel planner on Petey's server did not answer. Waiting for it."));
            }

            return null;
         } else {
            this.f_375 = false;
            List<PlannerMove> var10 = var9.moves();
            if (var10 != null && !var10.isEmpty() && var10.size() <= 80) {
               ArrayList var11 = new ArrayList();

               for (PlannerMove var13 : var10) {
                  var11.add(new TunnelStep(var13.x(), var13.y(), var13.z(), var13.shaft()));
               }

               return var11;
            } else {
               String var10001;
               if (var10 == null) {
                  int var16 = RemoteTunnelPlannerClient.lastPlannedNodeCount;
                  var10001 = "the planner found no way (" + var16 + " cells)";
               } else {
                  int var17 = var10.size();
                  var10001 = "the planner's way is " + var17 + " steps";
               }

               this.f_336 = var10001;
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private boolean m_69(ClientWorld var1, ClientPlayerEntity var2, String var3) {
      if (!this.f_160 && this.f_151 != null && this.f_373 < 3 && var2.isOnGround()) {
         List var4 = this.m_68(var1, var2, this.f_151);
         if (var4 == null) {
            return false;
         } else {
            this.f_373++;
            String var10003 = m_243(var2.getBlockPos());
            int var10004 = var4.size();
            int var5 = RemoteTunnelPlannerClient.lastPlannedNodeCount;
            int var6 = var10004;
            String var7 = var10003;
            this.m_250("acquire-replan", var3 + "; planned again from " + var7 + ": " + var6 + " steps (" + var5 + " cells)");
            this.m_113(var2, var4, false);
            return true;
         }
      } else {
         return false;
      }
   }

   private BlockAim m_70(ClientWorld var1, ClientPlayerEntity var2, float var3, BlockPos var4, Direction var5) {
      float var6 = this.tunnelDirection.getPositiveHorizontalDegrees();
      Vec3d var7 = var2.getEyePos();
      Vec3d var8 = var7.add(Vec3d.fromPolar(var3, var6).multiply(var2.getBlockInteractionRange()));
      BlockHitResult var9 = var1.raycast(new RaycastContext(var7, var8, ShapeType.OUTLINE, FluidHandling.NONE, var2));
      if (var9 instanceof BlockHitResult
         && var9.getType() == Type.BLOCK
         && var9.getBlockPos().equals(var4)
         && (var5 == null || var9.getSide() == var5)
         && m_172(var2, var4, var6, var3)) {
         return new BlockAim(var9.getSide(), var6, var3);
      } else {
         BlockAim var10 = m_170(var1, var2, var4);
         if (var10 == null || Direction.fromHorizontalDegrees(var10.yaw()) != this.tunnelDirection) {
            return null;
         } else if (var5 != null && var10.face() != var5) {
            return null;
         } else {
            return var5 != null && var5.getAxis().isHorizontal() && Math.abs(var10.pitch()) > 35.0F ? null : var10;
         }
      }
   }

   private static BlockAim m_71(ClientWorld var0, ClientPlayerEntity var1, BlockPos var2, Direction var3) {
      Vec3d var4 = Vec3d.ofCenter(var2);
      Vec3d var5 = var1.getEyePos();
      if (var2.getX() == MathHelper.floor(var5.x) && var2.getZ() == MathHelper.floor(var5.z) && var2.getY() > var5.y) {
         BlockHitResult var6 = var0.raycast(
            new RaycastContext(var5, var5.add(0.0, var1.getBlockInteractionRange(), 0.0), ShapeType.OUTLINE, FluidHandling.NONE, var1)
         );
         if (var6 instanceof BlockHitResult && var6.getType() == Type.BLOCK && var6.getBlockPos().equals(var2)) {
            return new BlockAim(var6.getSide(), var3.getPositiveHorizontalDegrees(), -90.0F);
         }
      }

      double var23 = -var3.getOffsetX() * 0.5;
      double var8 = -var3.getOffsetZ() * 0.5;
      Vec3d[] var10 = new Vec3d[]{
         var4.add(var23, 0.0, var8), var4.add(var23, 0.3, var8), var4.add(var23, -0.3, var8), var4.add(0.0, -0.5, 0.0), var4.add(0.0, 0.5, 0.0)
      };

      for (Vec3d var14 : var10) {
         Vec3d var15 = var14.subtract(var5);
         double var16 = Math.hypot(var15.x, var15.z);
         float var18 = var16 < 0.2 ? var3.getPositiveHorizontalDegrees() : (float)Math.toDegrees(Math.atan2(-var15.x, var15.z));
         if (Direction.fromHorizontalDegrees(var18) == var3) {
            float var19 = (float)(-Math.toDegrees(Math.atan2(var15.y, var16)));
            Vec3d var20 = var5.add(Vec3d.fromPolar(var19, var18).multiply(var1.getBlockInteractionRange()));
            BlockHitResult var21 = var0.raycast(new RaycastContext(var5, var20, ShapeType.OUTLINE, FluidHandling.NONE, var1));
            if (var21 instanceof BlockHitResult && var21.getType() == Type.BLOCK && var21.getBlockPos().equals(var2)) {
               return new BlockAim(var21.getSide(), var18, var19);
            }
         }
      }

      return null;
   }

   private boolean m_72(BlockPos var1) {
      if (this.f_376 != null && this.f_377 != null) {
         int var2 = var1.getX() - this.f_376.getX();
         int var3 = var1.getY() - this.f_376.getY();
         int var4 = var1.getZ() - this.f_376.getZ();
         if (Math.abs(var3) > 1) {
            return false;
         } else {
            return this.f_377.getAxis() == Axis.X ? (var2 == 0 && Math.abs(var4) <= 1) : (var4 == 0 && Math.abs(var2) <= 1);
         }
      } else {
         return false;
      }
   }

   private boolean m_73(ClientWorld var1, ClientPlayerEntity var2) {
      int var3 = var2.getBlockX();
      int var4 = m_242(var2);
      int var5 = var2.getBlockZ();

      for (Direction var9 : new Direction[]{
         this.tunnelDirection, this.tunnelDirection.rotateYClockwise(), this.tunnelDirection.rotateYCounterclockwise(), this.tunnelDirection.getOpposite()
      }) {
         ArrayList var10 = new ArrayList();

         for (int var11 = 1; var11 <= 3; var11++) {
            int var12 = var3 + var9.getOffsetX() * var11;
            int var13 = var5 + var9.getOffsetZ() * var11;
            if (!m_211(var1, var12, var13)
               || !m_215(var1, new BlockPos(var12, var4 + var11 - 1, var13))
               || !m_66(var1, var12, var4 + var11, var13)
               || this.f_227.contains(BlockPos.asLong(var12, var4 + var11, var13))
               || this.m_245(var1, new BlockPos(var12, var4 + var11 + 1, var13), var9)) {
               break;
            }

            var10.add(new TunnelStep(var12, var4 + var11, var13, false));
         }

         if (var10.size() >= 3) {
            this.f_151 = null;
            this.f_152 = null;
            this.m_113(var2, var10, false);
            String var14 = var9.getId();
            this.m_250("step-up", "boxed in; three steps up " + var14);
            return true;
         }
      }

      return false;
   }

   private boolean m_74(ClientWorld var1, int var2, int var3) {
      return this.m_75(var1, var2, this.f_137, var3, this.tunnelDirection);
   }

   private boolean m_75(ClientWorld var1, int var2, int var3, int var4, Direction var5) {
      Direction var6 = var5.rotateYClockwise();

      for (int var7 = this.f_131 ? -1 : 0; var7 <= (this.f_131 ? 1 : 0); var7++) {
         for (int var8 = 0; var8 <= (this.f_131 ? 2 : 1); var8++) {
            BlockPos var9 = new BlockPos(var2 + var6.getOffsetX() * var7, var3 + var8, var4 + var6.getOffsetZ() * var7);
            BlockState var10 = var1.getBlockState(var9);
            if (!var10.getFluidState().isEmpty() || !var10.isAir() && var10.getHardness(var1, var9) < 0.0F) {
               return true;
            }

            if (m_216(var1, var9)) {
               return true;
            }
         }
      }

      return (m_65(var1, var2, var3, var4) < 0);
   }

   private boolean m_76(ClientWorld var1, int var2, int var3, int var4, Direction var5, int var6) {
      for (int var7 = 1; var7 <= var6; var7++) {
         int var8 = var2 + var5.getOffsetX() * var7;
         int var9 = var4 + var5.getOffsetZ() * var7;
         if (!m_211(var1, var8, var9)) {
            return (var7 > 4);
         }

         if (this.m_75(var1, var8, var3, var9, var5)) {
            return false;
         }
      }

      return true;
   }

   private boolean m_77(ClientWorld var1, ClientPlayerEntity var2, int var3) {
      int var4 = var2.getBlockX();
      int var5 = m_242(var2);
      int var6 = var2.getBlockZ();
      if (!var2.isOnGround()) {
         return false;
      } else {
         for (int var10 : new int[]{3, -2, 5, -4, 7, -6, 9, -8, -10}) {
            int var11 = var5 + var10;
            if (var11 <= -40 && var11 >= -60) {
               if (var10 > 0) {
                  for (Direction var31 : new Direction[]{
                     this.tunnelDirection, this.tunnelDirection.rotateYClockwise(), this.tunnelDirection.rotateYCounterclockwise()
                  }) {
                     ArrayList var32 = new ArrayList();

                     for (int var33 = 1; var33 <= var10; var33++) {
                        int var35 = var4 + var31.getOffsetX() * var33;
                        int var38 = var6 + var31.getOffsetZ() * var33;
                        if (!m_211(var1, var35, var38)
                           || !m_215(var1, new BlockPos(var35, var5 + var33 - 1, var38))
                           || !m_66(var1, var35, var5 + var33, var38)
                           || this.f_227.contains(BlockPos.asLong(var35, var5 + var33, var38))
                           || this.m_245(var1, new BlockPos(var35, var5 + var33 + 1, var38), var31)) {
                           break;
                        }

                        var32.add(new TunnelStep(var35, var5 + var33, var38, false));
                     }

                     if (var32.size() >= var10) {
                        int var34 = var4 + var31.getOffsetX() * var10;
                        int var36 = var6 + var31.getOffsetZ() * var10;
                        if (this.m_76(var1, var34, var11, var36, this.tunnelDirection, 10 + (var31 == this.tunnelDirection ? 0 : var3))) {
                           String var10004;
                           if (var31 == this.tunnelDirection) {
                              var10004 = "";
                           } else {
                              String var22 = var31.getId();
                              var10004 = ", by steps to the " + var22;
                           }

                           String var23 = var10004;
                           this.m_109(var2, var32, "over it: up " + var10 + var23, var3);
                           return true;
                        }
                     }
                  }
               } else {
                  for (int var15 : new int[]{0, 3}) {
                     int var16 = var4 - this.tunnelDirection.getOffsetX() * var15;
                     int var17 = var6 - this.tunnelDirection.getOffsetZ() * var15;
                     if (var15 <= 0 || m_212(var1, var16, var5, var17)) {
                        byte var18 = 0;

                        for (int var19 = var5 - 1; var19 > var11 - 1 && var18 == 0; var19 -= 2) {
                           var18 = (this.m_245(var1, new BlockPos(var16, var19, var17), this.tunnelDirection)) ? (byte)1 : (byte)0;
                        }

                        if (var18 == 0) {
                           byte var37 = 1;

                           for (int var20 = 1; var20 <= -var10 + 1 && var37 != 0; var20++) {
                              var37 = (m_215(var1, new BlockPos(var16, var5 - var20, var17))) ? (byte)1 : (byte)0;
                           }

                           if (var37 != 0 && this.m_76(var1, var16, var11, var17, this.tunnelDirection, 10 + var15 + var3)) {
                              ArrayList var39 = new ArrayList();

                              for (int var21 = 1; var21 <= var15; var21++) {
                                 var39.add(
                                    new TunnelStep(
                                       var4 - this.tunnelDirection.getOffsetX() * var21, var5, var6 - this.tunnelDirection.getOffsetZ() * var21, false
                                    )
                                 );
                              }

                              for (byte var40 = -2; var40 >= var10; var40 -= 2) {
                                 var39.add(new TunnelStep(var16, var5 + var40, var17, true));
                              }

                              int var10003 = -var10;
                              String var26 = var15 > 0 ? ", from " + var15 + " blocks back" : "";
                              int var27 = var10003;
                              this.m_109(var2, var39, "under it: down " + var27 + var26, var3);
                              return true;
                           }
                        }
                     }
                  }
               }
            }
         }

         return false;
      }
   }

   private List m_78(ClientWorld var1, ClientPlayerEntity var2, int var3) {
      if (!var2.isOnGround()) {
         return null;
      } else {
         int var5 = var3 + 48;
         int var6 = 3 + var5 + 1;
         int var8 = var2.getBlockX();
         int var9 = m_242(var2);
         int var10 = var2.getBlockZ();
         Direction var11 = this.tunnelDirection;
         Direction var12 = var11.rotateYClockwise();
         Direction[] var13 = new Direction[]{var11, var12, var11.getOpposite(), var12.getOpposite()};
         int[] var14 = new int[]{1, 0, -1, 0};
         int[] var15 = new int[]{0, 1, 0, -1};
         int var16 = var6 * 29 * 4;
         float[] var17 = new float[var16];
         int[] var18 = new int[var16];
         Arrays.fill(var17, Float.MAX_VALUE);
         Arrays.fill(var18, -1);
         byte[] var19 = new byte[var16];
         PriorityQueue var20 = new PriorityQueue<>(TunnelFlyModule::m_260);

         for (int var21 = 0; var21 < 4; var21++) {
            int var22 = 404 + var21;
            var17[var22] = var21 == 0 ? 0.0F : 4.0F;
            var20.add(new float[]{var17[var22], var22});
         }

         int var36 = -1;

         while (!var20.isEmpty()) {
            float[] var37 = (float[])var20.poll();
            int var23 = (int)var37[1];
            if (!(var37[0] > var17[var23])) {
               int var24 = var23 & 3;
               int var25 = var23 >> 2;
               int var26 = var25 / 29 - 3;
               int var27 = var25 % 29 - 14;
               if (var27 == 0 && var26 > var3 && var18[var23] >= 0) {
                  int var28 = var8 + var11.getOffsetX() * (var26 + 1);
                  int var29 = var10 + var11.getOffsetZ() * (var26 + 1);
                  if (this.m_79(var1, var28, var9, var29, var11)) {
                     var36 = var23;
                     break;
                  }
               }

               for (int var43 = 0; var43 < 4; var43++) {
                  int var44 = var26 + var14[var43];
                  int var30 = var27 + var15[var43];
                  if (var44 >= -3 && var44 <= var5 && var30 >= -14 && var30 <= 14) {
                     int var31 = ((var44 + 3) * 29 + var30 + 14) * 4 + var43;
                     int var32 = var8 + var11.getOffsetX() * var44 + var12.getOffsetX() * var30;
                     int var33 = var10 + var11.getOffsetZ() * var44 + var12.getOffsetZ() * var30;
                     if (var19[var31] == 0) {
                        if (this.m_79(var1, var32, var9, var33, var13[var43])) {
                           byte var10002 = 1;
                        }

                        var19[var31] = 2;
                     }

                     if (var19[var31] == 1) {
                        boolean var34 = m_212(var1, var32, var9, var33);
                        float var35 = var37[0] + (var34 ? 5.0F : 10.0F) + (var43 != var24 ? 4.0F : 0.0F);
                        if (var35 < var17[var31]) {
                           var17[var31] = var35;
                           var18[var31] = var23;
                           var20.add(new float[]{var35, var31});
                        }
                     }
                  }
               }
            }
         }

         if (var36 < 0) {
            return null;
         } else {
            ArrayList var38 = new ArrayList();

            for (int var39 = var36; var18[var39] >= 0; var39 = var18[var39]) {
               int var40 = var39 >> 2;
               int var41 = var40 / 29 - 3;
               int var42 = var40 % 29 - 14;
               var38.add(
                  0,
                  new TunnelStep(
                     var8 + var11.getOffsetX() * var41 + var12.getOffsetX() * var42,
                     var9,
                     var10 + var11.getOffsetZ() * var41 + var12.getOffsetZ() * var42,
                     false
                  )
               );
            }

            return !var38.isEmpty() && var38.size() <= 90 ? var38 : null;
         }
      }
   }

   private boolean m_79(ClientWorld var1, int var2, int var3, int var4, Direction var5) {
      if (!m_211(var1, var2, var4) || this.f_227.contains(BlockPos.asLong(var2, var3, var4))) {
         return false;
      } else if (m_65(var1, var2, var3, var4) != 0 || !m_66(var1, var2, var3, var4)) {
         return false;
      } else if (!this.m_246(var1, var2, var3, var4) && !this.m_246(var1, var2, var3 + 1, var4) && !this.m_246(var1, var2, var3 + 2, var4)) {
         int var6 = !m_213(var1, new BlockPos(var2, var3, var4))
               && !m_213(var1, new BlockPos(var2, var3 + 1, var4))
               && !m_213(var1, new BlockPos(var2, var3 + 2, var4))
            ? 0
            : 1;
         if (var6 != 0
            ? !this.m_245(var1, new BlockPos(var2, var3 + 1, var4), var5)
            : !m_216(var1, new BlockPos(var2, var3, var4)) && !m_216(var1, new BlockPos(var2, var3 + 1, var4))) {
            Direction var7 = var5.rotateYClockwise();

            for (byte var8 = -1; var8 <= 1; var8 += 2) {
               int var9 = var2 + var7.getOffsetX() * var8;
               int var10 = var4 + var7.getOffsetZ() * var8;
               if (var1.getFluidState(this.f_346.set(var9, var3 - 1, var10)).isIn(FluidTags.LAVA)
                  || var1.getFluidState(this.f_346.set(var9, var3, var10)).isIn(FluidTags.LAVA)) {
                  return false;
               }
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private double m_80(ClientPlayerEntity var1) {
      return var1.getX() * this.tunnelDirection.getOffsetX() + var1.getZ() * this.tunnelDirection.getOffsetZ();
   }

   private static int m_81(PlayerInventory var0) {
      int var1 = -1;

      for (int var2 = 0; var2 < PlayerInventory.getHotbarSize(); var2++) {
         if (m_82(var0.getStack(var2), 2808150275659398534L) && (var1 < 0 || var0.getStack(var2).getCount() > var0.getStack(var1).getCount())) {
            var1 = var2;
         }
      }

      return var1;
   }

   private static boolean m_82(ItemStack var0, long var1) {
      return (var0.getItem() instanceof BlockItem var3 && f_394.contains(var3.getBlock()));
   }

   private static int m_83(PlayerInventory var0) {
      int var1 = 0;

      for (int var2 = 0; var2 < 36; var2++) {
         if (m_82(var0.getStack(var2), 2808150275659398534L)) {
            var1 = Math.max(var1, var0.getStack(var2).getCount());
         }
      }

      return var1;
   }

   private static int m_84(PlayerInventory var0, Item var1) {
      for (int var2 = 0; var2 < PlayerInventory.getHotbarSize(); var2++) {
         if (var0.getStack(var2).isOf(var1)) {
            return var2;
         }
      }

      return -1;
   }

   private boolean m_85(ClientWorld var1, int var2, int var3, int var4) {
      return (m_211(var1, var2, var4)
            && m_212(var1, var2, var3, var4)
            && m_214(var1, this.f_346.set(var2, var3 + 2, var4))
            && m_65(var1, var2, var3, var4) == 0
            && !m_216(var1, new BlockPos(var2, var3, var4)));
   }

   private boolean m_86(ClientWorld var1, int var2, int var3, int var4) {
      if (m_211(var1, var2, var4) && m_212(var1, var2, var3, var4) && m_65(var1, var2, var3, var4) == 0) {
         if (!m_216(var1, new BlockPos(var2, var3, var4)) && !m_216(var1, new BlockPos(var2, var3 + 1, var4))) {
            for (Direction var8 : f_58) {
               if (m_65(var1, var2 + var8.getOffsetX(), var3, var4 + var8.getOffsetZ()) < 0) {
                  return false;
               }
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean m_87(ClientWorld var1, ClientPlayerEntity var2, int var3) {
      return this.m_88(var1, var2, var3, true);
   }

   private boolean m_88(ClientWorld var1, ClientPlayerEntity var2, int var3, boolean var4) {
      int var5 = var2.getBlockX();
      int var6 = this.f_137;
      int var7 = var2.getBlockZ();
      int var8 = this.tunnelDirection.getOffsetX();
      int var9 = this.tunnelDirection.getOffsetZ();
      if (this.f_420.contains(BlockPos.asLong(var5 + var8 * var3, var6, var7 + var9 * var3))) {
         return false;
      } else {
         for (int var10 = var3 - 1; var10 >= var3 - 4; var10--) {
            if (!this.m_85(var1, var5 + var8 * var10, var6, var7 + var9 * var10)) {
               return false;
            }
         }

         int var31 = 0;
         byte var11 = 0;
         boolean var12 = LivingEntity.canGlideWith(var2.getEquippedStack(EquipmentSlot.CHEST), EquipmentSlot.CHEST);

         int var13;
         for (var13 = var12 ? 16 : 3; var31 <= var13; var31++) {
            int var14 = var5 + var8 * (var3 + var31);
            int var15 = var7 + var9 * (var3 + var31);
            if (this.m_85(var1, var14, var6, var15)) {
               break;
            }

            for (int var16 = 0; var16 <= 2; var16++) {
               if (!m_214(var1, this.f_346.set(var14, var6 + var16, var15))) {
                  return false;
               }
            }

            for (int var34 = 1; var34 <= 4; var34++) {
               var11 = (byte)(var11 | (var1.getFluidState(this.f_346.set(var14, var6 - var34, var15)).isIn(FluidTags.LAVA) ? 1 : 0));
            }
         }

         if (var31 != 0 && var31 <= var13) {
            int var32 = this.tunnelDirection.getAxis() == Axis.X ? var5 + var8 * var3 : var7 + var9 * var3;
            double var33 = (double)(var32 + (var8 + var9 < 0 ? 1 : 0)) * (var8 + var9);
            int var17 = var31 > (var11 != 0 ? 2 : 3) ? 1 : 0;
            int var18 = 3;
            if (var17 != 0) {
               double var19 = this.tunnelDirection.getAxis() == Axis.X ? var7 + 0.5 : var5 + 0.5;
               double var21 = this.m_89(var1, var2, var33 - 0.45, var19, 0);
               double var23 = this.m_89(var1, var2, var33 - 0.45, var19, 1);
               double var25 = Math.min(var21, var23) - 0.45 - var31;
               if (var21 < 0.0 || var23 < 0.0 || var25 < (var11 != 0 ? 2.5 : 1.5)) {
                  return false;
               }

               if (var4) {
                  this.f_392 = var21;
               }

               var18 = (int)Math.ceil(Math.max(var21, var23) - 0.2 - var31) + 2;
            }

            for (int var35 = 0; var35 < var18; var35++) {
               if (!this.m_85(var1, var5 + var8 * (var3 + var31 + var35), var6, var7 + var9 * (var3 + var31 + var35))) {
                  return false;
               }
            }

            if (!var4) {
               return true;
            } else {
               this.f_409 = var33;
               this.f_397 = var31;
               this.f_389 = (var17 != 0);
               this.f_390 = false;
               this.f_395 = 1;
               this.f_396 = 0;
               this.f_414 = false;
               this.f_410 = this.m_80(var2);
               this.m_182();
               String var10003 = var11 != 0 ? "lava" : "water or a hole";
               String var27 = var17 != 0
                  ? String.format(Locale.ROOT, "an elytra jump over it (worked out to carry %.1f)", this.f_392)
                  : "a sprint jump over it";
               String var29 = var10003;
               this.m_250("leap", var31 + " blocks of " + var29 + " " + var3 + " ahead: " + var27);
               return true;
            }
         } else {
            return false;
         }
      }
   }

   private double m_89(ClientWorld var1, ClientPlayerEntity var2, double var3, double var5, int var7) {
      int var8 = this.tunnelDirection.getAxis() == Axis.X ? 1 : 0;
      int var9 = this.tunnelDirection.getOffsetX() + this.tunnelDirection.getOffsetZ();
      float var10 = this.tunnelDirection.getPositiveHorizontalDegrees();
      double var13 = this.f_137;
      double var15 = 0.47000000000000003;
      double var17 = 0.42;
      double var11 = var3 + var15;
      var13 += var17;
      var15 *= 0.546;
      var17 = (var17 - 0.08) * 0.98;
      if (!this.m_91(var1, var2, (var8 != 0), var9, var11, var5, var13, 1.8)) {
         return -1.0;
      } else {
         for (int var19 = 0; var19 < var7; var19++) {
            var15 += 0.02548;
            var11 += var15;
            var13 += var17;
            var15 *= 0.91;
            var17 = (var17 - 0.08) * 0.98;
            if (!this.m_91(var1, var2, (var8 != 0), var9, var11, var5, var13, 1.8)) {
               return -1.0;
            }
         }

         double[] var30 = new double[]{var8 != 0 ? var15 * var9 : 0.0, var17, var8 != 0 ? 0.0 : var15 * var9};

         for (int var20 = 0; var20 < 70; var20++) {
            if (Math.abs(var30[1]) < 0.003) {
               var30[1] = 0.0;
            }

            PeteysElyBounce.glide(var30, var10, -6.0F);
            double var21 = var20 == 0 ? 1.8 : 0.6;
            Box var23 = m_90((var8 != 0), var9, var11, var5, var13, var21);
            double var24 = VoxelShapes.calculateMaxOffset(Axis.Y, var23, var1.getBlockCollisions(var2, var23.stretch(0.0, var30[1], 0.0)), var30[1]);
            var13 += var24;
            if (var24 != var30[1]) {
               if (var30[1] < 0.0) {
                  return Math.abs(var13 - this.f_137) < 0.01 ? var11 - var3 : -1.0;
               }

               var30[1] = 0.0;
            }

            var11 += var8 != 0 ? var30[0] * var9 : var30[2] * var9;
            if (!this.m_91(var1, var2, (var8 != 0), var9, var11, var5, var13, var21)) {
               return -1.0;
            }
         }

         return -1.0;
      }
   }

   private static Box m_90(boolean var0, int var1, double var2, double var4, double var6, double var8) {
      double var10 = var0 ? var2 * var1 : var4;
      double var12 = var0 ? var4 : var2 * var1;
      return new Box(var10 - 0.3, var6, var12 - 0.3, var10 + 0.3, var6 + var8, var12 + 0.3);
   }

   private boolean m_91(ClientWorld var1, ClientPlayerEntity var2, boolean var3, int var4, double var5, double var7, double var9, double var11) {
      Box var13 = m_90(var3, var4, var5, var7, var9, var11);
      return (m_211(var1, MathHelper.floor(var13.minX), MathHelper.floor(var13.minZ)) && var1.isSpaceEmpty(var2, var13) && !this.m_247(var1, var13));
   }

   private void m_92(ClientWorld var1, ClientPlayerEntity var2) {
      double var3 = this.m_80(var2);
      double var5 = this.f_409 - var3;
      double var7 = var3 - this.f_410;
      this.f_410 = var3;
      double var9 = this.tunnelDirection.getAxis() == Axis.X ? var2.getBlockZ() + 0.5 : var2.getBlockX() + 0.5;
      double var11 = this.tunnelDirection.getAxis() == Axis.X ? var2.getX() + this.tunnelDirection.getOffsetX() * 6.0 : var9;
      double var13 = this.tunnelDirection.getAxis() == Axis.X ? var9 : var2.getZ() + this.tunnelDirection.getOffsetZ() * 6.0;
      if (++this.f_396 > 160) {
         this.f_395 = 0;
         this.m_200();
      } else if (this.f_395 == 1) {
         if (var5 >= 3.5) {
            this.f_395 = 2;
         } else {
            this.m_111(var2, var2.getX() - this.tunnelDirection.getOffsetX() * 2.0, var2.getZ() - this.tunnelDirection.getOffsetZ() * 2.0);
         }
      } else {
         this.m_186(var2, (float)Math.toDegrees(Math.atan2(-(var11 - var2.getX()), var13 - var2.getZ())), 10.0F);
         this.f_145 = true;
         if (this.f_395 != 2) {
            DigInput.set(true, false, true);
            if (this.f_389) {
               if (this.f_396 == 101) {
                  this.f_391 = var3;
               }

               if (!var2.isOnGround() && !var2.isGliding() && !this.f_390 && this.f_396 <= 104 && var2.checkGliding()) {
                  this.m_169(var2);
               }

               if (!var2.isOnGround() && var2.isGliding()) {
                  this.m_187(var2, this.tunnelDirection.getPositiveHorizontalDegrees(), -6.0F, 0.6F);
               }

               if (var2.isOnGround() && this.f_396 > 104 && !this.f_390) {
                  this.f_390 = true;
                  this.m_250(
                     "leap-down",
                     String.format(Locale.ROOT, "%.1f blocks from the jump, %.1f past the far edge", var3 - this.f_391, var3 - this.f_409 - this.f_397)
                  );
               }
            }

            if (var2.isOnGround() && this.f_396 > 104 && var3 >= this.f_409 + this.f_397 - 0.3) {
               this.m_250("leapt", "");
               this.f_395 = 0;
               this.f_150 = 14;
               this.m_241(var2);
            }
         } else {
            DigInput.set(true, false, true);
            if (!this.f_414 && var5 <= 1.1) {
               if (!var2.isSprinting() || !(var7 >= (this.f_389 ? 0.27 : 0.24))) {
                  this.f_420
                     .add(
                        BlockPos.asLong(
                           MathHelper.floor(var2.getX() + this.tunnelDirection.getOffsetX() * (var5 + 0.5)),
                           this.f_137,
                           MathHelper.floor(var2.getZ() + this.tunnelDirection.getOffsetZ() * (var5 + 0.5))
                        )
                     );
                  String var15 = String.format(Locale.ROOT, "%.2f", var7);
                  this.m_250("leap-abort", "only " + var15 + " b/t a block before the edge");
                  this.f_395 = 0;
                  this.m_200();
                  return;
               }

               this.f_414 = true;
            }

            if (this.f_414 && var5 <= 0.45 && var2.isOnGround()) {
               DigInput.set(true, true, true);
               this.f_395 = 3;
               this.f_396 = 100;
            }
         }
      }
   }

   private BlockHitResult m_93(ClientWorld var1, ClientPlayerEntity var2, float var3, float var4) {
      Vec3d var5 = new Vec3d(var2.getX(), var2.getEyeY() - 0.1, var2.getZ());
      Vec3d var6 = Vec3d.fromPolar(var4, var3).multiply(1.5);

      for (int var7 = 0; var7 < 90; var7++) {
         var6 = var6.add(0.0, -0.03, 0.0).multiply(0.99);
         Vec3d var8 = var5.add(var6);
         BlockHitResult var9 = var1.raycast(new RaycastContext(var5, var8, ShapeType.COLLIDER, FluidHandling.NONE, var2));
         if (var9.getType() != Type.MISS) {
            this.f_429 = var5;
            return var9;
         }

         var5 = var8;
         if (!m_211(var1, MathHelper.floor(var8.x), MathHelper.floor(var8.z)) || var8.y < -66.0) {
            return null;
         }
      }

      return null;
   }

   private boolean m_94(ClientWorld var1, ClientPlayerEntity var2, float var3, float var4, BlockPos var5) {
      BlockHitResult var6 = this.m_93(var1, var2, var3, var4);
      if (var6 == null || var6.getSide() != Direction.UP || var6.getBlockPos().getY() != var5.getY() - 1) {
         return false;
      } else if (Math.abs(var6.getPos().x - (var5.getX() + 0.5)) > 6.0 || Math.abs(var6.getPos().z - (var5.getZ() + 0.5)) > 6.0) {
         return false;
      } else if (!this.m_86(var1, var6.getBlockPos().getX(), var5.getY(), var6.getBlockPos().getZ())) {
         return false;
      } else {
         Vec3d var7 = this.f_429;
         if (!(var7.y < var5.getY() - 0.01) && !(var7.y > var5.getY() + 2.5)) {
            double var8 = var7.x - var2.getX();
            double var10 = var7.z - var2.getZ();
            double var12 = Math.hypot(var8, var10);
            if (var12 < 1.0) {
               return false;
            } else {
               return (this.m_86(var1, MathHelper.floor(var7.x), var5.getY(), MathHelper.floor(var7.z))
                     && this.m_86(var1, MathHelper.floor(var7.x - var8 / var12 * 0.5), var5.getY(), MathHelper.floor(var7.z - var10 / var12 * 0.5)));
            }
         } else {
            return false;
         }
      }
   }

   private boolean m_95(ClientWorld var1, ClientPlayerEntity var2, BlockPos var3) {
      return this.m_96(var1, var2, var3, true);
   }

   private boolean m_96(ClientWorld var1, ClientPlayerEntity var2, BlockPos var3, boolean var4) {
      PlayerInventory var5 = var2.getInventory();
      int var6 = m_84(var5, Items.ENDER_PEARL);
      if (var6 >= 0 && this.f_401 <= 0 && !(var2.getHealth() < 12.0F) && !var2.getItemCooldownManager().isCoolingDown(var5.getStack(var6))) {
         if (var2.isOnGround() && this.m_86(var1, var3.getX(), var3.getY(), var3.getZ())) {
            double var7 = var3.getX() + 0.5 - var2.getX();
            double var9 = var3.getZ() + 0.5 - var2.getZ();
            if (!(var7 * var7 + var9 * var9 < 16.0) && !(var7 * var7 + var9 * var9 > 3600.0)) {
               Box var11 = new Box(var2.getX(), var2.getY(), var2.getZ(), var3.getX() + 0.5, var3.getY() + 1.0, var3.getZ() + 0.5).expand(3.0, 4.0, 3.0);
               if (!var1.getOtherEntities(var2, var11, TunnelFlyModule::m_259).isEmpty()) {
                  return false;
               } else {
                  float var12 = (float)Math.toDegrees(Math.atan2(-var7, var9));

                  for (float var13 = 70.0F; var13 >= -50.0F; var13--) {
                     if (this.m_94(var1, var2, var12, var13, var3)
                        && this.m_94(var1, var2, var12, var13 - 1.0F, var3)
                        && this.m_94(var1, var2, var12, var13 + 1.0F, var3)
                        && this.m_94(var1, var2, var12 - 1.5F, var13, var3)
                        && this.m_94(var1, var2, var12 + 1.5F, var13, var3)) {
                        if (!var4) {
                           return true;
                        }

                        this.f_417 = var12;
                        this.f_418 = var13;
                        this.f_398 = 1;
                        this.f_399 = 0;
                        this.m_182();
                        this.m_200();
                        String var10002 = m_243(var3);
                        int var10003 = Math.round(var12);
                        int var14 = Math.round(var13);
                        int var15 = var10003;
                        String var16 = var10002;
                        this.m_250("pearl", "to " + var16 + " yaw " + var15 + " pitch " + var14);
                        return true;
                     }
                  }

                  return false;
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private void m_97(MinecraftClient var1, ClientPlayerEntity var2) {
      this.m_200();
      this.f_399++;
      int var3 = m_84(var2.getInventory(), Items.ENDER_PEARL);
      if (this.f_398 == 1) {
         if (var3 >= 0 && this.f_399 <= 60) {
            if (var2.isOnGround() && !(var2.getVelocity().horizontalLengthSquared() > 1.0E-5)) {
               if (this.f_400 < 0) {
                  this.f_400 = var2.getInventory().getSelectedSlot();
               }

               var2.getInventory().setSelectedSlot(var3);
               this.m_187(var2, this.f_417, this.f_418, 0.6F);
               this.f_398 = 2;
            }
         } else {
            this.m_98(var2, "no throw");
         }
      } else if (this.f_398 == 2) {
         this.m_187(var2, this.f_417, this.f_418, 0.6F);
         if (!this.f_115.get() || this.humanLookController.isSettledAt(this.f_417, this.f_418, 1.0F) || this.f_399 >= 90) {
            var1.interactionManager.interactItem(var2, Hand.MAIN_HAND);
            var2.swingHand(Hand.MAIN_HAND);
            this.f_411 = var2.getX();
            this.f_412 = var2.getZ();
            this.f_398 = 3;
            this.f_399 = 0;
         }
      } else {
         double var4 = var2.getX() - this.f_411;
         double var6 = var2.getZ() - this.f_412;
         if (var4 * var4 + var6 * var6 > 9.0) {
            String var8 = m_243(var2.getBlockPos());
            this.m_98(var2, "landed at " + var8);
         } else if (this.f_399 > 100) {
            this.m_98(var2, "it never arrived");
         }
      }
   }

   private void m_98(ClientPlayerEntity var1, String var2) {
      if (this.f_400 >= 0) {
         var1.getInventory().setSelectedSlot(this.f_400);
      }

      this.f_400 = -1;
      this.f_398 = 0;
      this.f_401 = 30;
      this.f_150 = 14;
      this.m_241(var1);
      this.m_250("pearled", var2);
   }

   private BlockPos m_99(ClientWorld var1, int var2, int var3, int var4, int var5) {
      int var6 = 0;
      BlockPos var7 = null;

      for (int var8 = var5; var8 <= var5 + 40; var8++) {
         var6 = this.m_86(var1, var2 + this.tunnelDirection.getOffsetX() * var8, var3, var4 + this.tunnelDirection.getOffsetZ() * var8) ? var6 + 1 : 0;
         if (var6 == 3) {
            var7 = new BlockPos(var2 + this.tunnelDirection.getOffsetX() * (var8 - 1), var3, var4 + this.tunnelDirection.getOffsetZ() * (var8 - 1));
         }

         if (var6 == 7) {
            return new BlockPos(var2 + this.tunnelDirection.getOffsetX() * (var8 - 3), var3, var4 + this.tunnelDirection.getOffsetZ() * (var8 - 3));
         }

         if (var6 == 0 && var7 != null) {
            return var7;
         }
      }

      return var7;
   }

   private boolean m_100(ClientWorld var1, ClientPlayerEntity var2, int var3) {
      return this.m_101(var1, var2, var3, true);
   }

   private boolean m_101(ClientWorld var1, ClientPlayerEntity var2, int var3, boolean var4) {
      PlayerInventory var5 = var2.getInventory();
      int var6 = m_81(var5);
      if (var6 < 0) {
         return false;
      } else {
         int var7 = var2.getBlockX();
         int var8 = this.f_137;
         int var9 = var2.getBlockZ();
         int var10 = this.tunnelDirection.getOffsetX();
         int var11 = this.tunnelDirection.getOffsetZ();

         for (int var12 = 1; var12 < var3; var12++) {
            if (!this.m_85(var1, var7 + var10 * var12, var8, var9 + var11 * var12)) {
               return false;
            }
         }

         int var20 = 0;

         byte var13;
         for (var13 = 0; var20 <= 24; var20++) {
            int var14 = var7 + var10 * (var3 + var20);
            int var15 = var9 + var11 * (var3 + var20);
            if (m_65(var1, var14, var8, var15) == 0 && m_212(var1, var14, var8, var15)) {
               break;
            }

            if (!m_212(var1, var14, var8, var15)
               || !m_214(var1, this.f_346.set(var14, var8 - 1, var15)) && var1.getFluidState(this.f_346.set(var14, var8 - 1, var15)).isEmpty()) {
               return false;
            }

            if (!var1.getFluidState(this.f_346.set(var14, var8 - 1, var15)).isEmpty()) {
               return false;
            }

            for (int var16 = 2; var16 <= 14; var16++) {
               var13 = (byte)(var13 | (var1.getFluidState(this.f_346.set(var14, var8 - var16, var15)).isIn(FluidTags.LAVA) ? 1 : 0));
            }
         }

         if (var20 != 0 && var20 <= 24 && var5.getStack(var6).getCount() >= var20) {
            this.f_283 = var20;
            if (!var4) {
               return true;
            } else {
               int var21 = this.tunnelDirection.getAxis() == Axis.X ? var7 + var10 * var3 : var9 + var11 * var3;
               this.f_413 = (double)(var21 + (var10 + var11 < 0 ? 1 : 0)) * (var10 + var11);
               this.f_403 = var20;
               this.f_415 = (var13 != 0);
               this.f_402 = 1;
               this.f_404 = this.f_405 = 0;
               this.m_182();
               String var18 = var13 != 0 ? ", lava under it" : "";
               this.m_250("bridge", var20 + " blocks across" + var18 + ", " + var3 + " ahead");
               return true;
            }
         } else {
            return false;
         }
      }
   }

   private void m_102(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      int var4 = m_81(var3.getInventory());
      if (var4 < 0 || this.f_402 != 3 && ++this.f_404 > 160) {
         this.m_103(var3, var4 < 0 ? "out of blocks" : "stuck at the edge");
      } else {
         double var5 = this.f_413 - this.m_80(var3);
         int var7 = this.tunnelDirection.getOffsetX();
         int var8 = this.tunnelDirection.getOffsetZ();
         int var9 = (int)Math.floor(this.f_413 * (var7 + var8) + (var7 + var8 > 0 ? -0.5 : 0.5));
         int var10 = this.tunnelDirection.getAxis() == Axis.X ? var9 : var3.getBlockX();
         int var11 = this.tunnelDirection.getAxis() == Axis.X ? var3.getBlockZ() : var9;
         BlockPos var12 = new BlockPos(var10, this.f_137 - 1, var11);
         BlockPos var13 = var12.offset(this.tunnelDirection);
         if (this.f_402 == 3) {
            this.m_200();
            DigInput.sneak(true);
            if (++this.f_404 - 200 >= (this.f_415 ? 6 : 3)) {
               if (m_215(var2, this.f_419)) {
                  this.f_413++;
                  this.f_405 = 0;
                  if (--this.f_403 <= 0) {
                     this.m_103(var3, null);
                     return;
                  }
               } else if (++this.f_405 >= 3) {
                  this.m_103(var3, "the server didn't keep the block");
                  return;
               }

               this.f_402 = 1;
               this.f_404 = 0;
            }
         } else if (var5 > 0.25) {
            this.m_186(var3, this.tunnelDirection.getPositiveHorizontalDegrees(), 30.0F);
            DigInput.set(true, false, (var5 > 2.0));
            if (var5 <= 1.5) {
               DigInput.sneak(true);
            }

            this.f_145 = true;
         } else {
            DigInput.set((var5 > -0.22), false, false);
            DigInput.sneak(true);
            this.f_145 = true;
            var3.getInventory().setSelectedSlot(var4);
            Vec3d var14 = var3.getEyePos();
            Vec3d var15 = new Vec3d(var12.getX() + 0.5 + var7 * 0.5, var12.getY() + 0.55, var12.getZ() + 0.5 + var8 * 0.5);
            Vec3d var16 = var15.subtract(var14);
            float var17 = (float)Math.toDegrees(Math.atan2(-var16.x, var16.z));
            float var18 = (float)(-Math.toDegrees(Math.atan2(var16.y, Math.hypot(var16.x, var16.z))));
            BlockHitResult var19 = var2.raycast(
               new RaycastContext(
                  var14, var14.add(Vec3d.fromPolar(var18, var17).multiply(var3.getBlockInteractionRange())), ShapeType.OUTLINE, FluidHandling.NONE, var3
               )
            );
            if (var19.getType() == Type.BLOCK && var19.getBlockPos().equals(var12) && var19.getSide() == this.tunnelDirection) {
               this.m_187(var3, var17, var18, 0.6F);
               if (!(var3.getVelocity().horizontalLengthSquared() > 4.0E-4)) {
                  if (!this.f_115.get() || this.humanLookController.isSettledAt(var17, var18, 1.0F)) {
                     var1.interactionManager.interactBlock(var3, Hand.MAIN_HAND, var19);
                     var3.swingHand(Hand.MAIN_HAND);
                     this.f_419 = var13;
                     this.f_402 = 3;
                     this.f_404 = 200;
                     String var10002 = m_243(var13);
                     String var10003 = this.tunnelDirection.getId();
                     String var20 = m_243(var12);
                     String var21 = var10003;
                     String var22 = var10002;
                     this.m_250("place", var22 + " bridging, against the " + var21 + " face of " + var20);
                  }
               }
            } else {
               this.m_186(var3, this.tunnelDirection.getPositiveHorizontalDegrees(), 60.0F);
            }
         }
      }
   }

   private void m_103(ClientPlayerEntity var1, String var2) {
      this.f_402 = 0;
      this.m_200();
      this.m_241(var1);
      this.f_150 = 14;
      if (var2 != null) {
         this.f_420.add(BlockPos.asLong(var1.getBlockX(), this.f_137, var1.getBlockZ()));
         this.f_136 = 0;
      }

      this.m_250(var2 == null ? "bridged" : "bridge-abort", var2 == null ? "" : var2);
   }

   private boolean m_104(ClientWorld var1, ClientPlayerEntity var2, TunnelStep var3) {
      if (this.f_423 >= 6 || !var2.isOnGround()) {
         return false;
      } else if (m_81(var2.getInventory()) < 0) {
         return false;
      } else {
         int var4 = var3.x() - this.f_158;
         int var5 = var3.z() - this.f_159;
         if (Math.abs(var4) + Math.abs(var5) != 1) {
            return false;
         } else {
            Direction var6 = var4 > 0 ? Direction.EAST : (var4 < 0 ? Direction.WEST : (var5 > 0 ? Direction.SOUTH : Direction.NORTH));
            int var7 = m_242(var2);
            BlockPos var8 = new BlockPos(this.f_158, var7 - 1, this.f_159);
            BlockPos var9 = var8.offset(var6);
            if (m_215(var1, var8) && m_214(var1, var9) && var1.getFluidState(var9).isEmpty()) {
               if (!m_212(var1, var3.x(), var7, var3.z())) {
                  return false;
               } else {
                  byte var10 = 0;

                  for (int var11 = 2; var11 <= 14; var11++) {
                     var10 = (byte)(var10 | (var1.getFluidState(this.f_346.set(var9.getX(), var7 - var11, var9.getZ())).isIn(FluidTags.LAVA) ? 1 : 0));
                  }

                  this.m_182();
                  this.m_200();
                  this.f_424 = var6;
                  this.f_425 = var8;
                  this.f_426 = var9;
                  this.f_427 = (var10 != 0);
                  this.f_421 = 1;
                  this.f_422 = 0;
                  this.f_423++;
                  String var10002 = m_243(var9);
                  String var10003 = var10 != 0 ? ", lava under it" : "";
                  int var12 = this.f_423;
                  String var13 = var10003;
                  String var14 = var10002;
                  this.m_250("cut-bridge", "a hole at " + var14 + " under the cut's next cell" + var13 + ": a block there (" + var12 + " this cut)");
                  return true;
               }
            } else {
               return false;
            }
         }
      }
   }

   private void m_105(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      int var4 = m_81(var3.getInventory());
      if (var4 >= 0 && (this.f_421 != 1 || ++this.f_422 <= 120)) {
         Direction var5 = this.f_424;
         BlockPos var6 = this.f_425;
         BlockPos var7 = this.f_426;
         int var8 = var5.getOffsetX();
         int var9 = var5.getOffsetZ();
         if (this.f_421 == 2) {
            this.m_200();
            DigInput.sneak(true);
            if (++this.f_422 >= (this.f_427 ? 7 : 4)) {
               if (m_215(var2, var7)) {
                  this.f_421 = 0;
                  this.m_200();
                  this.m_241(var3);
                  this.f_156 = 0;
                  this.m_250("cut-bridged", m_243(var7));
               } else {
                  String var20 = m_243(var7);
                  this.m_106(var3, "the server didn't keep the block at " + var20);
               }
            }
         } else {
            double var10 = (var8 != 0 ? var6.getX() + 0.5 + var8 * 0.5 : var6.getZ() + 0.5 + var9 * 0.5) * (var8 + var9);
            double var12 = var10 - (var3.getX() * var8 + var3.getZ() * var9);
            if (!(var12 > -0.22) || this.f_422 > 40 && var12 < 0.05 && var3.getVelocity().horizontalLengthSquared() < 4.0E-4) {
               DigInput.set(false, false, false);
               DigInput.sneak(true);
               this.f_145 = true;
               var3.getInventory().setSelectedSlot(var4);
               Vec3d var14 = var3.getEyePos();
               Vec3d var15 = new Vec3d(var6.getX() + 0.5 + var8 * 0.5, var6.getY() + 0.55, var6.getZ() + 0.5 + var9 * 0.5);
               Vec3d var16 = var15.subtract(var14);
               float var17 = (float)Math.toDegrees(Math.atan2(-var16.x, var16.z));
               float var18 = (float)(-Math.toDegrees(Math.atan2(var16.y, Math.hypot(var16.x, var16.z))));
               BlockHitResult var19 = var2.raycast(
                  new RaycastContext(
                     var14, var14.add(Vec3d.fromPolar(var18, var17).multiply(var3.getBlockInteractionRange())), ShapeType.OUTLINE, FluidHandling.NONE, var3
                  )
               );
               if (var19.getType() == Type.BLOCK && var19.getBlockPos().equals(var6) && var19.getSide() == var5) {
                  this.m_187(var3, var17, var18, 0.6F);
                  if (!(var3.getVelocity().horizontalLengthSquared() > 4.0E-4)) {
                     if (!this.f_115.get() || this.humanLookController.isSettledAt(var17, var18, 1.0F)) {
                        var1.interactionManager.interactBlock(var3, Hand.MAIN_HAND, var19);
                        var3.swingHand(Hand.MAIN_HAND);
                        this.f_421 = 2;
                        this.f_422 = 0;
                        String var10002 = m_243(var7);
                        String var10003 = var5.getId();
                        String var21 = m_243(var6);
                        String var22 = var10003;
                        String var23 = var10002;
                        this.m_250("place", var23 + " the cut's floor, against the " + var22 + " face of " + var21);
                     }
                  }
               } else {
                  this.m_186(var3, var5.getPositiveHorizontalDegrees(), 60.0F);
               }
            } else {
               this.m_186(var3, var5.getPositiveHorizontalDegrees(), var12 > 0.6 ? 30.0F : 75.0F);
               DigInput.set(true, false, false);
               DigInput.sneak(true);
               this.f_145 = true;
            }
         }
      } else {
         this.m_106(var3, var4 < 0 ? "out of blocks" : "couldn't place it from the edge");
      }
   }

   private void m_106(ClientPlayerEntity var1, String var2) {
      this.f_421 = 0;
      this.m_200();
      this.m_241(var1);
      this.m_250("cut-bridge-abort", var2);
      if (this.f_154 < this.f_153.size()) {
         TunnelStep var3 = (TunnelStep)this.f_153.get(this.f_154);
         this.f_227.add(BlockPos.asLong(var3.x(), var3.y(), var3.z()));
         ClientWorld var4 = MinecraftClient.getInstance().world;
         if (var4 != null) {
            int var10003 = var3.x();
            int var10004 = m_242(var1);
            int var5 = var3.z();
            int var6 = var10004;
            int var7 = var10003;
            if (this.m_69(var4, var1, "nothing safe to stand on at " + var7 + " " + var6 + " " + var5)) {
               return;
            }
         }

         int var11 = var3.x();
         int var12 = m_242(var1);
         int var8 = var3.z();
         int var9 = var12;
         int var10 = var11;
         this.m_119(var1, false, "nothing safe to stand on at " + var10 + " " + var9 + " " + var8);
      }
   }

   private List m_107(ClientWorld var1, ClientPlayerEntity var2, TunnelBore var3) {
      int var4 = var2.getBlockX();
      int var5 = m_242(var2);
      int var6 = var2.getBlockZ();
      int var7 = var3.cell().getY();
      int var8 = var7 - var5;
      PlayerInventory var9 = var2.getInventory();
      int var10 = m_81(var9);
      String var10001;
      if (var8 < 2 || var8 > 14) {
         var10001 = "it is " + var8 + " up";
      } else if (var10 < 0) {
         var10001 = "no blocks in the hotbar";
      } else if (var9.getStack(var10).getCount() < var8) {
         int var33 = var9.getStack(var10).getCount();
         var10001 = "only " + var33 + " blocks";
      } else {
         var10001 = "";
      }

      this.f_336 = var10001;
      if (!this.f_336.isEmpty()) {
         return null;
      } else {
         int var11 = 0;
         int var12 = var3.axis() == Axis.X ? 1 : 0;
         int var13 = Math.max(1, var3.wide() / 2);
         int[] var16 = new int[1089];
         Arrays.fill(var16, -2);
         ArrayDeque var17 = new ArrayDeque();
         var16[544] = -1;
         var17.add(544);

         while (!var17.isEmpty()) {
            int var18 = (Integer)var17.poll();
            int var19 = var4 + var18 / 33 - 16;
            int var20 = var6 + var18 % 33 - 16;
            int var21 = 1;

            for (int var22 = var5 + 2; var22 <= var7 + 1 && var21 != 0; var22++) {
               var21 = m_214(var1, this.f_346.set(var19, var22, var20)) && !m_216(var1, new BlockPos(var19, var22, var20)) ? 1 : 0;
            }

            if (var21 != 0) {
               var11++;

               for (Direction var25 : f_58) {
                  int var26 = var19 + var25.getOffsetX();
                  int var27 = var20 + var25.getOffsetZ();
                  int var28 = var12 != 0 ? var26 : var27;
                  int var29 = var12 != 0 ? var27 - var3.cell().getZ() : var26 - var3.cell().getX();
                  if (var28 >= var3.lo() - 16
                     && var28 <= var3.hi() + 16
                     && Math.abs(var29) <= var13
                     && m_212(var1, var26, var7, var27)
                     && m_65(var1, var26, var7, var27) == 0
                     && !m_216(var1, new BlockPos(var26, var7, var27))) {
                     ArrayList var30 = new ArrayList();
                     var30.add(new TunnelStep(var26, var7, var27, false));
                     var30.add(0, new TunnelStep(var19, var7, var20, false, true));

                     for (int var31 = var18; var16[var31] >= 0; var31 = var16[var31]) {
                        var30.add(0, new TunnelStep(var4 + var31 / 33 - 16, var5, var6 + var31 % 33 - 16, false));
                     }

                     return var30;
                  }
               }
            }

            for (Direction var41 : f_58) {
               int var42 = var19 + var41.getOffsetX();
               int var43 = var20 + var41.getOffsetZ();
               int var44 = (var42 - var4 + 16) * 33 + var43 - var6 + 16;
               if (Math.abs(var42 - var4) <= 16
                  && Math.abs(var43 - var6) <= 16
                  && var16[var44] == -2
                  && m_212(var1, var42, var5, var43)
                  && m_65(var1, var42, var5, var43) == 0
                  && !m_216(var1, new BlockPos(var42, var5, var43))) {
                  var16[var44] = var18;
                  var17.add(var44);
               }
            }
         }

         int var34 = var3.hi();
         int var35 = var3.lo();
         this.f_336 = var11 + " open columns in reach, none beside its floor (seen from " + var35 + " to " + var34 + ")";
         return null;
      }
   }

   private void m_108(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3, TunnelStep var4) {
      int var5 = m_81(var3.getInventory());
      int var6 = m_242(var3);
      if (var5 >= 0 && ++this.f_407 <= 40 * Math.max(1, var4.y() - var6 + 2)) {
         if (!var3.isOnGround()) {
            this.m_187(var3, this.tunnelDirection.getPositiveHorizontalDegrees(), 90.0F, 4.0F);
            DigInput.set(false, false);
            var3.getInventory().setSelectedSlot(var5);
            if (!this.f_416 && !(var3.getY() < this.f_406 + 1.05)) {
               if (!this.m_199() && (!this.f_115.get() || !(this.humanLookController.getPitch() < 80.0F))) {
                  BlockPos var7 = new BlockPos(var3.getBlockX(), this.f_406 - 1, var3.getBlockZ());
                  Vec3d var8 = var3.getEyePos();
                  BlockHitResult var9 = var2.raycast(
                     new RaycastContext(var8, var8.add(0.0, -var3.getBlockInteractionRange(), 0.0), ShapeType.OUTLINE, FluidHandling.NONE, var3)
                  );
                  if (var9.getType() == Type.BLOCK && var9.getBlockPos().equals(var7) && var9.getSide() == Direction.UP) {
                     var1.interactionManager.interactBlock(var3, Hand.MAIN_HAND, var9);
                     var3.swingHand(Hand.MAIN_HAND);
                     this.f_416 = true;
                     String var12 = m_243(var7.up());
                     this.m_250("place", var12 + " under itself");
                  }
               }
            }
         } else if (this.m_43(var3)) {
            if (!m_214(var2, this.f_346.set(var3.getBlockX(), var6 + 2, var3.getBlockZ()))) {
               String var11 = m_243(var3.getBlockPos());
               this.m_119(var3, false, "no room to jump at " + var11);
            } else {
               this.f_406 = var6;
               this.f_416 = false;
               var3.getInventory().setSelectedSlot(var5);
               this.m_187(var3, this.tunnelDirection.getPositiveHorizontalDegrees(), 90.0F, 4.0F);
               if (!this.m_199() && (!this.f_115.get() || !(this.humanLookController.getPitch() < 80.0F))) {
                  DigInput.set(false, true);
                  this.f_145 = true;
               }
            }
         }
      } else {
         String var10003;
         if (var5 < 0) {
            var10003 = "no blocks in the hotbar to place";
         } else {
            String var10 = m_243(var3.getBlockPos());
            var10003 = "couldn't pillar up at " + var10;
         }

         this.m_119(var3, false, var10003);
      }
   }

   private void m_109(ClientPlayerEntity var1, List var2, String var3, int var4) {
      this.f_135++;
      this.f_151 = null;
      this.f_152 = null;
      this.m_113(var1, var2, false);
      this.m_250("level", "lava/water/drop " + var4 + " ahead; " + var3);
   }

   private void m_110(ClientPlayerEntity var1, int var2, int var3) {
      double var4 = this.tunnelDirection.getAxis() == Axis.X ? var1.getZ() - (Math.floor(var1.getZ()) + 0.5) : var1.getX() - (Math.floor(var1.getX()) + 0.5);
      if (Math.abs(var4) > 0.2) {
         this.m_111(var1, var2 + 0.5, var3 + 0.5);
      } else {
         this.m_186(var1, this.tunnelDirection.getPositiveHorizontalDegrees(), this.f_131 ? 10.0F : 35.0F);
         ClientWorld var6 = MinecraftClient.getInstance().world;
         int var7 = 0;

         while (
            var6 != null
               && var7 < 6
               && this.m_85(
                  var6,
                  var1.getBlockX() + this.tunnelDirection.getOffsetX() * (var7 + 1),
                  this.f_137,
                  var1.getBlockZ() + this.tunnelDirection.getOffsetZ() * (var7 + 1)
               )
         ) {
            var7++;
         }

         DigInput.set(true, (var7 >= 6 && var1.isOnGround()), true);
         int var8 = this.tunnelDirection.getAxis() == Axis.X ? 1 : 0;
         this.m_197(
            var8 != 0 ? var1.getX() + this.tunnelDirection.getOffsetX() * 3.0 : Math.floor(var1.getX()) + 0.5,
            var8 != 0 ? Math.floor(var1.getZ()) + 0.5 : var1.getZ() + this.tunnelDirection.getOffsetZ() * 3.0
         );
         this.f_145 = true;
      }
   }

   private void m_111(ClientPlayerEntity var1, double var2, double var4) {
      this.m_112(var1, var2, var4, Float.NaN, true);
   }

   private void m_112(ClientPlayerEntity var1, double var2, double var4, float var6, boolean var7) {
      double var8 = var2 - var1.getX();
      double var10 = var4 - var1.getZ();
      this.m_186(var1, Float.isNaN(var6) ? (float)Math.toDegrees(Math.atan2(-var8, var10)) : var6, 15.0F);
      int var12 = var8 * var8 + var10 * var10 < 0.09 ? 1 : 0;
      DigInput.set(
         (var12 == 0),
         (var7 && var12 == 0 && var1.horizontalCollision && var1.isOnGround()),
         (var8 * var8 + var10 * var10 > 2.25)
      );
      this.m_197(var2, var4);
      this.f_145 = true;
   }

   private void m_113(ClientPlayerEntity var1, List var2, boolean var3) {
      this.m_182();
      this.m_200();
      this.state = TunnelFlyState.ACQUIRE;
      this.f_153 = var2;
      this.f_154 = this.f_155 = this.f_156 = 0;
      this.f_421 = this.f_423 = 0;
      this.f_160 = var3;
      this.f_133 = this.tunnelDirection;
      this.f_158 = var1.getBlockX();
      this.f_159 = var1.getBlockZ();
      this.f_143 = 0;
      this.m_241(var1);
   }

   private void m_114(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      if (this.f_421 != 0) {
         this.m_105(var1, var2, var3);
      } else if (this.f_154 < this.f_153.size() && ((TunnelStep)this.f_153.get(this.f_154)).pillar() && this.f_138 == null && this.f_143 == 0) {
         TunnelStep var41 = (TunnelStep)this.f_153.get(this.f_154);
         if (var3.isOnGround() && m_242(var3) >= var41.y()) {
            this.f_158 = var3.getBlockX();
            this.f_159 = var3.getBlockZ();
            this.f_154++;
            this.f_407 = 0;
            this.f_156 = 0;
         } else if (++this.f_155 > 900) {
            this.m_119(var3, false, "took too long");
         } else {
            this.m_108(var1, var2, var3, var41);
         }
      } else {
         this.m_183(var3);
         if (!this.m_231(var2, var3)) {
            if (this.f_138 != null) {
               this.m_179(var1, var2, var3);
               if (this.f_138 != null || this.state != TunnelFlyState.ACQUIRE) {
                  return;
               }
            }

            if (++this.f_155 > 900) {
               this.m_119(var3, false, "took too long");
            } else {
               if (this.m_239(var3)) {
                  this.m_241(var3);
               }

               if (this.f_143 > 0) {
                  if (!this.f_131 || this.f_143 > 3 || !this.m_118(var2, var3)) {
                     this.f_143--;
                  }
               } else if (var2.getNonSpectatingEntities(FallingBlockEntity.class, var3.getBoundingBox().expand(4.0)).isEmpty()) {
                  if (activeOreSimMiner != null || this.f_160 || this.f_151 == null || !var3.isOnGround() || !this.m_116(var2, var3)) {
                     if (this.f_154 >= this.f_153.size()) {
                        this.m_119(var3, true, "");
                     } else {
                        TunnelStep var4 = (TunnelStep)this.f_153.get(this.f_154);
                        int var5 = m_242(var3);
                        if (!var4.shaft()) {
                           int var6 = this.f_154;
                           this.m_117(var3);
                           if (this.f_154 == var6) {
                              double var7 = var4.x() + 0.5 - var3.getX();
                              double var9 = var4.z() + 0.5 - var3.getZ();
                              if (var3.isOnGround() && var7 * var7 + var9 * var9 < 0.16) {
                                 this.f_158 = var4.x();
                                 this.f_159 = var4.z();
                                 this.f_154++;
                                 this.f_156 = 0;
                              } else if (++this.f_156 > 60) {
                                 this.f_227.add(BlockPos.asLong(var4.x(), var4.y(), var4.z()));
                                 int var46 = var4.x();
                                 int var24 = var4.z();
                                 int var25 = var4.y();
                                 int var26 = var46;
                                 if (!this.m_69(var2, var3, "couldn't get through at " + var26 + " " + var25 + " " + var24)) {
                                    var46 = var4.x();
                                    int var27 = var4.z();
                                    int var28 = var4.y();
                                    int var29 = var46;
                                    this.m_119(var3, false, "couldn't get through at " + var29 + " " + var28 + " " + var27);
                                 }
                              } else {
                                 if (var4.y() <= m_242(var3)
                                    && m_214(var2, this.f_346.set(var4.x(), m_242(var3), var4.z()))
                                    && m_214(var2, this.f_346.set(var4.x(), m_242(var3) + 1, var4.z()))) {
                                    int var11 = m_65(var2, var4.x(), m_242(var3), var4.z());
                                    if (var11 < 0 || var11 >= 2 && m_242(var3) - var11 != var4.y()) {
                                       if (var4.y() == m_242(var3) && this.m_104(var2, var3, var4)) {
                                          return;
                                       }

                                       this.f_227.add(BlockPos.asLong(var4.x(), var4.y(), var4.z()));
                                       int var10003 = var4.x();
                                       int var10004 = m_242(var3);
                                       int var30 = var4.z();
                                       int var31 = var10004;
                                       int var32 = var10003;
                                       if (this.m_69(var2, var3, "nothing safe to stand on at " + var32 + " " + var31 + " " + var30)) {
                                          return;
                                       }

                                       var10003 = var4.x();
                                       var10004 = m_242(var3);
                                       int var33 = var4.z();
                                       int var34 = var10004;
                                       int var35 = var10003;
                                       this.m_119(var3, false, "nothing safe to stand on at " + var35 + " " + var34 + " " + var33);
                                       return;
                                    }
                                 }

                                 int var44 = var4.x() - this.f_158;
                                 int var12 = var4.z() - this.f_159;
                                 Direction var13 = (var44 == 0 || var12 == 0) && (var44 != 0 || var12 != 0)
                                    ? (var44 > 0 ? Direction.EAST : (var44 < 0 ? Direction.WEST : (var12 > 0 ? Direction.SOUTH : Direction.NORTH)))
                                    : null;
                                 if (var13 == null) {
                                    String var36 = m_243(var3.getBlockPos());
                                    if (!this.m_69(var2, var3, "off the line at " + var36)) {
                                       String var37 = m_243(var3.getBlockPos());
                                       this.m_119(var3, false, "off the line at " + var37);
                                    }
                                 } else if (var3.isOnGround()) {
                                    int var14 = var4.y() > var5 ? 1 : 0;
                                    int var15 = this.f_131 && var4.y() == var5 - 1 && m_213(var2, new BlockPos(var4.x(), var5, var4.z())) ? 1 : 0;
                                    BlockPos var16 = new BlockPos(var4.x(), var14 != 0 ? var5 + 1 : var5, var4.z());
                                    BlockPos var17 = var16.up();
                                    BlockPos var18 = var17.up();
                                    BlockPos var19 = new BlockPos(var3.getBlockX(), var5 + 2, var3.getBlockZ());
                                    BlockPos var20;
                                    if (var15 != 0) {
                                       var20 = var16;
                                    } else if (var14 != 0 && m_213(var2, var19)) {
                                       var20 = var19;
                                    } else if (m_213(var2, var17)) {
                                       var20 = var17;
                                    } else if (!m_213(var2, var16)) {
                                       var20 = null;
                                    } else if (!this.f_131 || var14 != 0) {
                                       var20 = var16;
                                    } else if (m_213(var2, var19)) {
                                       var20 = var19;
                                    } else {
                                       var20 = m_213(var2, var18) ? var18 : null;
                                    }

                                    if (var20 == null) {
                                       this.m_112(
                                          var3,
                                          var4.x() + 0.5,
                                          var4.z() + 0.5,
                                          this.f_115.get() ? this.m_115(var2, var3, var5) : Float.NaN,
                                          !(var14 == 0 && !m_213(var2, var16))
                                       );
                                    } else if (this.m_245(var2, var20, var13)) {
                                       String var38 = m_243(var20);
                                       this.m_119(var3, false, "lava or water next to " + var38);
                                    } else {
                                       BlockAim var21 = m_71(var2, var3, var20, var13);
                                       if (var21 == null) {
                                          this.m_111(var3, this.f_158 + 0.5, this.f_159 + 0.5);
                                       } else if (!this.m_184(var3)) {
                                          if (var20 != var19 && Math.abs(MathHelper.wrapDegrees(var21.yaw() - var13.getPositiveHorizontalDegrees())) < 12.0F) {
                                             this.m_185(var3, var13, var4.x(), var4.z());
                                          } else {
                                             this.m_200();
                                          }

                                          String var10002 = m_243(var20);
                                          String var39 = var13.getId();
                                          String var40 = var10002;
                                          this.m_250("cut", var40 + " " + var39);
                                          this.m_176(var20, var21.face(), var21.yaw(), var21.pitch());
                                          if (!this.f_316) {
                                             this.m_179(var1, var2, var3);
                                          }
                                       }
                                    }
                                 }
                              }
                           }
                        } else if (var5 <= var4.y()) {
                           this.f_158 = var3.getBlockX();
                           this.f_159 = var3.getBlockZ();
                           this.f_154++;
                        } else if (!var3.isOnGround()) {
                           this.m_200();
                        } else if (this.m_43(var3)) {
                           BlockPos var42 = new BlockPos(var3.getBlockX(), var5 - 1, var3.getBlockZ());
                           if (this.m_245(var2, var42, this.tunnelDirection)) {
                              String var22 = m_243(var42);
                              this.m_119(var3, false, "lava or water next to " + var22);
                           } else if (!m_214(var2, var42) && !this.m_184(var3)) {
                              int var43 = m_65(var2, var42.getX(), var5 - (this.f_131 ? 2 : 1), var42.getZ());
                              if (var43 >= 0 && var43 < 2 && var5 - (this.f_131 ? 2 : 1) >= -61) {
                                 this.m_250("cut-down", m_243(var42));
                                 this.m_176(var42, Direction.UP, this.tunnelDirection.getPositiveHorizontalDegrees(), 90.0F);
                              } else {
                                 this.f_227.add(BlockPos.asLong(var4.x(), var4.y(), var4.z()));
                                 String var23 = m_243(var42);
                                 this.m_119(var3, false, "a drop under the shaft at " + var23);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private float m_115(ClientWorld var1, ClientPlayerEntity var2, int var3) {
      int var4 = -1;

      for (int var5 = this.f_154; var5 < this.f_153.size() && var5 <= this.f_154 + 3; var4 = var5++) {
         TunnelStep var6 = (TunnelStep)this.f_153.get(var5);
         if (var6.shaft() || var6.pillar() || var6.y() != var3 || !m_212(var1, var6.x(), var3, var6.z()) || m_65(var1, var6.x(), var3, var6.z()) != 0) {
            break;
         }
      }

      if (var4 <= this.f_154) {
         return Float.NaN;
      } else {
         TunnelStep var7 = (TunnelStep)this.f_153.get(var4);
         return (float)Math.toDegrees(Math.atan2(-(var7.x() + 0.5 - var2.getX()), var7.z() + 0.5 - var2.getZ()));
      }
   }

   private boolean m_116(ClientWorld var1, ClientPlayerEntity var2) {
      if (this.f_330) {
         return false;
      } else {
         int var3 = var2.getBlockX();
         int var4 = m_242(var2);
         int var5 = var2.getBlockZ();
         if (this.f_149.contains(BlockPos.asLong(var3, var4, var5))) {
            return false;
         } else {
            for (int[] var9 : new int[][]{{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
               if (!this.f_149.contains(BlockPos.asLong(var3 + var9[0], var4, var5 + var9[1]))) {
                  TunnelBore var10 = this.m_58(var1, var3 + var9[0], var4, var5 + var9[1]);
                  if (var10 != null) {
                     int var11 = var10.axis() == Axis.X ? 1 : 0;
                     int var12 = var11 != 0 ? var3 : var5;
                     int var13 = var11 != 0 ? var5 - var10.cell().getZ() : var3 - var10.cell().getX();
                     if (var12 >= var10.lo() - 3 && var12 <= var10.hi() + 3 && Math.abs(var13) <= var10.wide() / 2) {
                        int var14 = var10.axis() == this.f_151.axis()
                              && var10.cell().getY() == this.f_151.cell().getY()
                              && Math.abs(var11 != 0 ? var10.cell().getZ() - this.f_151.cell().getZ() : var10.cell().getX() - this.f_151.cell().getX()) <= 1
                           ? 1
                           : 0;
                        if (var14 == 0 && this.m_59(var10) >= 8 && !this.m_244(var1, var10.cell().getX(), var4, var10.cell().getZ())) {
                           List var15 = this.m_68(var1, var2, var10);
                           if (var15 == null && !this.f_374) {
                              var15 = this.m_67(var2, var10);
                           }

                           if (var15 != null) {
                              String var10002 = m_243(var10.cell());
                              String var10003 = String.valueOf(var10.axis());
                              int var16 = var10.hi() - var10.lo() + 1;
                              String var17 = var10003;
                              String var18 = var10002;
                              this.m_250("acquire-switch", "standing in a tunnel at " + var18 + " axis " + var17 + " run " + var16 + "; flying this one");
                              this.f_151 = var10;
                              this.f_330 = true;
                              this.f_152 = var10.cell();
                              this.m_182();
                              this.m_200();
                              this.f_153 = var15;
                              this.f_154 = this.f_156 = 0;
                              this.f_158 = var3;
                              this.f_159 = var5;
                              this.f_143 = 0;
                              return true;
                           }
                        }
                     }
                  }
               }
            }

            return false;
         }
      }
   }

   private void m_117(ClientPlayerEntity var1) {
      while (this.f_154 < this.f_153.size() && var1.isOnGround()) {
         TunnelStep var2 = (TunnelStep)this.f_153.get(this.f_154);
         int var3 = var2.x() - this.f_158;
         int var4 = var2.z() - this.f_159;
         if (!var2.shaft() && !var2.pillar() && Math.abs(var3) + Math.abs(var4) == 1 && m_242(var1) == var2.y()) {
            double var5 = (var1.getX() - (var2.x() + 0.5)) * var3 + (var1.getZ() - (var2.z() + 0.5)) * var4;
            double var7 = Math.abs((var1.getX() - (var2.x() + 0.5)) * var4) + Math.abs((var1.getZ() - (var2.z() + 0.5)) * var3);
            if (!(var5 < -0.4) && !(var7 > 0.35)) {
               this.f_158 = var2.x();
               this.f_159 = var2.z();
               this.f_154++;
               this.f_156 = 0;
               continue;
            }

            return;
         }

         return;
      }
   }

   private boolean m_118(ClientWorld var1, ClientPlayerEntity var2) {
      if (!var2.isOnGround()) {
         return false;
      } else {
         this.m_117(var2);
         int var3 = m_242(var2);
         int var4 = this.f_158;
         int var5 = this.f_159;
         Direction var6 = null;

         for (int var7 = this.f_154; var7 < this.f_153.size() && var7 <= this.f_154 + 2; var7++) {
            TunnelStep var8 = (TunnelStep)this.f_153.get(var7);
            int var9 = var8.x() - var4;
            int var10 = var8.z() - var5;
            if (var8.shaft() || var8.pillar() || var8.y() != var3 || Math.abs(var9) + Math.abs(var10) != 1) {
               return false;
            }

            if (m_214(var1, this.f_346.set(var8.x(), var3, var8.z())) && m_65(var1, var8.x(), var3, var8.z()) != 0) {
               return false;
            }

            Direction var11 = var9 > 0 ? Direction.EAST : (var9 < 0 ? Direction.WEST : (var10 > 0 ? Direction.SOUTH : Direction.NORTH));
            if (var6 == null) {
               var6 = var11;
            } else if (var11 != var6) {
               return false;
            }

            BlockPos var12 = new BlockPos(var8.x(), var3 + 1, var8.z());
            if (m_213(var1, var12)) {
               if (this.m_245(var1, var12, var6)) {
                  return false;
               }

               BlockAim var13 = m_71(var1, var2, var12, var6);
               if (var13 != null && !(Math.abs(MathHelper.wrapDegrees(var13.yaw() - var6.getPositiveHorizontalDegrees())) >= 12.0F) && !this.m_184(var2)) {
                  this.m_185(var2, var6, var8.x(), var8.z());
                  this.f_143 = 0;
                  String var10002 = m_243(var12);
                  String var14 = var6.getId();
                  String var15 = var10002;
                  this.m_250("cut", var15 + " " + var14 + " ahead");
                  this.m_176(var12, var13.face(), var13.yaw(), var13.pitch());
                  if (!this.f_316) {
                     this.m_179(MinecraftClient.getInstance(), var1, var2);
                  }

                  return true;
               }

               return false;
            }

            var4 = var8.x();
            var5 = var8.z();
         }

         return false;
      }
   }

   private void m_119(ClientPlayerEntity var1, boolean var2, String var3) {
      this.m_182();
      this.m_200();
      this.f_421 = 0;
      this.f_143 = 0;
      if (this.f_160) {
         this.f_160 = false;
         this.state = activeOreSimMiner != null ? TunnelFlyState.TUNNEL : TunnelFlyState.DESCEND;
         this.m_241(var1);
         this.m_250("relocated", var3);
      } else if (activeOreSimMiner != null) {
         this.m_53(var1, var2, var3);
      } else {
         if (var2 && this.f_151 != null && m_242(var1) != this.f_151.cell().getY()) {
            int var4 = m_242(var1) - this.f_151.cell().getY();
            if ((var4 < 0 && var4 >= -12 || var4 > 3 && var4 <= 8) && this.f_331++ < 3 && var1.isOnGround()) {
               List var5 = this.m_68(MinecraftClient.getInstance().world, var1, this.f_151);
               if (var5 == null && !this.f_374 && var4 < 0) {
                  var5 = var4 == -1 ? this.m_67(var1, this.f_151) : this.m_62(var1, this.f_151);
               }

               if (var5 != null && !var5.isEmpty()) {
                  int var10002 = m_242(var1);
                  int var10003 = this.f_151.cell().getY();
                  int var7 = var5.size();
                  int var8 = var10003;
                  int var9 = var10002;
                  this.m_250("acquire-replan", "at y " + var9 + ", the tunnel's floor is y " + var8 + ": " + var7 + " steps more");
                  this.m_113(var1, var5, false);
                  return;
               }
            }

            if (var4 < 0 || var4 > 3) {
               var2 = false;
               int var14 = m_242(var1);
               int var10 = this.f_151.cell().getY();
               int var11 = var14;
               var3 = "ended at y " + var11 + ", the tunnel's floor is y " + var10;
            }
         }

         if (var2 && this.f_151 != null) {
            int var12 = this.f_151.axis() == Axis.X ? 1 : 0;
            int var13 = var12 != 0 ? var1.getBlockX() : var1.getBlockZ();
            int var6 = this.f_151.hi() - var13 >= var13 - this.f_151.lo() ? 1 : 0;
            this.tunnelDirection = var12 != 0 ? (var6 != 0 ? Direction.EAST : Direction.WEST) : (var6 != 0 ? Direction.SOUTH : Direction.NORTH);
            this.m_122(var1);
         } else if (var2 && this.f_192 != null) {
            this.m_250("sidestepped", "");
            this.m_121(var1);
            this.tunnelDirection = this.f_192;
            this.f_192 = null;
            this.f_150 = 14;
         } else {
            this.f_192 = null;
            if (var2) {
               this.m_250("stepped-up", "");
               this.m_121(var1);
               if (this.f_134 != null) {
                  this.tunnelDirection = this.f_134;
               }
            } else {
               this.m_250("acquire-abort", var3);
               f_1.info("[Petey's TunnelFly Base Finder] Gave up cutting into the tunnel ({}); digging on.", var3);
               if (this.f_152 != null) {
                  this.m_120(this.f_152);
               }

               this.m_121(var1);
            }
         }
      }
   }

   private void m_120(BlockPos var1) {
      for (byte var2 = -4; var2 <= 4; var2 += 2) {
         for (byte var3 = -4; var3 <= 4; var3 += 2) {
            for (byte var4 = -4; var4 <= 4; var4 += 2) {
               this.f_341.add(m_159(var1.getX() + var2, var1.getY() + var3, var1.getZ() + var4));
            }
         }
      }
   }

   private void m_121(ClientPlayerEntity var1) {
      this.state = TunnelFlyState.TUNNEL;
      this.f_137 = m_242(var1);
      this.f_138 = null;
      this.f_143 = 0;
      this.m_200();
      this.m_241(var1);
   }

   private void m_122(ClientPlayerEntity var1) {
      this.m_182();
      this.m_200();
      this.state = TunnelFlyState.FLY;
      this.f_161 = false;
      this.f_180 = this.f_181 = this.f_166 = this.f_184 = 0;
      this.f_337 = -20;
      this.f_315 = false;
      this.f_163 = false;
      this.f_164 = this.f_165 = false;
      this.f_172 = this.tunnelDirection.getPositiveHorizontalDegrees();
      this.f_173 = 0.0F;
      this.f_221 = this.f_452 = false;
      this.f_194 = false;
      this.f_185 = this.f_172;
      this.f_313 = var1.getX();
      this.f_314 = var1.getZ();
      this.routePlanner.reset();
      this.f_230 = 0;
      this.m_241(var1);
      String var2 = this.tunnelDirection.getId();
      this.m_250("fly", "axis " + var2);
   }

   private void m_123(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      boolean var4 = this.f_75.is("Rockets");
      int var5 = !this.f_194 ? 1 : 0;
      this.f_166++;
      if (this.m_239(var3)) {
         this.m_241(var3);
      } else if (++this.f_144 > 60) {
         this.m_154(var3, "stuck");
         return;
      }

      double var6 = var3.getVelocity().horizontalLength();
      if (var3.horizontalCollision && this.f_179 > 0.3 && var6 < this.f_179 * 0.67) {
         this.m_250(
            "bump",
            String.format(
               Locale.ROOT,
               "%.2f -> %.2f b/t, route yaw %.0f, flying %.0f%s",
               this.f_179,
               var6,
               this.routePlanner.routeYaw,
               this.f_172,
               var3.isOnGround() ? ", on the floor" : ""
            )
         );
      }

      this.f_179 = var6;
      double var8 = var3.getX() - this.f_313;
      double var10 = var3.getZ() - this.f_314;
      if (var8 * var8 + var10 * var10 >= 36.0) {
         this.f_185 = (float)Math.toDegrees(Math.atan2(-var8, var10));
         this.f_313 = var3.getX();
         this.f_314 = var3.getZ();
      }

      boolean var12 = this.f_75.is("Run");
      this.routePlanner.runMode = var12;
      this.routePlanner.bouncing = (this.f_194 && this.f_161);
      this.routePlanner.hopStepsEnabled = (this.f_83.get() && !this.f_194 && !var12);
      this.routePlanner.blockedCells = this.f_94;
      if (!this.routePlanner.findAndUpdateRoute(var2, var3, this.f_341, this.f_228, this.f_185, var6)) {
         if (var5 != 0
            && this.f_161
            && this.f_164
            && var3.isOnGround()
            && var2.isSpaceEmpty(var3, var3.getBoundingBox().offset(0.0, -0.6, 0.0))
            && ++this.f_196 <= 3) {
            this.f_165 = false;
            this.m_250("lip", "no way on, on the lip of a hole: the jump over it");
         } else if (var5 != 0 && this.f_161 && this.f_164 && !var3.isOnGround() && ++this.f_184 <= 80) {
            this.f_165 = true;
         } else if (var5 == 0 && this.f_161 && var3.isGliding() && !var3.isOnGround() && this.m_125() && !this.m_160(var3) && ++this.f_184 <= 80) {
            if (this.f_340 >= 0) {
               var3.getInventory().setSelectedSlot(this.f_340);
               this.f_340 = -1;
            }

            this.m_135(var3);
         } else if (var5 == 0 && this.f_161 && var3.isGliding() && !var3.isOnGround() && ++this.f_184 <= 60) {
            if (this.f_340 >= 0) {
               var3.getInventory().setSelectedSlot(this.f_340);
               this.f_340 = -1;
            }

            this.f_173 = 25.0F;
         } else {
            String var22;
            if (this.f_166 < 20) {
               var22 = "boxed in";
            } else {
               String var17 = this.routePlanner.failureReason;
               var22 = "the end of the tunnel (" + var17 + ")";
            }

            this.m_154(var3, var22);
         }
      } else {
         this.f_184 = this.f_196 = 0;
         if (this.routePlanner.unseenChunkScore > 0) {
            this.f_230 = 0;
         } else if (++this.f_230 > 300 && var3.isOnGround()) {
            this.f_235 = true;
            this.m_154(var3, "nothing new to load along it");
            return;
         }

         this.f_172 = this.f_172 + MathHelper.clamp(MathHelper.wrapDegrees(this.routePlanner.routeYaw - this.f_172), -12.0F, 12.0F);
         if (var3.isOnGround()) {
            this.f_334 = (!m_214(var2, this.f_346.set(var3.getBlockX(), m_242(var3) + 2, var3.getBlockZ())));
         }

         this.f_333 = this.f_334 ? this.f_333 + 1 : 0;
         if (!this.f_334) {
            this.f_335 = 30;
         }

         if (this.f_333 >= this.f_335 && var3.isOnGround()) {
            this.f_335 = this.f_333 + 20;
            TunnelBore var13 = this.m_57(var2, var3);
            if (var13 != null) {
               int var14 = var13.axis() == Axis.X ? 1 : 0;
               boolean var15 = false;

               for (int var16 = var13.lo(); var16 <= var13.hi() && !var15; var16 += 2) {
                  var15 = this.routePlanner
                     .isVisitedAt(var14 != 0 ? var16 : var13.cell().getX(), var13.cell().getY(), var14 != 0 ? var13.cell().getZ() : var16);
               }

               List var21 = var15 ? null : (var13.cell().getY() > m_242(var3) ? this.m_62(var3, var13) : this.m_67(var3, var13));
               if (var21 != null && var21.size() <= 30) {
                  String var10002 = m_243(var13.cell());
                  String var10003 = String.valueOf(var13.axis());
                  int var18 = var21.size();
                  String var19 = var10003;
                  String var20 = var10002;
                  this.m_250("leave-low", "a real tunnel at " + var20 + " axis " + var19 + ", " + var18 + " steps away");
                  this.f_333 = 0;
                  this.m_154(var3, "a real tunnel in reach");
                  return;
               }
            }
         }

         if (var12) {
            if (!this.f_161) {
               this.m_149(var3);
            }

            this.m_150(var3);
         } else if (var5 != 0 && var4 && var3.isOnGround() && this.m_137(var2, var3)) {
            this.f_164 = this.f_165 = false;
            this.f_161 = false;
            this.f_194 = true;
            this.f_181 = 0;
            this.m_250(
               "to-rocket",
               String.format(
                  Locale.ROOT,
                  "%.0f blocks dead ahead it can fly and still land on floor; a rocket needs %.0f",
                  this.m_139(var2, var3, this.m_142(var2, var3, this.f_172), 28.4),
                  this.m_141(var3)
               )
            );
            this.m_124(var1, var2, var3, var6);
         } else {
            if (var5 != 0) {
               if (!this.f_161) {
                  this.m_148(var3);
               }

               if (this.f_161) {
                  this.m_144(var3, var6);
               }
            } else {
               this.m_124(var1, var2, var3, var6);
            }
         }
      }
   }

   private void m_124(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3, double var4) {
      if (this.f_340 >= 0) {
         var3.getInventory().setSelectedSlot(this.f_340);
         this.f_340 = -1;
      }

      if (this.f_161) {
         this.f_218 = Math.max(this.f_218, var4);
      }

      if (!this.f_161) {
         if (var3.isOnGround()) {
            this.f_315 = this.m_137(var2, var3);
         }

         if (!this.f_315) {
            this.f_194 = false;
            this.f_181 = 0;
         } else {
            this.m_151(var1, var3);
         }
      } else if (this.f_163) {
         if (!var3.isGliding()) {
            this.f_163 = false;
            this.f_180 = 0;
            if (!var3.isOnGround() && !var3.isTouchingWater()) {
               this.m_169(var3);
               var3.startGliding();
            }
         } else if (++this.f_183 >= 100) {
            this.f_163 = false;
            this.f_180 = 0;
         }
      } else if (!var3.isGliding()) {
         if (!this.f_221 || var3.isOnGround()) {
            if (var3.isOnGround()) {
               this.m_152();
               this.f_221 = this.f_452 = false;
               this.f_194 = false;
               this.f_161 = false;
               this.f_315 = false;
               this.m_168();
               this.m_250("touchdown", "");
            } else {
               this.m_153(var3);
            }
         }
      } else {
         int var6 = !this.m_160(var3) ? 1 : 0;
         double var7 = this.m_143(var2, var3, -1);
         double var9 = this.m_143(var2, var3, 1);
         double var11 = var3.getVelocity().y;
         this.m_142(var2, var3, this.f_172);
         var7 = Math.min(var7, Math.max(0.0, var3.getY() - this.f_222));
         double var13 = this.m_139(var2, var3, this.m_140(var2, var3), var4 * 12.0 + 8.0);
         double var15 = Math.max(0.35, (var13 - 8.0) / 12.0);
         if (this.m_125() && !var3.isOnGround()) {
            int var17 = m_219(var3.getInventory()) < 0 && !var3.getOffHandStack().isOf(Items.FIREWORK_ROCKET) ? 0 : 1;

            for (FireworkRocketEntity var19 : var2.getEntitiesByClass(FireworkRocketEntity.class, var3.getBoundingBox().expand(4.0), TunnelFlyModule::m_258)) {
               if (this.f_440 && !this.f_449.contains(var19.getId())) {
                  this.f_441 = true;
               }
            }

            if (this.f_440 && this.f_166 > this.f_446 + 12) {
               this.f_440 = false;
            }

            int var29 = this.f_166 - this.f_337;
            if (var6 != 0 && var17 != 0 && !this.f_440 && var29 >= Math.max(4, this.f_445 - 4)) {
               this.f_449.clear();

               for (FireworkRocketEntity var20 : var2.getEntitiesByClass(FireworkRocketEntity.class, var3.getBoundingBox().expand(4.0), TunnelFlyModule::m_257)) {
                  this.f_449.add(var20.getId());
               }

               if (this.m_126(var1, var2, var3)) {
                  this.f_446 = this.f_166 - var29 + this.f_445;
                  this.f_440 = true;
                  this.f_441 = false;
                  this.f_436 = 0;
               }
            } else if (var6 != 0 && var17 != 0 && this.f_440 && !this.f_441 && var29 >= 4 && this.m_126(var1, var2, var3)) {
               this.m_250("relight-lost", "the rocket lit " + var29 + " ticks ago was never seen: another");
               if (++this.f_436 >= 5) {
                  this.m_128("five rockets in a row lit and never seen burning");
                  return;
               }
            }

            if (var6 != 0) {
               this.f_221 = false;
               this.f_437 = 0;
               this.m_132(var2, var3, (var17 == 0), var15);
               if (this.f_438 != null) {
                  return;
               }
            } else if (var17 != 0 && !this.f_221 && var29 >= 3) {
               this.f_440 = false;
               if (!this.m_126(var1, var2, var3)) {
                  return;
               }

               if (++this.f_437 >= 6) {
                  this.m_128("six rockets in a row lit and never seen burning");
                  return;
               }
            }

            if (this.m_125() && var17 != 0 && this.f_166 - this.f_337 < 8) {
               this.f_173 = !(var7 < 0.7) && (!(var11 < -0.06) || !(var7 < 1.4)) ? (!(var9 < 0.4) && !(var7 > 1.2) ? 0.0F : 6.0F) : -3.0F;
               return;
            }
         }

         if (this.f_452) {
            if (var6 != 0 && var3.isGliding()) {
               this.f_173 = -90.0F;
               return;
            }

            this.f_452 = false;
            this.f_221 = true;
            this.m_250("wall-brake", String.format(Locale.ROOT, "the rocket is out (%.2f b/t): down onto the floor", var4));
         } else if (var6 != 0 && this.f_78.get() && this.f_302 != 2 && var9 < 2.6) {
            boolean var27 = ElytraWallBrake.willHitWall(var3, 3.0);
            int var30 = !elyBounceActive && var4 > var15 ? 1 : 0;
            if (var27 || var30 != 0) {
               this.f_452 = true;
               this.f_173 = -90.0F;
               this.m_250(
                  "wall-brake",
                  String.format(
                        Locale.ROOT,
                        "%s with a rocket burning (%.0f blocks of way left): looking straight up until it is out",
                        var27 ? "a wall dead ahead" : "too fast to land in the way left",
                        var13
                     )
                     + this.m_134(var2, var3)
               );
               return;
            }
         }

         int var28 = elyBounceActive || !(var4 > var15) || var6 != 0 && this.f_78.get() && this.f_117.get() ? 0 : 1;
         float var31 = 0.0F;
         byte var33 = 1;
         Vec3d var34 = Vec3d.fromPolar(0.0F, this.f_172);

         for (int var21 = 0; var21 <= 5 && var33 != 0; var21++) {
            var33 = (m_215(var2, BlockPos.ofFloored(var3.getX() + var34.x * var21, this.f_222 - 0.5, var3.getZ() + var34.z * var21))) ? (byte)1 : (byte)0;
         }

         if (var28 != 0) {
            this.f_221 = true;
         }

         if (this.f_221 && var33 != 0) {
            var31 = 25.0F;
         } else if (!(var7 < 0.7) && (!(var11 < -0.06) || !(var7 < 1.4))) {
            if (var9 < 0.4 || var7 > 1.2) {
               var31 = 6.0F;
            }
         } else {
            var31 = var6 != 0 ? -3.0F : -10.0F;
         }

         this.f_173 = var31;
         this.f_180++;
         if (this.f_77.get() && var28 == 0 && this.f_180 >= 17) {
            this.m_169(var3);
            this.f_163 = true;
            this.f_183 = 0;
         } else {
            double var35 = elyBounceActive ? this.f_76.get() / 20.0 : Math.min(this.f_76.get() / 20.0, var15);
            int var23 = var7 < 0.3 && var11 < 0.0 ? 1 : 0;
            if (var6 == 0
               && var28 == 0
               && !this.f_221
               && this.f_166 - this.f_337 >= 20
               && var13 >= this.m_141(var3)
               && (var4 < var35 || var23 != 0)
               && !m_133(this.f_172)) {
               if (var4 >= var35) {
                  String var25 = String.format(Locale.ROOT, "%.2f", var7);
                  this.m_250("rocket-emergency", "floor gap " + var25);
               }

               this.m_161(var1, var3);
            }
         }
      }
   }

   private boolean m_125() {
      return (this.f_118.get() && !this.f_439);
   }

   private boolean m_126(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      if (var3.isOnGround()) {
         return false;
      } else {
         float var4 = this.f_350 ? this.f_348 : var3.getYaw();
         float var5 = this.f_350 ? this.f_349 : var3.getPitch();
         if (var5 > -80.0F) {
            double var6 = Math.toRadians(var4);
            if (this.m_130(var2, var3, -Math.sin(var6), Math.cos(var6), 4.0) < 4.0) {
               this.f_173 = -90.0F;
               return false;
            }
         }

         this.m_161(var1, var3);
         return true;
      }
   }

   public static Vec3d getWindowMoveOverride() {
      TunnelFlyModule var0 = instance;
      return var0 != null && var0.isEnabled() && var0.state == TunnelFlyState.FLY && var0.f_161 && var0.f_194 && var0.f_162 ? var0.f_438 : null;
   }

   private void m_128(String var1) {
      this.f_439 = true;
      this.f_438 = null;
      this.m_250("rocket-window-off", var1 + ": the old rocket flight for the rest of this run");
   }

   private void m_129() {
      if (!this.f_439 && this.f_321 - this.f_444 <= 3) {
         System.arraycopy(this.f_447, 1, this.f_447, 0, this.f_447.length - 1);
         this.f_447[((int[])this.f_447).length - 1] = this.f_321;
         if (this.f_447[0] > 0 && this.f_321 - this.f_447[0] <= 200) {
            this.m_128("4 setbacks in 200 ticks while it drove");
         }
      }
   }

   private double m_130(ClientWorld var1, ClientPlayerEntity var2, double var3, double var5, double var7) {
      Box var9 = var2.getBoundingBox();

      for (double var10 = 0.25; var10 <= var7; var10 += 0.25) {
         Box var12 = var9.offset(var3 * var10, 0.0, var5 * var10);
         if (!m_211(var1, MathHelper.floor(var12.minX), MathHelper.floor(var12.minZ)) || !var1.isSpaceEmpty(var2, var12) || this.m_247(var1, var12)) {
            return var10 - 0.25;
         }
      }

      return var7;
   }

   private double m_131(ClientWorld var1, ClientPlayerEntity var2, double var3, double var5, double var7) {
      Box var9 = var2.getBoundingBox();
      int var10 = Math.abs(var3) >= Math.abs(var5) ? 1 : 0;
      double var11 = 1.66 / Math.max(Math.abs(var3), Math.abs(var5));

      for (double var13 = 0.25; var13 <= var7; var13 += 0.25) {
         double var15 = Math.min(var13, var11);
         Box var17 = var9.offset(var3 * var13, 0.0, var5 * var13).stretch(var10 != 0 ? 0.0 : -var3 * var15, 0.0, var10 != 0 ? -var5 * var15 : 0.0);
         if (!m_211(var1, MathHelper.floor(var17.minX), MathHelper.floor(var17.minZ)) || !var1.isSpaceEmpty(var2, var17) || this.m_247(var1, var17)) {
            return var13 - 0.25;
         }
      }

      return var7;
   }

   private void m_132(ClientWorld var1, ClientPlayerEntity var2, boolean var3, double var4) {
      if (this.f_442 > 0 && this.f_321 - this.f_444 <= 2 && var2.getHealth() < this.f_448 - 0.4F) {
         this.m_128(String.format(Locale.ROOT, "health %.1f -> %.1f while it drove", this.f_448, var2.getHealth()));
      } else {
         this.f_448 = var2.getHealth();
         this.f_442++;
         this.f_444 = this.f_321;
         float var6 = this.routePlanner.routeYaw;
         double var7 = Math.toRadians(var6);
         double var9 = -Math.sin(var7);
         double var11 = Math.cos(var7);
         int var13 = this.routePlanner.getPathY(0);

         for (int var14 = 1; var14 <= Math.min(this.routePlanner.pathLength, 4); var14++) {
            var13 = Math.max(var13, this.routePlanner.getPathY(var14));
         }

         double var42 = var13 + 0.8 - var2.getY();
         double var16 = this.m_143(var1, var2, 1);
         double var18 = this.m_131(var1, var2, var9, var11, 12.0);
         double var20 = Math.min(1.66 / Math.max(Math.abs(var9), Math.abs(var11)), var18 - 4.0);
         if (this.routePlanner.atRouteEnd) {
            var20 = Math.min(var20, Math.max(0.0, this.routePlanner.lookaheadDist - 0.2));
         }

         if (var3) {
            var20 = Math.min(var20, var4);
         }

         if (this.f_166 - this.f_337 >= this.f_445 && (!this.f_440 || !this.f_441)) {
            var20 = Math.min(var20, Math.max(0.0, (var18 - 4.0) / 3.0));
         }

         int var22 = var42 > 0.3 && var18 < 5.0 ? 1 : 0;
         double var23;
         double var25;
         double var27;
         if (var20 >= 0.16 && var22 == 0) {
            var23 = var9 * var20;
            var27 = var11 * var20;
            var25 = MathHelper.clamp(var42, -0.16, 0.16);
            this.f_173 = 0.0F;
            this.f_435 = 0;
         } else {
            double var29 = var9;
            double var31 = var11;
            double var33 = 1.0E9;

            for (int var35 = 1; var35 <= Math.min(this.routePlanner.pathLength, 2); var35++) {
               double var36 = this.routePlanner.getPathX(var35) + 0.5 - var2.getX();
               double var38 = this.routePlanner.getPathZ(var35) + 0.5 - var2.getZ();
               double var40 = Math.hypot(var36, var38);
               if (!(var40 < 0.25) || var35 >= this.routePlanner.pathLength) {
                  if (var40 > 0.001) {
                     var29 = var36 / var40;
                     var31 = var38 / var40;
                     var33 = var40;
                  }
                  break;
               }
            }

            double var43 = var22 == 0 && ++this.f_435 > 4
               ? Math.min(Math.min(0.16 / Math.max(Math.abs(var29), Math.abs(var31)), var33), this.m_130(var1, var2, var29, var31, 1.0))
               : 0.0;
            if (this.routePlanner.atRouteEnd) {
               var43 = Math.min(var43, Math.max(0.0, this.routePlanner.lookaheadDist - 0.2));
            }

            var23 = var29 * var43;
            var27 = var31 * var43;
            var25 = MathHelper.clamp(var42, -0.16, Math.max(0.0, Math.min(1.2, var16 - 0.05)));
            this.f_173 = -90.0F;
         }

         this.f_443 = Math.abs(var23) + Math.abs(var27) < 0.02 && Math.abs(var25) < 0.02 ? this.f_443 + 1 : 0;
         if (this.routePlanner.atRouteEnd && this.routePlanner.lookaheadDist < 0.6) {
            this.f_443 = Math.max(this.f_443, 32);
         }

         if (this.f_443 > 30 && this.m_136(var1, var2)) {
            var25 = -0.16;
         } else if (this.f_443 > 120) {
            this.m_128("nowhere to go and no floor under it");
            return;
         }

         if (this.f_443 == 31) {
            this.m_250(
               "window-blocked",
               String.format(
                  Locale.ROOT,
                  "%.1f clear ahead, aim %.1f off%s: down to the floor",
                  var18,
                  this.routePlanner.lookaheadDist,
                  this.routePlanner.atRouteEnd ? " (the end of the way)" : ""
               )
            );
         }

         this.f_172 = var6;
         this.f_438 = new Vec3d(var23, var25, var27);
         ElytraWallBrake.enabled = false;
      }
   }

   private static boolean m_133(float var0) {
      float var1 = Math.abs(MathHelper.wrapDegrees(var0)) % 90.0F;
      return (var1 > 10.0F && var1 < 80.0F);
   }

   private String m_134(ClientWorld var1, ClientPlayerEntity var2) {
      Vec3d var3 = var2.getVelocity();
      double var4 = var3.horizontalLength();
      if (var4 <= 0.05) {
         return "";
      } else {
         double var6 = this.m_130(var1, var2, var3.x / var4, var3.z / var4, 6.0);
         BlockPos var8 = BlockPos.ofFloored(var2.getX() + var3.x / var4 * (var6 + 0.6), var2.getY() + 0.3, var2.getZ() + var3.z / var4 * (var6 + 0.6));
         return String.format(
            Locale.ROOT,
            "; %.2f b/t, %.2f blocks ahead of the body: %s at %s; straight probe %.0f, route run %.0f, turn %.0f",
            var4,
            var6,
            Registries.BLOCK.getId(var1.getBlockState(var8).getBlock()).getPath(),
            m_243(var8),
            this.m_142(var1, var2, this.f_172),
            this.routePlanner.straightRun,
            Math.min(this.routePlanner.getCornerDistance(), 999.0)
         );
      }
   }

   private void m_135(ClientPlayerEntity var1) {
      this.f_444 = this.f_321;
      this.f_448 = var1.getHealth();
      this.f_173 = -90.0F;
      this.f_438 = new Vec3d(0.0, var1.getEntityWorld() instanceof ClientWorld var2 && this.m_136(var2, var1) ? -0.16 : 0.0, 0.0);
      ElytraWallBrake.enabled = false;
   }

   private boolean m_136(ClientWorld var1, ClientPlayerEntity var2) {
      Box var3 = var2.getBoundingBox();
      return (this.m_143(var1, var2, -1) < 2.95 && !this.m_247(var1, var3.stretch(0.0, -3.0, 0.0)));
   }

   private boolean m_137(ClientWorld var1, ClientPlayerEntity var2) {
      if (!this.f_219 && this.f_321 >= this.f_217) {
         if (m_219(var2.getInventory()) < 0 && !var2.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            return false;
         } else if (Math.abs(MathHelper.wrapDegrees(this.routePlanner.routeYaw - this.f_172)) > 5.0F
            || !var1.isSpaceEmpty(var2, var2.getBoundingBox().offset(0.0, 1.2, 0.0))) {
            return false;
         } else if (!m_133(this.f_172) && !m_133(this.routePlanner.routeYaw)) {
            Vec3d var3 = Vec3d.fromPolar(0.0F, this.f_172);
            Box var4 = new Box(var2.getX() - 0.3, var2.getY() + 0.05, var2.getZ() - 0.3, var2.getX() + 0.3, var2.getY() + 2.95, var2.getZ() + 0.3);

            for (double var5 = 0.25; var5 <= 4.0; var5 += 0.25) {
               if (!var1.isSpaceEmpty(var2, var4.offset(var3.x * var5, 0.0, var3.z * var5))) {
                  return false;
               }
            }

            if (!this.m_125()) {
               double var7 = this.m_141(var2);
               return (this.m_139(var1, var2, this.m_138(var1, var2, this.m_142(var1, var2, this.f_172)), 28.4) >= var7);
            } else {
               return (this.routePlanner.pathLength >= 12 && this.m_142(var1, var2, this.f_172) >= 10.0);
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private double m_138(ClientWorld var1, ClientPlayerEntity var2, double var3) {
      Vec3d var5 = Vec3d.fromPolar(0.0F, this.f_172);
      double var6 = (var2.isOnGround() ? var2.getY() : this.f_222) - 0.5;
      int var8 = 0;

      for (int var9 = 0; var9 <= (int)var3; var9++) {
         if (m_215(var1, BlockPos.ofFloored(var2.getX() + var5.x * var9, var6, var2.getZ() + var5.z * var9))) {
            var8 = 0;
         } else if (++var8 > 9) {
            return Math.max(0.0, (double)(var9 - var8));
         }
      }

      return var3;
   }

   private double m_139(ClientWorld var1, ClientPlayerEntity var2, double var3, double var5) {
      Vec3d var7 = Vec3d.fromPolar(0.0F, this.f_172);
      double var8 = (var2.isOnGround() ? var2.getY() : this.f_222) - 0.5;
      int var10 = 0;
      int var11 = (int)Math.ceil(var5);

      for (int var12 = (int)var3; var12 >= 0; var12--) {
         if (m_215(var1, BlockPos.ofFloored(var2.getX() + var7.x * var12, var8, var2.getZ() + var7.z * var12))) {
            if (++var10 >= var11) {
               return var12 + var10 - 1;
            }
         } else {
            var10 = 0;
         }
      }

      return Math.max(0.0, var10 - 1.0);
   }

   private double m_140(ClientWorld var1, ClientPlayerEntity var2) {
      double var3 = this.m_142(var1, var2, this.f_172);
      return this.routePlanner.getCornerDistance() >= 95.0 ? var3 : Math.min(this.routePlanner.getCornerDistance(), var3);
   }

   private double m_141(ClientPlayerEntity var1) {
      int var2 = m_219(var1.getInventory());
      ItemStack var3 = var2 >= 0 ? var1.getInventory().getStack(var2) : var1.getOffHandStack();
      FireworksComponent var4 = (FireworksComponent)var3.get(DataComponentTypes.FIREWORKS);
      int var5 = 10 * (1 + (var4 == null ? 1 : var4.flightDuration())) + 13;
      return this.f_78.get() && this.f_117.get() ? Math.max(0, var5 - 14) * 1.7 + 8.0 : var5 * 1.7 + 20.4 + 8.0;
   }

   private double m_142(ClientWorld var1, ClientPlayerEntity var2, float var3) {
      double var4 = var2.getY() - (var2.isOnGround() ? 0.0 : this.m_143(var1, var2, -1));
      if (var2.isOnGround() || var4 >= this.f_222 - 0.5) {
         this.f_222 = var4;
      }

      double var6 = this.f_222;
      Vec3d var8 = Vec3d.fromPolar(0.0F, var3);
      Box var9 = new Box(var2.getX() - 0.4, var6 + 0.35, var2.getZ() - 0.4, var2.getX() + 0.4, var6 + 1.9, var2.getZ() + 0.4);

      for (double var10 = 0.5; var10 <= 140.0; var10 += 0.5) {
         Box var12 = var9.offset(var8.x * var10, 0.0, var8.z * var10);
         if (!m_211(var1, MathHelper.floor(var12.minX), MathHelper.floor(var12.minZ)) || !var1.isSpaceEmpty(var2, var12) || this.m_247(var1, var12)) {
            return var10 - 0.5;
         }
      }

      return 140.0;
   }

   private double m_143(ClientWorld var1, ClientPlayerEntity var2, int var3) {
      Box var4 = var2.getBoundingBox();

      for (double var5 = 0.1; var5 <= 3.0; var5 += 0.1) {
         if (!var1.isSpaceEmpty(var2, var4.offset(0.0, var3 * var5, 0.0))) {
            return var5 - 0.1;
         }
      }

      return 3.0;
   }

   private void m_144(ClientPlayerEntity var1, double var2) {
      if (!LivingEntity.canGlideWith(var1.getEquippedStack(EquipmentSlot.CHEST), EquipmentSlot.CHEST)) {
         this.m_238("Your elytra can't glide any more.");
      } else {
         int var4 = Math.abs(MathHelper.wrapDegrees(this.routePlanner.routeYaw - this.f_172)) > 40.0F ? 1 : 0;
         double var5 = var1.isOnGround() ? var2 + 0.2 : var2;
         int var7 = 0;
         if (var1.isOnGround() && var1.getEntityWorld() instanceof ClientWorld var8 && this.routePlanner.hasRoute) {
            Vec3d var16 = var1.getVelocity();
            double var10 = Math.toRadians(this.f_172);
            double var12 = var16.x - Math.sin(var10) * 0.2;
            double var14 = var16.z + Math.cos(var10) * 0.2;
            if (Math.max(Math.abs(var12), Math.abs(var14)) + 0.05 > 0.4) {
               var7 = !m_145(var8, var1, var12, var14, Math.min(this.routePlanner.lookaheadDist, 12.0)) ? 1 : 0;
            }

            if ((var7 != 0) != this.f_220) {
               this.m_250(
                  "clip-coast",
                  var7 != 0
                     ? String.format(
                        Locale.ROOT,
                        "a jump now (%.2f b/t) would cut a corner within %.0f blocks: no jump",
                        var5,
                        Math.min(this.routePlanner.lookaheadDist, 12.0)
                     )
                     : "clear: jumping again"
               );
            }

            this.f_220 = (var7 != 0);
         }

         this.f_165 = !(var4 == 0
               && !(this.routePlanner.straightRun < 8.0)
               && !(var5 > (this.routePlanner.straightRun - 4.0) / 11.0)
               && (!(var5 > 0.6) || !(this.routePlanner.getCornerDistance() < var5 * 13.0 + 2.0))
               && !this.f_220);
         this.f_164 = (!var1.isTouchingWater() && !var1.isInLava());
         if (this.f_164) {
            this.m_200();
         } else {
            DigInput.set(true, true, true);
         }
      }
   }

   private static boolean m_145(ClientWorld var0, ClientPlayerEntity var1, double var2, double var4, double var6) {
      double var8 = Math.hypot(var2, var4);
      if (var8 < 0.001) {
         return true;
      } else {
         double var10 = var2 / var8;
         double var12 = var4 / var8;
         var2 = var10 * (var8 + 0.05);
         var4 = var12 * (var8 + 0.05);
         int var14 = Math.abs(var2) < Math.abs(var4) ? 1 : 0;
         int var15 = Math.min(Math.abs(var2), Math.abs(var4)) > 0.6 * Math.max(Math.abs(var2), Math.abs(var4)) ? 1 : 0;
         Box var16 = new Box(var1.getX() - 0.3, var1.getY() + 1.01, var1.getZ() - 0.3, var1.getX() + 0.3, var1.getY() + 1.7, var1.getZ() + 0.3);

         for (double var17 = 0.0; var17 <= var6; var17 += 0.15) {
            Box var19 = var16.offset(var10 * var17, 0.0, var12 * var17);
            if (var0.isSpaceEmpty(var1, var19)
               && (!m_146(var0, var1, var19, var2, var4, (var14 != 0)) || var15 != 0 && !m_146(var0, var1, var19, var2, var4, var14 == 0))) {
               return false;
            }
         }

         return true;
      }
   }

   private static boolean m_146(ClientWorld var0, ClientPlayerEntity var1, Box var2, double var3, double var5, boolean var7) {
      if (var7 && !m_147(var0, var1, var2, Axis.Z, var5)) {
         return false;
      } else {
         Box var8 = var7 ? var2.offset(0.0, 0.0, var5) : var2;
         if (!m_147(var0, var1, var8, Axis.X, var3)) {
            return false;
         } else {
            return !(!var7 && !m_147(var0, var1, var8.offset(var3, 0.0, 0.0), Axis.Z, var5));
         }
      }
   }

   private static boolean m_147(ClientWorld var0, ClientPlayerEntity var1, Box var2, Axis var3, double var4) {
      if (Math.abs(var4) < 1.0E-7) {
         return true;
      } else {
         Box var6 = var3 == Axis.X ? var2.stretch(var4, 0.0, 0.0) : var2.stretch(0.0, 0.0, var4);
         return (Math.abs(VoxelShapes.calculateMaxOffset(var3, var2, var0.getBlockCollisions(var1, var6), var4) - var4) < 1.0E-7);
      }
   }

   private void m_148(ClientPlayerEntity var1) {
      if (!LivingEntity.canGlideWith(var1.getEquippedStack(EquipmentSlot.CHEST), EquipmentSlot.CHEST)) {
         this.m_238("Your chest slot can't glide (put an elytra on).");
      } else {
         this.m_200();
         this.f_161 = true;
         this.f_164 = this.f_165 = false;
         this.f_173 = 0.0F;
         this.m_241(var1);
         this.m_250("takeoff", "ely bounce");
      }
   }

   private void m_149(ClientPlayerEntity var1) {
      this.m_200();
      this.f_161 = true;
      this.f_164 = this.f_165 = false;
      this.f_173 = 0.0F;
      this.m_241(var1);
      this.m_250("takeoff", "run (on foot)");
   }

   private void m_150(ClientPlayerEntity var1) {
      this.m_186(var1, this.f_172, 0.0F);
      double var2 = Math.toRadians(this.f_172);
      this.m_197(var1.getX() - Math.sin(var2) * 3.0, var1.getZ() + Math.cos(var2) * 3.0);
      int var4 = Math.abs(MathHelper.wrapDegrees(this.routePlanner.routeYaw - this.f_172)) > 40.0F ? 1 : 0;
      int var5;
      if (var1.isTouchingWater() || var1.isInLava()) {
         var5 = 1;
      } else if (!var1.isOnGround()) {
         var5 = 0;
      } else if (var1.horizontalCollision) {
         var5 = 1;
      } else {
         var5 = var4 == 0 && var1.isSprinting() && this.routePlanner.straightRun >= 5.0 && this.routePlanner.getCornerDistance() >= 5.0 ? 1 : 0;
      }

      DigInput.set(true, (var5 != 0), true);
      this.f_145 = true;
   }

   private void m_151(MinecraftClient var1, ClientPlayerEntity var2) {
      this.m_187(var2, this.f_172, 0.0F, 0.6F);
      if (!LivingEntity.canGlideWith(var2.getEquippedStack(EquipmentSlot.CHEST), EquipmentSlot.CHEST)) {
         this.m_238("Your chest slot can't glide (put an elytra on).");
      } else if (++this.f_181 > 80) {
         this.m_120(var2.getBlockPos());
         this.m_154(var2, "couldn't take off");
      } else if (var2.isOnGround()) {
         this.f_332 = 0;
         DigInput.set(true, true);
         this.f_145 = true;
      } else {
         this.m_200();
         if (++this.f_332 >= 2) {
            if (!(var2.getVelocity().y <= 0.05)) {
               if (var2.checkGliding()) {
                  DigInput.set(false, true);
                  this.f_145 = true;
                  this.f_351 = true;
                  var2.networkHandler.sendPacket(new ClientCommandC2SPacket(var2, Mode.START_FALL_FLYING));
                  this.f_161 = true;
                  this.f_180 = 0;
                  this.f_163 = false;
                  this.f_181 = 0;
                  this.f_173 = 0.0F;
                  this.m_241(var2);
                  this.m_250("takeoff", "");
                  this.f_215 = this.f_321;
                  this.f_218 = 0.0;
                  this.m_161(var1, var2);
               }
            }
         }
      }
   }

   private void m_152() {
      if (this.f_215 >= 0) {
         int var1 = this.f_321 - this.f_215;
         this.f_215 = -1;
         if (var1 <= 60 && !(this.f_218 >= 1.0)) {
            this.f_216++;
            this.f_217 = this.f_321 + 600;
            this.m_250(
               "rocket-failed",
               String.format(
                  Locale.ROOT, "down %d ticks after the takeoff, never above %.2f b/t (%d in a row): no rocket for %d s", var1, this.f_218, this.f_216, 30
               )
            );
            if (this.f_216 >= 3 && !this.f_219) {
               this.f_219 = true;
               int var2 = this.f_216;
               this.m_250("rockets-off", var2 + " rocket takeoffs in a row came straight back down: the bounce for the rest of this run");
            }
         } else {
            this.f_216 = 0;
         }
      }
   }

   private void m_153(ClientPlayerEntity var1) {
      if (!var1.isOnGround() && !var1.isTouchingWater()) {
         if (var1.checkGliding()) {
            DigInput.set(false, true);
            this.f_145 = true;
            this.f_351 = true;
            var1.networkHandler.sendPacket(new ClientCommandC2SPacket(var1, Mode.START_FALL_FLYING));
            this.f_180 = 0;
         }
      }
   }

   private void m_154(ClientPlayerEntity var1, String var2) {
      if (this.f_166 < 20 && this.f_152 != null) {
         this.m_120(this.f_152);
         if (this.f_151 != null) {
            int var3 = this.f_151.axis() == Axis.X ? 1 : 0;

            for (int var4 = this.f_151.lo(); var4 <= this.f_151.hi(); var4 += 4) {
               this.m_120(new BlockPos(var3 != 0 ? var4 : this.f_151.cell().getX(), this.f_151.cell().getY(), var3 != 0 ? this.f_151.cell().getZ() : var4));
            }
         }

         int var10002 = this.f_166;
         String var10003 = m_243(this.f_152);
         String var10004 = this.routePlanner.failureReason;
         String var10005 = m_243(var1.getBlockPos());
         String var5 = var1.isOnGround() ? "" : ", in the air";
         String var6 = var10005;
         String var7 = var10004;
         String var8 = var10003;
         int var9 = var10002;
         this.m_250("flight-failed", "after " + var9 + " ticks; not picking " + var8 + " again; route: " + var7 + "; standing at " + var6 + var5);
      }

      if (this.f_166 < 20) {
         this.f_195 = this.f_321 + 100;
      }

      if (this.f_194) {
         this.m_152();
      }

      this.f_161 = false;
      this.f_194 = false;
      this.f_164 = this.f_165 = false;
      this.m_168();
      this.m_200();
      this.state = TunnelFlyState.TUNNEL;
      this.f_137 = m_242(var1);
      this.tunnelDirection = this.f_166 < 20 && this.f_133 != null ? this.f_133 : Direction.fromHorizontalDegrees(this.f_172);
      Direction var12 = this.m_157(var1, this.tunnelDirection);
      if (var12 != this.tunnelDirection) {
         String var13 = this.tunnelDirection.getId();
         String var10 = var12.getId();
         String var11 = var13;
         this.m_250("new-ground", var11 + " -> " + var10);
         this.tunnelDirection = var12;
      }

      this.f_134 = this.tunnelDirection;
      this.f_138 = null;
      this.f_143 = 0;
      this.m_241(var1);
      this.f_150 = 14;
      this.f_171 = 2;
      this.m_250("land", var2);
      f_1.info("[Petey's TunnelFly Base Finder] Back to digging ({}).", var2);
   }

   private static long m_155(int var0, int var1) {
      return (long)var0 << 32 | var1 & 4294967295L;
   }

   private int m_156(int var1, int var2) {
      return TunnelRoutePlanner.countUnseenChunks(this.f_228, var1 >> 4, var2 >> 4, this.f_224);
   }

   private Direction m_157(ClientPlayerEntity var1, Direction var2) {
      Direction var3 = var2;
      int var4 = -1;
      int var5 = 0;

      for (Direction var9 : f_58) {
         int var10 = this.m_156(var1.getBlockX() + var9.getOffsetX() * 160, var1.getBlockZ() + var9.getOffsetZ() * 160);
         if (var9 == var2) {
            var5 = var10;
         }

         if (var10 > var4) {
            var4 = var10;
            var3 = var9;
         }
      }

      return var5 * 2 >= var4 ? var2 : var3;
   }

   private boolean m_158(long var1) {
      int var3 = BlockPos.unpackLongX(var1);
      int var4 = BlockPos.unpackLongY(var1);
      int var5 = BlockPos.unpackLongZ(var1);
      long var6 = m_159(var3, var4, var5);
      if (!this.f_341.contains(var6) && !this.f_94.contains(var6)) {
         ClientPlayerEntity var8 = MinecraftClient.getInstance().player;
         return (var8 != null
               && (this.state == TunnelFlyState.FLY || this.state == TunnelFlyState.TUNNEL)
               && var3 == var8.getBlockX()
               && var5 == var8.getBlockZ()
               && Math.abs(var4 - var8.getBlockY()) <= 1);
      } else {
         return true;
      }
   }

   private static long m_159(double var0, double var2, double var4) {
      return BlockPos.asLong(MathHelper.floor(var0) >> 1, MathHelper.floor(var2) >> 1, MathHelper.floor(var4) >> 1);
   }

   private boolean m_160(ClientPlayerEntity var1) {
      return var1.getEntityWorld().getEntitiesByClass(FireworkRocketEntity.class, var1.getBoundingBox().expand(4.0), TunnelFlyModule::m_256).isEmpty();
   }

   private void m_161(MinecraftClient var1, ClientPlayerEntity var2) {
      Hand var3 = Hand.MAIN_HAND;
      int var4 = -1;
      if (var2.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
         var3 = Hand.OFF_HAND;
      } else if (!var2.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) {
         var4 = m_219(var2.getInventory());
         if (var4 < 0) {
            this.m_238("Out of firework rockets.");
            return;
         }

         this.f_340 = var2.getInventory().getSelectedSlot();
         var2.getInventory().setSelectedSlot(var4);
      }

      ItemStack var5 = var3 == Hand.OFF_HAND ? var2.getOffHandStack() : var2.getMainHandStack();
      FireworksComponent var6 = (FireworksComponent)var5.get(DataComponentTypes.FIREWORKS);
      this.f_445 = 10 * (1 + (var6 == null ? 1 : var6.flightDuration()));
      String var10002;
      if (this.m_125()) {
         String var7 = this.f_440 ? "; takes over from the one burning" : "";
         int var8 = this.f_445;
         var10002 = "burns " + var8 + " ticks at least" + var7;
      } else {
         var10002 = "";
      }

      this.m_250("rocket", var10002);
      this.f_337 = this.f_166;
      var1.interactionManager.interactItem(var2, var3);
   }

   private void m_162(MinecraftClient var1, ClientPlayerEntity var2) {
      this.state = TunnelFlyState.LEAVING;
      this.f_182 = 0;
      this.m_182();
      this.m_200();
      String var10002 = this.f_342;
      String var3 = this.f_343 == null ? "?" : m_243(this.f_343);
      String var4 = var10002;
      this.m_250("leave", var4 + " at " + var3);
      if (!this.f_161) {
         this.m_164(var1, 1858359640953272825L);
      } else {
         if (this.f_270 != null) {
            Body var10001 = ModuleChat.body();
            String var5 = this.f_270;
            ModuleChat.send(this, var10001.danger(var5 + " Landing, then leaving."));
         } else {
            Body var8 = ModuleChat.body().danger("Found ");
            var10002 = this.f_342;
            String var6 = m_243(this.f_343);
            String var7 = var10002;
            ModuleChat.send(this, var8.text(var7 + " at " + var6 + ". Landing."));
         }
      }
   }

   private void m_163(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      if (!this.f_161 || var3.isOnGround() || ++this.f_182 > 100) {
         this.m_164(var1, 1858359640953272825L);
      } else if (this.m_247(var2, var3.getBoundingBox().stretch(0.0, -3.0, 0.0))) {
         this.m_164(var1, 1858359640953272825L);
      } else {
         this.f_173 = 25.0F;
      }
   }

   private void m_164(MinecraftClient var1, long var2) {
      this.m_168();
      this.f_161 = false;
      String var12;
      if (this.f_270 != null) {
         var12 = this.f_270;
         String var5 = this.f_343 == null ? "?" : m_243(this.f_343);
         String var6 = var12;
         var12 = var6 + " Left at " + var5 + ".";
      } else {
         var12 = this.f_342;
         String var7 = this.f_343 == null ? "?" : m_243(this.f_343);
         String var8 = var12;
         var12 = "Found " + var8 + " at " + var7;
      }

      String var4 = var12;
      if (this.f_270 != null) {
         ModuleChat.send(this, ModuleChat.body().danger(var4));
      } else {
         Body var10001 = ModuleChat.body().danger("Found ");
         String var10002 = this.f_342;
         String var9 = this.f_343 == null ? "?" : m_243(this.f_343);
         String var10 = var10002;
         ModuleChat.send(this, var10001.text(var10 + " at " + var9));
      }

      f_1.info("[Petey's TunnelFly Base Finder] {}", var4);
      this.requestDisable();
      PacketRecorder.recordLeavingSnapshot(var4);
      if (var1.getNetworkHandler() != null) {
         var1.getNetworkHandler().getConnection().disconnect(Text.literal("Petey's TunnelFly Base Finder: " + var4));
      }
   }

   public static void applyPreMovementLook(ClientPlayerEntity var0) {
      TunnelFlyModule var1 = instance;
      if (var1 != null && var1.isEnabled() && var1.f_161 && !var1.m_19() && var0 == MinecraftClient.getInstance().player) {
         if (var1.f_308 != 1 && var1.f_357 <= 0 && !var1.supplyManager.isBusy()) {
            float var2 = var1.f_172;
            float var3 = var1.f_173;
            if (var1.f_115.get()) {
               float[] var4 = var1.m_192(var0, var2, var3);
               var2 = var4[0];
               var3 = var4[1];
            }

            var1.f_174 = var0.getYaw();
            var1.f_175 = var0.getPitch();
            var1.f_176 = var0.bodyYaw;
            var1.f_177 = var0.renderYaw;
            var1.f_178 = var0.renderPitch;
            var0.setYaw(var2);
            var0.setPitch(var3);
            var1.f_162 = true;
         }
      }
   }

   public static float computeDroneLookYaw(float var0) {
      TunnelFlyModule var1 = instance;
      return var1 != null && var1.isEnabled() && var1.state == TunnelFlyState.FLY && DroneCameraController.isActive()
         ? var0 + MathHelper.wrapDegrees(var1.f_172 - var0)
         : Float.NaN;
   }

   private void m_167(MinecraftClient var1) {
      if (this.f_351) {
         this.f_351 = false;
         DigInput.set(false, false);
      }

      if (this.f_438 != null) {
         if (this.f_162 && var1.player != null && this.state == TunnelFlyState.FLY) {
            var1.player.setVelocity(this.f_438);
         }

         this.f_438 = null;
      }

      if (this.f_162) {
         ClientPlayerEntity var2 = var1.player;
         this.f_162 = false;
         if (var2 != null) {
            float var3 = computeDroneLookYaw(this.f_174);
            if (!Float.isNaN(var3)) {
               float[] var4 = computeGridRotationFrom(var3, 0.0F, this.f_174, this.f_175);
               this.f_174 = var4[0];
               this.f_175 = var4[1];
            }

            var2.setYaw(this.f_174);
            var2.setPitch(this.f_175);
            var2.setHeadYaw(this.f_174);
            var2.bodyYaw = this.f_176;
            var2.renderYaw = this.f_177 + (this.f_174 - this.f_177) * 0.5F;
            var2.renderPitch = this.f_178 + (this.f_175 - this.f_178) * 0.5F;
         }
      }
   }

   private void m_168() {
      if (this.f_162) {
         this.m_167(MinecraftClient.getInstance());
      }
   }

   private void m_169(ClientPlayerEntity var1) {
      var1.networkHandler.sendPacket(new ClientCommandC2SPacket(var1, Mode.START_FALL_FLYING));
   }

   private static BlockAim m_170(ClientWorld var0, ClientPlayerEntity var1, BlockPos var2) {
      Vec3d var3 = var1.getEyePos();
      Vec3d var4 = new Vec3d(var2.getX() + 0.5 - var3.x, var2.getY() + 0.5 - var3.y, var2.getZ() + 0.5 - var3.z);
      float var5 = (float)Math.toDegrees(Math.atan2(-var4.x, var4.z));
      float var6 = (float)(-Math.toDegrees(Math.atan2(var4.y, Math.hypot(var4.x, var4.z))));
      Vec3d var7 = var3.add(Vec3d.fromPolar(var6, var5).multiply(var1.getBlockInteractionRange()));
      BlockHitResult var8 = var0.raycast(new RaycastContext(var3, var7, ShapeType.OUTLINE, FluidHandling.NONE, var1));
      return var8 instanceof BlockHitResult && var8.getType() == Type.BLOCK && var8.getBlockPos().equals(var2)
         ? new BlockAim(var8.getSide(), var5, var6)
         : null;
   }

   private void m_171(ClientWorld var1, ClientPlayerEntity var2) {
      BlockPos var3 = this.f_138;
      this.f_454 = var3.equals(this.f_453) ? this.f_454 + 1 : 1;
      this.f_453 = var3;
      String var10002 = m_243(var3);
      String var10003 = m_243(var2.getBlockPos());
      int var4 = this.f_454;
      String var5 = var10003;
      String var6 = var10002;
      this.m_250("dig-unreachable", var6 + ": no look the drill can use reaches it from " + var5 + "; picked again from here (" + var4 + ")");
      this.m_182();
      if (this.f_454 >= 3 && this.state == TunnelFlyState.ACQUIRE) {
         this.f_454 = 0;
         String var7 = m_243(var3);
         if (!this.m_69(var1, var2, "no look reaches " + var7)) {
            String var8 = m_243(var3);
            this.m_119(var2, false, "no look reaches " + var8);
         }
      }
   }

   private static boolean m_172(ClientPlayerEntity var0, BlockPos var1, float var2, float var3) {
      Vec3d var4 = var0.getEyePos();
      return new Box(var1).contract(0.08).raycast(var4, var4.add(Vec3d.fromPolar(var3, var2).multiply(var0.getBlockInteractionRange() + 1.0))).isPresent();
   }

   private static boolean m_173(ClientWorld var0, ClientPlayerEntity var1, BlockPos var2, float var3, float var4) {
      Vec3d var5 = var1.getEyePos();
      BlockHitResult var6 = var0.raycast(
         new RaycastContext(var5, var5.add(Vec3d.fromPolar(var4, var3).multiply(var1.getBlockInteractionRange())), ShapeType.OUTLINE, FluidHandling.NONE, var1)
      );
      return (var6 instanceof BlockHitResult && var6.getType() == Type.BLOCK && var6.getBlockPos().equals(var2));
   }

   private BlockAim m_174(ClientWorld var1, ClientPlayerEntity var2, BlockPos var3, Direction var4) {
      Direction var5 = var4 != null ? var4 : this.tunnelDirection;
      if (var5 != null && var5.getAxis().isHorizontal()) {
         float var6 = var5.getPositiveHorizontalDegrees();
         float var7 = MathHelper.clamp(var2.getPitch(), -89.0F, 89.0F);

         for (int var8 = 0; var8 < 2; var8++) {
            for (float var12 : new float[]{0.0F, 4.0F, -4.0F, 8.0F, -8.0F, 14.0F, -14.0F, 20.0F, -20.0F}) {
               if (var8 != 1 || !(Math.abs(var12) > 14.0F)) {
                  float var13 = var6 + var12;
                  float var14 = Float.NaN;
                  float var15 = Float.MAX_VALUE;
                  float var16 = Float.NaN;

                  for (float var17 = -88.5F; var17 <= 88.6F; var17++) {
                     boolean var18 = m_173(var1, var2, var3, var13, var17);
                     if (var18 && Float.isNaN(var16)) {
                        var16 = var17;
                     }

                     if ((!var18 || var17 + 1.5F > 88.6F) && !Float.isNaN(var16)) {
                        float var19 = var18 ? var17 : var17 - 1.5F;
                        float var20 = (var16 + var19) * 0.5F;
                        float var21 = Math.abs(var20 - var7);
                        if (var21 < var15 && m_173(var1, var2, var3, var13, var20) && (var8 == 1 || m_172(var2, var3, var13, var20))) {
                           var15 = var21;
                           var14 = var20;
                        }

                        var16 = Float.NaN;
                     }
                  }

                  if (!Float.isNaN(var14)) {
                     Vec3d var22 = var2.getEyePos();
                     BlockHitResult var23 = var1.raycast(
                        new RaycastContext(
                           var22,
                           var22.add(Vec3d.fromPolar(var14, var13).multiply(var2.getBlockInteractionRange())),
                           ShapeType.OUTLINE,
                           FluidHandling.NONE,
                           var2
                        )
                     );
                     return new BlockAim(var23.getSide(), var2.getYaw() + MathHelper.wrapDegrees(var13 - var2.getYaw()), var14);
                  }
               }
            }
         }
      }

      return m_175(var1, var2, var3, var4);
   }

   private static BlockAim m_175(ClientWorld var0, ClientPlayerEntity var1, BlockPos var2, Direction var3) {
      BlockAim var4 = m_170(var0, var1, var2);
      if (var4 == null || var3 != null && Direction.fromHorizontalDegrees(var4.yaw()) != var3) {
         Vec3d var5 = var1.getEyePos();
         double[] var6 = new double[]{0.0, -0.3, 0.3};

         for (Direction var10 : Direction.values()) {
            for (double var14 : var6) {
               for (double var19 : var6) {
                  double var21 = var2.getX() + 0.5 + var10.getOffsetX() * 0.45;
                  double var23 = var2.getY() + 0.5 + var10.getOffsetY() * 0.45;
                  double var25 = var2.getZ() + 0.5 + var10.getOffsetZ() * 0.45;
                  if (var10.getAxis() == Axis.X) {
                     var23 += var14;
                     var25 += var19;
                  } else if (var10.getAxis() == Axis.Y) {
                     var21 += var14;
                     var25 += var19;
                  } else {
                     var21 += var14;
                     var23 += var19;
                  }

                  Vec3d var27 = new Vec3d(var21 - var5.x, var23 - var5.y, var25 - var5.z);
                  if (!(var27.lengthSquared() > var1.getBlockInteractionRange() * var1.getBlockInteractionRange())) {
                     float var28 = (float)Math.toDegrees(Math.atan2(-var27.x, var27.z));
                     float var29 = (float)(-Math.toDegrees(Math.atan2(var27.y, Math.hypot(var27.x, var27.z))));
                     if (var3 == null || Direction.fromHorizontalDegrees(var28) == var3) {
                        Vec3d var30 = var5.add(Vec3d.fromPolar(var29, var28).multiply(var1.getBlockInteractionRange()));
                        BlockHitResult var31 = var0.raycast(new RaycastContext(var5, var30, ShapeType.OUTLINE, FluidHandling.NONE, var1));
                        if (var31 instanceof BlockHitResult && var31.getType() == Type.BLOCK && var31.getBlockPos().equals(var2)) {
                           return new BlockAim(var31.getSide(), var28, var29);
                        }
                     }
                  }
               }
            }
         }

         return null;
      } else {
         return var4;
      }
   }

   private void m_176(BlockPos var1, Direction var2, float var3, float var4) {
      MinecraftClient var5 = MinecraftClient.getInstance();
      if (this.f_106.get() && var5.player != null && var5.world != null) {
         Direction var6 = m_181(var5.world, var5.player, var1);
         if (var6 != null
            && m_172(var5.player, var1, var5.player.getYaw(), var5.player.getPitch())
            && (!this.f_131 || Direction.fromHorizontalDegrees(var5.player.getYaw()) == Direction.fromHorizontalDegrees(var3))) {
            var2 = var6;
            var3 = var5.player.getYaw();
            var4 = var5.player.getPitch();
         }
      }

      this.f_138 = var1;
      this.f_139 = var2;
      this.f_140 = var3;
      this.f_141 = var4;
      this.f_142 = 0;
      this.f_466 = 0;
      if (!var1.equals(this.f_326)) {
         this.f_326 = var1;
         this.f_325 = false;
         this.f_289 = 0;
      }
   }

   private void m_177(ClientWorld var1) {
      if (this.f_106.get() && this.f_317 != 0) {
         this.f_317 = 0;
      }

      int var2 = DigWatch.ticksSinceRefused();
      if (this.f_106.get() && var2 <= 1 && this.f_321 - this.f_299 > 2) {
         this.f_299 = this.f_321;
         String var10002 = m_243(DigWatch.refusedPos());
         int var5 = Math.round(this.f_112.get() * 20.0F);
         String var6 = var10002;
         this.m_250("dig-refused", var6 + " put back at once; no dig for " + var5 + " ticks");
      }

      if (this.f_327 != null) {
         BlockState var3 = var1.getBlockState(this.f_327);
         if (!var3.isAir() && var3.getFluidState().isEmpty() && !(var3.getBlock() instanceof FallingBlock)) {
            if (this.f_106.get()) {
               int var4 = Math.round(this.f_112.get() * 20.0F);
               this.f_291 = this.f_321 + var4;
               this.f_317 = this.f_320 = this.f_318 = 0;
               String var16 = m_243(this.f_327);
               int var8 = this.f_324;
               String var9 = var16;
               this.m_250("dig-refused", var9 + " put back; finished " + var8 + " ticks after it was started; no dig for " + var4 + " ticks");
               this.f_327 = null;
               return;
            }

            if (this.f_320 > 0) {
               this.f_319 = Math.min(96, this.f_319 * 2);
            }

            this.f_320 = this.f_318 = 0;
            if (this.f_317 < 1) {
               this.f_317++;
            }

            String var15 = m_243(this.f_327);
            int var10 = this.f_317;
            int var11 = this.f_324;
            String var12 = var15;
            this.m_250("dig-refused", var12 + " put back; finished " + var11 + " ticks after it was started; pace now " + var10);
            this.f_327 = null;
         } else if (this.f_321 - this.f_323 > 6) {
            this.f_327 = null;
            if (this.f_320 > 0) {
               this.f_320--;
            }

            if (this.f_317 > 0 && ++this.f_318 >= (this.state == TunnelFlyState.DESCEND ? this.f_319 * 2 : this.f_319)) {
               this.f_317--;
               this.f_318 = 0;
               this.f_320 = 8;
               int var13 = this.f_319;
               int var14 = this.f_317;
               this.m_250("dig-pace", "pace " + var14 + " after " + var13 + " clean digs");
            } else if (this.f_317 == 0 && ++this.f_318 >= 40) {
               this.f_318 = 0;
               this.f_319 = 12;
            }
         }
      }
   }

   private int m_178(float var1) {
      int var2 = MathHelper.ceil(1.0F / var1 - 1.0E-4F);

      int var3 = switch (this.f_317) {
         case 0 -> var2;
         case 1 -> MathHelper.ceil(3.5F / var1) + 1;
         case 2 -> MathHelper.ceil(5.0F / var1) + 1;
         default -> MathHelper.ceil(10.0F / var1) + 1;
      };
      return Math.max(var2, Math.min(var3, var2 + 40));
   }

   private void m_179(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      this.m_187(var3, this.f_140, this.f_141, 0.6F);
      BlockState var4 = var2.getBlockState(this.f_138);
      if (var4.isAir() || !var4.getFluidState().isEmpty()) {
         BlockPos var16 = this.f_138;
         this.f_149.add(var16.asLong());
         if (onBlockDugCallback != null) {
            lastDigTicks = this.f_325 ? this.f_321 - this.f_322 - 1 : -1;
            lastDigDelta = this.f_68;
            if (this.f_69 != null) {
               lastDugBlockId = Registries.BLOCK.getId(this.f_69).toString();
            }

            onBlockDugCallback.accept(var16, Direction.fromHorizontalDegrees(this.f_140));
         }

         if (this.f_131) {
            Direction var17 = Direction.fromHorizontalDegrees(this.f_140).rotateYClockwise();

            for (int var20 = -1; var20 <= 1; var20++) {
               for (int var22 = -1; var22 <= 1; var22++) {
                  this.f_149.add(BlockPos.asLong(var16.getX() + var17.getOffsetX() * var20, var16.getY() + var22, var16.getZ() + var17.getOffsetZ() * var20));
               }
            }

            this.f_376 = var16;
            this.f_377 = Direction.fromHorizontalDegrees(this.f_140);
         }

         this.f_138 = null;
         this.m_241(var3);
         this.f_327 = var16;
         this.f_323 = this.f_321;
         this.f_324 = this.f_325 ? this.f_321 - this.f_322 - 1 : -1;
         Direction var18 = Direction.fromHorizontalDegrees(this.f_140).rotateYClockwise();
         byte var21 = 0;

         for (int var23 = this.f_131 ? -1 : 0; var23 <= (this.f_131 ? 1 : 0) && var21 == 0; var23++) {
            var21 = (byte)((var2.getBlockState(
                  this.f_346.set(var16.getX() + var18.getOffsetX() * var23, var16.getY() + (this.f_131 ? 2 : 1), var16.getZ() + var18.getOffsetZ() * var23)
               )
               .getBlock() instanceof FallingBlock) ? 1 : 0);
         }

         if (var21 != 0) {
            this.f_477 = this.f_321 + 10;
            String var9 = m_243(var16);
            this.m_250("gravel", "gravel or sand over the cut at " + var9 + ": nothing walked into until it is down");
         }

         this.f_143 = var21 != 0 ? 8 : (this.f_131 ? 3 : 0);
         this.f_231 = 0;
      } else if (!this.m_5() || var1.interactionManager.isBreakingBlock()) {
         if (++this.f_142 > 400) {
            String var10 = m_243(this.f_138);
            this.m_220("Couldn't break the block at " + var10 + ".");
         } else {
            float var5 = var4.calcBlockBreakingDelta(var3, var2, this.f_138);
            this.f_68 = var5;
            this.f_69 = var4.getBlock();
            int var6 = this.f_325
                  && this.f_317 > 0
                  && var5 > 0.0F
                  && var5 < 1.0F
                  && this.f_321 - this.f_322 < this.m_178(var5) - MathHelper.ceil(1.0F / var5 - 1.0E-4F) + 1
               ? 1
               : 0;
            if (this.f_115.get() && var6 == 0 && !var1.interactionManager.isBreakingBlock()) {
               if (m_181(var2, var3, this.f_138) == null) {
                  if (this.f_466 < 60 && m_173(var2, var3, this.f_138, this.f_140, this.f_141)) {
                     if (++this.f_466 > 5) {
                        this.m_200();
                     }

                     return;
                  }

                  BlockAim var7 = this.m_174(var2, var3, this.f_138, this.f_131 ? Direction.fromHorizontalDegrees(this.f_140) : null);
                  if (var7 == null && this.state == TunnelFlyState.ACQUIRE) {
                     if (++this.f_455 >= 10) {
                        this.f_455 = 0;
                        this.m_171(var2, var3);
                        return;
                     }
                  } else {
                     this.f_455 = 0;
                  }

                  if (var7 != null && ++this.f_466 < 60) {
                     this.f_140 = var7.yaw();
                     this.f_141 = var7.pitch();
                     this.f_139 = var7.face();
                     this.m_187(var3, this.f_140, this.f_141, 0.6F);
                     if (this.f_466 > 5) {
                        this.m_200();
                     }

                     return;
                  }
               } else {
                  this.f_466 = 0;
               }
            }

            if (var6 == 0) {
               MultiPlayerGameModeAccessor var19 = (MultiPlayerGameModeAccessor)var1.interactionManager;
               if (!this.f_115.get()
                  && !var1.interactionManager.isBreakingBlock()
                  && var19.petey$getDestroyDelay() <= 0
                  && this.f_289 < 2
                  && m_181(var2, var3, this.f_138) == null) {
                  BlockAim var8 = this.f_106.get()
                     ? m_175(var2, var3, this.f_138, this.f_131 ? Direction.fromHorizontalDegrees(this.f_140) : null)
                     : m_170(var2, var3, this.f_138);
                  if (var8 != null && (!this.f_131 || Direction.fromHorizontalDegrees(var8.yaw()) == Direction.fromHorizontalDegrees(this.f_140))) {
                     this.f_289++;
                     String var10002 = m_243(this.f_138);
                     int var10003 = Math.round(this.f_140);
                     int var10004 = Math.round(this.f_141);
                     int var10005 = Math.round(var8.yaw());
                     int var11 = Math.round(var8.pitch());
                     int var12 = var10005;
                     int var13 = var10004;
                     int var14 = var10003;
                     String var15 = var10002;
                     this.m_250("dig-reaim", var15 + ": the crosshair was on something else; look " + var14 + " " + var13 + " -> " + var12 + " " + var11);
                     this.f_140 = var8.yaw();
                     this.f_141 = var8.pitch();
                     this.f_139 = var8.face();
                     this.m_187(var3, this.f_140, this.f_141, 0.6F);
                     return;
                  }

                  this.f_289 = 2;
               }

               if (this.m_180(var1, this.f_138, this.f_139) || !this.f_325 && var1.interactionManager.isBreakingBlock()) {
                  this.f_325 = true;
                  this.f_322 = this.f_321;
                  this.f_289 = 0;
               }
            }

            this.f_316 = true;
            var3.swingHand(Hand.MAIN_HAND);
         }
      }
   }

   private boolean m_180(MinecraftClient var1, BlockPos var2, Direction var3) {
      MultiPlayerGameModeAccessor var4 = (MultiPlayerGameModeAccessor)var1.interactionManager;
      ClientPlayerEntity var5 = var1.player;
      if (this.f_288 != null) {
         if (!var1.world.getBlockState(this.f_288).isAir() && var1.interactionManager.isBreakingBlock() && m_181(var1.world, var5, this.f_288) != null) {
            var1.interactionManager.updateBlockBreakingProgress(this.f_288, this.f_287);
            return false;
         }

         this.f_288 = null;
      }

      if (var1.interactionManager.isBreakingBlock() || var4.petey$getDestroyDelay() > 0) {
         var1.interactionManager.updateBlockBreakingProgress(var2, this.f_285 == var2.asLong() ? this.f_286 : var3);
         return false;
      } else if (this.m_5()) {
         return false;
      } else {
         if (this.f_115.get()) {
            if (m_181(var1.world, var5, var2) != null && !this.m_196(var5, var2)) {
               if (this.f_467 == 4) {
                  String var11 = m_243(var2);
                  this.m_250("dig-edge", var11 + ": the look is on it but not well inside it (startOk); waiting");
               }

               if (++this.f_467 == 8 && var2.equals(this.f_138)) {
                  BlockAim var30 = m_170(var1.world, var5, var2);
                  if (var30 == null || this.f_131 && Direction.fromHorizontalDegrees(var30.yaw()) != Direction.fromHorizontalDegrees(this.f_140)) {
                     var30 = this.m_174(var1.world, var5, var2, this.f_131 ? Direction.fromHorizontalDegrees(this.f_140) : null);
                     if (var30 != null && !m_172(var5, var2, var30.yaw(), var30.pitch())) {
                        var30 = null;
                     }
                  }

                  if (var30 != null && (!this.f_131 || Direction.fromHorizontalDegrees(var30.yaw()) == Direction.fromHorizontalDegrees(this.f_140))) {
                     this.f_140 = var30.yaw();
                     this.f_141 = var30.pitch();
                     this.m_187(var5, this.f_140, this.f_141, 0.6F);
                  }
               }

               if (this.f_467 < 40) {
                  return false;
               }

               String var12 = m_243(var2);
               this.m_250("dig-edge", var12 + ": 40 ticks and startOk never passed; dug all the same");
            }

            this.f_467 = 0;
         } else {
            int var6 = Math.abs(MathHelper.wrapDegrees(var5.getYaw() - this.f_276)) < 0.05F && Math.abs(var5.getPitch() - this.f_277) < 0.05F ? 1 : 0;
            if (var6 == 0 && ++this.f_290 < (this.f_106.get() ? 10 : 3)) {
               if (this.f_106.get() && this.f_290 == 1) {
                  String var13 = m_243(var2);
                  this.m_250("dig-look", var13 + ": the look changed this tick; the click waits until the server has it");
               }

               return false;
            }

            this.f_290 = 0;
            int var7 = this.f_106.get() ? this.f_113.getInt() : 0;
            int var8 = this.f_106.get() ? Math.max(var7, this.f_115.get() ? 0 : Math.round(this.f_114.get() * 20.0F)) : 0;
            int var9 = var7 > 0 && this.f_292 < var7 ? 1 : 0;
            int var10 = this.f_293 < var8 ? 1 : 0;
            if (var9 != 0 && this.f_294 < 30 || var10 != 0 && this.f_294 < var8 + 30) {
               if (++this.f_294 == 6 && var9 != 0) {
                  this.m_200();
               }

               if (this.f_294 == 1 && var10 != 0 && var8 > var7) {
                  String var36 = m_243(var2);
                  int var15 = this.f_293;
                  String var16 = var36;
                  this.m_250("dig-still", var16 + ": the look changed " + var15 + " ticks ago; the click waits until it has been still " + var8);
               }

               return false;
            }

            if (var9 != 0 || var10 != 0) {
               String var10002 = m_243(var2);
               int var17 = this.f_293;
               int var18 = this.f_292;
               int var19 = this.f_294;
               String var20 = var10002;
               this.m_250(
                  "dig-unsettled",
                  var20 + ": still moving after " + var19 + " ticks (feet still " + var18 + " ticks, look " + var17 + "); clicked all the same"
               );
            }

            this.f_294 = 0;
         }

         Direction var31 = m_181(var1.world, var5, var2);
         if (var31 != null) {
            var3 = var31;
         } else {
            Vec3d var32 = var5.getEyePos();
            BlockHitResult var33 = var1.world
               .raycast(
                  new RaycastContext(
                     var32,
                     var32.add(Vec3d.fromPolar(var5.getPitch(), var5.getYaw()).multiply(var5.getBlockInteractionRange())),
                     ShapeType.OUTLINE,
                     FluidHandling.NONE,
                     var5
                  )
               );
            if (var33.getType() == Type.BLOCK) {
               BlockPos var34 = var33.getBlockPos();
               BlockState var35 = var1.world.getBlockState(var34);
               if (var35.getCollisionShape(var1.world, var34).isEmpty() && var35.getFluidState().isEmpty()) {
                  if (this.f_284 != var34.asLong()) {
                     this.f_284 = var34.asLong();
                     String var38 = String.valueOf(Registries.BLOCK.getId(var35.getBlock()));
                     String var39 = m_243(var34);
                     String var21 = m_243(var2);
                     String var22 = var39;
                     String var23 = var38;
                     this.m_250("dig-clear", var23 + " at " + var22 + " is under the crosshair, in front of " + var21 + ": dug first");
                  }

                  var1.interactionManager.attackBlock(var34, var33.getSide());
                  if (var1.interactionManager.isBreakingBlock()) {
                     this.f_288 = var34;
                     this.f_287 = var33.getSide();
                  }

                  return false;
               }

               if (m_213(var1.world, var34)
                  && (var34.getY() >= m_242(var5) || var2.getY() < m_242(var5))
                  && !this.m_245(var1.world, var34, var5.getHorizontalFacing())) {
                  if (this.f_284 != var34.asLong()) {
                     this.f_284 = var34.asLong();
                     String var37 = String.valueOf(Registries.BLOCK.getId(var35.getBlock()));
                     String var10003 = m_243(var34);
                     String var24 = m_243(var2);
                     String var25 = var10003;
                     String var26 = var37;
                     this.m_250("dig-way", var26 + " at " + var25 + " is under the crosshair, in the way of " + var24 + ": dug first");
                  }

                  var1.interactionManager.attackBlock(var34, var33.getSide());
                  if (var1.interactionManager.isBreakingBlock()) {
                     this.f_288 = var34;
                     this.f_287 = var33.getSide();
                  }

                  return false;
               }
            }

            if (this.f_106.get()) {
               if (this.f_284 != var2.asLong()) {
                  this.f_284 = var2.asLong();
                  this.f_295 = 0;
                  String var27 = m_243(var2);
                  this.m_250("dig-blind", var27 + ": the crosshair is on something else and no look reaches it; not dug");
               }

               if (++this.f_295 % 10 == 0) {
                  this.f_289 = 0;
               }

               if (this.f_295 > 100) {
                  this.f_295 = 0;
                  this.f_284 = Long.MIN_VALUE;
                  String var28 = m_243(var2);
                  this.m_220("No look reaches the block at " + var28 + ".");
               }

               return false;
            }

            if (this.f_284 != var2.asLong()) {
               this.f_284 = var2.asLong();
               String var29 = m_243(var2);
               this.m_250("dig-blind", var29 + ": the crosshair is on something else; dug all the same");
            }
         }

         this.f_286 = var3;
         this.f_285 = var2.asLong();
         var1.interactionManager.attackBlock(var2, var3);
         return var1.interactionManager.isBreakingBlock();
      }
   }

   private static Direction m_181(ClientWorld var0, ClientPlayerEntity var1, BlockPos var2) {
      Vec3d var3 = var1.getEyePos();
      Vec3d var4 = var3.add(Vec3d.fromPolar(var1.getPitch(), var1.getYaw()).multiply(var1.getBlockInteractionRange()));
      BlockHitResult var5 = var0.raycast(new RaycastContext(var3, var4, ShapeType.OUTLINE, FluidHandling.NONE, var1));
      return var5.getType() == Type.BLOCK && var5.getBlockPos().equals(var2) ? var5.getSide() : null;
   }

   private void m_182() {
      MinecraftClient var1 = MinecraftClient.getInstance();
      if ((this.f_138 != null || this.f_223 != null) && var1.interactionManager != null) {
         var1.interactionManager.cancelBlockBreaking();
      }

      this.f_223 = null;
      this.f_138 = null;
      this.f_326 = null;
   }

   private void m_183(ClientPlayerEntity var1) {
      if (!m_217(var1.getMainHandStack())) {
         int var2 = m_218(var1.getInventory());
         if (var2 >= 0) {
            var1.getInventory().setSelectedSlot(var2);
         }
      }
   }

   private boolean m_184(ClientPlayerEntity var1) {
      ItemStack var2 = var1.getMainHandStack();
      if (m_217(var2) && var2.isDamageable() && var2.getMaxDamage() - var2.getDamage() <= this.f_74.getInt()) {
         String var10001 = var2.getName().getString();
         int var3 = var2.getMaxDamage() - var2.getDamage();
         String var4 = var10001;
         this.m_238("Your " + var4 + " is down to " + var3 + " durability.");
         return true;
      } else {
         return false;
      }
   }

   private void m_185(ClientPlayerEntity var1, Direction var2, int var3, int var4) {
      DigInput.set(true, false, true);
      this.f_145 = true;
      this.f_456 = var2 != null && var2.getAxis().isHorizontal() ? var2 : null;
      this.f_457 = var3;
      this.f_458 = var4;
   }

   private void m_186(ClientPlayerEntity var1, float var2, float var3) {
      this.m_187(var1, var2, var3, 8.0F);
   }

   private void m_187(ClientPlayerEntity var1, float var2, float var3, float var4) {
      if (this.f_115.get()) {
         this.humanLookController.setTarget(var2, var3, var4);
      } else {
         var1.setYaw(var1.getYaw() + MathHelper.wrapDegrees(var2 - var1.getYaw()));
         var1.setPitch(var3);
         var1.setHeadYaw(var1.getYaw());
      }
   }

   private void m_188(ClientPlayerEntity var1) {
      this.f_465 = false;
      if (!this.humanLookController.isActive()) {
         this.humanLookController.activate(var1.getYaw(), var1.getPitch());
      } else if (!this.f_462 || var1.getYaw() != this.f_460 || var1.getPitch() != this.f_461) {
         this.humanLookController.syncCurrent(var1.getYaw(), var1.getPitch());
      }

      this.f_463 = this.humanLookController.getYaw();
      this.f_464 = this.humanLookController.getPitch();
      this.humanLookController.tick(this.f_116.get());
      var1.setYaw(this.humanLookController.getYaw());
      var1.setPitch(this.humanLookController.getPitch());
      var1.setHeadYaw(this.humanLookController.getYaw());
      this.f_460 = var1.getYaw();
      this.f_461 = var1.getPitch();
      this.f_462 = true;
   }

   public static void interpolateHumanLook(float var0) {
      TunnelFlyModule var1 = instance;
      if (var1 != null && var1.isEnabled() && var1.state != null && var1.f_115.get() && var1.f_462 && var1.humanLookController.isActive() && !var1.f_162) {
         ClientPlayerEntity var2 = MinecraftClient.getInstance().player;
         if (var2 != null && var2.getYaw() == var1.f_460 && var2.getPitch() == var1.f_461) {
            float var3 = MathHelper.clamp(var0, 0.0F, 1.0F);
            var2.setYaw(var1.f_463 + MathHelper.wrapDegrees(var1.humanLookController.getYaw() - var1.f_463) * var3);
            var2.setPitch(var1.f_464 + (var1.humanLookController.getPitch() - var1.f_464) * var3);
            var1.f_460 = var2.getYaw();
            var1.f_461 = var2.getPitch();
         }
      }
   }

   private void m_190() {
      ClientPlayerEntity var1 = MinecraftClient.getInstance().player;
      if (var1 != null && this.f_115.get() && this.f_462 && this.humanLookController.isActive() && var1.getYaw() == this.f_460 && var1.getPitch() == this.f_461
         )
       {
         var1.setYaw(this.humanLookController.getYaw());
         var1.setPitch(this.humanLookController.getPitch());
         this.f_460 = var1.getYaw();
         this.f_461 = var1.getPitch();
      }
   }

   public static float[] computeGridRotationFrom(float var0, float var1, float var2, float var3) {
      TunnelFlyModule var4 = instance;
      return var4 != null && var4.f_115.get()
         ? HumanRotationController.quantizeGcd(var2 + MathHelper.wrapDegrees(var0 - var2), var1, var2, var3)
         : new float[]{var0, var1};
   }

   private float[] m_192(ClientPlayerEntity var1, float var2, float var3) {
      float var4 = this.f_350 ? this.f_348 : var1.getYaw();
      float var5 = this.f_350 ? this.f_349 : var1.getPitch();
      return HumanRotationController.quantizeGcd(var4 + MathHelper.wrapDegrees(var2 - var4), var3, var4, var5);
   }

   private void m_193(ClientPlayerEntity var1, float var2, float var3) {
      if (!this.f_115.get()) {
         this.m_186(var1, var2, var3);
      } else {
         float[] var4 = this.m_192(var1, var2, var3);
         var1.setYaw(var4[0]);
         var1.setPitch(var4[1]);
         var1.setHeadYaw(var4[0]);
         this.humanLookController.snapTo(var4[0], var4[1]);
         this.f_460 = var4[0];
         this.f_461 = var4[1];
         this.f_462 = true;
      }
   }

   public static float[] computeHumanLookAngles(ClientPlayerEntity var0, float var1, float var2) {
      TunnelFlyModule var3 = instance;
      return var3 != null && var3.isEnabled() && var3.f_115.get() && var3.m_19() && var0 == MinecraftClient.getInstance().player
         ? var3.m_192(var0, var1, var2)
         : null;
   }

   static boolean lookAtSlowly(ClientPlayerEntity var0, float var1, float var2, float var3) {
      TunnelFlyModule var4 = instance;
      if (var4 != null && var4.isEnabled() && var4.f_115.get()) {
         var4.humanLookController.setTarget(var1, var2, var3);
         return var4.humanLookController.isSettledAt(var1, var2, Math.max(var3, 1.0F));
      } else {
         var0.setYaw(var0.getYaw() + MathHelper.wrapDegrees(var1 - var0.getYaw()));
         var0.setPitch(var2);
         return true;
      }
   }

   private boolean m_196(ClientPlayerEntity var1, BlockPos var2) {
      if (this.f_468 < 2) {
         return false;
      } else {
         Box var3 = new Box(var2);
         Vec3d var4 = var1.getEyePos();
         if (var3.contains(var4)) {
            return true;
         } else {
            Box var5 = var3.contract(0.08);
            double var6 = var1.getBlockInteractionRange() + 1.0;
            Vec3d var8 = Vec3d.fromPolar(var1.getPitch(), var1.getYaw()).multiply(var6);
            Vec3d var9 = var1.getVelocity();

            for (double var10 = 0.0; var10 <= 1.61; var10 += 0.8) {
               Vec3d var12 = var4.add(var9.x * var10, var1.isOnGround() ? 0.0 : var9.y * var10, var9.z * var10);
               if (var5.raycast(var12, var12.add(var8)).isEmpty()) {
                  return false;
               }
            }

            return !(this.f_350 && var5.raycast(var4, var4.add(Vec3d.fromPolar(this.f_349, this.f_348).multiply(var6))).isEmpty());
         }
      }
   }

   private void m_197(double var1, double var3) {
      this.f_465 = true;
      this.f_469 = var1;
      this.f_470 = var3;
      this.f_456 = null;
   }

   public static void updateWalkKeys() {
      TunnelFlyModule var0 = instance;
      ClientPlayerEntity var1 = MinecraftClient.getInstance().player;
      if (var0 != null
         && var1 != null
         && var0.isEnabled()
         && var0.state != null
         && var0.f_115.get()
         && var0.humanLookController.isActive()
         && DigInput.forward()) {
         double var3 = 0.0;
         boolean var5 = var0.f_465;
         if (!var5 && var0.f_456 != null) {
            int var32 = var0.f_456.getAxis() == Axis.X ? 1 : 0;
            double var33 = var32 != 0 ? var0.f_458 + 0.5 - var1.getZ() : var0.f_457 + 0.5 - var1.getX();
            double var35 = Math.toRadians(var1.getYaw());
            double var11 = -Math.sin(var35);
            double var13 = Math.cos(var35);
            double var15 = Math.cos(var35);
            double var17 = Math.sin(var35);
            double var19 = var0.f_456.getOffsetX() * var11 + var0.f_456.getOffsetZ() * var13;
            double var21 = var0.f_456.getOffsetX() * var15 + var0.f_456.getOffsetZ() * var17;
            int var23 = var19 > 0.383 ? 1 : 0;
            int var24 = var19 < -0.383 ? 1 : 0;
            int var25 = var21 > 0.383 ? 1 : 0;
            int var26 = var21 < -0.383 ? 1 : 0;
            if (Math.abs(var33) > 0.18 || var0.f_471 != 0 && Math.abs(var33) > 0.06 && Math.signum(var33) == var0.f_471) {
               var0.f_471 = var33 > 0.0 ? 1 : -1;
               double var27 = (var32 != 0 ? var13 : var11) * var33;
               double var29 = (var32 != 0 ? var17 : var15) * var33;
               if (Math.abs(var29) >= Math.abs(var27)) {
                  var25 = var29 > 0.0 ? 1 : 0;
                  var26 = var29 < 0.0 ? 1 : 0;
               } else {
                  var23 = var27 > 0.0 ? 1 : 0;
                  var24 = var27 < 0.0 ? 1 : 0;
               }
            } else {
               var0.f_471 = 0;
            }

            DigInput.keys((var23 != 0), (var24 != 0), (var25 != 0), (var26 != 0));
         } else {
            float var2;
            if (var5) {
               double var6 = var0.f_469 - var1.getX();
               double var8 = var0.f_470 - var1.getZ();
               var3 = Math.hypot(var6, var8);
               if (var3 < 0.08) {
                  DigInput.keys(false, false, false, false);
                  return;
               }

               var2 = (float)Math.toDegrees(Math.atan2(-var6, var8));
            } else {
               var2 = var0.humanLookController.getTargetYaw();
               var0.humanLookController.tightenTolerance(0.6F);
            }

            float var31 = MathHelper.wrapDegrees(var2 - var1.getYaw());
            float var7 = Math.abs(var31);
            int var34 = var31 < -22.5F && var31 > -157.5F ? 1 : 0;
            int var9 = var31 > 22.5F && var31 < 157.5F ? 1 : 0;
            if (var5 && var34 == 0 && var9 == 0 && var7 < 90.0F) {
               double var10 = var3 * Math.sin(Math.toRadians(var31));
               if (Math.abs(var10) > 0.18 || var0.f_471 != 0 && Math.abs(var10) > 0.06 && Math.signum(var10) == var0.f_471) {
                  var0.f_471 = var10 > 0.0 ? 1 : -1;
                  var9 = var10 > 0.0 ? 1 : 0;
                  var34 = var10 < 0.0 ? 1 : 0;
               } else {
                  var0.f_471 = 0;
               }
            } else {
               var0.f_471 = 0;
            }

            DigInput.keys((var7 < 67.5F), (var7 > 112.5F), (var34 != 0), (var9 != 0));
         }
      }
   }

   private boolean m_199() {
      return (this.f_115.get() && this.humanLookController.isMoving());
   }

   private void m_200() {
      DigInput.set(false, false);
      this.f_145 = false;
      this.f_456 = null;
   }

   private boolean m_201(ClientWorld var1) {
      if (!this.f_125.isEmpty() && !this.f_126.isEmpty()) {
         HashMap<Block, List<BlockPos>> var2 = new HashMap<>();
         ObjectIterator var3 = this.f_126.long2ObjectEntrySet().iterator();

         while (var3.hasNext()) {
            Entry var4 = (Entry)var3.next();
            long var5 = var4.getLongKey();
            if (var1.getBlockState(this.f_127.set(var5)).getBlock() != var4.getValue()) {
               var3.remove();
            } else if (m_202(var1, var5)) {
               var2.computeIfAbsent((Block)var4.getValue(), TunnelFlyModule::m_255).add(BlockPos.fromLong(var5));
            }
         }

         int var10 = 0;

         for (java.util.Map.Entry<Block, List<BlockPos>> var13 : var2.entrySet()) {
            if (BaseClusterScanner.isShulkerBox(var13.getKey())) {
               var10 += var13.getValue().size();
            }
         }

         for (java.util.Map.Entry<Block, List<BlockPos>> var14 : var2.entrySet()) {
            Integer var6 = this.f_125.get(var14.getKey());
            int var7 = BaseClusterScanner.isShulkerBox(var14.getKey()) ? var10 : var14.getValue().size();
            if (var6 != null && var7 >= var6) {
               String var8 = BaseClusterScanner.isShulkerBox(var14.getKey()) ? "Shulker Box" : var14.getKey().getName().getString();
               this.f_342 = var7 + "x " + var8;
               this.f_343 = var14.getValue().get(0);
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean m_202(ClientWorld var0, long var1) {
      BlockPos var3 = BlockPos.fromLong(var1);

      for (Direction var7 : Direction.values()) {
         BlockPos var8 = var3.offset(var7);
         if (m_211(var0, var8.getX(), var8.getZ()) && var0.getBlockState(var8).isAir()) {
            return true;
         }
      }

      return false;
   }

   private Path m_203(String var1) {
      Path var10000 = FabricLoader.getInstance().getConfigDir().resolve("petey-paid");
      String var2 = Integer.toHexString(var1.hashCode());
      return var10000.resolve("tunnelfly-memory-" + var2 + ".bin");
   }

   private void m_204(String var1) {
      this.f_96 = var1;
      this.f_94.clear();
      if (!f_347) {
      }
   }

   private void m_205() {
      this.f_97 = System.currentTimeMillis();
      if (this.f_96 != null && !f_347) {
      }
   }

   private void m_206() {
      this.f_94.clear();
      this.f_228.clear();
      if (this.f_96 != null) {
         try {
            Files.deleteIfExists(this.m_203(this.f_96));
         } catch (IOException var2) {
         }
      }

      ModuleChat.send(this, ModuleChat.body().text("Forgot every tunnel it has flown and every chunk it has seen on this server."));
   }

   private void m_207(ClientPlayerEntity var1) {
      BlockPos var2 = var1.getBlockPos();
      BlockPos var3 = this.baseScanner.findNearestLargeCluster(var2, this.f_99);
      HiddenEspModule var4 = (HiddenEspModule)ModuleRegistry.get(HiddenEspModule.class);
      if (var4 != null && var4.isEnabled()) {
         double var5 = var3 == null ? Double.MAX_VALUE : Math.sqrt(var3.getSquaredDistance(var2));

         for (BlockPos var8 : HiddenEspModule.exposedFindPositions) {
            if (!this.f_99.contains(BlockPos.asLong(var8.getX() >> 4, var8.getY() >> 4, var8.getZ() >> 4))) {
               double var9 = Math.sqrt(var8.getSquaredDistance(var2));
               if (var9 >= 24.0 && var9 <= 150.0 && var9 < var5) {
                  var5 = var9;
                  var3 = var8;
               }
            }
         }
      }

      if (var3 != null && Math.sqrt(var3.getSquaredDistance(var2)) < 24.0) {
         this.f_99.add(BlockPos.asLong(var3.getX() >> 4, var3.getY() >> 4, var3.getZ() >> 4));
         var3 = null;
      }

      if (var3 != null && !var3.equals(this.routePlanner.curiousTarget)) {
         String var10002 = m_243(var3);
         long var11 = Math.round(Math.sqrt(var3.getSquaredDistance(var2)));
         String var13 = var10002;
         this.m_250("curious", "leaning toward " + var13 + ", " + var11 + " blocks off");
      }

      this.routePlanner.curiousTarget = var3;
   }

   private void m_208(ClientPlayerEntity var1, double var2, int var4) {
      Spot var5 = DonutRegions.at(var1.getX(), var1.getZ());
      String var6 = String.format(Locale.ROOT, "%.1f%%", var2 * 100.0);
      String var10004 = m_243(var1.getBlockPos());
      String var10005;
      if (var5 == null) {
         var10005 = "";
      } else {
         String var9 = m_221(var5);
         var10005 = " (" + var9 + ")";
      }

      String var10 = var10005;
      String var11 = var10004;
      this.m_250("activity", var6 + " of the rock in y -64..-30 dug out, " + var4 + " chunks round " + var11 + var10);
      if (var5 != null && !var5.equals(this.f_93)) {
         this.f_93 = var5;
      }

      double var7 = this.f_91.get();
      if (!(var7 > 0.0) || !(var2 * 100.0 >= var7)) {
         this.f_101 = 0;
      } else if (++this.f_101 >= 2 && this.f_259 == 0 && this.state != TunnelFlyState.LEAVING) {
         this.f_101 = 0;
         this.m_226("This goliath is ripped up (" + var6 + " of the rock under y -30 dug out).");
      }
   }

   private void m_209(String var1) {
      this.m_250("base", var1);
      f_1.info("[Petey's TunnelFly Base Finder] {}", var1);
      ModuleChat.send(this, ModuleChat.body().danger("Found: ").text(var1));
      this.baseScanner.sendWebhook(this.f_89.get(), var1);
   }

   private static List m_210(MinecraftClient var0) {
      ArrayList var1 = new ArrayList();

      for (AbstractClientPlayerEntity var3 : var0.world.getPlayers()) {
         if (var3 != var0.player && var3.getUuid().version() != 2) {
            var1.add(var3.getGameProfile().name());
         }
      }

      return var1;
   }

   private static boolean m_211(ClientWorld var0, int var1, int var2) {
      return (var0.getChunkManager().getWorldChunk(var1 >> 4, var2 >> 4) != null);
   }

   private static boolean m_212(ClientWorld var0, int var1, int var2, int var3) {
      return (m_214(var0, new BlockPos(var1, var2, var3)) && m_214(var0, new BlockPos(var1, var2 + 1, var3)));
   }

   private static boolean m_213(ClientWorld var0, BlockPos var1) {
      BlockState var2 = var0.getBlockState(var1);
      return (!var2.isAir() && var2.getFluidState().isEmpty() && !var2.getCollisionShape(var0, var1).isEmpty() && var2.getHardness(var0, var1) >= 0.0F);
   }

   private static boolean m_214(ClientWorld var0, BlockPos var1) {
      BlockState var2 = var0.getBlockState(var1);
      return (var2.getCollisionShape(var0, var1).isEmpty() && var2.getFluidState().isEmpty());
   }

   private static boolean m_215(ClientWorld var0, BlockPos var1) {
      BlockState var2 = var0.getBlockState(var1);
      return (var2.getFluidState().isEmpty() && !var2.getCollisionShape(var0, var1).isEmpty());
   }

   private static boolean m_216(ClientWorld var0, BlockPos var1) {
      if (!var0.getBlockState(var1).getFluidState().isEmpty()) {
         return true;
      } else {
         for (Direction var5 : Direction.values()) {
            if (!var0.getBlockState(var1.offset(var5)).getFluidState().isEmpty()) {
               return true;
            }
         }

         return false;
      }
   }

   private static boolean m_217(ItemStack var0) {
      return var0.isIn(ItemTags.PICKAXES);
   }

   private static int m_218(PlayerInventory var0) {
      for (int var1 = 0; var1 < PlayerInventory.getHotbarSize(); var1++) {
         if (m_217(var0.getStack(var1))) {
            return var1;
         }
      }

      return -1;
   }

   private static int m_219(PlayerInventory var0) {
      for (int var1 = 0; var1 < PlayerInventory.getHotbarSize(); var1++) {
         if (var0.getStack(var1).isOf(Items.FIREWORK_ROCKET)) {
            return var1;
         }
      }

      return -1;
   }

   private void m_220(String var1) {
      if (this.f_249.get() && !elyBounceBlockActions) {
         this.m_226(var1);
      } else {
         this.m_238(var1);
      }
   }

   private static String m_221(Spot var0) {
      String var10000 = DonutRegions.NAMES[var0.region()];
      int var1 = var0.cell() + 1;
      String var2 = var10000;
      return var2 + " " + var1;
   }

   private Set<Spot> m_222() {
      HashSet var1 = new HashSet();

      for (String var3 : this.f_251.get()) {
         for (int var4 = 0; var4 < ((String[])DonutRegions.NAMES).length; var4++) {
            String var7 = DonutRegions.NAMES[var4];
            String var5 = var7 + " ";
            if (var3.startsWith(var5) && f_473[var4] != null) {
               try {
                  int var6 = Integer.parseInt(var3.substring(var5.length()).trim()) - 1;
                  if (var6 >= 0 && var6 < DonutRegions.CELLS[var4].length) {
                     var1.add(new Spot(var4, var6));
                  }
               } catch (NumberFormatException var8) {
               }
            }
         }
      }

      return var1;
   }

   private String m_223(ClientPlayerEntity var1) {
      Set<Spot> var2 = this.m_222();
      if (!var2.isEmpty() && var1 != null) {
         Spot var3 = DonutRegions.at(var1.getX(), var1.getZ());
         int var4 = var3 == null ? -1 : var3.region();
         int[] var5 = new int[((String[])DonutRegions.NAMES).length];

         for (Spot var7 : var2) {
            var5[var7.region()]++;
         }

         int var12 = -1;
         double var13 = 0.0;

         for (int var9 = 0; var9 < var5.length; var9++) {
            if (var9 != var4 && var5[var9] != 0 && f_473[var9] != null) {
               double var10 = (double)var5[var9] / DonutRegions.CELLS[var9].length;
               if (var10 > var13) {
                  var12 = var9;
                  var13 = var10;
               }
            }
         }

         if (var12 >= 0) {
            return f_473[var12];
         } else {
            return var4 >= 0 && ((int[])f_472)[var4] >= 0 ? f_473[((int[])f_472)[var4]] : null;
         }
      } else {
         return null;
      }
   }

   private void m_224() {
      MinecraftClient var1 = MinecraftClient.getInstance();
      Set<Spot> var2 = this.m_222();
      var1.execute(() -> this.m_253(var1, var2));
   }

   private boolean m_225(MinecraftClient var1, ClientPlayerEntity var2) {
      if (!elyBounceBlockActions && !var2.isDead()) {
         float var3 = var2.getHealth();
         if (!var2.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) && !(var3 > 10.0F)) {
            if (var3 <= 4.0F) {
               this.f_270 = String.format(Locale.ROOT, "Health %.1f and no totem in the offhand: left the server.", var3);
               this.f_342 = this.f_270;
               this.f_343 = var2.getBlockPos();
               this.state = TunnelFlyState.LEAVING;
               this.m_182();
               this.m_200();
               this.m_250("never-die", this.f_270);
               this.m_164(var1, 1858359640953272825L);
               return true;
            } else {
               if (!this.f_272) {
                  this.f_272 = true;
                  this.m_250("never-die", String.format(Locale.ROOT, "health %.1f, no totem in the offhand: /rtp now", var3));
                  ModuleChat.send(this, ModuleChat.body().danger(String.format(Locale.ROOT, "Health %.1f and no totem: /rtp now.", var3)));
                  this.f_259 = 0;
                  this.f_273 = true;
                  this.m_226("5 hearts and no totem in the offhand.");
               }

               return false;
            }
         } else {
            if (var3 > 10.0F) {
               this.f_272 = false;
            }

            return false;
         }
      } else {
         return false;
      }
   }

   private void m_226(String var1) {
      if (this.f_259 == 0) {
         MinecraftClient var2 = MinecraftClient.getInstance();
         ClientPlayerEntity var3 = var2.player;
         this.m_182();
         this.m_200();
         this.m_39(var2, var3);
         this.supplyManager.reset(var2);
         this.f_395 = this.f_398 = this.f_402 = this.f_302 = 0;
         if (this.state == TunnelFlyState.FLY && var3 != null) {
            this.m_154(var3, "going to /rtp");
         }

         this.f_259 = 1;
         this.f_260 = this.f_261 = 0;
         this.f_269 = var1;
         this.f_255 = !(!this.f_273 && this.f_197 <= 0);
         this.f_254 = 0;
         this.f_253 = this.f_255 ? null : this.m_223(var3);
         this.m_250("rtp-ask", var1);
      }
   }

   private String m_227() {
      if (this.f_253 != null) {
         return this.f_253;
      } else {
         for (int var1 = 0; var1 < ((String[])f_243).length; var1++) {
            if (this.f_250.is(f_243[var1])) {
               return f_244[var1];
            }
         }

         return f_244[0];
      }
   }

   private void m_228(MinecraftClient var1, ClientPlayerEntity var2) {
      this.m_200();
      if (var2.isSprinting()) {
         var2.setSprinting(false);
      }

      this.m_241(var2);
      this.f_274.clear();
      this.f_260++;
      if (this.f_259 == 1) {
         if (this.f_273 || var2.isOnGround() && !var2.isGliding() || this.f_260 >= 200 || this.f_197 != 0) {
            this.f_273 = false;
            this.f_267 = var2.getX();
            this.f_268 = var2.getZ();
            ClientPlayNetworkHandler var10000 = var2.networkHandler;
            String var7 = this.m_227();
            var10000.sendChatCommand("rtp " + var7);
            this.f_262++;
            String var24 = this.m_227();
            String var8 = this.f_269;
            String var9 = var24;
            this.m_250("rtp", "/rtp " + var9 + " (" + var8 + ")");
            this.f_259 = 2;
            this.f_260 = 0;
         }
      } else if (this.f_259 == 2) {
         double var21 = var2.getX() - this.f_267;
         double var5 = var2.getZ() - this.f_268;
         if (var21 * var21 + var5 * var5 > 10000.0) {
            String var23 = m_243(var2.getBlockPos());
            int var10 = this.f_260;
            String var11 = var23;
            this.m_250("rtp-landed", var11 + " after " + var10 + " ticks");
            this.f_259 = 3;
            this.f_260 = 0;
         } else {
            if (var1.currentScreen != null && this.f_260 > 20) {
               var2.closeHandledScreen();
            }

            if (this.f_260 > 100) {
               if (this.f_197 > 0 && this.f_261 >= 1) {
                  this.f_259 = 0;
                  String var12 = this.m_227();
                  this.m_250("rtp-none", "in lava: /rtp " + var12 + " took it nowhere, twice; leaving the server");
                  String var13 = this.m_227();
                  this.f_270 = "In lava with no way out, and /rtp " + var13 + " did not go through: left the server.";
                  this.f_342 = this.f_270;
                  this.f_343 = var2.getBlockPos();
                  this.state = TunnelFlyState.LEAVING;
                  this.m_182();
                  this.m_200();
                  this.m_164(var1, 1858359640953272825L);
                  return;
               }

               if (++this.f_261 >= 5) {
                  this.f_259 = 0;
                  String var10001 = this.f_269;
                  String var14 = this.m_227();
                  String var15 = var10001;
                  this.m_238(var15 + " And /rtp " + var14 + " did not take it anywhere, 5 times.");
                  return;
               }

               this.f_259 = 1;
               this.f_260 = 0;
            }
         }
      } else if (this.f_260 >= 10 && var2.isOnGround()) {
         Set var3 = this.m_222();
         if (!this.f_255 && !var3.isEmpty()) {
            Spot var4 = DonutRegions.at(var2.getX(), var2.getZ());
            if (var4 == null || !var3.contains(var4)) {
               if (++this.f_254 <= 40) {
                  this.f_253 = this.m_223(var2);
                  String var22 = var4 == null ? "?" : m_221(var4);
                  String var10003 = this.f_253;
                  int var16 = this.f_254;
                  String var17 = var10003;
                  String var18 = var22;
                  this.m_250("rtp-goliath", "landed on " + var18 + ", not a picked one: /rtp " + var17 + " (" + var16 + ")");
                  this.f_259 = 1;
                  this.f_260 = this.f_261 = 0;
                  return;
               }

               ModuleChat.send(this, ModuleChat.body().danger("None of the picked goliaths after 40 /rtp: starting here."));
            } else if (this.f_254 > 0) {
               String var10002 = m_221(var4);
               int var19 = this.f_254 + 1;
               String var20 = var10002;
               this.m_250("rtp-on", "on " + var20 + " after " + var19 + " /rtp");
            }
         }

         this.f_253 = null;
         this.f_254 = 0;
         this.f_259 = 0;
         this.tunnelDirection = var2.getHorizontalFacing();
         this.m_11(var2);
      }
   }

   private boolean m_229(MinecraftClient var1, ClientPlayerEntity var2) {
      double var3 = var2.getX();
      double var5 = var2.getZ();
      int var7 = !Double.isNaN(this.f_474) && (var3 - this.f_474) * (var3 - this.f_474) + (var5 - this.f_475) * (var5 - this.f_475) > 10000.0 ? 1 : 0;
      this.f_474 = var3;
      this.f_475 = var5;
      if (var7 != 0 && this.f_259 == 0 && this.f_398 == 0 && this.state != TunnelFlyState.LEAVING) {
         String var9 = m_243(var2.getBlockPos());
         this.m_250("moved", "put somewhere else by the server: " + var9 + "; starting over from here");
         this.m_230(var1, var2);
         return true;
      } else {
         int var8 = (this.state == TunnelFlyState.TUNNEL || this.state == TunnelFlyState.ACQUIRE || this.state == TunnelFlyState.FLY)
               && m_242(var2) > 0
               && var2.isOnGround()
               && this.f_232 == 0
               && this.f_309 == 0
               && !this.f_160
               && this.f_302 == 0
               && this.f_395 == 0
               && this.f_398 == 0
               && this.f_402 == 0
            ? 1
            : 0;
         this.f_476 = var8 != 0 ? this.f_476 + 1 : 0;
         if (this.f_476 < 40) {
            return false;
         } else {
            String var10002 = String.valueOf(this.state);
            int var10 = m_242(var2);
            String var11 = var10002;
            this.m_250("too-high", var11 + " at y " + var10 + ", above Y0: digging down from here");
            this.m_230(var1, var2);
            return true;
         }
      }
   }

   private void m_230(MinecraftClient var1, ClientPlayerEntity var2) {
      this.m_182();
      this.m_200();
      this.m_39(var1, var2);
      this.supplyManager.reset(var1);
      this.f_395 = this.f_398 = this.f_402 = this.f_302 = 0;
      this.f_161 = this.f_164 = this.f_165 = false;
      this.f_476 = 0;
      this.tunnelDirection = var2.getHorizontalFacing();
      this.m_11(var2);
   }

   private boolean m_231(ClientWorld var1, ClientPlayerEntity var2) {
      List<FallingBlockEntity> var3 = var1.getNonSpectatingEntities(FallingBlockEntity.class, var2.getBoundingBox().expand(3.0, 5.0, 3.0));
      int var4 = 0;

      for (FallingBlockEntity var6 : var3) {
         var4 |= Math.abs(var6.getX() - var2.getX()) < 0.95 && Math.abs(var6.getZ() - var2.getZ()) < 0.95 && var6.getY() > var2.getY() ? 1 : 0;
      }

      int var10 = var3.isEmpty() || this.f_479 >= 60 && var4 == 0 ? 0 : 1;
      this.f_478 = var10 != 0 ? 0 : this.f_478 + 1;
      if (var10 == 0 && this.f_321 >= this.f_477 && this.f_478 > 2) {
         this.f_479 = 0;
         return false;
      } else {
         this.f_479++;
         this.m_200();
         this.m_241(var2);
         int[] var11 = var4 != 0 ? this.m_232(var1, var2) : null;
         if (var11 != null) {
            this.m_197(var11[0] + 0.5, var11[1] + 0.5);
            DigInput.set(true, false, false);
            this.f_145 = true;
         }

         if (this.f_483 != this.f_321 / 40) {
            this.f_483 = this.f_321 / 40;
            String var10002;
            if (var4 != 0) {
               var10002 = "falling over its own head: a step back";
            } else {
               int var7 = var3.size();
               var10002 = var7 + " falling near";
            }

            String var8 = m_243(var2.getBlockPos());
            String var9 = var10002;
            this.m_250("gravel-wait", var9 + " at " + var8);
         }

         return true;
      }
   }

   private int[] m_232(ClientWorld var1, ClientPlayerEntity var2) {
      BlockPos var3 = var2.getBlockPos();
      int var4 = this.state == TunnelFlyState.ACQUIRE ? this.f_158 : var3.getX() - this.tunnelDirection.getOffsetX();
      int var5 = this.state == TunnelFlyState.ACQUIRE ? this.f_159 : var3.getZ() - this.tunnelDirection.getOffsetZ();
      if ((var4 != var3.getX() || var5 != var3.getZ()) && Math.abs(var4 - var3.getX()) + Math.abs(var5 - var3.getZ()) <= 1) {
         int var6 = var3.getY();
         return m_214(var1, this.f_346.set(var4, var6, var5))
               && m_214(var1, this.f_346.set(var4, var6 + 1, var5))
               && m_65(var1, var4, var6, var5) == 0
               && !m_216(var1, new BlockPos(var4, var6, var5))
            ? new int[]{var4, var5}
            : null;
      } else {
         return null;
      }
   }

   private boolean m_233(MinecraftClient var1, ClientWorld var2, ClientPlayerEntity var3) {
      if (this.f_484) {
         this.f_484 = false;
         if (this.f_480 == 0) {
            this.f_481 = 0;
            String var10002 = m_243(var3.getBlockPos());
            String var8 = String.format(Locale.ROOT, "%.1f", var3.getHealth());
            String var9 = var10002;
            this.m_250("in-wall", "suffocating at " + var9 + ", health " + var8);
         }

         this.f_480 = 40;
      } else if (var3.isInsideWall()) {
         this.f_480 = Math.max(this.f_480, 10);
      }

      if (this.f_480 == 0) {
         return false;
      } else {
         this.f_480--;
         if (this.state != TunnelFlyState.FLY && this.state != TunnelFlyState.LEAVING) {
            this.m_241(var3);
            this.f_481++;
            BlockPos var4 = var3.getBlockPos();
            BlockPos var5 = BlockPos.ofFloored(var3.getX(), var3.getEyeY(), var3.getZ());
            int[] var6 = this.state != TunnelFlyState.DESCEND && this.f_481 <= 15 ? this.m_232(var2, var3) : null;
            if (var6 != null) {
               if (this.f_138 != null) {
                  this.m_182();
               }

               this.m_197(var6[0] + 0.5, var6[1] + 0.5);
               DigInput.set(true, false, false);
               this.f_145 = true;
               return true;
            } else {
               this.m_200();
               BlockPos var7 = m_213(var2, var5) ? var5 : (m_213(var2, var4) ? var4 : null);
               if (var7 == null) {
                  this.m_183(var3);
                  if (--this.f_482 <= 0 && m_217(var3.getMainHandStack())) {
                     this.f_482 = 20;
                     var1.interactionManager.interactBlock(var3, Hand.MAIN_HAND, new BlockHitResult(Vec3d.ofCenter(var5), Direction.UP, var5, true));
                     String var10 = m_243(var5);
                     this.m_250("unbury-ask", "nothing at " + var10 + " as far as the game knows: asking the server");
                  }

                  return true;
               } else {
                  if (this.f_138 == null || !this.f_138.equals(var7)) {
                     String var13 = m_243(var7);
                     String var11 = Registries.BLOCK.getId(var2.getBlockState(var7).getBlock()).getPath();
                     String var12 = var13;
                     this.m_250("unbury-dig", var12 + " " + var11);
                     this.m_176(var7, Direction.UP, var3.getYaw(), var3.getPitch());
                  }

                  this.m_183(var3);
                  this.m_179(var1, var2, var3);
                  return true;
               }
            }
         } else {
            return false;
         }
      }
   }

   private boolean m_234(MinecraftClient var1, ClientPlayerEntity var2) {
      if (this.f_487) {
         this.f_487 = false;
         if (this.state != TunnelFlyState.LEAVING && this.f_490 < 6) {
            if (this.f_488 == 0) {
               this.m_182();
               this.m_200();
               this.m_39(var1, var2);
               this.supplyManager.reset(var1);
               this.f_395 = this.f_398 = this.f_402 = this.f_302 = this.f_259 = 0;
               this.f_161 = this.f_164 = this.f_165 = false;
               this.f_490 = 0;
            }

            this.f_488 = 1;
            this.f_489 = 0;
         }
      }

      if (this.f_488 == 0) {
         return false;
      } else {
         this.m_200();
         if (var2.isSprinting()) {
            var2.setSprinting(false);
         }

         this.m_241(var2);
         this.f_274.clear();
         this.f_489++;
         if (this.f_488 == 1) {
            this.f_491 = var2.getX();
            this.f_492 = var2.getZ();
            this.f_493 = var1.world;
            var2.networkHandler.sendChatCommand("leave");
            this.f_490++;
            String var14 = m_243(var2.getBlockPos());
            int var8 = this.f_490;
            String var9 = var14;
            this.m_250("limbo", "in the proxy's limbo at " + var9 + ": /leave (try " + var8 + ")");
            this.f_488 = 2;
            this.f_489 = 0;
            return true;
         } else {
            double var3 = var2.getX() - this.f_491;
            double var5 = var2.getZ() - this.f_492;
            int var7 = var3 * var3 + var5 * var5 > 10000.0 ? 1 : 0;
            if (this.f_488 == 2) {
               if (var7 == 0 && var1.world == this.f_493) {
                  if (var1.currentScreen != null && this.f_489 > 20) {
                     var2.closeHandledScreen();
                  }

                  if (this.f_489 > 200 && this.f_490 < 3) {
                     this.f_488 = 1;
                  }

                  return true;
               } else {
                  String var10002 = var7 != 0 ? "put far away, at " : "another world, same place: ";
                  String var10003 = m_243(var2.getBlockPos());
                  int var10 = this.f_489;
                  String var11 = var10003;
                  String var12 = var10002;
                  this.m_250("limbo-moved", var12 + var11 + " after " + var10 + " ticks");
                  this.f_488 = var7 != 0 ? 4 : 3;
                  this.f_489 = 0;
                  this.f_493 = null;
                  return true;
               }
            } else if (this.f_488 == 3 && var7 == 0 && this.f_489 < 60) {
               return true;
            } else if ((this.f_489 >= 10 || this.f_488 != 4) && var2.isOnGround()) {
               String var13 = m_243(var2.getBlockPos());
               this.m_250("limbo-out", "carrying on at " + var13);
               this.f_488 = 0;
               this.tunnelDirection = var2.getHorizontalFacing();
               this.m_11(var2);
               return true;
            } else {
               return true;
            }
         }
      }
   }

   private void m_235(ClientPlayerEntity var1) {
      if (this.f_249.get() && !elyBounceBlockActions && this.state != TunnelFlyState.LEAVING && this.f_321 % 20 == 0) {
         if (this.state != this.f_494) {
            this.f_494 = this.state;
            this.f_274.clear();
         }

         int var2 = var1.getBlockX() >> 4;
         int var3 = var1.getBlockZ() >> 4;

         for (int var4 = -1; var4 <= 1; var4++) {
            for (int var5 = -1; var5 <= 1; var5++) {
               this.f_275.add(ChunkPos.toLong(var2 + var4, var3 + var5));
            }
         }

         if (this.f_275.size() > 200000) {
            this.f_275.clear();
         }

         int var11 = m_242(var1);
         this.f_274.addLast(new int[]{this.f_321, this.f_275.size(), var11});
         int var12 = this.f_256.getInt() * 20;

         int[] var6;
         for (var6 = (int[])this.f_274.peekFirst(); this.f_274.size() > 1 && this.f_321 - var6[0] > var12; var6 = (int[])this.f_274.peekFirst()) {
            this.f_274.pollFirst();
         }

         if (this.f_321 - var6[0] >= var12) {
            if (activeOreSimMiner == null || this.state != TunnelFlyState.ACQUIRE && this.f_321 - this.f_369 >= var12) {
               int var7 = this.f_275.size() - var6[1];
               if (var7 < this.f_257.getInt() && (this.state != TunnelFlyState.DESCEND || var6[2] - var11 < 16)) {
                  this.f_274.clear();
                  int var10002 = this.f_256.getInt();
                  int var8 = this.f_257.getInt();
                  int var9 = var10002;
                  this.m_220("Getting nowhere: " + var7 + " new chunks in the last " + var9 + " s (it wants " + var8 + ").");
               }
            }
         }
      }
   }

   private boolean m_236(MinecraftClient var1, ClientPlayerEntity var2) {
      if (var2.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
         if (this.f_263 != 0 || this.f_266 != 0) {
            this.m_250("totem", "in the offhand again");
         }

         this.f_263 = this.f_265 = this.f_266 = 0;
         this.f_271 = false;
         return false;
      } else {
         PlayerInventory var3 = var2.getInventory();
         if (this.f_263 == 0) {
            if (++this.f_265 < 40 || var1.currentScreen != null || var2.currentScreenHandler != var2.playerScreenHandler || this.supplyManager.isBusy()) {
               return false;
            }

            int var4 = -1;

            for (int var5 = 0; var5 < 36 && var4 < 0; var5++) {
               if (var3.getStack(var5).isOf(Items.TOTEM_OF_UNDYING)) {
                  var4 = var5;
               }
            }

            if (var4 < 0) {
               if (this.f_265 == 40) {
                  this.m_250("totem-none", "no totem anywhere on it");
               }

               if (this.f_265 > 1200) {
                  this.m_237(var1, var2, "No totem in the offhand and none on you for a minute.");
               }

               return false;
            }

            if (this.state == TunnelFlyState.FLY) {
               this.m_154(var2, "no totem in the offhand");
            }

            this.m_182();
            this.f_263 = 1;
            this.f_264 = 0;
            int var6 = this.f_266 + 1;
            int var7 = this.f_265;
            this.m_250("totem", "none in the offhand for " + var7 + " ticks: putting one in (try " + var6 + ")");
         }

         this.m_200();
         if (var2.isSprinting()) {
            var2.setSprinting(false);
         }

         this.m_241(var2);
         this.f_274.clear();
         this.f_264++;
         if (this.f_263 != 1) {
            if (this.f_264 < 20) {
               return true;
            } else {
               this.f_263 = 0;
               this.f_265 = 30;
               if (++this.f_266 < 2) {
                  return true;
               } else {
                  this.f_266 = 0;
                  if (!this.f_271) {
                     this.f_271 = true;
                     this.m_226("A totem would not go into the offhand, 2 times.");
                  } else {
                     this.m_237(var1, var2, "A totem would not go into the offhand, here and after an /rtp.");
                  }

                  return true;
               }
            }
         } else if ((!var2.isOnGround() || var2.getVelocity().horizontalLengthSquared() > 1.0E-4) && this.f_264 < 60) {
            return true;
         } else {
            int var8 = -1;

            for (int var9 = 0; var9 < 36 && var8 < 0; var9++) {
               if (var3.getStack(var9).isOf(Items.TOTEM_OF_UNDYING)) {
                  var8 = var9;
               }
            }

            if (var8 < 0) {
               this.f_263 = 0;
               return false;
            } else {
               var1.interactionManager.clickSlot(var2.playerScreenHandler.syncId, var8 < 9 ? 36 + var8 : var8, 40, SlotActionType.SWAP, var2);
               if (!elyBounceGuiPause) {
                  var2.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(var2.playerScreenHandler.syncId));
               }

               this.f_263 = 2;
               this.f_264 = 0;
               return true;
            }
         }
      }
   }

   private void m_237(MinecraftClient var1, ClientPlayerEntity var2, String var3) {
      this.f_270 = var3;
      this.f_342 = var3;
      this.f_343 = var2.getBlockPos();
      this.m_162(var1, var2);
   }

   private void m_238(String var1) {
      this.m_200();
      this.m_182();
      this.m_168();
      this.m_250("stop", var1);
      f_1.info("[Petey's TunnelFly Base Finder] {} Stopped.", var1);
      ModuleChat.send(this, ModuleChat.body().danger(var1 + " Stopped."));
      this.requestDisable();
   }

   private boolean m_239(ClientPlayerEntity var1) {
      return (Math.abs(var1.getX() - this.f_146) + Math.abs(var1.getY() - this.f_147) + Math.abs(var1.getZ() - this.f_148) > 0.5);
   }

   private boolean m_240(ClientPlayerEntity var1) {
      if (this.f_107.get() && BlockBudget.onDonut()) {
         int var2 = Math.round(this.f_108.get());
         long var3 = BlockBudget.hourNow();
         if (this.f_109) {
            if (var3 > this.f_110 && BlockBudget.intoHourMs() >= 60000L) {
               this.f_109 = false;
               int var8 = BlockBudget.count();
               this.m_250("budget-resume", "hour " + var3 + ": " + var8 + " broken so far, limit " + var2);
               ModuleChat.send(this, ModuleChat.body().text("New hour: digging again."));
               this.m_241(var1);
               return false;
            }
         } else {
            int var5 = BlockBudget.count();
            if (var5 < var2) {
               return false;
            }

            if (this.state == TunnelFlyState.FLY || this.state == TunnelFlyState.LEAVING || var1.isGliding() || !var1.isOnGround()) {
               return false;
            }

            this.f_109 = true;
            this.f_110 = var3;
            this.f_111 = 0;
            this.m_250("budget-pause", var5 + " blocks broken this hour, limit " + var2);
            ModuleChat.send(
               this,
               ModuleChat.body()
                  .danger("Hourly block limit: ")
                  .text(var5 + " of " + var2 + " blocks broken this hour. Digging stops until a minute past the next hour, then goes on by itself.")
            );
         }

         if (this.f_138 != null) {
            this.m_182();
         }

         this.m_200();
         if (var1.isSprinting()) {
            var1.setSprinting(false);
         }

         this.m_241(var1);
         this.f_274.clear();
         if (this.f_111++ % 20 == 0) {
            long var15 = Math.max(0L, 3600000L - BlockBudget.intoHourMs() + (var3 > this.f_110 ? -3540000L : 60000L));
            var1.sendMessage(
               Text.literal(
                  String.format(
                     Locale.ROOT, "Blocks this hour: %d / %d. Digging again in %d:%02d", BlockBudget.count(), var2, var15 / 60000L, var15 / 1000L % 60L
                  )
               ),
               true
            );
         }

         return true;
      } else {
         this.f_109 = false;
         return false;
      }
   }

   private void m_241(ClientPlayerEntity var1) {
      this.f_144 = 0;
      this.f_146 = var1.getX();
      this.f_147 = var1.getY();
      this.f_148 = var1.getZ();
   }

   private static int m_242(ClientPlayerEntity var0) {
      return (int)Math.floor(var0.getY() + 0.001);
   }

   private static String m_243(BlockPos var0) {
      int var10000 = var0.getX();
      int var1 = var0.getZ();
      int var2 = var0.getY();
      int var3 = var10000;
      return var3 + " " + var2 + " " + var1;
   }

   private boolean m_244(ClientWorld var1, int var2, int var3, int var4) {
      for (int var5 = -1; var5 <= 1; var5++) {
         for (int var6 = -1; var6 <= 2; var6++) {
            for (int var7 = -1; var7 <= 1; var7++) {
               if (var1.getFluidState(this.f_346.set(var2 + var5, var3 + var6, var4 + var7)).isIn(FluidTags.LAVA)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private boolean m_245(ClientWorld var1, BlockPos var2, Direction var3) {
      Direction var4 = (var3.getAxis().isVertical() ? this.tunnelDirection : var3).rotateYClockwise();
      int var5 = this.f_131 ? 1 : 0;

      for (int var6 = -var5; var6 <= var5; var6++) {
         for (int var7 = -var5; var7 <= var5; var7++) {
            int var8 = var2.getX() + var4.getOffsetX() * var6;
            int var9 = var2.getY() + var7;
            int var10 = var2.getZ() + var4.getOffsetZ() * var6;
            if (this.m_246(var1, var8, var9, var10)) {
               return true;
            }

            if (!m_214(var1, this.f_346.set(var8, var9, var10))) {
               if (this.m_246(var1, var8 + 1, var9, var10)
                  || this.m_246(var1, var8 - 1, var9, var10)
                  || this.m_246(var1, var8, var9, var10 + 1)
                  || this.m_246(var1, var8, var9, var10 - 1)
                  || this.m_246(var1, var8, var9 + 1, var10)) {
                  return true;
               }

               if (var6 == 0 && var7 == -var5 && this.m_246(var1, var8, var9 - 1, var10)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private boolean m_246(ClientWorld var1, int var2, int var3, int var4) {
      return (!var1.getFluidState(this.f_346.set(var2, var3, var4)).isEmpty());
   }

   private boolean m_247(ClientWorld var1, Box var2) {
      int var3 = MathHelper.floor(var2.minX);
      int var4 = MathHelper.floor(var2.maxX);
      int var5 = MathHelper.floor(var2.minY);
      int var6 = MathHelper.floor(var2.maxY);
      int var7 = MathHelper.floor(var2.minZ);
      int var8 = MathHelper.floor(var2.maxZ);

      for (int var9 = var3; var9 <= var4; var9++) {
         for (int var10 = var5; var10 <= var6; var10++) {
            for (int var11 = var7; var11 <= var8; var11++) {
               if (!var1.getFluidState(this.f_346.set(var9, var10, var11)).isEmpty()) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void m_248() {
      this.m_249();
      if (this.f_104.get()) {
         try {
            Path var1 = MinecraftClient.getInstance().runDirectory.toPath().resolve("petey-tunnelfly-debug.csv");
            this.f_344 = Files.newBufferedWriter(var1);
            this.f_344.write("tick,state,x,y,z,feet,vx,vy,vz,hspeed,onGround,fallFlying,sprint,food,health,prop,heading,flyYaw,flyPitch,camYaw,tag,info\n");
            this.f_345 = 0;
            f_1.info("[Petey's TunnelFly Base Finder] Debug log -> {}", var1);
         } catch (IOException var2) {
            this.f_344 = null;
            f_1.warn("[Petey's TunnelFly Base Finder] couldn't open the debug log", var2);
         }
      }
   }

   private void m_249() {
      if (this.f_344 != null) {
         try {
            this.f_344.flush();
            this.f_344.close();
         } catch (IOException var10) {
         }

         this.f_344 = null;

         try {
            Path var1 = MinecraftClient.getInstance().runDirectory.toPath();
            Path var2 = var1.resolve("petey-tunnelfly-logs");
            Files.createDirectories(var2);
            String var3 = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            Files.copy(var1.resolve("petey-tunnelfly-debug.csv"), var2.resolve("tunnelfly-" + var3 + ".csv"), StandardCopyOption.REPLACE_EXISTING);

            List<Path> var4;
            try (Stream<Path> var5 = Files.list(var2)) {
               var4 = var5.sorted(Comparator.reverseOrder()).skip(30L).toList();
            }

            for (Path var6 : var4) {
               Files.deleteIfExists(var6);
            }
         } catch (IOException var12) {
         }
      }
   }

   private void m_250(String var1, String var2) {
      ClientPlayerEntity var3 = MinecraftClient.getInstance().player;
      if (var3 != null) {
         DashboardController.recordEvent(var1, var2);
         if (this.runRecorder.isActive() && !"tick".equals(var1)) {
            String var4 = switch (var1) {
               case "acquire" -> "tunnel";
               case "SETBACK" -> "setback";
               case "CORRECTION" -> "correction";
               case "eat" -> "eat";
               case "stop" -> "stop";
               case "relocate", "level", "round", "turn" -> "hazard";
               case "leave" -> {
                  if (this.f_342 != null && this.f_342.startsWith("player")) {
                     yield "player";
                  }

                  yield "base";
               }
               default -> null;
            };
            if (var4 != null) {
               this.runRecorder.recordEvent(var4, var3.getX(), var3.getY(), var3.getZ(), var2 == null ? "" : var2);
            }
         }

         if (this.f_344 != null) {
            Vec3d var8 = var3.getVelocity();

            try {
               this.f_344
                  .write(
                     String.format(
                        Locale.ROOT,
                        "%d,%s,%.3f,%.3f,%.3f,%d,%.4f,%.4f,%.4f,%.4f,%b,%b,%b,%d,%.1f,%s,%s,%.1f,%.1f,%.1f,%s,%s%n",
                        this.f_345,
                        this.state,
                        var3.getX(),
                        var3.getY(),
                        var3.getZ(),
                        m_242(var3),
                        var8.x,
                        var8.y,
                        var8.z,
                        var8.horizontalLength(),
                        var3.isOnGround(),
                        var3.isGliding(),
                        var3.isSprinting(),
                        var3.getHungerManager().getFoodLevel(),
                        var3.getHealth(),
                        this.f_75.get(),
                        this.tunnelDirection,
                        this.f_172,
                        this.f_173,
                        var3.getYaw(),
                        var1,
                        var2 == null ? "" : var2.replace(',', ';')
                     )
                  );
               if ((this.f_345 & 15) == 0) {
                  this.f_344.flush();
               }
            } catch (IOException var7) {
            }
         }
      }
   }

   private void m_251(MinecraftClient var1) {
      if (this.f_495 < 0) {
         if (!this.isEnabled() && var1.player != null && var1.world != null && var1.world.getTime() % 20L == 0L) {
            Path var5 = var1.runDirectory.toPath().resolve("petey-tunnelfly.test");
            if (Files.exists(var5)) {
               try {
                  Files.deleteIfExists(var5);
               } catch (IOException var4) {
               }

               this.f_125 = Map.of(Blocks.LAVA, 1, Blocks.GLOW_LICHEN, 1);
               this.f_126.clear();
               ChunkScanner.register(this.f_129);
               ChunkScanner.register(this.baseScanner.chunkConsumer);
               this.f_128 = true;
               this.f_495 = 0;
               f_1.info("[Petey's TunnelFly Base Finder] TEST started at {}", m_243(var1.player.getBlockPos()));
            }
         }
      } else {
         if (++this.f_495 % 20 == 0 && var1.world != null) {
            ObjectIterator var2 = this.f_126.long2ObjectEntrySet().iterator();

            while (var2.hasNext()) {
               Entry var3 = (Entry)var2.next();
               if (m_202(var1.world, var3.getLongKey())) {
                  f_1.info(
                     "[Petey's TunnelFly Base Finder] TEST would leave: {} at {}",
                     ((Block)var3.getValue()).getName().getString(),
                     m_243(BlockPos.fromLong(var3.getLongKey()))
                  );
                  this.m_252();
                  return;
               }
            }
         }

         if (this.f_495 >= 200) {
            f_1.info("[Petey's TunnelFly Base Finder] TEST found nothing to leave for ({} candidates below Y0)", this.f_126.size());
            this.m_252();
         }
      }
   }

   private void m_252() {
      this.f_495 = -1;
      if (this.f_128) {
         ChunkScanner.unregister(this.f_129);
         ChunkScanner.unregister(this.baseScanner.chunkConsumer);
         this.baseScanner.clear();
         this.f_103.clear();
         this.f_102.clear();
      }

      this.f_128 = false;
      this.f_126.clear();
      this.m_9();
   }

   private void m_253(MinecraftClient var1, Set var2) {
      var1.setScreen(new GoliathPickerScreen(var2, this::m_254));
   }

   private void m_254(Set<Spot> var1) {
      if (var1 != null) {
         this.f_251.clear();

         for (Spot var3 : var1) {
            if (f_473[var3.region()] != null) {
               this.f_251.addValue(m_221(var3));
            }
         }

         Body var10001 = ModuleChat.body();
         String var10002;
         if (this.f_251.size() == 0) {
            var10002 = "/rtp Goliaths: any.";
         } else {
            String var6 = String.join(", ", this.f_251.get());
            var10002 = "/rtp Goliaths: " + var6 + ".";
         }

         ModuleChat.send(this, var10001.text(var10002));
      }
   }

   private static List<BlockPos> m_255(Block var0) {
      return new ArrayList<>();
   }

   private static boolean m_256(FireworkRocketEntity var0) {
      return true;
   }

   private static boolean m_257(FireworkRocketEntity var0) {
      return true;
   }

   private static boolean m_258(FireworkRocketEntity var0) {
      return true;
   }

   private static boolean m_259(Entity var0) {
      return (var0 instanceof LivingEntity && var0.isAlive() && !var0.isSpectator());
   }

   private static int m_260(float[] var0, float[] var1) {
      return Float.compare(var0[0], var1[0]);
   }

   private static int m_261(long[] var0, long[] var1) {
      return Long.compare(var0[0], var1[0]);
   }

   private boolean m_262(ClientWorld var1, boolean var2, BlockPos var3) {
      return !(!m_213(var1, var3) || var2 && this.m_72(var3));
   }

   private void m_263(int var1) {
      if (PeteysElyBounce.lowHopping() && !this.f_237 && ++this.f_238 >= 3) {
         this.f_237 = true;
         int var4 = this.f_238;
         this.m_250("low-bounce-off", "thrown back " + var4 + " times in a low bounce");
      }

      String var10001 = var1 < 0 ? "SETBACK" : "CORRECTION";
      String var5 = this.f_321 - this.f_444 <= 3 ? " (rocket window)" : "";
      this.m_250(var10001, "teleport id " + var1 + var5);
      if (var1 < 0) {
         this.m_129();
         this.f_239 = this.f_321 - this.f_240 <= 2 ? this.f_239 + 1 : 1;
         this.f_240 = this.f_321;
         if ((this.f_239 == 4 || this.f_239 == 40) && this.f_241 == 0) {
            this.f_241 = 3;
         }
      }
   }

   private static void m_264(PeteysAutoTotem var0) {
      var0.setEnabled(true);
   }

   private boolean m_265(ItemStack var1) {
      return !(!SupplyAndSellManager.matchesItemIdOrTagList(var1, this.f_120.get())
            && (activeOreSimMiner == null || !OreSimMinerModule.isOreDropOrBlockItem(var1)));
   }

   private static boolean m_266(ItemStack var0) {
      return (var0.getItem() instanceof BlockItem var1 && f_394.contains(var1.getBlock()));
   }

   private static Style m_267(Path var0, Style var1) {
      return var1.withUnderline(true).withClickEvent(new OpenFile(var0.toAbsolutePath().toString()));
   }

   private Map m_268() {
      return this.f_125;
   }

}
