package dev.activityv4.rtp;

import java.util.Locale;

final class AutoRtpCycle {
    private Phase state = Phase.OFF;
    private long areaArrivedAt;
    private long nextRtpAllowedAt;
    private long confirmDeadline;
    private int sent;
    private boolean menuChoiceMade;
    private String status = "Auto RTP off";

    AutoRtpCycle() {
    }

    void start(long now) {
        this.sent = 0;
        this.nextRtpAllowedAt = now;
        this.arrived(now);
    }

    void stop(String reason) {
        this.state = Phase.OFF;
        this.status = reason;
    }

    String status() {
        return this.status;
    }

    boolean running() {
        return this.state != Phase.OFF;
    }

    boolean waiting() {
        return this.state == Phase.WAITING;
    }

    boolean canPickMenu() {
        return this.waiting() && !this.menuChoiceMade;
    }

    void menuPicked() {
        this.menuChoiceMade = true;
    }

    void arrived(long now) {
        this.state = Phase.SCAN;
        this.menuChoiceMade = false;
        this.areaArrivedAt = now;
        this.status = "Watching this area";
    }

    boolean advance(long now, boolean paused, boolean busy, int scanSeconds, int cooldownSeconds, int timeoutSeconds, int maxTeleports) {
        if (this.state == Phase.OFF) {
            return false;
        }
        if (this.waiting()) {
            if (now >= this.confirmDeadline) {
                this.stop("Stopped \u00b7 teleport was not confirmed");
            }
            return false;
        }
        if (busy || paused || now - this.areaArrivedAt < (long)scanSeconds * 1000L || now < this.nextRtpAllowedAt) {
            return false;
        }
        if (maxTeleports > 0 && this.sent >= maxTeleports) {
            this.stop("Stopped \u00b7 RTP limit reached");
            return false;
        }
        ++this.sent;
        this.state = Phase.WAITING;
        this.confirmDeadline = now + (long)timeoutSeconds * 1000L;
        this.nextRtpAllowedAt = now + (long)cooldownSeconds * 1000L;
        int attemptNumber = this.sent;
        this.status = "Waiting for RTP " + attemptNumber;
        return true;
    }

    static String command(String rawCommand) {
        String commandText;
        commandText = rawCommand == null ? "" : rawCommand.strip();
        if (commandText.startsWith("/")) {
            commandText = commandText.substring(1);
        }
        if (commandText.isBlank() || commandText.length() > 255 || commandText.codePoints().anyMatch(Character::isISOControl)) {
            return "";
        }
        return commandText;
    }

    static boolean matchesItem(String wantedList, String itemName) {
        if (wantedList == null || itemName == null) {
            return false;
        }
        String normalizedName = itemName.strip().toLowerCase(Locale.ROOT);
        for (String wantedEntry : wantedList.split(",")) {
            String normalizedEntry = wantedEntry.strip().toLowerCase(Locale.ROOT);
            if (normalizedEntry.isEmpty() || !normalizedEntry.equals(normalizedName)) continue;
            return true;
        }
        return false;
    }

    private static enum Phase {
        OFF,
        SCAN,
        WAITING;

    }
}
