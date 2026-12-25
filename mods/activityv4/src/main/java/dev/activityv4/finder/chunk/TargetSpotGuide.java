package dev.activityv4.finder.chunk;

import dev.activityv4.render.marker.MarkerStyleOption;

public final class TargetSpotGuide {
    public double x;
    public double y;
    public double z;
    private ChunkClueScanner spotScanner;
    private ChunkClueScanner.ScanChunk current;
    private long reached;
    private long lastChimeNanos;
    private double lastPlayerX;
    private double lastPlayerZ;
    private boolean tracking;
    private int settingsSignature;

    public void clear() {
        this.spotScanner = null;
        this.current = null;
        this.tracking = false;
        this.lastChimeNanos = 0L;
        this.reached = 0L;
    }

    public void tick(double playerX, double playerZ) {
        if (this.tracking && Math.hypot(playerX - this.lastPlayerX, playerZ - this.lastPlayerZ) > 256.0) {
            this.clear();
        }
        this.lastPlayerX = playerX;
        this.lastPlayerZ = playerZ;
        this.tracking = true;
        int signature = MarkerStyleOption.ENHANCED.get() * 16 + MarkerStyleOption.MODE.get() * 2 + MarkerStyleOption.NOHOLES.get();
        if (signature != this.settingsSignature) {
            this.current = null;
            this.reached = 0L;
            this.settingsSignature = signature;
        }
        if (this.spotScanner == null) {
            this.spotScanner = new ChunkClueScanner();
        }
        this.spotScanner.tick(playerX, playerZ);
    }

    public static double frameHeight(double previousY, double currentY, float tickProgress) {
        if (Math.abs(currentY - previousY) > 8.0 || !Double.isFinite(previousY) || !Float.isFinite(tickProgress)) {
            return currentY;
        }
        return previousY + (currentY - previousY) * (double)Math.clamp(tickProgress, 0.0f, 1.0f);
    }

    public boolean update(double markerY, double playerX, double playerZ, long nowNanos) {
        ChunkClueScanner.ScanChunk chosenSpot;
        if (this.spotScanner == null) {
            return false;
        }
        this.y = markerY;
        if (this.current != null) {
            if (Math.hypot(this.x - playerX, this.z - playerZ) <= 16.0) {
                if (this.reached == 0L) {
                    this.reached = nowNanos;
                }
                if (nowNanos - this.reached >= 30000000000L) {
                    this.spotScanner.visit(nowNanos);
                    this.current = null;
                }
            } else if (Math.hypot(this.x - playerX, this.z - playerZ) > 32.0) {
                this.reached = 0L;
            }
            if (this.current != null && this.reached != 0L && nowNanos - this.reached < 30000000000L) {
                return true;
            }
        }
        if ((chosenSpot = this.spotScanner.choose(playerX, playerZ, nowNanos)) == null) {
            this.current = null;
            this.reached = 0L;
            return false;
        }
        if (!chosenSpot.equals(this.current)) {
            this.current = chosenSpot;
            this.x = chosenSpot.centerX();
            this.z = chosenSpot.centerZ();
            this.reached = 0L;
            this.spotScanner.notifyPlayer();
            if (MarkerStyleOption.SOUND.get() != 0 && (this.lastChimeNanos == 0L || nowNanos - this.lastChimeNanos >= 3000000000L)) {
                this.lastChimeNanos = nowNanos;
                TargetChime.play();
            }
        }
        return true;
    }
}
