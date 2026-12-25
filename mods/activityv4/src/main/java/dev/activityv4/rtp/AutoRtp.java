package dev.activityv4.rtp;

import com.mojang.authlib.GameProfile;
import dev.activityv4.ui.notification.FindAlertToast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ChatCommandSignedC2SPacket;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

public final class AutoRtp {
    private static final double TELEPORT_DISTANCE_SQUARED = 256.0;
    private static final long SERVER_REPLY_WINDOW_MS = 5000L;
    private static final long COMMAND_ERROR_WINDOW_MS = 2500L;
    private static final long MENU_PAUSE_MS = 1000L;
    private static final long DEATH_RESUME_DELAY_MS = 3000L;
    private static final long NO_WORLD_TIMEOUT_MS = 30000L;
    private static final long MENU_CLICK_DELAY_MS = 300L;
    private static final long MENU_ITEM_WAIT_MS = 2500L;
    private static final long MENU_EXPECT_WINDOW_MS = 4000L;
    private static final int MAX_MENU_CLICKS = 3;
    private static final int MAX_LISTED_MENU_ITEMS = 10;
    private static final long LONG_COOLDOWN_MS = 60000L;
    private static final long STATUS_REFRESH_MS = 2000L;
    private static final long NEVER = Long.MIN_VALUE;
    private final AutoRtpHost host;
    private final AutoRtpSchedule cycle = new AutoRtpSchedule();
    private ClientConnection sessionConnection;
    private ClientWorld lastWorld;
    private Vec3d teleportOrigin;
    private boolean wasDead;
    private long noWorldSince;
    private boolean lastAttemptTeleported;
    private long commandSentAt = Long.MIN_VALUE;
    private boolean sendingOwnCommand;
    private volatile long lastManualInteractionAt = Long.MIN_VALUE;
    private int rtpMenuSyncId = -1;
    private int ignoredMenuSyncId = -1;
    private long menuOpenedAt;
    private boolean menuItemClicked;
    private int menuClickCount;
    private long lastMenuClickAt;
    private long announcedCooldownUntil;
    private String lastStatusText = "";
    private long lastStatusSentAt;
    private long investigationPendingSince = Long.MIN_VALUE;
    private boolean rtpRequestSent;
    private volatile long sessionGeneration;

    public AutoRtp(AutoRtpHost host) {
        this.host = host;
    }

    public boolean isRunning() {
        return this.cycle.isRunning();
    }

    public void start() {
        if (!this.cycle.isRunning()) {
            String findReason = this.host.activityv4PotentialFindReason();
            if (findReason != null) {
                this.host.disableSetting();
                String offReason = findReason;
                this.host.notifyInfo("Auto RTP stays off: " + offReason + ". Clear or investigate the evidence before restarting.");
                return;
            }
            MinecraftClient client = MinecraftClient.getInstance();
            ClientPlayerEntity player = client.player;
            ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
            if (player != null && client.world != null && networkHandler != null && networkHandler.getConnection().isOpen()) {
                long cooldownLeft;
                long now = System.currentTimeMillis();
                AutoRtpSchedule.AutoRtpTimings settings = this.buildCycleSettings();
                ++this.sessionGeneration;
                this.cycle.start(now, settings);
                this.sessionConnection = networkHandler.getConnection();
                this.lastWorld = client.world;
                this.teleportOrigin = AutoRtp.positionOf(player);
                this.wasDead = player.isDead();
                this.noWorldSince = 0L;
                this.lastAttemptTeleported = false;
                this.rtpRequestSent = false;
                this.investigationPendingSince = Long.MIN_VALUE;
                this.announcedCooldownUntil = 0L;
                this.lastStatusText = "";
                this.resetMenuState();
                String minIntervalText = AutoRtp.formatDuration(settings.intervalMillis());
                String scanTimeText = AutoRtp.formatDuration(settings.scanMillis());
                String command = this.getRtpCommand();
                StringBuilder startMessage = new StringBuilder("Auto RTP started: /" + command + ", " + scanTimeText + " scan per spot, at least " + minIntervalText + " between RTPs");
                if (settings.teleportLimit() > 0) {
                    startMessage.append(", max ").append(settings.teleportLimit());
                }
                if ((cooldownLeft = this.cycle.serverCooldownRemaining(now)) > 0L) {
                    this.announcedCooldownUntil = now + cooldownLeft;
                    startMessage.append(", server cooldown ").append(AutoRtp.formatDuration(cooldownLeft)).append(" left");
                    if (cooldownLeft >= 60000L) {
                        startMessage.append(" (turn Activity V4 off and on to clear it)");
                    }
                }
                this.host.notifyInfo(startMessage.append('.').toString());
            } else {
                this.host.notifyWarning("Join a server first, Auto RTP is off.");
                this.host.disableSetting();
            }
        }
    }

    public void stopByUser() {
        if (this.cycle.isRunning()) {
            String countSuffix = AutoRtp.rtpCountSuffix(this.cycle.completedTeleportCount());
            int teleportCount = this.cycle.completedTeleportCount();
            this.shutDown("Auto RTP stopped after " + teleportCount + countSuffix + ".");
        }
    }

    public void clearServerCooldown() {
        this.cycle.clearServerCooldown();
    }

    private void shutDown(String stopMessage) {
        boolean wasRunning = this.cycle.isRunning();
        ++this.sessionGeneration;
        this.cycle.stop();
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null && player.networkHandler != null && player.networkHandler.getConnection() != null && player.networkHandler.getConnection().isOpen()) {
            this.closeRtpMenu(player);
        }
        this.resetMenuState();
        this.sessionConnection = null;
        this.lastWorld = null;
        this.teleportOrigin = null;
        this.investigationPendingSince = Long.MIN_VALUE;
        this.rtpRequestSent = false;
        this.host.disableSetting();
        if (wasRunning && stopMessage != null) {
            this.host.notifyInfo(stopMessage);
        }
    }

    private void stopWithRestartHint(String reason) {
        String reasonText = reason;
        this.shutDown(reasonText + " Turn auto-rtp off and on to start again.");
    }

    public boolean onActivityFound(int activityX, int activityZ, boolean skipPendingWarning) {
        if (this.cycle.isRunning()) {
            this.stopForDiscovery("Player Activity", activityX, activityZ, skipPendingWarning);
            return true;
        }
        return false;
    }

    public void onChunkData() {
        if (this.cycle.isRunning()) {
            this.cycle.onChunkReceived(System.currentTimeMillis());
        }
    }

    private void stopForDiscovery(String findLabel, int findX, int findZ, boolean suppressPendingWarning) {
        String toastDetail;
        String computedLocationText;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        boolean teleporting = this.cycle.currentPhase() == AutoRtpSchedule.AutoRtpPhase.TELEPORTING;
        boolean movedAway = player != null && this.teleportOrigin != null && (client.world != this.lastWorld || AutoRtp.positionOf(player).squaredDistanceTo(this.teleportOrigin) > 256.0);
        boolean teleportStillPending = this.rtpRequestSent && this.cycle.isAwaitingTeleport() && player != null && !movedAway;
        int teleportCount = this.cycle.completedTeleportCount() + (teleporting && movedAway ? 1 : 0);
        boolean showCoordinates = this.host.isShowCoordinates();
        if (showCoordinates) {
            int shownZ = findZ;
            int shownX = findX;
            computedLocationText = " at " + shownX + ", " + shownZ;
        } else {
            computedLocationText = "";
        }
        String pluralSuffix = AutoRtp.rtpCountSuffix(teleportCount);
        int totalTeleports = teleportCount;
        String locationText = computedLocationText;
        String foundLabel = findLabel;
        this.stopWithRestartHint(foundLabel + " found" + locationText + " after " + totalTeleports + pluralSuffix + ". Auto RTP stopped.");
        if (teleportStillPending && !suppressPendingWarning) {
            String command = this.getRtpCommand();
            this.host.notifyWarning("Your /" + command + " is still pending: move a little to cancel it (most servers cancel a teleport when you move), or the server may still teleport you away.");
        }
        ItemStack itemStack = new ItemStack(Items.PLAYER_HEAD);
        String titleLabel = findLabel;
        String toastTitle = titleLabel + " Found - Auto RTP";
        if (showCoordinates) {
            int toastZ = findZ;
            int toastX = findX;
            toastDetail = "at " + toastX + ", " + toastZ;
        } else {
            String toastSuffix = AutoRtp.rtpCountSuffix(teleportCount);
            int toastTeleports = teleportCount;
            toastDetail = "after " + toastTeleports + toastSuffix;
        }
        FindAlertToast.show(itemStack, toastTitle, Text.literal(toastDetail), this.host.isSoundEnabled());
        if (this.host.isSoundEnabled()) {
            client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.0f));
        }
    }

    public void onClientTick() {
        if (this.cycle.isRunning()) {
            if (this.stopIfPotentialFind()) {
                return;
            }
            long monotonicNow = System.nanoTime() / 1000000L;
            if (this.host.activityv4InvestigationPending()) {
                if (this.investigationPendingSince == Long.MIN_VALUE) {
                    this.investigationPendingSince = monotonicNow;
                }
                if (monotonicNow - this.investigationPendingSince < 1500L) {
                    return;
                }
            } else {
                this.investigationPendingSince = Long.MIN_VALUE;
            }
            MinecraftClient client = MinecraftClient.getInstance();
            ClientPlayerEntity player = client.player;
            ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
            long now = System.currentTimeMillis();
            if (this.sessionConnection != null && this.sessionConnection.isOpen() && (networkHandler == null || networkHandler.getConnection() == this.sessionConnection)) {
                if (player != null && client.world != null && networkHandler != null && client.interactionManager != null) {
                    this.noWorldSince = 0L;
                    AutoRtpSchedule.AutoRtpTimings settings = this.buildCycleSettings();
                    if (player.isDead()) {
                        if (!this.wasDead) {
                            this.wasDead = true;
                            this.cycle.abortAttempt(now, settings);
                            this.resetMenuState();
                        }
                        this.cycle.holdOffUntil(now + 3000L);
                        String statusPrefix = this.formatStatusPrefix(settings);
                        this.showActionBar(now, statusPrefix + " - paused, you died", now - this.lastStatusSentAt >= 2000L);
                    } else {
                        boolean worldChanged;
                        if (this.wasDead) {
                            this.wasDead = false;
                            this.lastWorld = client.world;
                            this.teleportOrigin = AutoRtp.positionOf(player);
                            this.cycle.holdOffUntil(now + 3000L);
                        }
                        worldChanged = client.world != this.lastWorld;
                        if (worldChanged) {
                            this.lastWorld = client.world;
                        }
                        if (worldChanged || this.teleportOrigin != null && AutoRtp.positionOf(player).squaredDistanceTo(this.teleportOrigin) > 256.0) {
                            switch (this.cycle.currentPhase()) {
                                case TELEPORTING: {
                                    this.handleTeleported(player, now, settings);
                                    break;
                                }
                                case SCANNING: {
                                    this.teleportOrigin = AutoRtp.positionOf(player);
                                    this.cycle.extendScan(now, settings);
                                    break;
                                }
                                default: {
                                    if (this.cycle.acceptLateTeleport(now, settings)) {
                                        this.teleportOrigin = AutoRtp.positionOf(player);
                                        this.closeRtpMenu(player);
                                        this.resetMenuState();
                                        break;
                                    }
                                    if (!worldChanged) break;
                                    this.stopWithRestartHint("World changed, Auto RTP stopped.");
                                    return;
                                }
                            }
                        }
                        if (!this.handleRtpMenu(client, player, now, settings)) {
                            String pauseReason;
                            pauseReason = client.currentScreen != null && !this.isRtpMenuShowing(client, player) ? "a menu is open" : null;
                            if (pauseReason != null) {
                                this.cycle.holdOffUntil(now + 1000L);
                            }
                            switch (this.cycle.advance(now, settings)) {
                                case SEND: {
                                    this.sendRtpCommand(player, networkHandler, now);
                                    break;
                                }
                                case TIMED_OUT: {
                                    this.lastAttemptTeleported = false;
                                    this.closeRtpMenu(player);
                                    break;
                                }
                                case SCAN_CLEAR: {
                                    this.lastAttemptTeleported = true;
                                    break;
                                }
                                case LIMIT: {
                                    int maxTeleports = settings.teleportLimit();
                                    this.stopWithRestartHint("Max RTPs reached (" + maxTeleports + "), no base found. Auto RTP stopped.");
                                    return;
                                }
                                case GAVE_UP: {
                                    this.closeRtpMenu(player);
                                    this.stopWithRestartHint("No teleport after 5 tries, check rtp-command and menu-item. Auto RTP stopped.");
                                    return;
                                }
                            }
                            this.updateStatusMessage(now, pauseReason, settings);
                        }
                    }
                } else {
                    if (this.noWorldSince == 0L) {
                        this.noWorldSince = now;
                    }
                    if (now - this.noWorldSince > 30000L) {
                        this.stopWithRestartHint("No world for 30s, Auto RTP stopped.");
                    }
                }
            } else {
                this.stopWithRestartHint("Disconnected, Auto RTP stopped.");
            }
        }
    }

    private void sendRtpCommand(ClientPlayerEntity player, ClientPlayNetworkHandler networkHandler, long now) {
        if (this.stopIfPotentialFind()) {
            return;
        }
        this.teleportOrigin = AutoRtp.positionOf(player);
        this.resetMenuState();
        this.commandSentAt = now;
        this.sendingOwnCommand = true;
        try {
            networkHandler.sendChatCommand(this.getRtpCommand());
            this.rtpRequestSent = true;
        }
        finally {
            this.sendingOwnCommand = false;
        }
    }

    private void handleTeleported(ClientPlayerEntity player, long now, AutoRtpSchedule.AutoRtpTimings settings) {
        this.rtpRequestSent = false;
        this.teleportOrigin = AutoRtp.positionOf(player);
        this.closeRtpMenu(player);
        this.resetMenuState();
        this.cycle.onTeleportArrived(now, settings);
    }

    public void onPacketReceived(Packet<?> packet) {
        if (this.cycle.isRunning()) {
            if (packet instanceof EntityDamageS2CPacket) {
                EntityDamageS2CPacket damagePacket = (EntityDamageS2CPacket)packet;
                this.handleDamage(damagePacket);
            } else if (packet instanceof GameMessageS2CPacket) {
                GameMessageS2CPacket gameMessagePacket = (GameMessageS2CPacket)packet;
                this.handleServerMessage(gameMessagePacket.content().getString(), !gameMessagePacket.overlay());
            } else if (packet instanceof TitleS2CPacket) {
                TitleS2CPacket titlePacket = (TitleS2CPacket)packet;
                this.handleServerMessage(titlePacket.text().getString(), false);
            } else if (packet instanceof SubtitleS2CPacket) {
                SubtitleS2CPacket subtitlePacket = (SubtitleS2CPacket)packet;
                this.handleServerMessage(subtitlePacket.text().getString(), false);
            }
        }
    }

    public void onPacketSent(Packet<?> packet) {
        PlayerInteractEntityC2SPacket interactPacket;
        if (!this.sendingOwnCommand && (packet instanceof PlayerInteractBlockC2SPacket || packet instanceof CommandExecutionC2SPacket || packet instanceof ChatCommandSignedC2SPacket || packet instanceof PlayerInteractEntityC2SPacket && AutoRtp.isManualEntityInteraction(interactPacket = (PlayerInteractEntityC2SPacket)packet))) {
            this.lastManualInteractionAt = System.currentTimeMillis();
        }
    }

    private static boolean isManualEntityInteraction(PlayerInteractEntityC2SPacket packet) {
        return true;
    }

    private void handleServerMessage(String message, boolean fromChat) {
        boolean teleporting;
        long now = System.currentTimeMillis();
        teleporting = this.cycle.currentPhase() == AutoRtpSchedule.AutoRtpPhase.TELEPORTING;
        if (!(!teleporting && !this.cycle.wasSentWithin(now, 5000L) || fromChat && RtpChatReply.isChatFromPlayer(message, AutoRtp.getOtherPlayerNames()))) {
            RtpChatReply reply = RtpChatReply.parseReply(message);
            boolean sentRecently = this.cycle.wasSentWithin(now, 2500L);
            switch (reply.replyKind()) {
                case COOLDOWN: {
                    this.rtpRequestSent = false;
                    this.cycle.onCooldownRefusal(now, reply.durationMillis());
                    this.announceLongCooldown(now, reply.durationMillis());
                    break;
                }
                case WARMUP: {
                    this.cycle.onWarmupStarted(now, reply.durationMillis(), this.buildCycleSettings());
                    if (reply.getFollowUpCooldownMillis() < 0L) break;
                    this.cycle.applyServerCooldown(now, reply.getFollowUpCooldownMillis());
                    this.announceLongCooldown(now, reply.getFollowUpCooldownMillis());
                    break;
                }
                case CANCELLED: {
                    this.rtpRequestSent = false;
                    this.cycle.onTeleportCancelled(now);
                    break;
                }
                case UNKNOWN_COMMAND: {
                    if (!sentRecently) break;
                    String unknownCommand = this.getRtpCommand();
                    this.stopWithRestartHint("The server does not know /" + unknownCommand + ", check rtp-command. Auto RTP stopped.");
                    break;
                }
                case NO_PERMISSION: {
                    if (!sentRecently) break;
                    String deniedCommand = this.getRtpCommand();
                    this.stopWithRestartHint("No permission for /" + deniedCommand + ". Auto RTP stopped.");
                    break;
                }
                case COMBAT: {
                    if (!teleporting || !sentRecently) break;
                    this.stopWithRestartHint("In combat, Auto RTP stopped.");
                }
            }
        }
    }

    private void announceLongCooldown(long now, long cooldownMillis) {
        long cooldownEnd = now + cooldownMillis;
        if (cooldownMillis >= 60000L && cooldownEnd > this.announcedCooldownUntil + 5000L) {
            this.announcedCooldownUntil = cooldownEnd;
            String durationText = AutoRtp.formatDuration(cooldownMillis);
            this.host.notifyInfo("Server cooldown " + durationText + ", Auto RTP waits.");
        }
    }

    private static List<String> getOtherPlayerNames() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
        if (networkHandler == null) {
            return List.of();
        }
        ClientPlayerEntity player = client.player;
        UUID ownUuid = player == null ? null : player.getUuid();
        String ownName = player == null ? null : player.getGameProfile().name();
        ArrayList<String> playerNames = new ArrayList<String>();
        for (PlayerListEntry playerEntry : networkHandler.getPlayerList()) {
            GameProfile profile = playerEntry.getProfile();
            if (profile == null || profile.name() == null || Objects.equals(profile.id(), ownUuid) || profile.name().equalsIgnoreCase(ownName)) continue;
            playerNames.add(profile.name());
        }
        return playerNames;
    }

    private void handleDamage(EntityDamageS2CPacket packet) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player != null && client.world != null && packet.entityId() == player.getId()) {
            Entity attacker;
            Entity entity = attacker = packet.sourceCauseId() >= 0 ? client.world.getEntityById(packet.sourceCauseId()) : null;
            if (attacker != player) {
                boolean attackedByPlayer;
                attackedByPlayer = attacker instanceof PlayerEntity || packet.sourceType().matchesKey(DamageTypes.PLAYER_ATTACK) || packet.sourceType().matchesKey(DamageTypes.PLAYER_EXPLOSION);
                if (attackedByPlayer) {
                    String attackerName;
                    String computedAttackerName;
                    if (attacker instanceof PlayerEntity) {
                        PlayerEntity attackingPlayer = (PlayerEntity)attacker;
                        computedAttackerName = attackingPlayer.getGameProfile().name();
                    } else {
                        computedAttackerName = "a player";
                    }
                    String hitByName = attackerName = computedAttackerName;
                    this.stopWithRestartHint("Hit by " + hitByName + ", Auto RTP stopped (combat).");
                }
            }
        }
    }

    private boolean handleRtpMenu(MinecraftClient client, ClientPlayerEntity player, long now, AutoRtpSchedule.AutoRtpTimings settings) {
        if (this.stopIfPotentialFind()) {
            return true;
        }
        if (this.cycle.currentPhase() == AutoRtpSchedule.AutoRtpPhase.TELEPORTING && AutoRtp.isContainerScreenOpen(client, player)) {
            ScreenHandler screenHandler = player.currentScreenHandler;
            if (screenHandler.syncId != this.rtpMenuSyncId) {
                if (screenHandler.syncId == this.ignoredMenuSyncId) {
                    return false;
                }
                if (!this.isRtpMenuExpected(now)) {
                    this.ignoredMenuSyncId = screenHandler.syncId;
                    return false;
                }
                if (this.menuClickCount >= 3) {
                    this.stopWithRestartHint("The RTP menu keeps opening, Auto RTP stopped.");
                    return true;
                }
                this.rtpMenuSyncId = screenHandler.syncId;
                this.menuOpenedAt = now;
                this.menuItemClicked = false;
                this.cycle.extendTeleportDeadline(now, settings);
            }
            if (!this.menuItemClicked && now - this.menuOpenedAt >= 300L) {
                boolean stillWaiting;
                ArrayList<String> itemNames = new ArrayList<String>();
                String menuItem = this.host.getMenuItemSetting().trim();
                int slotId = AutoRtp.findMenuSlot(screenHandler, menuItem, itemNames);
                stillWaiting = now - this.menuOpenedAt < 2500L;
                if (menuItem.isEmpty()) {
                    if (itemNames.isEmpty() && stillWaiting) {
                        return false;
                    }
                    String itemListHint = AutoRtp.describeMenuItems(itemNames);
                    this.stopWithRestartHint("The RTP command opened a menu, set menu-item to the item to click" + itemListHint + ". Auto RTP stopped.");
                    return true;
                }
                if (slotId >= 0) {
                    if (this.stopIfPotentialFind()) {
                        return true;
                    }
                    client.interactionManager.clickSlot(screenHandler.syncId, slotId, 0, SlotActionType.PICKUP, player);
                    this.menuItemClicked = true;
                    ++this.menuClickCount;
                    this.lastMenuClickAt = now;
                    this.cycle.extendTeleportDeadline(now, settings);
                    return false;
                }
                if (stillWaiting) {
                    return false;
                }
                String availableItems = AutoRtp.describeMenuItems(itemNames);
                String wantedItem = menuItem;
                this.stopWithRestartHint("No \"" + wantedItem + "\" in the RTP menu" + availableItems + ". Auto RTP stopped.");
                return true;
            }
            return false;
        }
        return false;
    }

    private boolean isRtpMenuExpected(long now) {
        return this.commandSentAt != Long.MIN_VALUE && this.lastManualInteractionAt < this.commandSentAt ? now - this.commandSentAt <= 4000L || this.menuClickCount > 0 && now - this.lastMenuClickAt <= 4000L : false;
    }

    private static int findMenuSlot(ScreenHandler screenHandler, String menuItemList, List<String> seenNames) {
        ArrayList<Slot> itemSlots = new ArrayList<Slot>();
        ArrayList<String> displayNames = new ArrayList<String>();
        ArrayList<String> itemIds = new ArrayList<String>();
        for (Slot slot : screenHandler.slots) {
            if (slot.inventory instanceof PlayerInventory) break;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) continue;
            String displayName = RtpChatReply.normalizeChatText(stack.getName().getString());
            itemSlots.add(slot);
            displayNames.add(displayName);
            itemIds.add(Registries.ITEM.getId(stack.getItem()).getPath());
            if (displayName.isEmpty() || seenNames.contains(displayName)) continue;
            seenNames.add(displayName);
        }
        for (String wantedEntry : menuItemList.split(",")) {
            String wantedName = RtpChatReply.normalizeChatText(wantedEntry);
            if (wantedName.isEmpty()) continue;
            String wantedId = wantedName.replace(' ', '_');
            for (int slotIndex = 0; slotIndex < itemSlots.size(); ++slotIndex) {
                if (!displayNames.get(slotIndex).contains(wantedName) && !itemIds.get(slotIndex).equals(wantedId)) continue;
                return itemSlots.get(slotIndex).id;
            }
        }
        return -1;
    }

    private static String describeMenuItems(List<String> itemNames) {
        if (itemNames.isEmpty()) {
            return "";
        }
        List<String> listedNames = itemNames.size() > 10 ? itemNames.subList(0, 10) : itemNames;
        String ellipsis = itemNames.size() > listedNames.size() ? ", ..." : "";
        String joinedNames = String.join((CharSequence)", ", listedNames);
        return " (items: " + joinedNames + ellipsis + ")";
    }

    private static boolean isContainerScreenOpen(MinecraftClient client, ClientPlayerEntity player) {
        return player.currentScreenHandler != player.playerScreenHandler && client.currentScreen instanceof HandledScreen;
    }

    private boolean isRtpMenuShowing(MinecraftClient client, ClientPlayerEntity player) {
        return this.rtpMenuSyncId >= 0 && AutoRtp.isContainerScreenOpen(client, player) && player.currentScreenHandler.syncId == this.rtpMenuSyncId;
    }

    private void closeRtpMenu(ClientPlayerEntity player) {
        if (this.rtpMenuSyncId >= 0 && player.currentScreenHandler != player.playerScreenHandler && player.currentScreenHandler.syncId == this.rtpMenuSyncId) {
            player.closeHandledScreen();
        }
    }

    private void resetMenuState() {
        this.rtpMenuSyncId = -1;
        this.ignoredMenuSyncId = -1;
        this.menuItemClicked = false;
        this.menuClickCount = 0;
    }

    private boolean stopIfPotentialFind() {
        String findReason = this.host.activityv4PotentialFindReason();
        return findReason != null && this.activityv4StopForPotentialFind(findReason);
    }

    public long activityv4SessionGeneration() {
        return this.sessionGeneration;
    }

    public boolean activityv4StopForPotentialFind(String findReason) {
        if (!this.cycle.isRunning()) {
            return false;
        }
        boolean teleportStillPending = this.rtpRequestSent && this.cycle.isAwaitingTeleport();
        String reasonText = findReason;
        this.stopWithRestartHint("Auto RTP stopped: " + reasonText + ".");
        if (teleportStillPending) {
            this.host.notifyWarning("An RTP request was already sent to the server. Move to cancel it if your server supports movement cancellation, or use its cancel command.");
        }
        return true;
    }

    private void updateStatusMessage(long now, String pauseReason, AutoRtpSchedule.AutoRtpTimings settings) {
        String statusText;
        String prefix = this.formatStatusPrefix(settings);
        if (pauseReason != null) {
            String pauseText = pauseReason;
            String pausedPrefix = prefix;
            statusText = pausedPrefix + " - paused, " + pauseText;
        } else {
            long waitMillis = this.cycle.millisUntilNextSend(now);
            statusText = switch (this.cycle.currentPhase()) {
                case AutoRtpSchedule.AutoRtpPhase.TELEPORTING -> {
                    String teleportPrefix = prefix;
                    yield teleportPrefix + " - waiting for the teleport";
                }
                case AutoRtpSchedule.AutoRtpPhase.SCANNING -> {
                    String scanLeftText = AutoRtp.formatDuration(this.cycle.scanTimeRemaining(now));
                    String scanPrefix = prefix;
                    yield scanPrefix + " - scanning, " + scanLeftText + " left";
                }
                case AutoRtpSchedule.AutoRtpPhase.WAITING -> {
                    if (this.cycle.serverCooldownRemaining(now) > 0L) {
                        String cooldownWaitText = AutoRtp.formatDuration(waitMillis);
                        String cooldownPrefix = prefix;
                        yield cooldownPrefix + " - server cooldown, next in " + cooldownWaitText;
                    }
                    if (this.cycle.completedTeleportCount() == 0 && this.cycle.usedTeleportCount() == 0) {
                        String computedStartDelaySuffix;
                        if (waitMillis >= 1000L) {
                            String startDelayText = AutoRtp.formatDuration(waitMillis);
                            computedStartDelaySuffix = " in " + startDelayText;
                        } else {
                            computedStartDelaySuffix = "";
                        }
                        String startDelaySuffix = computedStartDelaySuffix;
                        String startPrefix = prefix;
                        yield startPrefix + " - starting" + startDelaySuffix;
                    }
                    if (!this.lastAttemptTeleported) {
                        String retryDelayText = AutoRtp.formatDuration(waitMillis);
                        String retryPrefix = prefix;
                        yield retryPrefix + " - no teleport, retry in " + retryDelayText;
                    }
                    if (this.cycle.isWaitingForChunks(now)) {
                        String loadingPrefix = prefix;
                        yield loadingPrefix + " - no base yet, chunks still loading";
                    }
                    String nextDelayText = AutoRtp.formatDuration(waitMillis);
                    String nextPrefix = prefix;
                    yield nextPrefix + " - no base, next in " + nextDelayText;
                }
                default -> "";
            };
        }
        this.showActionBar(now, statusText, this.cycle.currentPhase() != AutoRtpSchedule.AutoRtpPhase.TELEPORTING && now - this.lastStatusSentAt >= 2000L);
    }

    private String formatStatusPrefix(AutoRtpSchedule.AutoRtpTimings settings) {
        String computedLimitText;
        int computedAttemptNumber = this.cycle.usedTeleportCount();
        if (settings.teleportLimit() > 0) {
            int maxTeleports = settings.teleportLimit();
            computedLimitText = "/" + maxTeleports;
        } else {
            computedLimitText = "";
        }
        String limitText = computedLimitText;
        int attemptNumber = computedAttemptNumber;
        return "Auto RTP #" + attemptNumber + limitText;
    }

    private void showActionBar(long now, String text, boolean force) {
        if (!(text.isEmpty() || text.equals(this.lastStatusText) && !force)) {
            this.lastStatusText = text;
            this.lastStatusSentAt = now;
            ClientPlayerEntity player = MinecraftClient.getInstance().player;
            if (player != null) {
                player.sendMessage(Text.literal(text), true);
            }
        }
    }

    private AutoRtpSchedule.AutoRtpTimings buildCycleSettings() {
        return new AutoRtpSchedule.AutoRtpTimings(this.host.getScanTimeMillis(), this.host.getMinIntervalMillis(), this.host.getTeleportTimeoutMillis(), this.host.getMaxTeleports());
    }

    private String getRtpCommand() {
        String command = this.host.getRtpCommandSetting().trim();
        while (command.startsWith("/")) {
            command = command.substring(1).trim();
        }
        return command.isEmpty() ? "rtp" : command;
    }

    private static Vec3d positionOf(ClientPlayerEntity player) {
        return new Vec3d(player.getX(), player.getY(), player.getZ());
    }

    private static String formatDuration(long millis) {
        String formattedDuration;
        long totalSeconds = (millis + 999L) / 1000L;
        if (totalSeconds >= 120L) {
            formattedDuration = String.format(Locale.ROOT, "%dm %ds", totalSeconds / 60L, totalSeconds % 60L);
        } else {
            long seconds = totalSeconds;
            formattedDuration = seconds + "s";
        }
        return formattedDuration;
    }

    private static String rtpCountSuffix(int count) {
        return count == 1 ? " RTP" : " RTPs";
    }

    public static interface AutoRtpHost {
        default public String activityv4PotentialFindReason() {
            return null;
        }

        default public boolean activityv4InvestigationPending() {
            return false;
        }

        public String getRtpCommandSetting();

        public long getScanTimeMillis();

        public long getMinIntervalMillis();

        public long getTeleportTimeoutMillis();

        public int getMaxTeleports();

        public String getMenuItemSetting();

        public boolean isSoundEnabled();

        public boolean isShowCoordinates();

        public void notifyInfo(String message);

        public void notifyWarning(String message);

        public void disableSetting();
    }
}
