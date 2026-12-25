package dev.activityv4.finder;

import dev.activityv4.event.EntityEvents;
import dev.activityv4.event.PacketEvent;
import dev.activityv4.event.RenderEvents;
import dev.activityv4.event.TickEvents;
import dev.activityv4.feature.FeatureCategory;
import dev.activityv4.feature.FeatureModule;
import dev.activityv4.feature.option.ColorOption;
import dev.activityv4.feature.option.DecimalOption;
import dev.activityv4.feature.option.IntegerOption;
import dev.activityv4.feature.option.OptionGroup;
import dev.activityv4.feature.option.TextOption;
import dev.activityv4.feature.option.ToggleOption;
import dev.activityv4.finder.activity.ActivityTracker;
import dev.activityv4.finder.activity.PacketActivityDecoder;
import dev.activityv4.finder.entityage.EntityAgePinpointer;
import dev.activityv4.finder.mob.MobHeadBearingTracker;
import dev.activityv4.finder.mob.MobObservationRecorder;
import dev.activityv4.finder.mob.MobReturnSurvey;
import dev.activityv4.render.ChunkOutlineBuilder;
import dev.activityv4.render.SurveyEffectRenderer;
import dev.activityv4.render.ThroughWallRenderer;
import dev.activityv4.render.WorldToScreenProjector;
import dev.activityv4.render.marker.FlightCircleRenderer;
import dev.activityv4.rtp.AutoRtp;
import dev.activityv4.rtp.RtpBypassSource;
import dev.activityv4.util.ActivityLog;
import dev.activityv4.util.ExtensionStorage;
import dev.activityv4.util.PackedChunkPos;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;
import net.minecraft.advancement.AdvancementManager;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.VehicleEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.AdvancementUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

public class ActivityFinderModule
extends FeatureModule
implements RtpBypassSource {
    private static final int CHUNK_TRACK_RADIUS = 13;
    private static final int CHUNK_RELEASE_RADIUS = 15;
    private static final int PLAYER_MATCH_MARGIN_CHUNKS = 10;
    private static final int DEFAULT_SIGN_RADIUS_CHUNKS = 8;
    private static final long CHUNK_FORGET_MS = 300000L;
    private static final long LANDING_COLLECT_MS = 4000L;
    private static final long LANDING_TIMEOUT_MS = 60000L;
    private static final int OWN_LOAD_ID_GAP = 20000;
    private static final int MAX_NEWEST_ID_GAP = 2000000;
    private static final int MAX_VALID_ENTITY_ID = 1500000000;
    private static final double MAX_IDS_PER_SECOND = 30000.0;
    private static final double DEFAULT_IDS_PER_SECOND = 3500.0;
    private static final long SIGHTING_JUDGE_DELAY_MS = 600L;
    private static final long AREA_SETTLE_MS = 500L;
    private static final long AREA_QUIET_WAIT_MS = 20000L;
    private static final long MIN_LANDING_CUTOFF_MS = 1500L;
    private static final long HOP_CONFIRM_DELAY_MS = 1500L;
    private static final long MIN_UNMEASURED_ID_AGE = 100000L;
    private static final long ID_OUTLIER_TOLERANCE = 300000L;
    private static final double PREVIOUS_SERVER_IDS_PER_SECOND = 8000.0;
    private static final int OLD_STREAK_LOG_THRESHOLD = 12;
    private static final long MAX_TRACE_FILE_BYTES = 4000000L;
    private static final long HELD_CHUNKS_VALID_MS = 300000L;
    private static final int MIN_EMPTY_SIGN_DISTANCE_CHUNKS = 5;
    private static final int MAX_OLD_MOB_CLUES = 600;
    private static final int MAX_EMPTY_SIGNS = 6000;
    private static final long NARROW_ANNOUNCE_INTERVAL_MS = 8000L;
    private static final int MAX_SEEN_ENTITY_IDS = 200000;
    private static final double STRONG_SIGN_AGE_SECONDS = 120.0;
    private static final long CHUNK_NOT_HELD = Long.MAX_VALUE;
    private static final long CHUNK_UNJUDGEABLE = Long.MIN_VALUE;
    private static final long LOAD_ID_PENDING = -9223372036854775807L;
    private static final long NO_TIMESTAMP = Long.MIN_VALUE;
    private static final String LOG_PREFIX = "[Activity v4] ";
    private static final boolean DIAGNOSTICS_ENABLED = Files.exists(ExtensionStorage.resolveStorageFile("diagnostics.on"));
    private final OptionGroup generalSettings;
    private final OptionGroup renderSettings;
    private final OptionGroup autoRtpSettings;
    private final IntegerOption minAgeSeconds;
    private final IntegerOption minSigns;
    private final IntegerOption memoryMinutes;
    private final ToggleOption chatMessages;
    private final ToggleOption popupEnabled;
    private final ColorOption areaColor;
    private final IntegerOption drawHeight;
    private final ToggleOption beamEnabled;
    private final ToggleOption labelsEnabled;
    private final ToggleOption markClues;
    private final ToggleOption autoRtpEnabled;
    private final TextOption rtpCommand;
    private final DecimalOption scanTimeSeconds;
    private final DecimalOption rtpDelaySeconds;
    private final IntegerOption rtpTimeoutSeconds;
    private final IntegerOption maxRtps;
    private final TextOption rtpMenuItem;
    final List<TrackedPlayer> trackedPlayers;
    private final Long2LongOpenHashMap chunkLoadIds;
    private final Long2LongOpenHashMap chunkOutOfRangeSince;
    private final IntOpenHashSet seenEntityIds;
    private final ArrayDeque<MobSighting> pendingSightings;
    private final List<MobSighting> landingSightings;
    private final List<OldMobClue> oldMobClues;
    private final Long2LongOpenHashMap emptyChunkSigns;
    final List<ActivityArea> activityAreas;
    private final IntOpenHashSet reportedAreaKeys;
    private final List<long[]> reportedFinds;
    private static final int FIND_MERGE_DISTANCE = 96;
    private int lastFindNumber;
    private final LongOpenHashSet carriedOverChunks;
    private long chunksSavedAt;
    private long newestEntityId;
    private long newestIdSeenAt;
    private double idsPerSecond;
    private boolean idRateMeasured;
    private long rateBaselineId;
    private long rateBaselineAt;
    private long nextBaselineId;
    private long nextBaselineAt;
    private long lastOutlierId;
    private volatile String pendingHopReason;
    private volatile long hopSignalAt;
    private World lastWorld;
    private ClientPlayNetworkHandler advancementNetworkHandler;
    private PlacedAdvancement advancementRoot;
    private Identifier advancementRootId;
    private final ArrayDeque<long[]> previousServerIdRanges;
    private long ownLoadStartId;
    private int previousServerSkipCount;
    private int consecutiveOldMobs;
    private Writer traceWriter;
    private long traceCharsRemaining;
    private int tickCount;
    private long lastOwnMobAt;
    private boolean judgingLanding;
    private long carriedOverNewestId;
    private long carriedOverNewestIdAt;
    private boolean awaitingLanding;
    private long landingWaitStartedAt;
    private long firstLandingMobAt;
    private boolean markNewChunksUnjudgeable;
    private int lastPlayerChunkX;
    private int lastPlayerChunkZ;
    private RegistryKey<World> lastDimension;
    private boolean areasDirty;
    private long lastSummaryLogAt;
    private int outlierSkipCount;
    private int judgedMobCount;
    private int ownMobCount;
    private AutoRtp autoRtpController;
    private static boolean autoRtpResetDone;
    private final ChunkOutlineBuilder outlineBuilder;
    private final float[] screenPosition;
    private static final String HELD_CHUNKS_FILE = "activity-v4-held.txt";
    private static final String LEGACY_HELD_CHUNKS_FILE = "activity-v4-legacy-held.txt";
    private static final int LABEL_DETAIL_COLOR = -1315861;
    private final OptionGroup pinpointSettings;
    private final ToggleOption pinpointEnabled;
    public final ToggleOption activityv4GuideEnabled;
    public final ToggleOption activityv4FlightCircle;
    private final ToggleOption pinpointHudEnabled;
    private final EntityAgePinpointer pinpointTracker;
    private BiConsumer<Object, EntityAgePinpointer.PinpointView> pinpointPainter;
    private IntSupplier pinpointColorSupplier;
    private boolean pinpointWasEnabled;
    private long sessionResetAt;
    private final OptionGroup evidenceSettings;
    final ToggleOption activityv4ReceivedPlayers;
    private final ToggleOption interactionCluesEnabled;
    private final ToggleOption toolCluesEnabled;
    private final ToggleOption storageEventsEnabled;
    private final ToggleOption projectileCluesEnabled;
    private final ToggleOption playerEffectsEnabled;
    private final ToggleOption movementCluesEnabled;
    private final ToggleOption repeatedLocationsEnabled;
    private final IntegerOption minimumVisits;
    private final IntegerOption pointLimit;
    private final ActivityTracker locationEvidence;
    List<ActivityTracker.ActivityMarker> activityv4PointMarkers;
    World activityv4PointWorld;
    private Object evidenceNetworkHandler;
    private volatile long sessionGeneration;
    private volatile AtomicInteger pendingActivityTasks;
    private final OptionGroup mobSurveySettings;
    private final IntegerOption simulationChunks;
    private final IntegerOption surveyRadius;
    private final IntegerOption awaySeconds;
    private final IntegerOption movementThreshold;
    final MobReturnSurvey activityv4Survey;
    private long nextSurveySampleAt;
    private final OptionGroup mobAttentionSettings;
    final ToggleOption activityv4MobBearings;
    private final IntegerOption minimumBearingMobs;
    private final IntegerOption bearingRange;
    private final IntegerOption bearingHoldSeconds;
    private final ToggleOption calmMobBearings;
    private final ToggleOption bearingLinesEnabled;
    private final ToggleOption recordMobObservations;
    private final ToggleOption areaCentreHint;
    private volatile PacketQueue mobPacketQueue;
    private final MobObservationRecorder mobAttentionAnalyzer;
    private long nextBearingEvaluationAt;
    private int lastSimulationChunks;
    private double lastPlayerX;
    private double lastPlayerZ;
    private boolean hasLastPlayerPosition;
    private final AtomicInteger droppedMobPackets;
    private String lastRtpStopReason;

    private static void logDiagnostic(String format, Object ... formatArgs) {
        if (DIAGNOSTICS_ENABLED) {
            String messagePattern = format;
            ActivityLog.LOGGER.info(LOG_PREFIX + messagePattern, formatArgs);
        }
    }

    private boolean isAutoRtpOn() {
        return this.autoRtpEnabled != null && this.autoRtpEnabled.isOn();
    }

    public ActivityFinderModule() {
        super(FeatureCategory.BASE_FINDING, "activity-v4", "Activity V4", "Combines received player positions, interaction clues and entity-age estimates.");
        this.generalSettings = this.optionRegistry.generalGroup();
        this.renderSettings = this.optionRegistry.getOrCreateGroup("Render");
        this.autoRtpSettings = this.optionRegistry.getOrCreateGroup("Auto RTP");
        this.minAgeSeconds = this.generalSettings.addInteger("min-age", "Seconds someone has to have been in an area to count. Lower catches someone who got there just before you; higher only finds players who have been there a while.", 10, 3, 600).sliderRange(3, 120);
        this.minSigns = this.generalSettings.addInteger("min-signs", "Signs an area needs before it is reported. Lower reports sooner; higher means fewer false alarms. A very strong sign is reported on its own.", 2, 1, 10);
        this.memoryMinutes = this.generalSettings.addInteger("memory", "Minutes a find stays drawn after it was last confirmed.", 15, 1, 120).sliderRange(1, 60);
        this.chatMessages = this.generalSettings.addToggle("chat", "Say each find in chat.", true);
        this.popupEnabled = this.generalSettings.addToggle("pop-up", "Show the Player Activity Detected pop-up, with its sound, on each find.", true);
        this.areaColor = this.renderSettings.addColor("color", "Colour of the area the player is in.", ColorOption.packArgb(255, 85, 170, 45));
        this.drawHeight = this.renderSettings.addInteger("height", "Height the area is drawn at.", 64, -64, 320).sliderRange(-64, 200);
        this.beamEnabled = this.renderSettings.addToggle("beam", "A line up through the middle of each area.", true);
        this.labelsEnabled = this.renderSettings.addToggle("labels", "A label over the middle of each area.", true);
        this.markClues = this.renderSettings.addToggle("mark-clues", "Box the clues each find came from.", false);
        this.autoRtpEnabled = this.autoRtpSettings.addToggle("auto-rtp", "Check each RTP spot and stop on any potential player or activity find. Always off when the game starts.", false).onChange(enabled -> {
            if (this.isEnabled()) {
                if (enabled.booleanValue()) {
                    this.getAutoRtpController().start();
                } else {
                    this.getAutoRtpController().stopByUser();
                }
            }
        });
        this.rtpCommand = this.autoRtpSettings.addText("rtp-command", "The command to run, without the slash, like rtp.", "rtp").visibleWhen(this::isAutoRtpOn);
        this.scanTimeSeconds = this.autoRtpSettings.addDecimal("scan-time", "Seconds to look at each spot after landing. Less than 6 can miss a find.", 8.0, 5.0, 60.0).decimals(1).visibleWhen(this::isAutoRtpOn);
        this.rtpDelaySeconds = this.autoRtpSettings.addDecimal("rtp-delay", "Seconds at least between one RTP and the next. Any cooldown the server names is waited out as well.", 6.0, 3.0, 120.0).sliderRange(3.0, 60.0).decimals(1).visibleWhen(this::isAutoRtpOn);
        this.rtpTimeoutSeconds = this.autoRtpSettings.addInteger("rtp-timeout", "Seconds to wait for a teleport before trying again. A warm-up the server names is added on.", 10, 3, 60).visibleWhen(this::isAutoRtpOn);
        this.maxRtps = this.autoRtpSettings.addInteger("max-rtps", "Stop after this many RTPs. 0 never stops.", 100, 0, 500).visibleWhen(this::isAutoRtpOn);
        this.rtpMenuItem = this.autoRtpSettings.addText("menu-item", "If the command opens a menu, the item to click in it, like overworld. Several can be given, separated by commas.", "").visibleWhen(this::isAutoRtpOn);
        this.trackedPlayers = new ArrayList<TrackedPlayer>();
        this.chunkLoadIds = new Long2LongOpenHashMap();
        this.chunkOutOfRangeSince = new Long2LongOpenHashMap();
        this.seenEntityIds = new IntOpenHashSet();
        this.pendingSightings = new ArrayDeque();
        this.landingSightings = new ArrayList<MobSighting>();
        this.oldMobClues = new ArrayList<OldMobClue>();
        this.emptyChunkSigns = new Long2LongOpenHashMap();
        this.activityAreas = new ArrayList<ActivityArea>();
        this.reportedAreaKeys = new IntOpenHashSet();
        this.reportedFinds = new ArrayList<long[]>();
        this.carriedOverChunks = new LongOpenHashSet();
        this.chunksSavedAt = Long.MIN_VALUE;
        this.newestEntityId = Long.MIN_VALUE;
        this.idsPerSecond = 3500.0;
        this.rateBaselineAt = Long.MIN_VALUE;
        this.nextBaselineAt = Long.MIN_VALUE;
        this.lastOutlierId = Long.MIN_VALUE;
        this.previousServerIdRanges = new ArrayDeque();
        this.ownLoadStartId = Long.MIN_VALUE;
        this.lastOwnMobAt = Long.MIN_VALUE;
        this.carriedOverNewestId = Long.MIN_VALUE;
        this.lastPlayerChunkX = Integer.MIN_VALUE;
        this.outlineBuilder = new ChunkOutlineBuilder();
        this.screenPosition = new float[2];
        this.pinpointSettings = this.optionRegistry.getOrCreateGroup("Pinpoint");
        this.pinpointEnabled = this.pinpointSettings.addToggle("pinpoint", "Refine potential finds using entity ID order across chunks. A narrowed result estimates a 3\u00d73-chunk region; height is unknown.", true);
        this.activityv4GuideEnabled = this.pinpointSettings.addToggle("guide-arrow", "Automatically guide you toward unvisited parts of the selected potential find.", true);
        this.activityv4FlightCircle = this.pinpointSettings.addToggle("flight-circle", "Draw a world sampling circle, next observation destination and narrowed region.", true);
        this.pinpointHudEnabled = this.pinpointSettings.addToggle("pinpoint-hud", "Activity V4 search card with a sampling circle, next direction and heuristic progress. Appears on potential finds.", true);
        this.pinpointTracker = new EntityAgePinpointer();
        this.pinpointColorSupplier = () -> -9131265;
        this.pinpointWasEnabled = true;
        this.evidenceSettings = this.optionRegistry.getOrCreateGroup("Location evidence");
        this.activityv4ReceivedPlayers = this.evidenceSettings.addToggle("received-players", "Mark player coordinates already received by the client, including players behind terrain. Last-seen positions are labelled.", true);
        this.interactionCluesEnabled = this.evidenceSettings.addToggle("interaction-clues", "Show received activity clues. The switches below choose additional methods. Event locations do not establish an unseen player's position.", false);
        this.toolCluesEnabled = this.evidenceSettings.addToggle("tool-clues", "Received tool and workstation sounds, including grinding, smithing, enchanting and brewing. Their actor is unconfirmed.", false);
        this.storageEventsEnabled = this.evidenceSettings.addToggle("storage-events", "Received chest, ender chest and shulker viewer-count events, including events without a matching sound. Their actor is unconfirmed.", false);
        this.projectileCluesEnabled = this.evidenceSettings.addToggle("projectile-clues", "Received pearl, fishing-line, potion, experience-bottle and firework spawn points. A flight point is not its thrower's position. Own projectiles with a received owner ID are skipped.", false);
        this.playerEffectsEnabled = this.evidenceSettings.addToggle("player-effects", "Received player hurt, totem, death, completed-item and equipment-break events. Requires a received player entity and skips your own effects.", true);
        this.movementCluesEnabled = this.evidenceSettings.addToggle("movement-clues", "Optional received footstep, landing and swimming sounds. Mobs and your own activity may produce these; no player is confirmed.", false);
        this.repeatedLocationsEnabled = this.evidenceSettings.addToggle("repeated-locations", "Mark repeated settled visits by a received player. Requires leaving by 64 blocks before a return counts. A server home is not confirmed.", false);
        this.minimumVisits = this.evidenceSettings.addInteger("minimum-visits", "Separate settled visits required for a return-location clue.", 2, 2, 10);
        this.pointLimit = this.evidenceSettings.addInteger("point-limit", "Maximum received location markers. Players take priority over interaction clues.", 24, 1, 64);
        this.locationEvidence = new ActivityTracker();
        this.activityv4PointMarkers = List.of();
        this.pendingActivityTasks = new AtomicInteger();
        this.mobSurveySettings = this.optionRegistry.getOrCreateGroup("Mob return survey");
        this.simulationChunks = this.mobSurveySettings.addInteger("simulation-chunks", "Assumed server simulation distance in chunks. This is configurable and has not been measured for your server.", 10, 3, 32);
        this.surveyRadius = this.mobSurveySettings.addInteger("survey-radius", "Radius in blocks for collecting received mobs around the survey centre.", 48, 16, 128);
        this.awaySeconds = this.mobSurveySettings.addInteger("away-seconds", "Continuous time outside the assumed-range circle before returning.", 30, 10, 180);
        this.movementThreshold = this.mobSurveySettings.addInteger("movement-threshold", "Minimum block displacement across the observation gap. Player cause remains unconfirmed.", 3, 1, 16);
        this.activityv4Survey = new MobReturnSurvey();
        this.mobAttentionSettings = this.optionRegistry.getOrCreateGroup("Mob attention");
        this.activityv4MobBearings = this.mobAttentionSettings.addToggle("mob-bearings", "Estimate a search region from several sustained mob head directions. Mob attention does not confirm a player or base.", true);
        this.minimumBearingMobs = this.mobAttentionSettings.addInteger("minimum-bearing-mobs", "Independent mobs required for a convergence. Repeated packets from one mob count once.", 3, 3, 8);
        this.bearingRange = this.mobAttentionSettings.addInteger("bearing-range", "Maximum distance in blocks along each mob bearing. This does not extend mob sensing or entity tracking.", 48, 12, 96);
        this.bearingHoldSeconds = this.mobAttentionSettings.addInteger("bearing-hold-seconds", "Stable packet observations required before using a mob direction.", 2, 2, 8);
        this.calmMobBearings = this.mobAttentionSettings.addToggle("calm-mob-bearings", "Also consider calm mobs. This can add wandering or mob-to-mob attention and increase false finds.", false);
        this.bearingLinesEnabled = this.mobAttentionSettings.addToggle("bearing-lines", "Show contributing horizontal mob directions at the search display plane.", false);
        this.recordMobObservations = this.mobAttentionSettings.addToggle("record-mob-observations", "Keep a bounded local recording of received mob packets. Save Mob Recording writes it to a local file.", true);
        this.areaCentreHint = this.mobAttentionSettings.addToggle("area-centre-hint", "Optional mathematical centre of an inferred area. The centre is not the player's position or a digging target.", false);
        this.mobPacketQueue = new PacketQueue(new ConcurrentLinkedQueue<QueuedPacket>(), new AtomicInteger());
        this.mobAttentionAnalyzer = new MobObservationRecorder();
        this.droppedMobPackets = new AtomicInteger();
        this.lastRtpStopReason = "No stop recorded";
        this.chunkLoadIds.defaultReturnValue(Long.MAX_VALUE);
        this.chunkOutOfRangeSince.defaultReturnValue(Long.MIN_VALUE);
        this.emptyChunkSigns.defaultReturnValue(Long.MIN_VALUE);
        this.listen(PacketEvent.PacketReceiveEvent.class, this::onPacketReceived);
        this.listen(PacketEvent.PacketSendEvent.class, this::onPacketSent);
        this.listen(EntityEvents.EntityLoadEvent.class, this::onEntitySpawned);
        this.listen(TickEvents.EndTickEvent.class, this::onClientTick);
        this.listen(RenderEvents.WorldRenderEvent.class, this::onWorldRender);
        this.listen(RenderEvents.HudRenderEvent.class, this::onHudRender);
    }

    @Override
    protected void onEnable() {
        this.startSession(ActivityFinderModule.CLIENT.player == null || ActivityFinderModule.CLIENT.player.age < 100);
    }

    @Override
    protected void onServerJoin() {
        this.startSession(true);
    }

    @Override
    protected void onDisable() {
        this.endSession();
    }

    @Override
    protected void onServerLeave() {
        this.endSession();
    }

    private void startSession(boolean joining) {
        this.resetSession();
        this.clearChunkTracking();
        this.oldMobClues.clear();
        this.activityAreas.clear();
        this.reportedAreaKeys.clear();
        this.reportedFinds.clear();
        this.lastFindNumber = 0;
        this.previousServerIdRanges.clear();
        this.trackedPlayers.clear();
        this.pendingHopReason = null;
        this.lastOwnMobAt = Long.MIN_VALUE;
        this.previousServerSkipCount = 0;
        this.idsPerSecond = 3500.0;
        this.idRateMeasured = false;
        this.lastWorld = ActivityFinderModule.CLIENT.world;
        this.captureAdvancementRoot();
        this.openTraceLog();
        boolean joinedFlag = joining;
        this.writeTrace("on joining=" + joinedFlag);
        if (joining) {
            if (this.chunksSavedAt == Long.MIN_VALUE) {
                this.loadHeldChunks();
            }
            this.beginLandingWait("joined a server");
        } else {
            this.carriedOverChunks.clear();
            this.chunksSavedAt = Long.MIN_VALUE;
            this.carriedOverNewestId = Long.MIN_VALUE;
            this.markNewChunksUnjudgeable = true;
        }
        if (!joining && ActivityFinderModule.CLIENT.world != null) {
            IntArrayList loadedEntityIds = new IntArrayList();
            for (Entity entity : ActivityFinderModule.CLIENT.world.getEntities()) {
                int entityId = entity.getId();
                this.seenEntityIds.add(entityId);
                if (!ActivityFinderModule.isJudgeableEntity(entity)) continue;
                loadedEntityIds.add(entityId);
            }
            long newestId = ActivityFinderModule.findNewestEntityId(loadedEntityIds);
            if (newestId != Long.MIN_VALUE) {
                this.newestEntityId = newestId;
                this.newestIdSeenAt = System.currentTimeMillis();
                this.updateIdRate(this.newestIdSeenAt);
            }
        }
        if (!autoRtpResetDone) {
            autoRtpResetDone = true;
            if (this.autoRtpEnabled.get().booleanValue()) {
                this.autoRtpEnabled.set(false);
            }
        }
        if (this.autoRtpEnabled.get().booleanValue()) {
            this.getAutoRtpController().start();
        }
    }

    private void endSession() {
        this.resetSession();
        this.captureHeldChunks();
        this.saveHeldChunks();
        this.clearChunkTracking();
        this.oldMobClues.clear();
        this.activityAreas.clear();
        this.closeTraceLog();
        if (this.autoRtpController != null) {
            this.autoRtpController.stopByUser();
            this.autoRtpController.clearServerCooldown();
        }
        if (this.autoRtpEnabled.get().booleanValue()) {
            this.autoRtpEnabled.set(false);
        }
    }

    private void clearChunkTracking() {
        this.chunkLoadIds.clear();
        this.chunkOutOfRangeSince.clear();
        this.seenEntityIds.clear();
        this.pendingSightings.clear();
        this.landingSightings.clear();
        this.emptyChunkSigns.clear();
        this.newestEntityId = Long.MIN_VALUE;
        this.lastOutlierId = Long.MIN_VALUE;
        this.nextBaselineAt = Long.MIN_VALUE;
        this.rateBaselineAt = Long.MIN_VALUE;
        this.awaitingLanding = false;
        this.consecutiveOldMobs = 0;
        this.ownLoadStartId = Long.MIN_VALUE;
        this.markNewChunksUnjudgeable = false;
        this.lastPlayerChunkX = Integer.MIN_VALUE;
        this.lastDimension = null;
        this.areasDirty = true;
        this.ownMobCount = 0;
        this.judgedMobCount = 0;
        this.outlierSkipCount = 0;
    }

    private void captureHeldChunks() {
        if (!this.chunkLoadIds.isEmpty() && this.newestEntityId != Long.MIN_VALUE) {
            this.carriedOverChunks.clear();
            for (Long2LongMap.Entry loadIdEntry : this.chunkLoadIds.long2LongEntrySet()) {
                if (this.chunkOutOfRangeSince.get(loadIdEntry.getLongKey()) != Long.MIN_VALUE) continue;
                this.carriedOverChunks.add(loadIdEntry.getLongKey());
            }
            this.chunksSavedAt = System.currentTimeMillis();
            this.carriedOverNewestId = this.newestEntityId;
            this.carriedOverNewestIdAt = this.newestIdSeenAt;
        }
    }

    private void saveHeldChunks() {
        if (this.chunksSavedAt != Long.MIN_VALUE && this.carriedOverNewestId != Long.MIN_VALUE) {
            StringBuilder contents = new StringBuilder().append(this.chunksSavedAt).append(' ').append(this.carriedOverNewestId).append(' ').append(this.carriedOverNewestIdAt).append('\n');
            LongIterator chunkIterator = this.carriedOverChunks.iterator();
            while (chunkIterator.hasNext()) {
                long chunkKey = chunkIterator.next();
                contents.append(chunkKey).append(' ');
            }
            try {
                Path heldPath = ExtensionStorage.resolveStorageFile(HELD_CHUNKS_FILE);
                Files.createDirectories(heldPath.getParent());
                Files.writeString(heldPath, (CharSequence)contents);
            }
            catch (IOException | RuntimeException saveError) {
                ActivityLog.LOGGER.warn("[Activity v4] could not save the chunks held: {}", (Object)saveError.toString());
            }
        }
    }

    private void loadHeldChunks() {
        try {
            Path heldPath = ExtensionStorage.resolveStorageFile(HELD_CHUNKS_FILE);
            if (!Files.exists(heldPath)) {
                heldPath = ExtensionStorage.resolveStorageFile(LEGACY_HELD_CHUNKS_FILE);
            }
            if (!Files.exists(heldPath)) {
                return;
            }
            String[] sections = Files.readString(heldPath).split("\n", 2);
            String[] header = sections[0].trim().split(" ");
            long savedAt = Long.parseLong(header[0]);
            if (System.currentTimeMillis() - savedAt > 300000L) {
                return;
            }
            this.carriedOverChunks.clear();
            if (sections.length > 1) {
                for (String chunkText : sections[1].trim().split(" ")) {
                    if (chunkText.isEmpty()) continue;
                    this.carriedOverChunks.add(Long.parseLong(chunkText));
                }
            }
            this.chunksSavedAt = savedAt;
            this.carriedOverNewestId = Long.parseLong(header[1]);
            this.carriedOverNewestIdAt = Long.parseLong(header[2]);
            ActivityFinderModule.logDiagnostic("back within five minutes of leaving: {} chunks held before are not judged if this is the same server", this.carriedOverChunks.size());
        }
        catch (IOException | RuntimeException readError) {
            ActivityLog.LOGGER.warn("[Activity v4] could not read the chunks held: {}", (Object)readError.toString());
        }
    }

    private void beginLandingWait(String reason) {
        this.awaitingLanding = true;
        this.landingWaitStartedAt = System.currentTimeMillis();
        this.firstLandingMobAt = Long.MIN_VALUE;
        ActivityFinderModule.logDiagnostic("{}: waiting for the first mobs to find our own landing", reason);
    }

    private void handleServerHop(long now, String reason, boolean exactHop) {
        String computedPositionText;
        this.resetSession();
        if (this.awaitingLanding && this.firstLandingMobAt != Long.MIN_VALUE && now - this.firstLandingMobAt >= 1500L) {
            this.finishLanding(now, true);
        }
        if (!exactHop) {
            this.oldMobClues.removeIf(clue -> now - clue.seenAt() < 3000L);
        }
        if (this.newestEntityId != Long.MIN_VALUE) {
            this.previousServerIdRanges.addLast(new long[]{this.ownLoadStartId == Long.MIN_VALUE ? this.newestEntityId : Math.min(this.ownLoadStartId, this.newestEntityId), this.newestEntityId, this.newestIdSeenAt});
            while (this.previousServerIdRanges.size() > 4) {
                this.previousServerIdRanges.removeFirst();
            }
        }
        this.captureHeldChunks();
        this.clearChunkTracking();
        this.idsPerSecond = 3500.0;
        this.idRateMeasured = false;
        this.areasDirty = true;
        if (ActivityFinderModule.CLIENT.player == null) {
            computedPositionText = "";
        } else {
            int playerZ = ActivityFinderModule.CLIENT.player.getBlockZ();
            int playerX = ActivityFinderModule.CLIENT.player.getBlockX();
            computedPositionText = " at " + playerX + "," + playerZ;
        }
        String positionText = computedPositionText;
        String reasonText = reason;
        boolean exactFlag = exactHop;
        this.writeTrace("hop exact=" + exactFlag + " why=" + reasonText + positionText);
        this.beginLandingWait(reason);
    }

    private boolean isFromPreviousServer(long entityId, long seenAt) {
        for (long[] idRange : this.previousServerIdRanges) {
            if (!ActivityFinderModule.fitsServerIdRange(idRange, entityId, seenAt)) continue;
            return true;
        }
        return false;
    }

    private static boolean fitsServerIdRange(long[] idRange, long entityId, long seenAt) {
        return seenAt - idRange[2] > 300000L ? false : entityId >= idRange[0] - 100000L && (double)entityId <= (double)idRange[1] + 8000.0 * (double)Math.max(0L, seenAt - idRange[2]) / 1000.0 + 200000.0;
    }

    private void captureAdvancementRoot() {
        Iterator<PlacedAdvancement> roots;
        ClientPlayNetworkHandler networkHandler;
        this.advancementRoot = null;
        this.advancementRootId = null;
        this.advancementNetworkHandler = networkHandler = CLIENT.getNetworkHandler();
        if (networkHandler != null && (roots = networkHandler.getAdvancementHandler().getManager().getRoots().iterator()).hasNext()) {
            PlacedAdvancement root;
            this.advancementRoot = root = roots.next();
            this.advancementRootId = root.getAdvancementEntry().id();
        }
    }

    private boolean hasAdvancementTreeChanged() {
        ClientPlayNetworkHandler currentHandler = CLIENT.getNetworkHandler();
        if (currentHandler != this.advancementNetworkHandler) {
            return true;
        }
        if (currentHandler == null) {
            return false;
        }
        AdvancementManager advancements = currentHandler.getAdvancementHandler().getManager();
        return this.advancementRoot == null ? advancements.getRoots().iterator().hasNext() : advancements.get(this.advancementRootId) != this.advancementRoot;
    }

    private void openTraceLog() {
        this.closeTraceLog();
        if (DIAGNOSTICS_ENABLED) {
            try {
                File traceFile = ExtensionStorage.resolveStorageFile("activity-v4-trace.log").toFile();
                traceFile.getParentFile().mkdirs();
                this.traceWriter = new BufferedWriter(new FileWriter(traceFile, StandardCharsets.UTF_8, traceFile.length() < 4000000L));
                this.traceCharsRemaining = 8000000L;
            }
            catch (IOException | RuntimeException openError) {
                this.traceWriter = null;
            }
        }
    }

    private void closeTraceLog() {
        Writer writer = this.traceWriter;
        this.traceWriter = null;
        if (writer != null) {
            try {
                Writer writerLock = writer;
                synchronized (writerLock) {
                    writer.close();
                }
            }
            catch (IOException closeError) {
                // Ignored.
            }
        }
    }

    private void writeTrace(String line) {
        Writer writer = this.traceWriter;
        if (writer != null && this.traceCharsRemaining > 0L) {
            try {
                Writer writerLock = writer;
                synchronized (writerLock) {
                    writer.write(Long.toString(System.currentTimeMillis()));
                    writer.write(32);
                    writer.write(line);
                    writer.write(10);
                }
                this.traceCharsRemaining -= (long)(line.length() + 15);
            }
            catch (IOException writeError) {
                this.traceWriter = null;
            }
        }
    }

    private void flushTraceLog() {
        Writer writer = this.traceWriter;
        if (writer != null) {
            try {
                Writer writerLock = writer;
                synchronized (writerLock) {
                    writer.flush();
                }
            }
            catch (IOException flushError) {
                this.traceWriter = null;
            }
        }
    }

    private AutoRtp getAutoRtpController() {
        if (this.autoRtpController == null) {
            this.autoRtpController = new AutoRtp(new AutoRtp.AutoRtpHost(){

                @Override
                public String activityv4PotentialFindReason() {
                    return ActivityFinderModule.this.activityv4AutoRtpFindReason();
                }

                @Override
                public boolean activityv4InvestigationPending() {
                    return !ActivityFinderModule.this.pendingSightings.isEmpty() || ActivityFinderModule.this.pendingActivityTasks.get() > 0 || ActivityFinderModule.this.activityv4MobBearings.get() != false && ActivityFinderModule.this.mobPacketQueue.size.get() > 0;
                }

                @Override
                public String getRtpCommandSetting() {
                    return ActivityFinderModule.this.rtpCommand.get();
                }

                @Override
                public long getScanTimeMillis() {
                    return Math.round(ActivityFinderModule.this.scanTimeSeconds.get() * 1000.0);
                }

                @Override
                public long getMinIntervalMillis() {
                    return Math.round(ActivityFinderModule.this.rtpDelaySeconds.get() * 1000.0);
                }

                @Override
                public long getTeleportTimeoutMillis() {
                    return (long)ActivityFinderModule.this.rtpTimeoutSeconds.get().intValue() * 1000L;
                }

                @Override
                public int getMaxTeleports() {
                    return ActivityFinderModule.this.maxRtps.get();
                }

                @Override
                public String getMenuItemSetting() {
                    return ActivityFinderModule.this.rtpMenuItem.get();
                }

                @Override
                public boolean isSoundEnabled() {
                    return true;
                }

                @Override
                public boolean isShowCoordinates() {
                    return true;
                }

                @Override
                public void notifyInfo(String message) {
                    // The original drops this message.
                }

                @Override
                public void notifyWarning(String message) {
                    // The original drops this message.
                }

                @Override
                public void disableSetting() {
                    ActivityFinderModule.this.autoRtpEnabled.set(false);
                }
            });
        }
        return this.autoRtpController;
    }

    private void onPacketReceived(PacketEvent.PacketReceiveEvent event) {
        this.queueMobPacket(event.packet);
        this.captureActivityClue(event.packet);
        Packet packet = event.packet;
        if (packet instanceof AdvancementUpdateS2CPacket) {
            AdvancementUpdateS2CPacket advancementPacket = (AdvancementUpdateS2CPacket)packet;
            int addedCount = advancementPacket.getAdvancementsToEarn().size();
            boolean clearsCurrent = advancementPacket.shouldClearCurrent();
            this.writeTrace("net advancements clear=" + clearsCurrent + " add=" + addedCount);
            if (advancementPacket.shouldClearCurrent()) {
                this.hopSignalAt = System.currentTimeMillis();
                this.pendingHopReason = "moved to another server (advancements reset)";
            }
        } else if (event.packet instanceof PlayerRespawnS2CPacket) {
            this.writeTrace("net respawn");
            this.hopSignalAt = System.currentTimeMillis();
            this.pendingHopReason = "respawned";
        }
        if (this.autoRtpController != null && this.autoRtpController.isRunning()) {
            Packet incomingPacket = event.packet;
            AutoRtp rtpController = this.autoRtpController;
            long rtpGeneration = rtpController.activityv4SessionGeneration();
            long generation = this.sessionGeneration;
            CLIENT.execute(() -> {
                if (this.autoRtpController != rtpController || rtpController.activityv4SessionGeneration() != rtpGeneration || this.sessionGeneration != generation || !rtpController.isRunning()) {
                    return;
                }
                if (incomingPacket instanceof ChunkDataS2CPacket) {
                    rtpController.onChunkData();
                }
                rtpController.onPacketReceived(incomingPacket);
            });
        }
    }

    private void onPacketSent(PacketEvent.PacketSendEvent event) {
        if (this.autoRtpController != null && this.autoRtpController.isRunning()) {
            this.autoRtpController.onPacketSent(event.packet);
        }
    }

    private static boolean isJudgeableEntity(Entity entity) {
        int entityId = entity.getId();
        if (entityId <= 0 || entityId >= 1500000000) {
            return false;
        }
        return !(entity instanceof PlayerEntity) && !(entity instanceof ArmorStandEntity) ? entity instanceof LivingEntity || entity instanceof AbstractDecorationEntity || entity instanceof VehicleEntity || entity instanceof EndCrystalEntity : false;
    }

    private static long findNewestEntityId(IntArrayList entityIds) {
        int index;
        if (entityIds.isEmpty()) {
            return Long.MIN_VALUE;
        }
        entityIds.sort(null);
        for (index = entityIds.size() - 1; index >= 2 && entityIds.getInt(index) - entityIds.getInt(index - 1) > 2000000; --index) {
        }
        return entityIds.getInt(index);
    }

    private void onEntitySpawned(EntityEvents.EntityLoadEvent event) {
        Entity entity = event.entity;
        if (entity != null && ActivityFinderModule.CLIENT.player != null && entity != ActivityFinderModule.CLIENT.player) {
            this.checkForServerHop(System.currentTimeMillis());
            int entityId = entity.getId();
            if (this.seenEntityIds.add(entityId)) {
                if (this.seenEntityIds.size() > 200000) {
                    this.seenEntityIds.clear();
                }
                if (!ActivityFinderModule.isJudgeableEntity(entity)) {
                    if (entity instanceof PlayerEntity) {
                        this.trackPlayer(entity, entityId);
                    }
                } else {
                    long now = System.currentTimeMillis();
                    int chunkX = (int)Math.floor(entity.getX()) >> 4;
                    int chunkZ = (int)Math.floor(entity.getZ()) >> 4;
                    if (this.pinpointEnabled.get().booleanValue()) {
                        this.pinpointTracker.observe(new EntityAgePinpointer.EntitySighting(entityId, chunkX, chunkZ, now));
                    }
                    int chunkDistance = Math.max(Math.abs(chunkX - (ActivityFinderModule.CLIENT.player.getBlockX() >> 4)), Math.abs(chunkZ - (ActivityFinderModule.CLIENT.player.getBlockZ() >> 4)));
                    MobSighting sighting = new MobSighting(entity, entity.getEntityWorld(), entityId, EntityType.getId(entity.getType()).getPath(), entity.getX(), entity.getY(), entity.getZ(), chunkX, chunkZ, chunkDistance, now, entity instanceof Monster, entity instanceof AnimalEntity);
                    String landingSuffix = this.awaitingLanding ? " landing" : "";
                    int loggedDistance = chunkDistance;
                    int blockZ = entity.getBlockZ();
                    int blockY = entity.getBlockY();
                    int blockX = entity.getBlockX();
                    String typeName = sighting.typeName();
                    int loggedId = entityId;
                    this.writeTrace("+ " + loggedId + " " + typeName + " " + blockX + "," + blockY + "," + blockZ + " away=" + loggedDistance + landingSuffix);
                    if (this.awaitingLanding) {
                        if (this.firstLandingMobAt == Long.MIN_VALUE) {
                            this.firstLandingMobAt = now;
                        }
                        this.landingSightings.add(sighting);
                    } else if (this.newestEntityId == Long.MIN_VALUE) {
                        this.newestEntityId = entityId;
                        this.newestIdSeenAt = now;
                        this.updateIdRate(now);
                        this.assignPendingLoadIds(Long.MIN_VALUE);
                    } else {
                        if ((long)entityId > this.newestEntityId) {
                            double elapsedSeconds = (double)(now - this.newestIdSeenAt) / 1000.0;
                            if ((double)((long)entityId - this.newestEntityId) > 30000.0 * elapsedSeconds + 200000.0) {
                                boolean confirmsJump = this.lastOutlierId != Long.MIN_VALUE && Math.abs((long)entityId - this.lastOutlierId) <= 300000L;
                                this.lastOutlierId = entityId;
                                if (!confirmsJump) {
                                    if (this.outlierSkipCount++ < 20) {
                                        ActivityFinderModule.logDiagnostic("left out {} id {} - {} above the newest number after {} s", sighting.typeName(), entityId, (long)entityId - this.newestEntityId, String.format(Locale.ROOT, "%.1f", elapsedSeconds));
                                    }
                                    return;
                                }
                                this.nextBaselineAt = Long.MIN_VALUE;
                                this.rateBaselineAt = Long.MIN_VALUE;
                            }
                            this.newestEntityId = entityId;
                            this.newestIdSeenAt = now;
                            this.updateIdRate(now);
                        }
                        this.pendingSightings.add(sighting);
                    }
                }
            }
        }
    }

    private void trackPlayer(Entity playerEntity, int entityId) {
        long now = System.currentTimeMillis();
        TrackedPlayer tracked = null;
        for (TrackedPlayer candidate : this.trackedPlayers) {
            if (candidate.entityId != entityId) continue;
            tracked = candidate;
            break;
        }
        if (tracked == null) {
            if (this.trackedPlayers.size() >= 64) {
                this.trackedPlayers.remove(0);
            }
            tracked = new TrackedPlayer(entityId, playerEntity.getName().getString());
            tracked.firstSeenAt = now;
            this.trackedPlayers.add(tracked);
        }
        tracked.entity = playerEntity;
        tracked.outOfView = false;
        tracked.lastX = playerEntity.getX();
        tracked.lastY = playerEntity.getY();
        tracked.lastZ = playerEntity.getZ();
        tracked.lastSeenAt = now;
        int blockZ = playerEntity.getBlockZ();
        int blockY = playerEntity.getBlockY();
        int blockX = playerEntity.getBlockX();
        String loggedName = tracked.playerName;
        int loggedId = entityId;
        this.writeTrace("player " + loggedId + " " + loggedName + " " + blockX + "," + blockY + "," + blockZ);
    }

    private void updateTrackedPlayers(long now) {
        long memoryMs = (long)this.memoryMinutes.get().intValue() * 60000L;
        Iterator<TrackedPlayer> playerIterator = this.trackedPlayers.iterator();
        while (playerIterator.hasNext()) {
            TrackedPlayer player = playerIterator.next();
            if (player.outOfView) {
                if (now - player.lastSeenAt <= memoryMs) continue;
                playerIterator.remove();
                continue;
            }
            if (!player.entity.isRemoved() && player.entity.getEntityWorld() == ActivityFinderModule.CLIENT.world) {
                player.lastX = player.entity.getX();
                player.lastY = player.entity.getY();
                player.lastZ = player.entity.getZ();
                player.lastSeenAt = now;
                continue;
            }
            player.outOfView = true;
            long inViewMs = player.lastSeenAt - player.firstSeenAt;
            int blockZ = (int)Math.floor(player.lastZ);
            int blockY = (int)Math.floor(player.lastY);
            int blockX = (int)Math.floor(player.lastX);
            String loggedName = player.playerName;
            int loggedId = player.entityId;
            this.writeTrace("player gone " + loggedId + " " + loggedName + " last " + blockX + "," + blockY + "," + blockZ + " in view " + inViewMs + " ms");
        }
    }

    private void reportPlayersInAreas() {
        nextPlayer: for (TrackedPlayer player : this.trackedPlayers) {
            if (player.reportedInArea) continue;
            int chunkX = (int)Math.floor(player.lastX) >> 4;
            int chunkZ = (int)Math.floor(player.lastZ) >> 4;
            for (ActivityArea area : this.activityAreas) {
                if (!this.isReported(area) || chunkX < area.minChunkX - 10 || chunkX > area.maxChunkX + 10 || chunkZ < area.minChunkZ - 10 || chunkZ > area.maxChunkZ + 10) continue;
                player.reportedInArea = true;
                String viewSuffix = player.outOfView ? " (out of view again)." : ".";
                int blockZ = (int)Math.floor(player.lastZ);
                int blockY = (int)Math.floor(player.lastY);
                int blockX = (int)Math.floor(player.lastX);
                String loggedName = player.playerName;
                String message = "A player showed up in that area: " + loggedName + " at " + blockX + ", " + blockY + ", " + blockZ + viewSuffix;
                ActivityLog.LOGGER.info("[Activity v4] {}", (Object)message);
                this.writeTrace(message);
                if (!this.chatMessages.get().booleanValue()) continue nextPlayer;
                // The original builds a chat message here but never sends it.
                continue nextPlayer;
            }
        }
    }

    private void updateIdRate(long now) {
        if (this.rateBaselineAt == Long.MIN_VALUE) {
            this.rateBaselineId = this.nextBaselineId = this.newestEntityId;
            this.rateBaselineAt = this.nextBaselineAt = now;
        } else {
            double measuredRate;
            if (now - this.rateBaselineAt >= 45000L && (measuredRate = (double)(this.newestEntityId - this.rateBaselineId) / ((double)(now - this.rateBaselineAt) / 1000.0)) >= 150.0 && measuredRate <= 12000.0) {
                this.idsPerSecond = measuredRate;
                this.idRateMeasured = true;
            }
            if (now - this.nextBaselineAt >= 90000L) {
                if (now - this.rateBaselineAt >= 180000L) {
                    this.rateBaselineId = this.nextBaselineId;
                    this.rateBaselineAt = this.nextBaselineAt;
                }
                this.nextBaselineId = this.newestEntityId;
                this.nextBaselineAt = now;
            }
        }
    }

    private void onClientTick(TickEvents.EndTickEvent event) {
        if (ActivityFinderModule.CLIENT.world != null && ActivityFinderModule.CLIENT.player != null) {
            long now = System.currentTimeMillis();
            this.sampleLocationEvidence(now);
            if (this.lastSimulationChunks != this.simulationChunks.get()) {
                this.lastSimulationChunks = this.simulationChunks.get();
                this.areasDirty = true;
            }
            this.checkForServerHop(now);
            if (++this.tickCount % 20 == 0) {
                String landingSuffix = this.awaitingLanding ? " landing" : "";
                String newestText = this.newestEntityId == Long.MIN_VALUE ? "none" : Long.toString(this.newestEntityId);
                int playerZ = ActivityFinderModule.CLIENT.player.getBlockZ();
                int playerY = ActivityFinderModule.CLIENT.player.getBlockY();
                int playerX = ActivityFinderModule.CLIENT.player.getBlockX();
                this.writeTrace("pos " + playerX + "," + playerY + "," + playerZ + " newest=" + newestText + landingSuffix);
                this.flushTraceLog();
            }
            RegistryKey<World> dimension = ActivityFinderModule.CLIENT.world.getRegistryKey();
            if (this.lastDimension != null && !this.lastDimension.equals(dimension)) {
                this.chunkLoadIds.clear();
                this.chunkOutOfRangeSince.clear();
                this.emptyChunkSigns.clear();
                this.pendingSightings.clear();
                this.markNewChunksUnjudgeable = true;
                this.lastPlayerChunkX = Integer.MIN_VALUE;
            }
            this.lastDimension = dimension;
            int chunkX = ActivityFinderModule.CLIENT.player.getBlockX() >> 4;
            int chunkZ = ActivityFinderModule.CLIENT.player.getBlockZ() >> 4;
            if (chunkX != this.lastPlayerChunkX || chunkZ != this.lastPlayerChunkZ) {
                this.lastPlayerChunkX = chunkX;
                this.lastPlayerChunkZ = chunkZ;
                this.updateHeldChunks(chunkX, chunkZ, now);
            }
            if (this.awaitingLanding) {
                if (this.firstLandingMobAt != Long.MIN_VALUE && now - this.firstLandingMobAt >= 4000L) {
                    this.finishLanding(now, false);
                } else if (this.firstLandingMobAt == Long.MIN_VALUE && now - this.landingWaitStartedAt >= 60000L) {
                    this.awaitingLanding = false;
                }
            }
            while (!this.pendingSightings.isEmpty() && now - this.pendingSightings.peek().seenAt() >= 600L) {
                this.judgeMobSighting(this.pendingSightings.poll(), now);
            }
            if (this.expireOldClues(now)) {
                this.areasDirty = true;
            }
            if (this.areasDirty) {
                this.areasDirty = false;
                this.rebuildAreas(now);
            }
            this.updateTrackedPlayers(now);
            if (!this.activityAreas.isEmpty()) {
                this.announceAreas(now);
                this.reportPlayersInAreas();
            }
            this.updatePinpoint(now);
            if (now - this.lastSummaryLogAt >= 60000L) {
                this.lastSummaryLogAt = now;
                ActivityFinderModule.logDiagnostic("last minute - newest number {}, about {} a second{}, {} chunks held, {} mobs judged ({} ours), {} old in {} areas, {} left out", this.newestEntityId == Long.MIN_VALUE ? "none yet" : Long.toString(this.newestEntityId), Math.round(this.idsPerSecond), this.idRateMeasured ? "" : " (not measured yet)", this.chunkLoadIds.size(), this.judgedMobCount, this.ownMobCount, this.oldMobClues.size(), this.activityAreas.size(), this.outlierSkipCount);
                this.ownMobCount = 0;
                this.judgedMobCount = 0;
            }
        }
        if (this.autoRtpController != null) {
            this.autoRtpController.onClientTick();
        }
    }

    private void checkForServerHop(long now) {
        String hopReason;
        boolean worldReplaced;
        worldReplaced = this.lastWorld != null && ActivityFinderModule.CLIENT.world != null && ActivityFinderModule.CLIENT.world != this.lastWorld;
        if (ActivityFinderModule.CLIENT.world != null) {
            this.lastWorld = ActivityFinderModule.CLIENT.world;
        }
        if ((hopReason = this.pendingHopReason) == null) {
            if (worldReplaced) {
                this.handleServerHop(now, "the world was replaced", true);
                this.captureAdvancementRoot();
            } else if (this.tickCount % 20 == 0 && this.hasAdvancementTreeChanged()) {
                this.captureAdvancementRoot();
            }
        } else {
            boolean exactHop;
            exactHop = worldReplaced || this.hasAdvancementTreeChanged();
            if (exactHop || now - this.hopSignalAt >= 1500L) {
                this.pendingHopReason = null;
                this.handleServerHop(now, hopReason, exactHop);
                this.captureAdvancementRoot();
            }
        }
    }

    private void updateHeldChunks(int centreChunkX, int centreChunkZ, long now) {
        for (int offsetX = -13; offsetX <= 13; ++offsetX) {
            for (int offsetZ = -13; offsetZ <= 13; ++offsetZ) {
                long chunkKey = PackedChunkPos.pack(centreChunkX + offsetX, centreChunkZ + offsetZ);
                long existingLoadId = this.chunkLoadIds.get(chunkKey);
                if (existingLoadId != Long.MAX_VALUE) {
                    long outSince = this.chunkOutOfRangeSince.get(chunkKey);
                    if (outSince == Long.MIN_VALUE) continue;
                    this.chunkOutOfRangeSince.remove(chunkKey);
                    if (now - outSince <= 300000L) continue;
                }
                long newLoadId = this.markNewChunksUnjudgeable ? Long.MIN_VALUE : (!this.awaitingLanding && this.newestEntityId != Long.MIN_VALUE ? this.newestEntityId : -9223372036854775807L);
                this.chunkLoadIds.put(chunkKey, newLoadId);
            }
        }
        this.markNewChunksUnjudgeable = false;
        ObjectIterator loadIdIterator = this.chunkLoadIds.long2LongEntrySet().fastIterator();
        while (loadIdIterator.hasNext()) {
            Long2LongMap.Entry heldEntry = (Long2LongMap.Entry)loadIdIterator.next();
            long heldKey = heldEntry.getLongKey();
            int distance = Math.max(Math.abs(PackedChunkPos.unpackX(heldKey) - centreChunkX), Math.abs(PackedChunkPos.unpackZ(heldKey) - centreChunkZ));
            if (distance <= 15) continue;
            long leftAt = this.chunkOutOfRangeSince.get(heldKey);
            if (leftAt == Long.MIN_VALUE) {
                this.chunkOutOfRangeSince.put(heldKey, now);
                continue;
            }
            if (now - leftAt <= 300000L) continue;
            loadIdIterator.remove();
            this.chunkOutOfRangeSince.remove(heldKey);
        }
    }

    private void assignPendingLoadIds(long loadId) {
        for (Long2LongMap.Entry pendingEntry : this.chunkLoadIds.long2LongEntrySet()) {
            if (pendingEntry.getLongValue() != -9223372036854775807L) continue;
            pendingEntry.setValue(loadId);
        }
    }

    private void finishLanding(long now, boolean cutShort) {
        this.awaitingLanding = false;
        if (!this.landingSightings.isEmpty()) {
            int originalCount = this.landingSightings.size();
            World landingWorld = this.landingSightings.get(originalCount - 1).world();
            this.landingSightings.removeIf(droppedSighting -> droppedSighting.world() != landingWorld || !cutShort && droppedSighting.entity().isRemoved());
            int staleCount = originalCount - this.landingSightings.size();
            int previousServerCount = 0;
            Iterator<long[]> rangeIterator = this.previousServerIdRanges.iterator();
            while (rangeIterator.hasNext()) {
                long[] idRange = rangeIterator.next();
                int matchCount = 0;
                for (MobSighting sighting : this.landingSightings) {
                    if (!ActivityFinderModule.fitsServerIdRange(idRange, sighting.entityId(), sighting.seenAt())) continue;
                    ++matchCount;
                }
                if (matchCount == 0) continue;
                if (matchCount * 5 >= this.landingSightings.size() * 3) {
                    rangeIterator.remove();
                    continue;
                }
                previousServerCount += matchCount;
                this.landingSightings.removeIf(claimedSighting -> ActivityFinderModule.fitsServerIdRange(idRange, claimedSighting.entityId(), claimedSighting.seenAt()));
            }
            IntArrayList remainingIds = new IntArrayList();
            for (MobSighting remaining : this.landingSightings) {
                remainingIds.add(remaining.entityId());
            }
            long newestId = ActivityFinderModule.findNewestEntityId(remainingIds);
            if (newestId == Long.MIN_VALUE) {
                this.landingSightings.clear();
                this.assignPendingLoadIds(Long.MIN_VALUE);
            } else {
                String computedPreviousText;
                String computedStaleText;
                long loadStartId = newestId;
                for (int index = remainingIds.size() - 1; index >= 0; --index) {
                    int candidateId = remainingIds.getInt(index);
                    if ((long)candidateId > newestId) continue;
                    if (loadStartId - (long)candidateId > 20000L) break;
                    loadStartId = candidateId;
                }
                this.newestEntityId = newestId;
                this.newestIdSeenAt = now;
                this.ownLoadStartId = loadStartId;
                this.updateIdRate(now);
                boolean sameServer = this.carriedOverNewestId != Long.MIN_VALUE && this.chunksSavedAt != Long.MIN_VALUE && now - this.chunksSavedAt <= 300000L && newestId >= this.carriedOverNewestId - 50000L && (double)newestId <= (double)this.carriedOverNewestId + 30000.0 * ((double)(now - this.carriedOverNewestIdAt) / 1000.0) + 200000.0;
                for (Long2LongMap.Entry unresolvedEntry : this.chunkLoadIds.long2LongEntrySet()) {
                    if (unresolvedEntry.getLongValue() != -9223372036854775807L) continue;
                    unresolvedEntry.setValue(sameServer && this.carriedOverChunks.contains(unresolvedEntry.getLongKey()) ? Long.MIN_VALUE : loadStartId);
                }
                int belowStartCount = 0;
                for (MobSighting landedMob : this.landingSightings) {
                    if ((long)landedMob.entityId() >= loadStartId) continue;
                    ++belowStartCount;
                }
                String computedCutShortSuffix = cutShort ? " (cut short by the next move)" : "";
                int computedShownMobCount = this.landingSightings.size();
                if (staleCount > 0) {
                    int shownStale = staleCount;
                    computedStaleText = ", " + shownStale + " left over from the last server";
                } else {
                    computedStaleText = "";
                }
                if (previousServerCount > 0) {
                    int shownPrevious = previousServerCount;
                    computedPreviousText = ", " + shownPrevious + " numbered by a server we just left";
                } else {
                    computedPreviousText = "";
                }
                String sameServerSuffix = sameServer ? " (same server as before)" : "";
                String previousText = computedPreviousText;
                String staleText = computedStaleText;
                int shownBelowCount = belowStartCount;
                long shownLoadStart = loadStartId;
                long shownNewestId = newestId;
                int shownMobCount = computedShownMobCount;
                String cutShortSuffix = computedCutShortSuffix;
                String summary = "landing" + cutShortSuffix + ": " + shownMobCount + " mobs, newest number " + shownNewestId + ", our own load starts at " + shownLoadStart + ", " + shownBelowCount + " below it" + staleText + previousText + sameServerSuffix;
                ActivityFinderModule.logDiagnostic("{}", summary);
                this.writeTrace(summary);
                this.judgingLanding = true;
                for (MobSighting pendingSighting : this.landingSightings) {
                    if ((long)pendingSighting.entityId() > newestId) continue;
                    this.judgeMobSighting(pendingSighting, now);
                }
                this.judgingLanding = false;
                this.consecutiveOldMobs = 0;
                this.lastOwnMobAt = now;
                this.landingSightings.clear();
            }
        }
    }

    private void judgeMobSighting(MobSighting sighting, long now) {
        TameableEntity tameable;
        Entity entity = sighting.entity();
        if (!(entity instanceof TameableEntity) || !(tameable = (TameableEntity)entity).isTamed() || tameable.getOwner() != ActivityFinderModule.CLIENT.player) {
            long chunkLoadId;
            if (!this.judgingLanding) {
                if (sighting.world() != ActivityFinderModule.CLIENT.world) {
                    return;
                }
                if (this.isFromPreviousServer(sighting.entityId(), sighting.seenAt())) {
                    if (this.previousServerSkipCount++ < 20) {
                        ActivityFinderModule.logDiagnostic("left out {} id {} - it fits the counter of a server we just left", sighting.typeName(), sighting.entityId());
                    }
                    return;
                }
            }
            if ((chunkLoadId = this.chunkLoadIds.get(PackedChunkPos.pack(sighting.chunkX(), sighting.chunkZ()))) != Long.MAX_VALUE && chunkLoadId != Long.MIN_VALUE && chunkLoadId != -9223372036854775807L) {
                int searchRadius = sighting.hostile() ? 5 : 2;
                long earliestLoadId = chunkLoadId;
                for (int offsetX = -searchRadius; offsetX <= searchRadius; ++offsetX) {
                    for (int offsetZ = -searchRadius; offsetZ <= searchRadius; ++offsetZ) {
                        long neighbourLoadId = this.chunkLoadIds.get(PackedChunkPos.pack(sighting.chunkX() + offsetX, sighting.chunkZ() + offsetZ));
                        if (neighbourLoadId == Long.MAX_VALUE) continue;
                        if (neighbourLoadId == Long.MIN_VALUE || neighbourLoadId == -9223372036854775807L) {
                            return;
                        }
                        if (neighbourLoadId >= earliestLoadId) continue;
                        earliestLoadId = neighbourLoadId;
                    }
                }
                ++this.judgedMobCount;
                long idAge = earliestLoadId - (long)sighting.entityId();
                double ageSeconds = (double)idAge / this.idsPerSecond;
                if (!(ageSeconds >= (double)this.minAgeSeconds.get().intValue()) || !this.idRateMeasured && idAge < 100000L) {
                    AnimalEntity animalEntity;
                    if (!((long)sighting.entityId() < chunkLoadId || !sighting.animal() || sighting.chunkDistance() < 5 || entity instanceof AnimalEntity && (animalEntity = (AnimalEntity)entity).isBaby())) {
                        ++this.ownMobCount;
                        this.recordOwnMob(now);
                        if (this.emptyChunkSigns.size() >= 6000) {
                            this.trimEmptyChunkSigns(now);
                        }
                        this.emptyChunkSigns.put(PackedChunkPos.pack(sighting.chunkX(), sighting.chunkZ()), now);
                        if (!this.activityAreas.isEmpty()) {
                            this.areasDirty = true;
                        }
                    } else if ((long)sighting.entityId() >= chunkLoadId) {
                        ++this.ownMobCount;
                        this.recordOwnMob(now);
                    }
                } else {
                    String computedShownAgeText;
                    if (this.oldMobClues.size() >= 600) {
                        this.oldMobClues.remove(0);
                    }
                    this.oldMobClues.add(new OldMobClue(sighting.entityId(), sighting.typeName(), sighting.posX(), sighting.posY(), sighting.posZ(), sighting.chunkX(), sighting.chunkZ(), idAge, ageSeconds, this.idRateMeasured, now));
                    this.areasDirty = true;
                    if (!this.judgingLanding && ++this.consecutiveOldMobs == 12) {
                        ActivityFinderModule.logDiagnostic("{} old mobs in a row and none of our own in between (not acted on)", this.consecutiveOldMobs);
                    }
                    String computedShownType = sighting.typeName();
                    int computedShownId = sighting.entityId();
                    int computedShownX = (int)Math.floor(sighting.posX());
                    int computedShownY = (int)Math.floor(sighting.posY());
                    int computedShownZ = (int)Math.floor(sighting.posZ());
                    if (this.idRateMeasured) {
                        String durationText = ActivityFinderModule.formatDuration(ageSeconds);
                        computedShownAgeText = " (about " + durationText + ")";
                    } else {
                        computedShownAgeText = "";
                    }
                    int shownDistance = sighting.chunkDistance();
                    String shownAgeText = computedShownAgeText;
                    long shownIdAge = idAge;
                    int shownZ = computedShownZ;
                    int shownY = computedShownY;
                    int shownX = computedShownX;
                    int shownId = computedShownId;
                    String shownType = computedShownType;
                    String message = "old " + shownType + " id " + shownId + " at " + shownX + ", " + shownY + ", " + shownZ + ": " + shownIdAge + " numbers" + shownAgeText + " before its chunk came near us; first seen " + shownDistance + " chunks away";
                    ActivityFinderModule.logDiagnostic("{}", message);
                    this.writeTrace(message);
                }
            }
        }
    }

    private void recordOwnMob(long now) {
        this.lastOwnMobAt = now;
        this.consecutiveOldMobs = 0;
    }

    private boolean expireOldClues(long now) {
        long memoryMs = (long)this.memoryMinutes.get().intValue() * 60000L;
        boolean changed = this.oldMobClues.removeIf(clue -> now - clue.seenAt() > memoryMs);
        if (this.tickCount % 20 == 0 && this.emptyChunkSigns.long2LongEntrySet().removeIf(signEntry -> now - signEntry.getLongValue() > memoryMs) && !this.activityAreas.isEmpty()) {
            changed = true;
        }
        return changed;
    }

    private void trimEmptyChunkSigns(long now) {
        long memoryMs = (long)this.memoryMinutes.get().intValue() * 60000L;
        this.emptyChunkSigns.long2LongEntrySet().removeIf(expiredSign -> now - expiredSign.getLongValue() > memoryMs);
        if (this.emptyChunkSigns.size() >= 4500) {
            long[] signTimes = this.emptyChunkSigns.values().toLongArray();
            Arrays.sort(signTimes);
            long medianTime = signTimes[signTimes.length / 2];
            this.emptyChunkSigns.long2LongEntrySet().removeIf(olderSign -> olderSign.getLongValue() < medianTime);
            if (!this.activityAreas.isEmpty()) {
                this.areasDirty = true;
            }
        }
    }

    private void rebuildAreas(long now) {
        this.activityAreas.clear();
        int maxSpanChunks = this.simulationChunks.get() * 2;
        for (OldMobClue clue : this.oldMobClues) {
            ActivityArea matchedArea = null;
            for (ActivityArea existingArea : this.activityAreas) {
                if (Math.max(existingArea.maxChunkX, clue.chunkX()) - Math.min(existingArea.minChunkX, clue.chunkX()) > maxSpanChunks || Math.max(existingArea.maxChunkZ, clue.chunkZ()) - Math.min(existingArea.minChunkZ, clue.chunkZ()) > maxSpanChunks) continue;
                matchedArea = existingArea;
                break;
            }
            if (matchedArea == null) {
                matchedArea = new ActivityArea();
                matchedArea.minChunkX = matchedArea.maxChunkX = clue.chunkX();
                matchedArea.minChunkZ = matchedArea.maxChunkZ = clue.chunkZ();
                this.activityAreas.add(matchedArea);
            }
            matchedArea.clues.add(clue);
            matchedArea.minChunkX = Math.min(matchedArea.minChunkX, clue.chunkX());
            matchedArea.maxChunkX = Math.max(matchedArea.maxChunkX, clue.chunkX());
            matchedArea.minChunkZ = Math.min(matchedArea.minChunkZ, clue.chunkZ());
            matchedArea.maxChunkZ = Math.max(matchedArea.maxChunkZ, clue.chunkZ());
            matchedArea.earliestClueAt = Math.min(matchedArea.earliestClueAt, clue.seenAt());
            matchedArea.latestClueAt = Math.max(matchedArea.latestClueAt, clue.seenAt());
            matchedArea.oldestAgeSeconds = Math.max(matchedArea.oldestAgeSeconds, clue.ageSeconds());
            matchedArea.hasMeasuredAge |= clue.ageMeasured();
            if (!clue.ageMeasured()) continue;
            matchedArea.earliestArrivalAt = matchedArea.earliestArrivalAt == Long.MIN_VALUE ? clue.seenAt() - Math.round(clue.ageSeconds() * 1000.0) : Math.min(matchedArea.earliestArrivalAt, clue.seenAt() - Math.round(clue.ageSeconds() * 1000.0));
        }
        for (ActivityArea area : this.activityAreas) {
            this.estimateAreaRegion(area, now);
        }
    }

    private void estimateAreaRegion(ActivityArea area, long now) {
        int candidateCount;
        int simulationDistance = this.simulationChunks.get();
        int signRadius = Math.max(1, simulationDistance - 2);
        int minX = area.maxChunkX - simulationDistance;
        int maxX = area.minChunkX + simulationDistance;
        int minZ = area.maxChunkZ - simulationDistance;
        int maxZ = area.minChunkZ + simulationDistance;
        int gridWidth = maxX - minX + 1;
        int gridDepth = maxZ - minZ + 1;
        if (gridWidth <= 0 || gridDepth <= 0) {
            area.candidateChunkRuns.clear();
            area.outlineEdges.clear();
            area.candidateChunkCount = 0;
            return;
        }
        int signCount = 0;
        int[] signChunkXs = new int[Math.max(1, this.emptyChunkSigns.size())];
        int[] signChunkZs = new int[signChunkXs.length];
        int[] signWeights = new int[signChunkXs.length];
        for (Long2LongMap.Entry emptySignEntry : this.emptyChunkSigns.long2LongEntrySet()) {
            int signChunkZ;
            int signChunkX;
            long signAt = emptySignEntry.getLongValue();
            if (signAt < area.earliestArrivalAt || !CoverageGrid.isSquareOverlappingArea(minX, minZ, gridWidth, gridDepth, signChunkX = PackedChunkPos.unpackX(emptySignEntry.getLongKey()), signChunkZ = PackedChunkPos.unpackZ(emptySignEntry.getLongKey()), signRadius)) continue;
            signChunkXs[signCount] = signChunkX;
            signChunkZs[signCount] = signChunkZ;
            signWeights[signCount] = now - signAt <= 300000L ? 2 : 1;
            ++signCount;
        }
        int[] scores = CoverageGrid.accumulateCoverage(minX, minZ, gridWidth, gridDepth, signChunkXs, signChunkZs, signWeights, signCount, signRadius);
        int lowestScore = Integer.MAX_VALUE;
        for (int score : scores) {
            lowestScore = Math.min(lowestScore, score);
        }
        area.emptySignCount = signCount;
        LongArrayList candidateChunks = new LongArrayList();
        area.candidateChunkRuns.clear();
        double sumX = 0.0;
        double sumZ = 0.0;
        for (int row = 0; row < gridDepth; ++row) {
            int runStart = -1;
            for (int column = 0; column <= gridWidth; ++column) {
                boolean isCandidate;
                isCandidate = column < gridWidth && scores[column + row * gridWidth] == lowestScore;
                if (isCandidate) {
                    candidateChunks.add(PackedChunkPos.pack(minX + column, minZ + row));
                    sumX += (double)(minX + column) + 0.5;
                    sumZ += (double)(minZ + row) + 0.5;
                    if (runStart >= 0) continue;
                    runStart = column;
                    continue;
                }
                if (runStart < 0) continue;
                area.candidateChunkRuns.addElements(area.candidateChunkRuns.size(), new int[]{minX + runStart, minZ + row, minX + column - 1, minZ + row});
                runStart = -1;
            }
        }
        area.candidateChunkCount = candidateCount = candidateChunks.size();
        double meanX = sumX / (double)candidateCount;
        double meanZ = sumZ / (double)candidateCount;
        int centreX = (int)Math.floor(meanX);
        int centreZ = (int)Math.floor(meanZ);
        if (centreX < minX || centreX > maxX || centreZ < minZ || centreZ > maxZ || scores[centreX - minX + (centreZ - minZ) * gridWidth] != lowestScore) {
            double bestDistanceSq = Double.MAX_VALUE;
            for (int index = 0; index < candidateCount; ++index) {
                double deltaZ;
                long chunkKey = candidateChunks.getLong(index);
                double deltaX = (double)PackedChunkPos.unpackX(chunkKey) + 0.5 - meanX;
                if (!(deltaX * deltaX + (deltaZ = (double)PackedChunkPos.unpackZ(chunkKey) + 0.5 - meanZ) * deltaZ < bestDistanceSq)) continue;
                bestDistanceSq = deltaX * deltaX + deltaZ * deltaZ;
                centreX = PackedChunkPos.unpackX(chunkKey);
                centreZ = PackedChunkPos.unpackZ(chunkKey);
            }
            meanX = (double)centreX + 0.5;
            meanZ = (double)centreZ + 0.5;
        }
        area.centreChunkX = centreX;
        area.centreChunkZ = centreZ;
        area.centreX = meanX * 16.0;
        area.centreZ = meanZ * 16.0;
        int farthest = 0;
        for (int chunkIndex = 0; chunkIndex < candidateCount; ++chunkIndex) {
            long boundKey = candidateChunks.getLong(chunkIndex);
            farthest = Math.max(farthest, (int)Math.ceil(Math.max(Math.abs((double)PackedChunkPos.unpackX(boundKey) + 0.5 - meanX), Math.abs((double)PackedChunkPos.unpackZ(boundKey) + 0.5 - meanZ))));
        }
        area.radiusChunks = Math.max(2, farthest);
        this.outlineBuilder.rebuildOutline(candidateChunks, area.outlineEdges);
    }

    private void announceAreas(long now) {
        for (ActivityArea area : this.activityAreas) {
            boolean rtpHandled;
            String arrivalText;
            String computedStayText;
            if (this.isReported(area)) {
                this.updateReportedFind(area, now);
                continue;
            }
            if (area.clues.size() < this.minSigns.get() && area.oldestAgeSeconds < 120.0 || now - area.earliestClueAt < 500L || area.earliestClueAt > this.lastOwnMobAt && now - area.earliestClueAt < 20000L) continue;
            this.reportedAreaKeys.add(area.anchorEntityId());
            int blockX = (int)Math.round(area.centreX);
            int blockZ = (int)Math.round(area.centreZ);
            if (this.findReportedNear(blockX, blockZ, now) != null) {
                this.updateReportedFind(area, now);
                continue;
            }
            area.findNumber = ++this.lastFindNumber;
            this.reportedFinds.add(new long[]{blockX, blockZ, now, area.candidateChunkCount, area.radiusChunks, now, area.findNumber});
            int computedShownNumber = area.findNumber;
            String computedRadiusText = ActivityFinderModule.formatChunkCount(area.radiusChunks);
            if (area.hasMeasuredAge) {
                String durationText = ActivityFinderModule.formatDuration(area.oldestAgeSeconds);
                computedStayText = " Here for at least " + durationText + ".";
            } else {
                computedStayText = "";
            }
            String stayText = computedStayText;
            String radiusText = computedRadiusText;
            int shownZ = blockZ;
            int shownX = blockX;
            int shownNumber = computedShownNumber;
            String message = "Find " + shownNumber + ": possible activity area, around " + shownX + ", " + shownZ + " (within " + radiusText + ")." + stayText + " This is an estimated search area, not a player position. Check the full area and mob attention clues.";
            ActivityLog.LOGGER.info("[Activity v4] {}", (Object)message);
            this.writeTrace(message);
            Object[] logArguments = new Object[4];
            logArguments[0] = area.findNumber;
            logArguments[1] = area.clues.size();
            logArguments[2] = area.emptySignCount;
            if (area.hasMeasuredAge) {
                String arrivalDuration = ActivityFinderModule.formatDuration(area.oldestAgeSeconds);
                arrivalText = "loaded about " + arrivalDuration + " before arrival";
            } else {
                arrivalText = "loaded before arrival (time unknown)";
            }
            logArguments[3] = arrivalText;
            ActivityFinderModule.logDiagnostic("find {} details: {} old mobs, {} empty-chunk signs, {}", logArguments);
            if (this.chatMessages.get().booleanValue()) {
                // The original builds a chat message here but never sends it.
            }
            if (!(rtpHandled = this.autoRtpController != null && this.autoRtpController.onActivityFound(blockX, blockZ, false)) && !this.popupEnabled.get().booleanValue()) continue;
        }
    }

    private void updateReportedFind(ActivityArea area, long now) {
        int blockZ;
        int blockX = (int)Math.round(area.centreX);
        long[] reported = this.findReportedNear(blockX, blockZ = (int)Math.round(area.centreZ), now);
        if (reported != null) {
            reported[2] = now;
            area.findNumber = (int)reported[6];
            long previousRadius = reported[4];
            boolean isNarrower = (long)area.candidateChunkCount * 2L <= reported[3] || (long)area.radiusChunks <= previousRadius - (long)(previousRadius <= 3L ? 1 : 2) ? true : (false);
            if (isNarrower && now - reported[5] >= 8000L) {
                reported[0] = blockX;
                reported[1] = blockZ;
                reported[3] = area.candidateChunkCount;
                reported[4] = area.radiusChunks;
                reported[5] = now;
                String radiusText = ActivityFinderModule.formatChunkCount(area.radiusChunks);
                int shownZ = blockZ;
                int shownX = blockX;
                int shownNumber = area.findNumber;
                String message = "Find " + shownNumber + " narrowed down: around " + shownX + ", " + shownZ + " (within " + radiusText + ").";
                ActivityLog.LOGGER.info("[Activity v4] {}", (Object)message);
                this.writeTrace(message);
                ActivityFinderModule.logDiagnostic("find {} narrowed from {} old mobs and {} empty-chunk signs", area.findNumber, area.clues.size(), area.emptySignCount);
                if (this.chatMessages.get().booleanValue()) {
                    // The original builds a chat message here but never sends it.
                }
            }
        }
    }

    private long[] findReportedNear(int blockX, int blockZ, long now) {
        long memoryMs = (long)this.memoryMinutes.get().intValue() * 60000L;
        this.reportedFinds.removeIf(staleFind -> now - staleFind[2] > memoryMs);
        for (long[] find : this.reportedFinds) {
            if (Math.abs(find[0] - (long)blockX) > 96L || Math.abs(find[1] - (long)blockZ) > 96L) continue;
            return find;
        }
        return null;
    }

    private static String formatChunkCount(int chunkCount) {
        String unit = chunkCount == 1 ? " chunk" : " chunks";
        int shownCount = chunkCount;
        return shownCount + unit;
    }

    private static String formatDuration(double seconds) {
        String formattedDuration;
        if (seconds < 90.0) {
            long wholeSeconds = Math.round(seconds);
            return wholeSeconds + " s";
        }
        if (seconds < 5400.0) {
            long wholeMinutes = Math.round(seconds / 60.0);
            formattedDuration = wholeMinutes + " min";
        } else {
            formattedDuration = String.format(Locale.ROOT, "%.1f h", seconds / 3600.0);
        }
        return formattedDuration;
    }

    private static ItemStack createPopupIcon() {
        ItemStack headStack = new ItemStack(Items.PLAYER_HEAD);
        headStack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return headStack;
    }

    boolean isReported(ActivityArea area) {
        return this.reportedAreaKeys.contains(area.anchorEntityId());
    }

    private void onWorldRender(RenderEvents.WorldRenderEvent renderEvent) {
        FlightCircleRenderer.render(this, renderEvent);
    }

    private void onHudRender(RenderEvents.HudRenderEvent hudEvent) {
    }

    public void activityv4SetPinpointPainter(BiConsumer<Object, EntityAgePinpointer.PinpointView> painter, IntSupplier colorSupplier) {
        this.pinpointPainter = painter;
        if (colorSupplier != null) {
            this.pinpointColorSupplier = colorSupplier;
        }
    }

    public EntityAgePinpointer.PinpointView activityv4PinpointView() {
        return this.pinpointEnabled.get() != false && ActivityFinderModule.CLIENT.world != null && this.activityv4PointWorld == ActivityFinderModule.CLIENT.world && this.evidenceNetworkHandler == CLIENT.getNetworkHandler() ? this.pinpointTracker.view() : null;
    }

    public boolean activityv4PinpointGuideEnabled() {
        return this.activityv4GuideEnabled.get();
    }

    public void activityv4NextPinpointArea() {
        this.pinpointTracker.nextArea();
    }

    private void updatePinpoint(long now) {
        boolean enabled = this.pinpointEnabled.get();
        if (!enabled) {
            if (this.pinpointWasEnabled) {
                this.pinpointTracker.clear();
            }
            this.pinpointWasEnabled = false;
            return;
        }
        this.pinpointWasEnabled = true;
        ClientPlayerEntity player = ActivityFinderModule.CLIENT.player;
        ArrayList<EntityAgePinpointer.PinpointCandidate> findInputs = new ArrayList<EntityAgePinpointer.PinpointCandidate>();
        for (ActivityArea area : this.activityAreas) {
            if (area.clues.isEmpty()) continue;
            ArrayList<EntityAgePinpointer.EntitySighting> observations = new ArrayList<EntityAgePinpointer.EntitySighting>();
            for (OldMobClue clue : area.clues) {
                if (clue.seenAt() < this.sessionResetAt) continue;
                observations.add(new EntityAgePinpointer.EntitySighting(clue.entityId(), clue.chunkX(), clue.chunkZ(), clue.seenAt()));
            }
            if (observations.isEmpty()) continue;
            double centreX = area.centreX;
            double centreZ = area.centreZ;
            if (!Double.isFinite(centreX) || !Double.isFinite(centreZ)) {
                centreX = observations.stream().mapToDouble(xObservation -> (double)xObservation.chunkX() * 16.0 + 8.0).average().orElse(0.0);
                centreZ = observations.stream().mapToDouble(zObservation -> (double)zObservation.chunkZ() * 16.0 + 8.0).average().orElse(0.0);
            }
            findInputs.add(new EntityAgePinpointer.PinpointCandidate(area.anchorEntityId(), area.findNumber, centreX, centreZ, Math.max(1, area.radiusChunks), area.latestClueAt, observations));
            if (findInputs.size() < 32) continue;
            break;
        }
        this.pinpointTracker.tick(now, player.getX(), player.getZ(), player.getYaw(), findInputs);
    }

    private void renderPinpointCircle(RenderEvents.WorldRenderEvent renderEvent) {
        circleDone: {
            int color;
            double drawY;
            ThroughWallRenderer renderer;
            EntityAgePinpointer.PinpointView view;
            drawGuide: {
                view = this.activityv4PinpointView();
                if (view == null || !this.activityv4FlightCircle.get().booleanValue() || renderEvent.shapeRenderer == null || ActivityFinderModule.CLIENT.player == null) {
                    return;
                }
                renderer = renderEvent.shapeRenderer;
                drawY = ActivityFinderModule.CLIENT.player.getY() - 2.0;
                double centreX = view.centreX();
                double centreZ = view.centreZ();
                color = 0xFF000000 | this.pinpointColorSupplier.getAsInt() & 0xFFFFFF;
                for (int segment = 0; segment < 96; ++segment) {
                    double startAngle = (double)segment * Math.PI / 48.0;
                    double endAngle = (double)(segment + 1) * Math.PI / 48.0;
                    SurveyEffectRenderer.orbit(renderer, centreX + Math.cos(startAngle) * view.ringRadius(), drawY, centreZ + Math.sin(startAngle) * view.ringRadius(), centreX + Math.cos(endAngle) * view.ringRadius(), drawY, centreZ + Math.sin(endAngle) * view.ringRadius(), color, segment, view);
                }
                if (!view.narrowed()) break drawGuide;
                SurveyEffectRenderer.lock(renderer, centreX - 24.0, centreZ - 24.0, centreX + 24.0, centreZ + 24.0, drawY, 0x22000000 | color & 0xFFFFFF);
                for (int gridLine = 0; gridLine <= 3; ++gridLine) {
                    SurveyEffectRenderer.finalGrid(renderer, centreX - 24.0 + (double)(gridLine * 16), drawY + 0.05, centreZ - 24.0, centreX - 24.0 + (double)(gridLine * 16), drawY + 0.05, centreZ + 24.0, color);
                    SurveyEffectRenderer.finalGrid(renderer, centreX - 24.0, drawY + 0.05, centreZ - 24.0 + (double)(gridLine * 16), centreX + 24.0, drawY + 0.05, centreZ - 24.0 + (double)(gridLine * 16), color);
                }
                break circleDone;
            }
            if (!view.hasGuide() || !this.activityv4GuideEnabled.get().booleanValue()) break circleDone;
            for (int guideSegment = 0; guideSegment < 32; ++guideSegment) {
                double guideStartAngle = (double)guideSegment * Math.PI / 16.0;
                double guideEndAngle = (double)(guideSegment + 1) * Math.PI / 16.0;
                SurveyEffectRenderer.flight(renderer, view.guideX() + Math.cos(guideStartAngle) * 10.0, drawY, view.guideZ() + Math.sin(guideStartAngle) * 10.0, view.guideX() + Math.cos(guideEndAngle) * 10.0, drawY, view.guideZ() + Math.sin(guideEndAngle) * 10.0, color, guideSegment, view);
            }
            double deltaX = view.guideX() - view.observerX();
            double deltaZ = view.guideZ() - view.observerZ();
            int dashCount = Math.min(32, Math.max(1, (int)(Math.hypot(deltaX, deltaZ) / 8.0)));
            for (int dash = 0; dash < dashCount; ++dash) {
                double startFraction = (double)dash / (double)dashCount;
                double endFraction = ((double)dash + 0.5) / (double)dashCount;
                SurveyEffectRenderer.arrow(renderer, view.observerX() + deltaX * startFraction, drawY, view.observerZ() + deltaZ * startFraction, view.observerX() + deltaX * endFraction, drawY, view.observerZ() + deltaZ * endFraction, color, dash);
            }
        }
    }

    private void resetSession() {
        this.sessionResetAt = System.currentTimeMillis();
        this.pinpointTracker.clear();
        ++this.sessionGeneration;
        this.pendingActivityTasks = new AtomicInteger();
        this.locationEvidence.clear();
        this.activityv4PointMarkers = List.of();
        this.activityv4PointWorld = ActivityFinderModule.CLIENT.world;
        this.evidenceNetworkHandler = CLIENT.getNetworkHandler();
        this.activityv4Survey.clear();
        this.nextSurveySampleAt = 0L;
        this.mobPacketQueue = new PacketQueue(new ConcurrentLinkedQueue<QueuedPacket>(), new AtomicInteger());
        this.mobAttentionAnalyzer.clear();
        this.droppedMobPackets.set(0);
        this.nextBearingEvaluationAt = 0L;
        this.hasLastPlayerPosition = false;
    }

    private void sampleLocationEvidence(long now) {
        if (this.activityv4PointWorld != ActivityFinderModule.CLIENT.world || this.evidenceNetworkHandler != CLIENT.getNetworkHandler()) {
            this.resetSession();
        }
        ArrayList<ActivityTracker.PlayerSnapshot> playerSamples = new ArrayList<ActivityTracker.PlayerSnapshot>();
        if (ActivityFinderModule.CLIENT.world != null && ActivityFinderModule.CLIENT.player != null) {
            for (AbstractClientPlayerEntity otherPlayer : ActivityFinderModule.CLIENT.world.getPlayers()) {
                if (otherPlayer == ActivityFinderModule.CLIENT.player || otherPlayer.getUuid().equals(ActivityFinderModule.CLIENT.player.getUuid()) || otherPlayer.isRemoved() || !otherPlayer.isAlive() || otherPlayer.isSpectator()) continue;
                playerSamples.add(new ActivityTracker.PlayerSnapshot(otherPlayer.getUuid(), otherPlayer.getName().getString(), otherPlayer.getX(), otherPlayer.getY(), otherPlayer.getZ()));
                if (playerSamples.size() < 128) continue;
                break;
            }
        }
        long memoryMs = (long)this.memoryMinutes.get().intValue() * 60000L;
        this.locationEvidence.sample(now, playerSamples, memoryMs);
        this.updateMobSurvey(now);
        this.processMobPackets(now);
        if (ActivityFinderModule.CLIENT.player == null) {
            this.activityv4PointMarkers = List.of();
            return;
        }
        this.activityv4PointMarkers = this.locationEvidence.markers(now, memoryMs, this.activityv4ReceivedPlayers.get(), this.interactionCluesEnabled.get(), this.repeatedLocationsEnabled.get(), this.minimumVisits.get(), this.pointLimit.get(), ActivityFinderModule.CLIENT.player.getX(), ActivityFinderModule.CLIENT.player.getY(), ActivityFinderModule.CLIENT.player.getZ(), this.enabledClueMethods());
        if (!playerSamples.isEmpty()) {
            this.stopForFind("a received player position is available");
        }
    }

    private void captureActivityClue(Packet<?> packet) {
        if (!this.isEnabled() || !this.interactionCluesEnabled.get().booleanValue()) {
            return;
        }
        ActivityTracker.ClueCategory clueMethod = PacketActivityDecoder.method(packet);
        if (clueMethod == null || !this.enabledClueMethods().contains((Object)clueMethod)) {
            return;
        }
        ClientWorld world = ActivityFinderModule.CLIENT.world;
        ClientPlayNetworkHandler networkHandler = CLIENT.getNetworkHandler();
        long generation = this.sessionGeneration;
        long receivedAt = System.currentTimeMillis();
        if (world == null || networkHandler == null) {
            return;
        }
        AtomicInteger pendingTasks = this.pendingActivityTasks;
        if (pendingTasks.incrementAndGet() > 128) {
            pendingTasks.decrementAndGet();
            return;
        }
        CLIENT.execute(() -> {
            try {
                if (!this.isEnabled() || generation != this.sessionGeneration || ActivityFinderModule.CLIENT.world != world || CLIENT.getNetworkHandler() != networkHandler || ActivityFinderModule.CLIENT.player == null || !this.interactionCluesEnabled.get().booleanValue()) {
                    return;
                }
                PacketActivityDecoder.PacketActivity clue = PacketActivityDecoder.decode(packet, world, ActivityFinderModule.CLIENT.player);
                if (clue != null && this.enabledClueMethods().contains((Object)clue.method())) {
                    this.locationEvidence.activity(receivedAt, clue.method(), clue.source(), clue.x(), clue.y(), clue.z(), clue.evidence());
                    String sourceName = clue.source();
                    this.stopForFind("received " + sourceName);
                }
            }
            finally {
                pendingTasks.decrementAndGet();
            }
        });
    }

    private Set<ActivityTracker.ClueCategory> enabledClueMethods() {
        EnumSet<ActivityTracker.ClueCategory> methods = EnumSet.of(ActivityTracker.ClueCategory.INTERACTION);
        if (this.toolCluesEnabled.get().booleanValue()) {
            methods.add(ActivityTracker.ClueCategory.WORKSTATION);
        }
        if (this.storageEventsEnabled.get().booleanValue()) {
            methods.add(ActivityTracker.ClueCategory.STORAGE);
        }
        if (this.projectileCluesEnabled.get().booleanValue()) {
            methods.add(ActivityTracker.ClueCategory.PROJECTILE);
        }
        if (this.playerEffectsEnabled.get().booleanValue()) {
            methods.add(ActivityTracker.ClueCategory.PLAYER_EFFECT);
        }
        if (this.movementCluesEnabled.get().booleanValue()) {
            methods.add(ActivityTracker.ClueCategory.MOVEMENT);
        }
        return methods;
    }

    public void activityv4ClearLocationEvidence() {
        this.resetSession();
        this.oldMobClues.clear();
        this.activityAreas.clear();
        this.reportedAreaKeys.clear();
        this.reportedFinds.clear();
        this.trackedPlayers.clear();
        this.pendingSightings.clear();
        this.areasDirty = false;
    }

    public String activityv4AutoRtpFindReason() {
        if (!this.mobAttentionAnalyzer.bearings().candidates().isEmpty() && this.activityv4MobBearings.get().booleanValue()) {
            return "sustained mob directions converge on a search area";
        }
        if (!this.oldMobClues.isEmpty()) {
            return "a potential entity-age find needs investigation";
        }
        if (!this.activityAreas.isEmpty()) {
            return "a potential activity area needs investigation";
        }
        if (!this.activityv4PointMarkers.isEmpty()) {
            return "location evidence needs investigation";
        }
        if (this.activityv4Survey.phase() != MobReturnSurvey.SurveyPhase.IDLE && this.activityv4Survey.phase() != MobReturnSurvey.SurveyPhase.COMPLETE) {
            return "a mob return survey is in progress";
        }
        return null;
    }

    private void stopForFind(String reason) {
        if (this.autoRtpEnabled.get().booleanValue()) {
            this.lastRtpStopReason = reason;
        }
        if (this.autoRtpController != null && this.autoRtpController.activityv4StopForPotentialFind(reason)) {
            return;
        }
        if (this.autoRtpEnabled.get().booleanValue()) {
            this.autoRtpEnabled.set(false);
            // The original builds a chat message here but never sends it.
        }
    }

    public String activityv4PointReport() {
        String simulationText = String.valueOf(this.simulationChunks.get());
        String lastStop = this.lastRtpStopReason;
        int droppedCount = this.droppedMobPackets.get();
        String mobReport = this.mobAttentionAnalyzer.report();
        String pinpointReport = this.pinpointTracker.report();
        String surveyReport = this.activityv4Survey.report();
        String cluesEnabledText = String.valueOf(this.interactionCluesEnabled.get());
        String methodsText = String.valueOf(this.enabledClueMethods());
        int markerCount = this.activityv4PointMarkers.size();
        int areaCount = this.activityAreas.size();
        String evidenceReport = this.locationEvidence.report(System.currentTimeMillis());
        return evidenceReport + "Inferred areas: " + areaCount + "\nRendered point clues: " + markerCount + "\nEnabled activity methods: " + methodsText + "\nActivity clues enabled: " + cluesEnabledText + "\n" + surveyReport + pinpointReport + mobReport + "Dropped mob packets: " + droppedCount + "\nLast RTP stop: " + lastStop + "\nArea radius assumption: " + simulationText + " chunks; area centres are not player coordinates.\n";
    }

    private void queueMobPacket(Packet<?> packet) {
        if (!this.isEnabled() || !this.activityv4MobBearings.get().booleanValue() && !this.recordMobObservations.get().booleanValue() || !MobObservationRecorder.candidate(packet)) {
            return;
        }
        ClientWorld world = ActivityFinderModule.CLIENT.world;
        ClientPlayNetworkHandler networkHandler = CLIENT.getNetworkHandler();
        if (world == null || networkHandler == null) {
            return;
        }
        PacketQueue queue = this.mobPacketQueue;
        if (queue.size.incrementAndGet() > 512) {
            queue.size.decrementAndGet();
            this.droppedMobPackets.incrementAndGet();
            return;
        }
        queue.packets.add(new QueuedPacket(packet, world, networkHandler, this.sessionGeneration, System.currentTimeMillis()));
    }

    private void processMobPackets(long now) {
        QueuedPacket queued;
        if (ActivityFinderModule.CLIENT.player != null) {
            ClientPlayerEntity player = ActivityFinderModule.CLIENT.player;
            if (this.hasLastPlayerPosition && Math.hypot(player.getX() - this.lastPlayerX, player.getZ() - this.lastPlayerZ) > 96.0) {
                this.mobAttentionAnalyzer.clear();
            }
            this.lastPlayerX = player.getX();
            this.lastPlayerZ = player.getZ();
            this.hasLastPlayerPosition = true;
        }
        MobHeadBearingTracker.MobBearingSettings bearingSettings = new MobHeadBearingTracker.MobBearingSettings(this.minimumBearingMobs.get(), this.bearingRange.get(), this.bearingHoldSeconds.get(), this.calmMobBearings.get());
        this.mobAttentionAnalyzer.settings(bearingSettings);
        PacketQueue queue = this.mobPacketQueue;
        for (int processed = 0; processed < 512 && (queued = queue.packets.poll()) != null; ++processed) {
            queue.size.decrementAndGet();
            if (queued.generation != this.sessionGeneration || queued.world != ActivityFinderModule.CLIENT.world || queued.connection != CLIENT.getNetworkHandler() || now - queued.at > 3000L || now < queued.at) continue;
            this.mobAttentionAnalyzer.accept(queued.packet, queued.world, ActivityFinderModule.CLIENT.player, queued.at, this.recordMobObservations.get());
        }
        if (ActivityFinderModule.CLIENT.player == null) {
            return;
        }
        if (!this.activityv4MobBearings.get().booleanValue()) {
            this.mobAttentionAnalyzer.bearings().clear();
            return;
        }
        if (now >= this.nextBearingEvaluationAt) {
            this.nextBearingEvaluationAt = now + 500L;
            ClientPlayerEntity observer = ActivityFinderModule.CLIENT.player;
            List<MobHeadBearingTracker.MobAttentionCandidate> regions = this.mobAttentionAnalyzer.bearings().evaluate(now, observer.getX(), observer.getEyeY(), observer.getZ(), observer.getId(), bearingSettings);
            if (!regions.isEmpty()) {
                this.stopForFind("sustained mob directions converge on a search area");
            }
        }
    }

    public String activityv4SaveMobRecording() {
        try {
            String savedPath = String.valueOf(this.mobAttentionAnalyzer.save(ExtensionStorage.resolveStorageFile("mob-observations")).toAbsolutePath());
            return "Saved " + savedPath;
        }
        catch (IOException | SecurityException saveError) {
            String errorMessage = saveError.getMessage();
            return "Could not save mob recording: " + errorMessage;
        }
    }

    public String activityv4FinderStatus() {
        String computedPinpointText;
        EntityAgePinpointer.PinpointView view = this.activityv4PinpointView();
        if (view == null) {
            computedPinpointText = "";
        } else {
            int progress = view.progress();
            String viewStatus = view.status();
            computedPinpointText = viewStatus + "; " + progress + "% heuristic progress. ";
        }
        String lastStop = this.lastRtpStopReason;
        int markerCount = this.activityv4PointMarkers.size();
        int regionCount = this.mobAttentionAnalyzer.bearings().candidates().size();
        int areaCount = this.activityAreas.size();
        String pinpointText = computedPinpointText;
        return pinpointText + "Search areas: " + areaCount + "; mob attention regions: " + regionCount + "; point clues: " + markerCount + ". Last RTP stop: " + lastStop + ".";
    }

    public String activityv4SearchCoordinates() {
        EntityAgePinpointer.PinpointView view = this.activityv4PinpointView();
        String estimateText = view == null ? "" : String.format(Locale.ROOT, "Entity-age estimate: X %.1f Z %.1f; %s; %d%% heuristic progress; evidence %d; player and base unconfirmed; Y unknown.\n", view.centreX(), view.centreZ(), view.status(), view.progress(), view.evidenceAt());
        List<MobHeadBearingTracker.MobAttentionCandidate> regions = this.activityv4MobCandidates();
        if (regions.isEmpty()) {
            String prefix = estimateText;
            return prefix + "No sustained mob convergence. Use the full estimated search area; its centre is not a digging target.";
        }
        StringBuilder report = new StringBuilder(estimateText).append("Experimental mob attention regions; player unconfirmed; Y unknown.\n");
        for (MobHeadBearingTracker.MobAttentionCandidate region : regions) {
            report.append(String.format(Locale.ROOT, "X %.1f Z %.1f; search radius ~%.0f blocks; %d mobs\n", region.x(), region.z(), region.radius(), region.mobs()));
        }
        return report.toString();
    }

    public List<MobHeadBearingTracker.MobAttentionCandidate> activityv4MobCandidates() {
        return this.activityv4PointWorld == ActivityFinderModule.CLIENT.world && this.evidenceNetworkHandler == CLIENT.getNetworkHandler() && ActivityFinderModule.CLIENT.world != null ? this.mobAttentionAnalyzer.bearings().candidates() : List.of();
    }

    private void renderMobBearings(RenderEvents.WorldRenderEvent renderEvent) {
        if (!this.activityv4MobBearings.get().booleanValue() || ActivityFinderModule.CLIENT.player == null || renderEvent.shapeRenderer == null) {
            return;
        }
        ThroughWallRenderer renderer = renderEvent.shapeRenderer;
        double drawY = ActivityFinderModule.CLIENT.player.getY() + 0.25;
        for (MobHeadBearingTracker.MobAttentionCandidate region : this.activityv4MobCandidates()) {
            for (int segment = 0; segment < 64; ++segment) {
                double startAngle = (double)segment * Math.PI / 32.0;
                double endAngle = (double)(segment + 1) * Math.PI / 32.0;
                renderer.addEdge(region.x() + Math.cos(startAngle) * region.radius(), drawY, region.z() + Math.sin(startAngle) * region.radius(), region.x() + Math.cos(endAngle) * region.radius(), drawY, region.z() + Math.sin(endAngle) * region.radius(), -2247589);
            }
            renderer.addFlatRect(region.x() - region.radius(), region.z() - region.radius(), region.x() + region.radius(), region.z() + region.radius(), drawY, 366851163);
            if (!this.bearingLinesEnabled.get().booleanValue()) continue;
            for (MobHeadBearingTracker.MobHeadSample supporter : this.mobAttentionAnalyzer.bearings().supporters(region)) {
                renderer.addEdge(supporter.x(), drawY, supporter.z(), region.x(), drawY, region.z(), -2132954021);
            }
        }
    }

    private void renderMobBearingLabels(RenderEvents.HudRenderEvent hudEvent) {
        if (!this.activityv4MobBearings.get().booleanValue() || !this.labelsEnabled.get().booleanValue() || ActivityFinderModule.CLIENT.player == null) {
            return;
        }
        for (MobHeadBearingTracker.MobAttentionCandidate region : this.activityv4MobCandidates()) {
            if (!WorldToScreenProjector.projectToScreen(region.x(), ActivityFinderModule.CLIENT.player.getY() + 5.0, region.z(), this.screenPosition)) continue;
            String[] mobRegionLines = new String[2];
            mobRegionLines[0] = String.format(Locale.ROOT, "%d mobs \u00b7 X %.0f Z %.0f \u00b7 search radius ~%.0f blocks", region.mobs(), region.x(), region.z(), region.radius());
            String overlapText = this.describeOverlaps(region);
            mobRegionLines[1] = overlapText + "Player unconfirmed \u00b7 Y unknown";
            this.drawLabel(hudEvent.drawContext, this.screenPosition[0], this.screenPosition[1], "Mob attention \u00b7 experimental", -2247589, -1315861, mobRegionLines);
        }
    }

    private String describeOverlaps(MobHeadBearingTracker.MobAttentionCandidate region) {
        int chunkX = (int)Math.floor(region.x() / 16.0);
        int chunkZ = (int)Math.floor(region.z() / 16.0);
        boolean overlapsAgeArea = false;
        boolean overlapsSurvey = false;
        for (ActivityArea area : this.activityAreas) {
            int offset = 0;
            while (offset + 3 < area.candidateChunkRuns.size()) {
                if (chunkX >= area.candidateChunkRuns.getInt(offset) && chunkX <= area.candidateChunkRuns.getInt(offset + 2) && chunkZ == area.candidateChunkRuns.getInt(offset + 1)) {
                    overlapsAgeArea = true;
                }
                offset += 4;
            }
        }
        for (MobReturnSurvey.ChunkSupport rankedCell : this.activityv4Survey.ranking()) {
            if (rankedCell.supportingChecks() <= 0 || rankedCell.cell().x() != chunkX || rankedCell.cell().z() != chunkZ) continue;
            overlapsSurvey = true;
        }
        String surveyText = overlapsSurvey ? "Return-survey overlap \u00b7 " : "";
        String ageText = overlapsAgeArea ? "Age-area overlap \u00b7 " : "";
        return ageText + surveyText;
    }

    public String activityv4StartMobSurvey() {
        if (!this.isEnabled() || ActivityFinderModule.CLIENT.world == null || ActivityFinderModule.CLIENT.player == null) {
            return "Enable Activity V4 in a world before starting a survey.";
        }
        ClientPlayerEntity player = ActivityFinderModule.CLIENT.player;
        ActivityArea nearestArea = null;
        double nearestDistance = Double.MAX_VALUE;
        for (ActivityArea area : this.activityAreas) {
            double distance = Math.hypot(area.centreX - player.getX(), area.centreZ - player.getZ());
            if (!this.isReported(area) || !(distance < nearestDistance)) continue;
            nearestArea = area;
            nearestDistance = distance;
        }
        double centreX = nearestArea == null ? player.getX() : nearestArea.centreX;
        double centreZ = nearestArea == null ? player.getZ() : nearestArea.centreZ;
        ArrayList<MobReturnSurvey.CandidateChunk> cells = new ArrayList<MobReturnSurvey.CandidateChunk>();
        if (nearestArea != null) {
            int offset = 0;
            while (offset + 3 < nearestArea.candidateChunkRuns.size()) {
                int startX = nearestArea.candidateChunkRuns.getInt(offset);
                int rowZ = nearestArea.candidateChunkRuns.getInt(offset + 1);
                int endX = nearestArea.candidateChunkRuns.getInt(offset + 2);
                for (int cellX = startX; cellX <= endX && cells.size() < 1024; ++cellX) {
                    cells.add(new MobReturnSurvey.CandidateChunk(cellX, rowZ));
                }
                offset += 4;
            }
        }
        this.stopForFind("a mob return survey is starting");
        this.activityv4Survey.start(System.currentTimeMillis(), centreX, centreZ, cells, new MobReturnSurvey.SurveySettings(this.simulationChunks.get(), this.surveyRadius.get(), (long)this.awaySeconds.get().intValue() * 1000L, this.movementThreshold.get().intValue()));
        this.nextSurveySampleAt = 0L;
        String surveyStatus = this.activityv4Survey.status();
        return "Mob survey started. " + surveyStatus;
    }

    public void activityv4StopMobSurvey() {
        this.activityv4Survey.clear();
    }

    private void updateMobSurvey(long now) {
        if (!this.activityv4Survey.visible() || this.activityv4Survey.phase() == MobReturnSurvey.SurveyPhase.COMPLETE || ActivityFinderModule.CLIENT.player == null || ActivityFinderModule.CLIENT.world == null || now < this.nextSurveySampleAt) {
            return;
        }
        this.nextSurveySampleAt = now + 500L;
        ArrayList<MobReturnSurvey.MobSample> mobSamples = new ArrayList<MobReturnSurvey.MobSample>();
        for (Entity entity : ActivityFinderModule.CLIENT.world.getEntities()) {
            TameableEntity tameable;
            if (!(entity instanceof MobEntity) || entity.isRemoved() || !entity.isAlive() || entity instanceof TameableEntity && (tameable = (TameableEntity)entity).isTamed() || Math.hypot(entity.getX() - this.activityv4Survey.centerX(), entity.getZ() - this.activityv4Survey.centerZ()) > 256.0) continue;
            mobSamples.add(new MobReturnSurvey.MobSample(entity.getUuid(), entity.getX(), entity.getY(), entity.getZ()));
            if (mobSamples.size() < 256) continue;
            break;
        }
        mobSamples.sort(Comparator.comparingDouble(mobSample -> Math.hypot(mobSample.x() - this.activityv4Survey.centerX(), mobSample.z() - this.activityv4Survey.centerZ())));
        this.activityv4Survey.tick(now, ActivityFinderModule.CLIENT.player.getX(), ActivityFinderModule.CLIENT.player.getZ(), mobSamples);
    }

    private void renderSurveyGuide(RenderEvents.WorldRenderEvent renderEvent) {
        if (!this.activityv4Survey.visible() || ActivityFinderModule.CLIENT.player == null || ActivityFinderModule.CLIENT.world == null || renderEvent.shapeRenderer == null) {
            return;
        }
        ThroughWallRenderer renderer = renderEvent.shapeRenderer;
        double centreX = this.activityv4Survey.centerX();
        double centreZ = this.activityv4Survey.centerZ();
        double radius = this.activityv4Survey.departureRadius();
        double drawY = ActivityFinderModule.CLIENT.player.getY() + 0.15;
        int outlineColor = -2247589;
        for (int segment = 0; segment < 64; ++segment) {
            double startAngle = (double)segment * Math.PI / 32.0;
            double endAngle = (double)(segment + 1) * Math.PI / 32.0;
            renderer.addEdge(centreX + Math.cos(startAngle) * radius, drawY, centreZ + Math.sin(startAngle) * radius, centreX + Math.cos(endAngle) * radius, drawY, centreZ + Math.sin(endAngle) * radius, outlineColor);
        }
        double directionAngle = (double)this.activityv4Survey.suggestedDirection() * Math.PI / 2.0;
        renderer.addEdge(centreX, drawY, centreZ, centreX + Math.cos(directionAngle) * (radius + 16.0), drawY, centreZ + Math.sin(directionAngle) * (radius + 16.0), outlineColor);
        List<MobReturnSurvey.ChunkSupport> ranking = this.activityv4Survey.ranking();
        int topSupport = ranking.isEmpty() ? 0 : ranking.getFirst().supportingChecks();
        for (MobReturnSurvey.ChunkSupport rankedCell : ranking) {
            if (rankedCell.supportingChecks() <= 0) continue;
            int fillColor = rankedCell.supportingChecks() == topSupport ? 1161027003 : 624143035;
            renderer.addFlatRect((double)rankedCell.cell().x() * 16.0, (double)rankedCell.cell().z() * 16.0, (double)(rankedCell.cell().x() + 1) * 16.0, (double)(rankedCell.cell().z() + 1) * 16.0, drawY + 0.05, fillColor);
        }
        for (MobReturnSurvey.MobSample movedMob : this.activityv4Survey.movedSamples()) {
            renderer.addBox(movedMob.x() - 0.4, movedMob.y(), movedMob.z() - 0.4, movedMob.x() + 0.4, movedMob.y() + 1.2, movedMob.z() + 0.4, 819835995, outlineColor);
        }
    }

    private void renderSurveyLabel(RenderEvents.HudRenderEvent hudEvent) {
        if (!this.activityv4Survey.visible() || !this.labelsEnabled.get().booleanValue() || ActivityFinderModule.CLIENT.player == null) {
            return;
        }
        if (!WorldToScreenProjector.projectToScreen(this.activityv4Survey.centerX(), ActivityFinderModule.CLIENT.player.getY() + 4.0, this.activityv4Survey.centerZ(), this.screenPosition)) {
            return;
        }
        String directions = (new String[]{"east", "south", "west", "north"})[this.activityv4Survey.suggestedDirection()];
        String phaseName = this.activityv4Survey.phase().name().toLowerCase(Locale.ROOT);
        String[] surveyLines = new String[3];
        surveyLines[0] = this.activityv4Survey.status();
        surveyLines[1] = this.activityv4Survey.summary();
        String nextDirection = directions;
        long departureBlocks = Math.round(this.activityv4Survey.departureRadius());
        surveyLines[2] = "Assumed departure " + departureBlocks + " blocks \u00b7 next " + nextDirection + " \u00b7 base Y unknown";
        this.drawLabel(hudEvent.drawContext, this.screenPosition[0], this.screenPosition[1], "Mob return survey \u00b7 " + phaseName, -2247589, -1315861, surveyLines);
    }

    private void renderPointMarkers(RenderEvents.WorldRenderEvent renderEvent) {
        if (ActivityFinderModule.CLIENT.world == null || ActivityFinderModule.CLIENT.player == null || this.activityv4PointWorld != ActivityFinderModule.CLIENT.world) {
            return;
        }
        ThroughWallRenderer renderer = renderEvent.shapeRenderer;
        if (renderer == null) {
            return;
        }
        int areaColor = this.areaColor.argb();
        int opaqueColor = areaColor | 0xFF000000;
        for (ActivityTracker.ActivityMarker marker : this.activityv4PointMarkers) {
            if (marker.kind() == ActivityTracker.MarkerKind.ACTIVITY) continue;
            double halfWidth = marker.kind() == ActivityTracker.MarkerKind.PLAYER ? 0.3 : 0.5;
            double boxHeight = marker.kind() == ActivityTracker.MarkerKind.PLAYER ? 1.8 : 1.0;
            int lineColor = marker.loaded() ? opaqueColor : opaqueColor & 0xFFFFFF | 0xB0000000;
            renderer.addBox(marker.x() - halfWidth, marker.y(), marker.z() - halfWidth, marker.x() + halfWidth, marker.y() + boxHeight, marker.z() + halfWidth, areaColor, lineColor);
            if (!this.beamEnabled.get().booleanValue()) continue;
            renderer.addEdge(marker.x(), marker.y() + boxHeight, marker.z(), marker.x(), marker.y() + boxHeight + 8.0, marker.z(), lineColor);
        }
    }

    private void renderPointLabels(RenderEvents.HudRenderEvent hudEvent) {
        if (!this.labelsEnabled.get().booleanValue() || ActivityFinderModule.CLIENT.player == null || this.activityv4PointWorld != ActivityFinderModule.CLIENT.world) {
            return;
        }
        int titleColor = this.areaColor.argb() | 0xFF000000;
        for (ActivityTracker.ActivityMarker marker : this.activityv4PointMarkers) {
            String computedDetailText;
            String labelTitle;
            double labelHeight;
            if (marker.kind() == ActivityTracker.MarkerKind.ACTIVITY) continue;
            labelHeight = marker.kind() == ActivityTracker.MarkerKind.PLAYER ? 2.2 : 1.4;
            if (!WorldToScreenProjector.projectToScreen(marker.x(), marker.y() + labelHeight, marker.z(), this.screenPosition)) continue;
            if (marker.kind() == ActivityTracker.MarkerKind.PLAYER) {
                String seenSuffix = marker.loaded() ? " \u00b7 received" : " \u00b7 last seen";
                String playerName = marker.name();
                labelTitle = playerName + seenSuffix;
            } else if (marker.kind() == ActivityTracker.MarkerKind.RETURN_POINT) {
                String pointName = marker.name();
                labelTitle = pointName + " \u00b7 return point";
            } else {
                labelTitle = marker.name();
            }
            if (marker.kind() == ActivityTracker.MarkerKind.PLAYER) {
                computedDetailText = marker.loaded() ? "Received player position" : ActivityTracker.age(System.currentTimeMillis(), marker.at());
            } else if (marker.kind() == ActivityTracker.MarkerKind.RETURN_POINT) {
                int visits = marker.visits();
                computedDetailText = visits + " visits \u00b7 home unconfirmed";
            } else {
                String ageText = ActivityTracker.age(System.currentTimeMillis(), marker.at());
                String evidenceText = marker.evidence();
                computedDetailText = evidenceText + " \u00b7 " + ageText;
            }
            String detailText = computedDetailText;
            this.drawLabel(hudEvent.drawContext, this.screenPosition[0], this.screenPosition[1], labelTitle, titleColor, -1315861, ActivityTracker.coordinates(marker), detailText);
        }
    }

    private void drawLabel(DrawContext context, float screenX, float screenY, String title, int titleColor, int detailColor, String ... detailLines) {
        TextRenderer textRenderer = ActivityFinderModule.CLIENT.textRenderer;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(screenX, screenY);
        context.getMatrices().scale(1.25f, 1.25f);
        int lineHeight = 10;
        int topY = -(1 + detailLines.length) * lineHeight;
        context.drawTextWithShadow(textRenderer, title, -textRenderer.getWidth(title) / 2, topY, titleColor);
        for (int lineIndex = 0; lineIndex < detailLines.length; ++lineIndex) {
            context.drawTextWithShadow(textRenderer, detailLines[lineIndex], -textRenderer.getWidth(detailLines[lineIndex]) / 2, topY + (lineIndex + 1) * lineHeight, detailColor);
        }
        context.getMatrices().popMatrix();
    }

    @Override
    public boolean bypassRtpActive() {
        return this.autoRtpEnabled.get();
    }

    private record PacketQueue(ConcurrentLinkedQueue<QueuedPacket> packets, AtomicInteger size) {
    }

    private record MobSighting(Entity entity, World world, int entityId, String typeName, double posX, double posY, double posZ, int chunkX, int chunkZ, int chunkDistance, long seenAt, boolean hostile, boolean animal) {
    }

    static final class TrackedPlayer {
        final int entityId;
        final String playerName;
        Entity entity;
        double lastX;
        double lastY;
        double lastZ;
        long firstSeenAt;
        long lastSeenAt;
        boolean outOfView;
        boolean reportedInArea;

        TrackedPlayer(int entityId, String playerName) {
            this.entityId = entityId;
            this.playerName = playerName;
        }
    }

    static final class ActivityArea {
        final List<OldMobClue> clues = new ArrayList<OldMobClue>();
        int minChunkX;
        int maxChunkX;
        int minChunkZ;
        int maxChunkZ;
        long earliestClueAt = Long.MAX_VALUE;
        long latestClueAt;
        double oldestAgeSeconds;
        boolean hasMeasuredAge;
        final IntArrayList candidateChunkRuns = new IntArrayList();
        final IntArrayList outlineEdges = new IntArrayList();
        int candidateChunkCount;
        double centreX;
        double centreZ;
        int centreChunkX;
        int centreChunkZ;
        int radiusChunks;
        int emptySignCount;
        long earliestArrivalAt = Long.MIN_VALUE;
        int findNumber;

        private ActivityArea() {
        }

        int anchorEntityId() {
            return this.clues.get(0).entityId();
        }
    }

    private record OldMobClue(int entityId, String typeName, double posX, double posY, double posZ, int chunkX, int chunkZ, long idGap, double ageSeconds, boolean ageMeasured, long seenAt) {
    }

    private record QueuedPacket(Packet<?> packet, World world, Object connection, long generation, long at) {
    }
}
