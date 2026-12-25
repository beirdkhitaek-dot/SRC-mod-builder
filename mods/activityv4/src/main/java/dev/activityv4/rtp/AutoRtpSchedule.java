package dev.activityv4.rtp;

public final class AutoRtpSchedule {
    public static final long MIN_SEND_SPACING_MILLIS = 3000L;
    public static final long MIN_SCAN_MILLIS = 2000L;
    public static final long MIN_DELAY_MILLIS = 3000L;
    public static final long COOLDOWN_PADDING_MILLIS = 1000L;
    public static final long MAX_SERVER_COOLDOWN_MILLIS = 900000L;
    public static final long MAX_WARMUP_MILLIS = 60000L;
    public static final long REFUSAL_GRACE_MILLIS = 2000L;
    public static final long CHUNK_QUIET_MILLIS = 1500L;
    public static final long MAX_CHUNK_WAIT_MILLIS = 8000L;
    public static final long LATE_TELEPORT_WINDOW_MILLIS = 5000L;
    public static final int MAX_CONSECUTIVE_FAILURES = 5;
    private static final long NEVER = -2305843009213693952L;
    private AutoRtpPhase phase = AutoRtpPhase.OFF;
    private int usedTeleports;
    private int completedTeleports;
    private int consecutiveFailures;
    private boolean refused;
    private boolean arrivedThisAttempt;
    private boolean useRefunded;
    private long lastSentAt = -2305843009213693952L;
    private long serverCooldownUntil;
    private long nextIntervalAt;
    private long holdUntil;
    private long teleportDeadline;
    private long scanEndsAt;
    private long waitingSince;
    private long attemptEndedAt = -2305843009213693952L;
    private long lastChunkAt = -2305843009213693952L;

    public void start(long now, AutoRtpTimings timings) {
        this.phase = AutoRtpPhase.WAITING;
        this.consecutiveFailures = 0;
        this.completedTeleports = 0;
        this.usedTeleports = 0;
        this.useRefunded = false;
        this.arrivedThisAttempt = false;
        this.refused = false;
        this.nextIntervalAt = this.lastSentAt == -2305843009213693952L ? now : Math.max(now, this.lastSentAt + timings.intervalMillis());
        this.holdUntil = 0L;
        this.waitingSince = now;
        this.attemptEndedAt = -2305843009213693952L;
        this.lastChunkAt = -2305843009213693952L;
    }

    public void stop() {
        this.phase = AutoRtpPhase.OFF;
    }

    public void clearServerCooldown() {
        this.serverCooldownUntil = 0L;
    }

    public AutoRtpAction advance(long now, AutoRtpTimings timings) {
        switch (this.phase.ordinal()) {
            case 1: {
                if (now < this.nextSendAt()) {
                    return AutoRtpAction.NONE;
                }
                if (timings.teleportLimit() > 0 && this.usedTeleports >= timings.teleportLimit()) {
                    return AutoRtpAction.LIMIT;
                }
                ++this.usedTeleports;
                this.lastSentAt = now;
                this.teleportDeadline = now + timings.teleportTimeoutMillis();
                this.useRefunded = false;
                this.arrivedThisAttempt = false;
                this.refused = false;
                this.phase = AutoRtpPhase.TELEPORTING;
                return AutoRtpAction.SEND;
            }
            case 2: {
                if (now < this.teleportDeadline) {
                    return AutoRtpAction.NONE;
                }
                if (this.refused) {
                    this.usedTeleports = Math.max(0, this.usedTeleports - 1);
                    this.useRefunded = true;
                } else {
                    if (this.consecutiveFailures + 1 >= 5) {
                        this.consecutiveFailures = 5;
                        return AutoRtpAction.GAVE_UP;
                    }
                    ++this.consecutiveFailures;
                }
                this.returnToWaiting(now, timings);
                return AutoRtpAction.TIMED_OUT;
            }
            case 3: {
                if (now < this.scanEndsAt) {
                    return AutoRtpAction.NONE;
                }
                this.returnToWaiting(now, timings);
                return AutoRtpAction.SCAN_CLEAR;
            }
        }
        return AutoRtpAction.NONE;
    }

    public void onTeleportArrived(long now, AutoRtpTimings timings) {
        if (this.phase == AutoRtpPhase.TELEPORTING) {
            this.phase = AutoRtpPhase.SCANNING;
            ++this.completedTeleports;
            this.consecutiveFailures = 0;
            this.refused = false;
            this.arrivedThisAttempt = true;
            this.scanEndsAt = now + timings.scanMillis();
        }
    }

    public void extendScan(long now, AutoRtpTimings timings) {
        if (this.phase == AutoRtpPhase.SCANNING) {
            this.scanEndsAt = Math.max(this.scanEndsAt, now + timings.scanMillis());
        }
    }

    public boolean acceptLateTeleport(long now, AutoRtpTimings timings) {
        if (this.phase == AutoRtpPhase.WAITING && this.attemptEndedAt != -2305843009213693952L && now - this.attemptEndedAt <= 5000L) {
            if (!this.arrivedThisAttempt) {
                ++this.completedTeleports;
                if (this.useRefunded) {
                    ++this.usedTeleports;
                }
            }
            this.phase = AutoRtpPhase.SCANNING;
            this.consecutiveFailures = 0;
            this.refused = false;
            this.arrivedThisAttempt = true;
            this.useRefunded = false;
            this.attemptEndedAt = -2305843009213693952L;
            this.scanEndsAt = now + timings.scanMillis();
            return true;
        }
        return false;
    }

    public void onCooldownRefusal(long now, long cooldownDuration) {
        if (this.phase != AutoRtpPhase.OFF) {
            this.applyServerCooldown(now, cooldownDuration);
            if (this.phase == AutoRtpPhase.TELEPORTING) {
                this.refused = true;
                this.teleportDeadline = Math.min(this.teleportDeadline, now + 2000L);
            }
        }
    }

    public void applyServerCooldown(long now, long cooldownDuration) {
        if (this.phase != AutoRtpPhase.OFF) {
            long cooldownWithPadding = Math.min(900000L, Math.max(0L, cooldownDuration)) + 1000L;
            this.serverCooldownUntil = Math.max(this.serverCooldownUntil, now + cooldownWithPadding);
        }
    }

    public void onWarmupStarted(long now, long warmupDuration, AutoRtpTimings timings) {
        if (this.phase == AutoRtpPhase.TELEPORTING && !this.refused) {
            this.teleportDeadline = Math.max(this.teleportDeadline, now + Math.min(60000L, Math.max(0L, warmupDuration)) + timings.teleportTimeoutMillis());
        }
    }

    public void extendTeleportDeadline(long now, AutoRtpTimings timings) {
        if (this.phase == AutoRtpPhase.TELEPORTING) {
            this.teleportDeadline = Math.max(this.teleportDeadline, now + timings.teleportTimeoutMillis());
        }
    }

    public void onTeleportCancelled(long now) {
        if (this.phase == AutoRtpPhase.TELEPORTING && !this.refused) {
            this.teleportDeadline = Math.min(this.teleportDeadline, now);
        }
    }

    public void abortAttempt(long now, AutoRtpTimings timings) {
        if (this.phase == AutoRtpPhase.TELEPORTING || this.phase == AutoRtpPhase.SCANNING) {
            this.returnToWaiting(now, timings);
        }
    }

    public void holdOffUntil(long resumeAt) {
        this.holdUntil = Math.max(this.holdUntil, resumeAt);
    }

    public void onChunkReceived(long receivedAt) {
        this.lastChunkAt = receivedAt;
    }

    private void returnToWaiting(long now, AutoRtpTimings timings) {
        this.phase = AutoRtpPhase.WAITING;
        this.refused = false;
        this.nextIntervalAt = Math.max(now, this.lastSentAt + timings.intervalMillis());
        this.waitingSince = now;
        this.attemptEndedAt = now;
    }

    private long earliestAllowedSendAt() {
        long blockedUntil = Math.max(this.nextIntervalAt, Math.max(this.holdUntil, this.serverCooldownUntil));
        return this.lastSentAt == -2305843009213693952L ? blockedUntil : Math.max(blockedUntil, this.lastSentAt + 3000L);
    }

    private long chunkSettleDeadline() {
        return this.lastChunkAt == -2305843009213693952L ? 0L : Math.min(this.lastChunkAt + 1500L, this.waitingSince + 8000L);
    }

    private long nextSendAt() {
        return Math.max(this.earliestAllowedSendAt(), this.chunkSettleDeadline());
    }

    public AutoRtpPhase currentPhase() {
        return this.phase;
    }

    public boolean isRunning() {
        return this.phase != AutoRtpPhase.OFF;
    }

    public boolean isAwaitingTeleport() {
        return this.phase == AutoRtpPhase.TELEPORTING && !this.refused;
    }

    public int usedTeleportCount() {
        return this.usedTeleports;
    }

    public int completedTeleportCount() {
        return this.completedTeleports;
    }

    public boolean wasSentWithin(long now, long windowMillis) {
        return this.lastSentAt != -2305843009213693952L && now - this.lastSentAt <= windowMillis;
    }

    public long millisUntilNextSend(long now) {
        return Math.max(0L, this.nextSendAt() - now);
    }

    public boolean isWaitingForChunks(long now) {
        return this.phase == AutoRtpPhase.WAITING && now >= this.earliestAllowedSendAt() && now < this.chunkSettleDeadline();
    }

    public long serverCooldownRemaining(long now) {
        return Math.max(0L, this.serverCooldownUntil - now);
    }

    public long scanTimeRemaining(long now) {
        return this.phase == AutoRtpPhase.SCANNING ? Math.max(0L, this.scanEndsAt - now) : 0L;
    }

    public static enum AutoRtpPhase {
        OFF,
        WAITING,
        TELEPORTING,
        SCANNING;

    }

    public record AutoRtpTimings(long scanMillis, long intervalMillis, long teleportTimeoutMillis, int teleportLimit) {
        public AutoRtpTimings(long scanMillis, long intervalMillis, long teleportTimeoutMillis, int teleportLimit) {
            long clampedScanMillis = Math.max(2000L, scanMillis);
            long clampedIntervalMillis = Math.max(3000L, intervalMillis);
            long clampedTimeoutMillis = Math.max(3000L, teleportTimeoutMillis);
            int clampedLimit = Math.max(0, teleportLimit);
            this.scanMillis = clampedScanMillis;
            this.intervalMillis = clampedIntervalMillis;
            this.teleportTimeoutMillis = clampedTimeoutMillis;
            this.teleportLimit = clampedLimit;
        }
    }

    public static enum AutoRtpAction {
        NONE,
        SEND,
        TIMED_OUT,
        SCAN_CLEAR,
        LIMIT,
        GAVE_UP;

    }
}
